package com.shilapi.xcertplay

import android.content.ComponentName
import android.content.Intent

/**
 * The ECARX E02 `com.malaysia.ConnectService.ServiceProxy` binder.
 *
 * `ServiceProxy.onBind` returns the service named by `ServiceName`. Android caches one binder per
 * intent filter, so each service gets its own `ServiceProxy/<name>` type; without it the second
 * bind would receive the first service's binder.
 */
internal object EcarxConnectService {
    const val PACKAGE = "com.malaysia.ConnectService"
    const val CLASS = "com.malaysia.ConnectService.ServiceProxy"
    const val ACTION = "com.malaysia.ConnectService.ServiceProxy"

    fun intent(serviceName: String): Intent = Intent()
        .setComponent(ComponentName(PACKAGE, CLASS))
        .setAction(ACTION)
        .setType("ServiceProxy/$serviceName")
        .putExtra("ServiceName", serviceName)
}
