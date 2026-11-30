package com.shilapi.xcertplay

import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.util.Log
import com.shilapi.xcertplay.airplay.CarPlayMediaButton

/**
 * Reads the ECARX E02 wheel's mute key from the vendor input service.
 *
 * `com.malaysia.ConnectService` calls `SettingService.reqSetMute()` for this key, which mutes the
 * head unit, and does not notify its clients unless the car Bluetooth is connected. A second
 * `IInputManager.requestKeysInterception` observer receives the raw code; on a press DiPlay toggles
 * CarPlay playback, so the head unit mutes and CarPlay pauses on the same button.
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

    private val handler = Handler(Looper.getMainLooper())
    private val press = EcarxMutePress()
    @Volatile private var registered = false
    @Volatile private var input: IBinder? = null

    private val observer = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code != TRANSACTION_ON_KEY_EVENT) return super.onTransact(code, data, reply, flags)
            data.enforceInterface(OBSERVER_DESCRIPTOR)
            val pressed = data.readInt() != 0
            val keyCode = data.readInt()
            if (press.shouldSend(pressed, keyCode)) {
                handler.post {
                    CarPlayMediaKeys.onExternalMediaKey(CarPlayMediaButton.PLAY_PAUSE, "ecarx-mute")
                }
            }
            return true
        }
    }

    @Synchronized
    fun start() {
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

/** One CarPlay play/pause press per mute down, so held-key repeats do not toggle twice. */
internal class EcarxMutePress {
    private var down = false

    @Synchronized
    fun shouldSend(pressed: Boolean, keyCode: Int): Boolean {
        if (keyCode != EcarxWheelKeyCodes.KEY_MUTE) return false
        if (!pressed) {
            down = false
            return false
        }
        if (down) return false
        down = true
        return true
    }

    @Synchronized
    fun reset() {
        down = false
    }
}
