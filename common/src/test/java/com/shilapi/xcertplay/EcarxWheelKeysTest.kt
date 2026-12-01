package com.shilapi.xcertplay

import com.shilapi.xcertplay.airplay.CarPlayMediaButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The ECARX E02 wheel keys map to CarPlay HID presses, and the mute bridge pauses and resumes
 * exactly once per short press. The head-unit bindings themselves need the car; these tests cover
 * the decisions made before crossing that boundary.
 */
class EcarxWheelKeysTest {

    @Test fun nextAndPreviousMapToCarPlay() {
        assertEquals(CarPlayMediaButton.NEXT, EcarxWheelKeyCodes.mediaButton(EcarxWheelKeyCodes.KEY_NEXT))
        assertEquals(
            CarPlayMediaButton.PREVIOUS,
            EcarxWheelKeyCodes.mediaButton(EcarxWheelKeyCodes.KEY_PREVIOUS),
        )
    }

    @Test fun muteIsNotForwardedAsAMediaKey() {
        assertNull(EcarxWheelKeyCodes.mediaButton(EcarxWheelKeyCodes.KEY_MUTE))
    }

    @Test fun registeredKeysSkipMediaWhenCarBluetoothAudioIsOn() {
        assertTrue(EcarxWheelKeyCodes.registeredKeys(bluetoothAudio = true).isEmpty())
        assertEquals(
            listOf(EcarxWheelKeyCodes.KEY_NEXT, EcarxWheelKeyCodes.KEY_PREVIOUS),
            EcarxWheelKeyCodes.registeredKeys(bluetoothAudio = false).toList(),
        )
    }

    @Test fun shortMuteReleaseIsAcceptedAndRepeatsAreIgnored() {
        val press = EcarxMutePress()

        assertFalse(press.onKey(pressed = true, keyCode = EcarxWheelKeyCodes.KEY_MUTE, nowMillis = 1_000))
        assertFalse("a held key's repeat must not start a second press", press.onKey(true, EcarxWheelKeyCodes.KEY_MUTE, 1_100))
        assertTrue(press.onKey(pressed = false, keyCode = EcarxWheelKeyCodes.KEY_MUTE, nowMillis = 1_400))
        assertFalse("a release without its down is ignored", press.onKey(false, EcarxWheelKeyCodes.KEY_MUTE, 1_500))
    }

    @Test fun longMutePressIsIgnored() {
        val press = EcarxMutePress()

        assertFalse(press.onKey(pressed = true, keyCode = EcarxWheelKeyCodes.KEY_MUTE, nowMillis = 1_000))
        assertFalse(press.onKey(pressed = false, keyCode = EcarxWheelKeyCodes.KEY_MUTE, nowMillis = 2_100))
    }

    @Test fun mutePressIgnoresOtherWheelKeys() {
        val press = EcarxMutePress()

        assertFalse(press.onKey(pressed = true, keyCode = EcarxWheelKeyCodes.KEY_NEXT, nowMillis = 1_000))
        assertFalse(press.onKey(pressed = false, keyCode = EcarxWheelKeyCodes.KEY_NEXT, nowMillis = 1_100))
    }

    @Test fun muteOnPausesAndMuteOffResumes() {
        var playing = true
        val sent = mutableListOf<Int>()
        val bridge = EcarxMuteBridge({ playing }, { sent += it })

        bridge.onShortPress(actualMuteOn = true)
        assertEquals(listOf(CarPlayMediaButton.PAUSE), sent)

        playing = false
        bridge.onShortPress(actualMuteOn = false)
        assertEquals(listOf(CarPlayMediaButton.PAUSE, CarPlayMediaButton.PLAY), sent)
    }

    @Test fun muteOnWhileAlreadyPausedSendsNothing() {
        val sent = mutableListOf<Int>()
        val bridge = EcarxMuteBridge({ false }, { sent += it })

        bridge.onShortPress(actualMuteOn = true)
        bridge.onShortPress(actualMuteOn = false)

        assertTrue(sent.isEmpty())
    }

    @Test fun externalResumePreventsPlayOnUnmute() {
        var playing = true
        val sent = mutableListOf<Int>()
        val bridge = EcarxMuteBridge({ playing }, { sent += it })

        bridge.onShortPress(actualMuteOn = true)
        playing = true
        bridge.onPlaybackChanged(playing = true)
        bridge.onShortPress(actualMuteOn = false)

        assertEquals(listOf(CarPlayMediaButton.PAUSE), sent)
    }

    @Test fun unknownMuteStateFallsBackToALocalToggle() {
        val sent = mutableListOf<Int>()
        val bridge = EcarxMuteBridge({ true }, { sent += it })

        bridge.onShortPress(actualMuteOn = null)

        assertEquals(listOf(CarPlayMediaButton.PAUSE), sent)
    }

    @Test fun e02DetectionUsesProductModelOrEcarxBrand() {
        assertTrue(EcarxConnectHeadUnit.matches(listOf("ihu524p", "ss11r", "ecarx")))
        assertTrue(EcarxConnectHeadUnit.matches(listOf("ss11r")))
        assertTrue(EcarxConnectHeadUnit.matches(listOf("some-ecarx-device")))
    }

    @Test fun otherHeadUnitsDoNotRunTheConnectServicePath() {
        assertFalse(EcarxConnectHeadUnit.matches(listOf("geely_fx11", "cs11_a4", "geely", "lynk")))
        assertFalse(EcarxConnectHeadUnit.matches(emptyList()))
    }
}
