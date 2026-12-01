package com.shilapi.xcertplay

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import java.util.concurrent.Executors

/**
 * Reads the ECARX E02 head unit's real mute state from `SettingService`.
 *
 * Only `reqSetGetMute()` is used; the callback interface is deliberately not registered because
 * ConnectService uses those callbacks to apply settings. A read-only callback could change the
 * head unit's stored state.
 */
internal object EcarxSettingService {
    private const val TAG = "DiPlay-EcarxSetting"
    private const val SERVICE_NAME = "SettingService"
    private const val DESCRIPTOR = "com.malaysia.ConnectServiceApi.SettingService.ISettingService"
    private const val TRANSACTION_REQ_SET_GET_MUTE = 0x7
    private const val SETTING_MUTE_ON = 0
    private const val SETTING_MUTE_OFF = 1

    private val executor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "diplay-ecarx-setting").apply { isDaemon = true }
    }
    private var appContext: Context? = null
    private var bound = false
    @Volatile private var service: IBinder? = null

    @Synchronized
    fun start(context: Context) {
        appContext = context.applicationContext
        if (bound) return
        bound = runCatching {
            context.applicationContext.bindService(
                EcarxConnectService.intent(SERVICE_NAME),
                connection,
                Context.BIND_AUTO_CREATE,
            )
        }.getOrDefault(false)
        Log.i(TAG, "bind SettingService requested=$bound")
    }

    @Synchronized
    fun stop() {
        service = null
        val context = appContext
        if (bound && context != null) runCatching { context.unbindService(connection) }
        bound = false
        appContext = null
    }

    /** Reads the IHU mute state; null when SettingService is not bound or the read fails. */
    fun readMute(onResult: (Boolean?) -> Unit) {
        val binder = service
        if (binder == null) {
            onResult(null)
            return
        }
        executor.execute {
            onResult(runCatching { readMuteBlocking(binder) }.getOrNull())
        }
    }

    private fun readMuteBlocking(binder: IBinder): Boolean? {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(DESCRIPTOR)
            if (!binder.transact(TRANSACTION_REQ_SET_GET_MUTE, data, reply, 0)) return null
            reply.readException()
            return when (reply.readInt()) {
                SETTING_MUTE_ON -> true
                SETTING_MUTE_OFF -> false
                else -> null
            }
        } finally {
            reply.recycle()
            data.recycle()
        }
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            service = binder
            Log.i(TAG, "SettingService connected=${binder != null}")
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            Log.w(TAG, "SettingService disconnected")
        }
    }
}
