package com.shilapi.xcertplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The CPAA values the ECARX E02 head unit's ConnectService and Bluetooth phone app compare against.
 * The binder itself needs the car; these tests cover the decisions made before crossing it.
 */
class EcarxCpaaTest {

    @Test fun connectStateReportsCarPlayOnlyWhileASessionIsActive() {
        assertEquals(
            EcarxCpaa.CONNECT_STATE_CAR_PLAY,
            EcarxCpaa.connectState(sessionActive = true),
        )
        assertEquals(
            EcarxCpaa.CONNECT_STATE_UNCONNECTED,
            EcarxCpaa.connectState(sessionActive = false),
        )
    }

    @Test fun pageStateFollowsTheCarPlayScreen() {
        assertEquals(EcarxCpaa.PAGE_STATE_ACTIVE, EcarxCpaa.pageState(active = true))
        assertEquals(EcarxCpaa.PAGE_STATE_PASSIVE, EcarxCpaa.pageState(active = false))
    }

    @Test fun callCommandsMapToAnswerAndHangUp() {
        assertEquals(EcarxCpaaCallAction.ANSWER, EcarxCpaa.callAction(EcarxCpaa.PHONE_ANSWER))
        assertEquals(EcarxCpaaCallAction.END, EcarxCpaa.callAction(EcarxCpaa.PHONE_RING_OFF))
    }

    @Test fun unknownCallCommandsAreIgnored() {
        assertNull(EcarxCpaa.callAction(2))
        assertNull(EcarxCpaa.callAction(-1))
    }
}
