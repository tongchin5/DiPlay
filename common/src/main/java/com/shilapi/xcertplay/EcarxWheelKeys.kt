package com.shilapi.xcertplay

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.malaysia.ConnectServiceApi.InputService.IInputService
import com.malaysia.ConnectServiceApi.InputService.IInputServiceCallback

/**
 * ECARX E02 steering-wheel media keys.
 *
 * The wheel is intercepted by `com.malaysia.ConnectService` before Android sees it. Its input
 * service maps next/previous to vendor codes and only forwards them to registered clients, so
 * without this client they are a no-op. ConnectService's exported `ServiceProxy` binds with extra
 * `ServiceName=InputService`; its `InputRegistCallback` filters the requested keys against the
 * codes it accepts.
 *
 * Mute is handled separately by [EcarxMuteKeyObserver], because ConnectService mutes the head unit
 * itself and does not call clients when the car Bluetooth is idle.
 */
internal object EcarxWheelKeys {
    private const val TAG = "DiPlay-EcarxWheel"
    private const val SERVICE_PACKAGE = "com.malaysia.ConnectService"
    private const val SERVICE_CLASS = "com.malaysia.ConnectService.ServiceProxy"
    private const val SERVICE_NAME = "InputService"
    private const val RETRY_MILLIS = 3_000L

    private val handler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var bound = false
    private var manager: IInputService? = null
    private var listener: IInputServiceCallback? = null

    /** Binds while a CarPlay session is active; safe to call repeatedly. */
    @Synchronized
    fun start(context: Context) {
        if (!EcarxConnectHeadUnit.detected) return
        appContext = context.applicationContext
        EcarxMuteKeyObserver.start()
        if (bound) return
        bindLocked()
    }

    /** Unbinds when the CarPlay session ends. */
    @Synchronized
    fun stop() {
        EcarxMuteKeyObserver.stop()
        listener?.let { registered ->
            runCatching { manager?.InputUnregistCallback(registered) }
        }
        listener = null
        manager = null
        handler.removeCallbacksAndMessages(null)
        val context = appContext
        if (bound && context != null) runCatching { context.unbindService(connection) }
        bound = false
        appContext = null
    }

    private fun bindLocked() {
        val context = appContext ?: return
        val intent = Intent().setComponent(ComponentName(SERVICE_PACKAGE, SERVICE_CLASS))
            .putExtra("ServiceName", SERVICE_NAME)
        bound = runCatching { context.bindService(intent, connection, Context.BIND_AUTO_CREATE) }
            .getOrDefault(false)
        Log.i(TAG, "bind ConnectService requested=$bound")
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val context = appContext ?: return
            if (service == null) return
            val keys = EcarxWheelKeyCodes.registeredKeys(
                AirPlayPersistence.loadCarBluetoothAudio(context),
            )
            if (keys.isEmpty()) {
                Log.i(TAG, "car Bluetooth audio on: next/previous stay with the head unit")
                return
            }
            val registered = object : IInputServiceCallback.Stub() {
                override fun onHkShortPress(key: Int): Boolean {
                    forward(key)
                    return true
                }

                override fun onHkLongPress(key: Int): Boolean = false
                override fun onHkRelease(key: Int): Boolean = false
                override fun onKeyPressed(key: Int): Boolean = false
                override fun onKeyReleased(key: Int): Boolean = false
            }
            val input = IInputService.Stub.asInterface(service)
            synchronized(this@EcarxWheelKeys) {
                manager = input
                listener = registered
            }
            runCatching { input.InputRegistCallback(keys, registered) }
                .onSuccess { accepted ->
                    Log.i(TAG, "registered wheel keys=${accepted.joinToString()}")
                }
                .onFailure { Log.w(TAG, "InputRegistCallback failed", it) }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            val retry: Boolean
            synchronized(this@EcarxWheelKeys) {
                manager = null
                listener = null
                retry = appContext != null
            }
            if (retry) {
                handler.postDelayed({
                    synchronized(this@EcarxWheelKeys) {
                        if (appContext != null && manager == null) {
                            bound = false
                            bindLocked()
                        }
                    }
                }, RETRY_MILLIS)
            }
        }
    }

    private fun forward(keyCode: Int) {
        val index = EcarxWheelKeyCodes.mediaButton(keyCode) ?: return
        CarPlayMediaKeys.onExternalMediaKey(index, "ecarx-connect")
    }
}
