package com.shilapi.xcertplay

import android.os.Build

/**
 * Identifies the ECARX E02 head unit family, whose wheel keys go through
 * `com.malaysia.ConnectService` instead of the Geely `com.geely.inputservice`.
 *
 * The unit in the firmware dump reports `ro.product.device=IHU524P`, `ro.product.model=SS11R`
 * and `ro.product.brand=ecarx`. The brand is used as a fallback because the same ConnectService
 * input protocol is expected on other ECARX builds; binding fails harmlessly where the service is
 * absent.
 */
internal object EcarxConnectHeadUnit {
    private const val PRODUCT = "ihu524p"
    private const val MODEL = "ss11r"

    private val identifiers: List<String>
        get() = runCatching {
            listOf(Build.PRODUCT, Build.DEVICE, Build.MODEL, Build.MANUFACTURER, Build.BRAND)
                .map { it.lowercase() }
        }.getOrDefault(emptyList())

    val detected: Boolean get() = matches(identifiers)

    internal fun matches(ids: List<String>): Boolean = ids.any { id ->
        id == PRODUCT || id == MODEL || id.contains("ecarx")
    }
}
