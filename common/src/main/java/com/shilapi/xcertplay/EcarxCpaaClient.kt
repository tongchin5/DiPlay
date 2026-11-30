package com.shilapi.xcertplay

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.malaysia.ConnectServiceApi.CPAAService.CPAACallInfo
import com.malaysia.ConnectServiceApi.CPAAService.ICPAAService
import com.malaysia.ConnectServiceApi.CPAAService.ICPAAServiceCallback
import com.shilapi.xcertplay.orchestration.CarPlayController

/**
 * Values and pure decisions for the ECARX E02 `CPAAService` state, reverse-engineered from
 * `com.malaysia.ConnectService` and `com.malaysia.btphone`.
 */
internal object EcarxCpaa {
    const val CONNECT_STATE_UNCONNECTED = 0
    const val CONNECT_STATE_CAR_PLAY = 1
    const val CONNECT_TYPE_WIRELESS = 1
    const val PAGE_STATE_PASSIVE = 0
    const val PAGE_STATE_ACTIVE = 1
    const val PHONE_ANSWER = 1
    const val PHONE_RING_OFF = 0

    fun connectState(sessionActive: Boolean): Int =
        if (sessionActive) CONNECT_STATE_CAR_PLAY else CONNECT_STATE_UNCONNECTED

    fun pageState(active: Boolean): Int =
        if (active) PAGE_STATE_ACTIVE else PAGE_STATE_PASSIVE

    fun callAction(command: Int): EcarxCpaaCallAction? = when (command) {
        PHONE_ANSWER -> EcarxCpaaCallAction.ANSWER
        PHONE_RING_OFF -> EcarxCpaaCallAction.END
        else -> null
    }
}

internal enum class EcarxCpaaCallAction { ANSWER, END }

/**
 * ECARX E02 CarPlay state for `com.malaysia.ConnectService`.
 *
 * The head unit's Bluetooth phone app (`com.malaysia.btphone`) draws its native call window unless
 * ConnectService reports CarPlay connected and its page active. ConnectService only reports that
 * from clients registered through `ICPAAService.registerCallback`; the firmware expects the OEM
 * CarPlay app (`com.neu.CarPlay.App`), which is not installed on the units DiPlay runs on.
 *
 * This client binds the same exported `ServiceProxy` as [EcarxWheelKeys] with
 * `ServiceName=CPAAService`, publishes the CarPlay state and forwards the phone keys that
 * `com.malaysia.btphone` routes to the CarPlay client. It does not change Bluetooth pairing or
 * audio routing.
 */
internal object EcarxCpaaClient {
    private const val TAG = "DiPlay-EcarxCPAA"
    private const val SERVICE_PACKAGE = "com.malaysia.ConnectService"
    private const val SERVICE_CLASS = "com.malaysia.ConnectService.ServiceProxy"
    private const val SERVICE_NAME = "CPAAService"
    private const val RETRY_MILLIS = 3_000L

    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var appContext: Context? = null
    @Volatile private var controller: CarPlayController? = null
    @Volatile private var resumedScreens = 0

    private var bound = false
    private var manager: ICPAAService? = null
    private var listener: ICPAAServiceCallback? = null
    private var lastConnect = Int.MIN_VALUE
    private var lastPage = Int.MIN_VALUE
    private var lastType = Int.MIN_VALUE

    /** Binds while a CarPlay screen is open; safe to call repeatedly. */
    @Synchronized
    fun start(context: Context, controller: CarPlayController) {
        if (!EcarxConnectHeadUnit.detected) return
        appContext = context.applicationContext
        this.controller = controller
        if (manager == null) {
            if (!bound) bindLocked()
            return
        }
        registerLocked()
        publishLocked()
    }

    /** Unregisters and unbinds when the CarPlay screen closes. */
    @Synchronized
    fun stop() {
        val service = manager
        val callback = listener
        if (service != null && callback != null) {
            runCatching { service.unregisterCallback(callback) }
        }
        manager = null
        listener = null
        handler.removeCallbacksAndMessages(null)
        val context = appContext
        if (bound && context != null) runCatching { context.unbindService(connection) }
        bound = false
        appContext = null
        controller = null
        lastConnect = Int.MIN_VALUE
        lastPage = Int.MIN_VALUE
        lastType = Int.MIN_VALUE
    }

    /** The CarPlay screen resumed: a call arriving now must stay in CarPlay. */
    fun screenResumed() {
        resumedScreens += 1
        publish()
    }

    /** The CarPlay screen paused: the native phone UI may come back. */
    fun screenPaused() {
        if (resumedScreens > 0) resumedScreens -= 1
        publish()
    }

    /** The AirPlay session started or ended; refresh the states ConnectService caches. */
    fun sessionChanged() = publish()

    private fun publish() {
        synchronized(this) { publishLocked() }
    }

    private fun bindLocked() {
        val context = appContext ?: return
        val intent = Intent()
            .setComponent(ComponentName(SERVICE_PACKAGE, SERVICE_CLASS))
            .setAction(SERVICE_CLASS)
            .setType("ServiceProxy/$SERVICE_NAME")
            .putExtra("ServiceName", SERVICE_NAME)
        bound = runCatching { context.bindService(intent, connection, Context.BIND_AUTO_CREATE) }
            .getOrDefault(false)
        Log.i(TAG, "bind ConnectService requested=$bound")
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service == null) {
                Log.w(TAG, "ConnectService returned no CPAAService binder")
                return
            }
            synchronized(this@EcarxCpaaClient) {
                if (appContext == null) return
                manager = ICPAAService.Stub.asInterface(service)
                registerLocked()
                publishLocked()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            val retry: Boolean
            synchronized(this@EcarxCpaaClient) {
                manager = null
                listener = null
                lastConnect = Int.MIN_VALUE
                lastPage = Int.MIN_VALUE
                lastType = Int.MIN_VALUE
                retry = appContext != null
            }
            if (retry) {
                handler.postDelayed({
                    synchronized(this@EcarxCpaaClient) {
                        if (appContext != null && manager == null) {
                            bound = false
                            bindLocked()
                        }
                    }
                }, RETRY_MILLIS)
            }
        }
    }

    /** Registers once per binder; the vendor keeps the callback until unregister or binder death. */
    private fun registerLocked() {
        if (listener != null) return
        val service = manager ?: return
        val callback = object : ICPAAServiceCallback.Stub() {
            override fun onGetCPAAConnectState(): Int = connectState()

            override fun onGetCPAAConnectType(): Int = EcarxCpaa.CONNECT_TYPE_WIRELESS

            override fun onGetPageState(): Int = pageState()

            override fun onGetPhoneCallState(): Int = 0

            override fun onGetAudioState(): Int = 0

            override fun onGetMicState(): Int = 0

            override fun onGetNavState(): Int = 0

            override fun onGetCPAAVRState(): Int = 0

            override fun onGetCPAAState(type: Int): Int = 0

            override fun onCommand(command: Int): Boolean = false

            override fun onIHUStateForJson(json: String?): Boolean = false

            override fun onGetCallInfo(): CPAACallInfo? = null

            override fun onGetCallInfoForJson(): String? = null

            override fun onDisConnectCPAA(): Int = -1

            override fun onOpenMusic(): Int = -1

            override fun onToHome(): Int = -1

            override fun onOpenNav(): Int = -1

            override fun onControlCall(action: Int): Int {
                val callAction = EcarxCpaa.callAction(action) ?: return -1
                val target = controller ?: CarPlayBackgroundSession.snapshot()?.controller
                val sent = when (callAction) {
                    EcarxCpaaCallAction.ANSWER -> target?.answerCall() == true
                    EcarxCpaaCallAction.END -> target?.endCall() == true
                }
                Log.i(TAG, "controlCall=$action sent=$sent")
                return if (sent) 0 else -1
            }

            override fun onOpenCPAA(flag: Int): Int {
                bringToFront()
                return 0
            }

            override fun onOpenPhoneCall(): Int {
                bringToFront()
                return 0
            }
        }
        val registered = runCatching { service.registerCallback(callback) }.getOrDefault(false)
        if (!registered) {
            Log.w(TAG, "registerCallback refused")
            return
        }
        listener = callback
        lastConnect = Int.MIN_VALUE
        lastPage = Int.MIN_VALUE
        lastType = Int.MIN_VALUE
        Log.i(TAG, "registered with ConnectService")
    }

    private fun connectState(): Int =
        EcarxCpaa.connectState(controller?.activeAirPlaySession() != null)

    private fun pageState(): Int = EcarxCpaa.pageState(resumedScreens > 0)

    /** Pushes state changes to ConnectService, which forwards them to com.malaysia.btphone. */
    private fun publishLocked() {
        val service = manager ?: return
        if (listener == null) return
        val connect = connectState()
        if (lastConnect != connect) {
            val sent = runCatching { service.notifyCPAAConnectStateChange(connect) }.getOrDefault(false)
            if (sent) {
                lastConnect = connect
                Log.i(TAG, "connect state=$connect")
            }
        }
        val type = EcarxCpaa.CONNECT_TYPE_WIRELESS
        if (lastType != type) {
            val sent = runCatching { service.notifyCPAAConnectTypeChange(type) }.getOrDefault(false)
            if (sent) {
                lastType = type
                Log.i(TAG, "connect type=$type")
            }
        }
        val page = pageState()
        if (lastPage != page) {
            val sent = runCatching { service.notifyPageStateChange(page) }.getOrDefault(false)
            if (sent) {
                lastPage = page
                Log.i(TAG, "page state=$page")
            }
        }
    }

    private fun bringToFront() {
        handler.post {
            val context = appContext ?: return@post
            runCatching {
                context.startActivity(
                    CarPlayScreen.intent(context)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT),
                )
            }.onFailure { Log.w(TAG, "could not open CarPlay", it) }
        }
    }
}
