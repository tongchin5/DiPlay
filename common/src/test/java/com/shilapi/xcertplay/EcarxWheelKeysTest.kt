package com.shilapi.xcertplay

import com.shilapi.xcertplay.airplay.CarPlayMediaButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The ECARX E02 wheel keys map to CarPlay HID presses, and the raw mute observer toggles playback
 * once per press. The head-unit binding itself needs the car; these tests cover the decisions it
 * makes before crossing that boundary.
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

    @Test fun mutePressSendsOnceAndResetsOnRelease() {
        val press = EcarxMutePress()

        assertTrue(press.shouldSend(pressed = true, keyCode = EcarxWheelKeyCodes.KEY_MUTE))
        assertFalse("a held-key repeat must not toggle twice", press.shouldSend(true, EcarxWheelKeyCodes.KEY_MUTE))
        assertFalse(press.shouldSend(pressed = false, keyCode = EcarxWheelKeyCodes.KEY_MUTE))
        assertTrue(press.shouldSend(pressed = true, keyCode = EcarxWheelKeyCodes.KEY_MUTE))
    }

    @Test fun mutePressIgnoresOtherWheelKeys() {
        val press = EcarxMutePress()

        assertFalse(press.shouldSend(pressed = true, keyCode = EcarxWheelKeyCodes.KEY_NEXT))
        assertFalse(press.shouldSend(pressed = false, keyCode = EcarxWheelKeyCodes.KEY_NEXT))
        assertTrue(press.shouldSend(pressed = true, keyCode = EcarxWheelKeyCodes.KEY_MUTE))
    }

    @Test fun mutePressResetAllowsTheNextPress() {
        val press = EcarxMutePress()

        assertTrue(press.shouldSend(pressed = true, keyCode = EcarxWheelKeyCodes.KEY_MUTE))
        press.reset()
        assertTrue(press.shouldSend(pressed = true, keyCode = EcarxWheelKeyCodes.KEY_MUTE))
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
