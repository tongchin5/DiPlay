package com.shilapi.xcertplay

import com.shilapi.xcertplay.airplay.CarPlayMediaButton

/**
 * The ECARX E02 steering-wheel key codes that DiPlay can use.
 *
 * The head unit's `com.malaysia.ConnectService` intercepts the wheel before Android sees it. Its
 * `InputServiceImpl` accepts exactly these vendor codes; next and previous are only forwarded to
 * registered `IInputServiceCallback` clients, so without a client they do nothing.
 *
 * Mute is not in [registeredKeys]: ConnectService mutes the head unit itself and, without a car
 * Bluetooth connection, never calls its clients. [EcarxMuteKeyObserver] reads that key from the
 * vendor input service instead, so one press mutes the head unit and pauses CarPlay.
 */
internal object EcarxWheelKeyCodes {
    const val KEY_NEXT = 200087
    const val KEY_PREVIOUS = 200088
    const val KEY_MUTE = 200164

    /**
     * The keys to subscribe to on ConnectService.
     *
     * With CarPlay audio on the car's Bluetooth, the head unit's own AVRCP already drives the
     * iPhone's music, so forwarding next/previous over iAP2 too would double-fire.
     */
    fun registeredKeys(bluetoothAudio: Boolean): IntArray =
        if (bluetoothAudio) intArrayOf() else intArrayOf(KEY_NEXT, KEY_PREVIOUS)

    /** The CarPlay media HID press for [keyCode], or null when the key is not a media key. */
    fun mediaButton(keyCode: Int): Int? = when (keyCode) {
        KEY_NEXT -> CarPlayMediaButton.NEXT
        KEY_PREVIOUS -> CarPlayMediaButton.PREVIOUS
        else -> null
    }
}
