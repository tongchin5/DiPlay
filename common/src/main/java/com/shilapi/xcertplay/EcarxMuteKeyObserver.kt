package com.shilapi.xcertplay

import android.content.Context
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.SystemClock
import android.util.Log

/**
 * Reads the ECARX E02 wheel's mute key from the vendor input service.
 *
 * `com.malaysia.ConnectService` calls `SettingService.reqSetMute()` for this key, which mutes the
 * head unit, and does not notify its clients unless the car Bluetooth is connected. A second
 * `IInputManager.requestKeysInterception` observer receives the raw code. On a short press DiPlay
 * reads the resulting IHU mute state and drives CarPlay with explicit PAUSE/PLAY, so the head unit
 * mutes and CarPlay pauses on the same button.
 *
 * The vendor `IInputManager` is not in the public SDK. It is reached through the framework binder:
 * `InputManagerService.requestKeysInterception` in this firmware has no permission or UID check.
 * The observer is registered only for [EcarxWheelKeyCodes.KEY_MUTE], but the framework broadcasts
 * key events to all observers, so other codes are ignored here.
 */
internal object EcarxMuteKeyObserver {
    private const val TAG = "DiPlay-EcarxMute"
    private const val INPUT_DESCRIPTOR = "android.hardware.input.IInputManager"
    private const val OBSERVER_DESCRIPTOR = "android.hardware.input.IKeyEventObserver"
    private const val TRANSACTION_REQUEST_KEYS_INTERCEPTION = 0x1c
    private const val TRANSACTION_ABANDON_KEYS_INTERCEPTION = 0x1d
    private const val TRANSACTION_ON_KEY_EVENT = 1
    /** ConnectService applies mute on release; read after it has run. */
    private const val MUTE_SETTLE_MILLIS = 200L

    private val handler = Handler(Looper.getMainLooper())
    private val press = EcarxMutePress()
    private val bridge = EcarxMuteBridge(
        isPlaying = { CarPlayMediaKeys.isPlaying() || CarPlayVideo.isPlaying() },
        send = { index -> CarPlayMediaKeys.onExternalMediaKey(index, "ecarx-mute") },
        note = { message ->
            Log.i(TAG, message)
            WheelKeyLog.note(message)
        },
    )
    @Volatile private var registered = false
    @Volatile private var input: IBinder? = null
    private var generation = 0

    private val observer = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code != TRANSACTION_ON_KEY_EVENT) return super.onTransact(code, data, reply, flags)
            data.enforceInterface(OBSERVER_DESCRIPTOR)
            val pressed = data.readInt() != 0
            val keyCode = data.readInt()
            handler.post { onMuteEvent(pressed, keyCode) }
            return true
        }
    }

    @Synchronized
    fun start(context: Context) {
        EcarxSettingService.start(context)
        if (registered) return
        val service = inputService() ?: return
        val ok = transact(service, TRANSACTION_REQUEST_KEYS_INTERCEPTION) { data ->
            data.writeIntArray(intArrayOf(EcarxWheelKeyCodes.KEY_MUTE))
            data.writeStrongBinder(observer)
        }
        if (!ok) return
        input = service
        registered = true
        Log.i(TAG, "observing mute key=${EcarxWheelKeyCodes.KEY_MUTE}")
    }

    @Synchronized
    fun stop() {
        generation++
        handler.removeCallbacksAndMessages(null)
        EcarxSettingService.stop()
        bridge.reset()
        val service = input
        input = null
        registered = false
        press.reset()
        if (service == null) return
        val abandoned = transact(service, TRANSACTION_ABANDON_KEYS_INTERCEPTION) { data ->
            data.writeStrongBinder(observer)
        }
        if (abandoned) Log.i(TAG, "stopped observing the mute key")
    }

    /** The iPhone started or stopped playing; may run on any thread. */
    fun onPlaybackChanged(playing: Boolean) {
        if (!registered) return
        handler.post { bridge.onPlaybackChanged(playing) }
    }

    private fun onMuteEvent(pressed: Boolean, keyCode: Int) {
        if (!press.onKey(pressed, keyCode, SystemClock.uptimeMillis())) return
        val token = ++generation
        handler.postDelayed({
            EcarxSettingService.readMute { muteOn ->
                handler.post {
                    if (token == generation) bridge.onShortPress(muteOn)
                }
            }
        }, MUTE_SETTLE_MILLIS)
    }

    private fun transact(service: IBinder, code: Int, write: (Parcel) -> Unit): Boolean {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(INPUT_DESCRIPTOR)
            write(data)
            service.transact(code, data, reply, 0)
            reply.readException()
            true
        } catch (t: Throwable) {
            Log.w(TAG, "input transact $code failed", t)
            false
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    private fun inputService(): IBinder? = runCatching {
        val serviceManager = Class.forName("android.os.ServiceManager")
        serviceManager.getMethod("getService", String::class.java)
            .invoke(null, "input") as? IBinder
    }.onFailure { Log.w(TAG, "input service unavailable", it) }.getOrNull()
}

/** One action per short mute release; held or repeated presses are ignored. */
internal class EcarxMutePress(private val longPressMillis: Long = 1_000L) {
    private var downAt = -1L

    @Synchronized
    fun onKey(pressed: Boolean, keyCode: Int, nowMillis: Long): Boolean {
        if (keyCode != EcarxWheelKeyCodes.KEY_MUTE) return false
        if (pressed) {
            if (downAt < 0L) downAt = nowMillis
            return false
        }
        val start = downAt
        downAt = -1L
        if (start < 0L) return false
        return nowMillis - start < longPressMillis
    }

    @Synchronized
    fun reset() {
        downAt = -1L
    }
}
