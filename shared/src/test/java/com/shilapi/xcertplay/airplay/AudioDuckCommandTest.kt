package com.shilapi.xcertplay.airplay

import java.net.Socket
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** duckAudio and unduckAudio mark each navigation prompt (#946); they reach the sink as one duck state. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class AudioDuckCommandTest {
    @Test fun duckCommandsReachTheMediaHandlerWithTheIphoneLevelAndOtherCommandsDoNot() {
        val ducks = mutableListOf<Boolean>()
        val volumes = mutableListOf<Float>()
        val commands = mutableListOf<String>()
        val session = session(
            object : AirPlayMediaHandler {
                override fun onAudioDuck(session: AirPlaySession, ducked: Boolean, volumeDb: Float) {
                    ducks += ducked
                    volumes += volumeDb
                }
            },
            object : AirPlaySessionListener {
                override fun onCommand(session: AirPlaySession, type: String, params: Map<String, Any?>) { commands += type }
            },
        )
        try {
            for (type in listOf("duckAudio", "modesChanged", "unduckAudio", "requestUI")) {
                command(session, type, volumeDb = if (type == "duckAudio") -13.98f else null)
            }
        } finally { session.close() }
        assertEquals(listOf(true, false), ducks)
        assertEquals(-13.98f, volumes[0], 0.001f)
        assertEquals(0f, volumes[1], 0f)
        assertEquals(listOf("duckAudio", "modesChanged", "unduckAudio", "requestUI"), commands)
    }

    @Test fun engineForwardsDucksAndEndsAPromptWhoseSessionCloses() {
        val ducks = mutableListOf<Boolean>()
        val volumes = mutableListOf<Float>()
        val engine = CarPlayMediaEngine(object : MediaSink {
            override fun onAudioDuck(ducked: Boolean, volumeDb: Float) {
                ducks += ducked
                volumes += volumeDb
            }
        })
        val first = session(engine)
        val other = session(engine)
        try {
            engine.onAudioDuck(first, true, -14f)
            engine.onAudioDuck(first, false)
            engine.onSessionClosed(first)
            assertEquals(listOf(true, false), ducks)
            assertEquals(-14f, volumes[0], 0f)

            engine.onAudioDuck(first, true, -12f)
            engine.onSessionClosed(other)
            assertEquals(listOf(true, false, true), ducks)
            engine.onSessionClosed(first)
            assertEquals(listOf(true, false, true, false), ducks)
            assertEquals(0f, volumes.last(), 0f)
        } finally {
            first.close()
            other.close()
        }
    }

    private fun command(session: AirPlaySession, type: String, volumeDb: Float? = null) {
        val params = mapOf("durationMs" to 500L) + if (volumeDb != null) mapOf("volume" to volumeDb) else emptyMap()
        val body = BplistCodec.encode(mapOf("type" to type, "params" to params))
        AirPlaySession::class.java.getDeclaredMethod("handle", RtspMessage.Request::class.java)
            .apply { isAccessible = true }
            .invoke(session, RtspMessage.Request("POST", "/command", "RTSP/1.0", emptyMap(), body))
    }

    private fun session(
        media: AirPlayMediaHandler,
        listener: AirPlaySessionListener = object : AirPlaySessionListener {},
    ): AirPlaySession = AirPlaySession(
        socket = Socket(),
        config = AirPlayConfig("test", "02:00:00:00:00:02", "02:00:00:00:00:01", "1.0",
            main = AirPlayDisplayConfig(800, 480)),
        identity = AirPlayIdentity.generate(), pairings = PairingStore(), mfi = null,
        listener = listener,
        media = media,
    )
}
