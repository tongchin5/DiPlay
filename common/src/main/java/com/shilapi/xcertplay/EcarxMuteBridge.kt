package com.shilapi.xcertplay

import com.shilapi.xcertplay.airplay.CarPlayMediaButton

/**
 * Keeps the E02 mute button and CarPlay playback in step.
 *
 * Mute on pauses CarPlay only if it was playing. Mute off resumes only if DiPlay paused it and it is
 * still paused. Explicit PAUSE/PLAY avoid starting playback when CarPlay was already paused.
 */
internal class EcarxMuteBridge(
    private val isPlaying: () -> Boolean,
    private val send: (Int) -> Unit,
    private val note: (String) -> Unit = {},
) {
    private var pausedByMute = false
    private var fallbackMuted = false

    fun onShortPress(actualMuteOn: Boolean?) {
        val muteOn = actualMuteOn ?: run {
            fallbackMuted = !fallbackMuted
            fallbackMuted
        }
        val playing = isPlaying()
        if (muteOn) {
            if (playing) {
                pausedByMute = true
                send(CarPlayMediaButton.PAUSE)
                note("mute on, paused CarPlay")
            } else {
                pausedByMute = false
                note("mute on, CarPlay already paused")
            }
        } else {
            val resume = pausedByMute && !playing
            pausedByMute = false
            if (resume) {
                send(CarPlayMediaButton.PLAY)
                note("mute off, resumed CarPlay")
            } else {
                note("mute off, no CarPlay change")
            }
        }
    }

    /** The iPhone started playing while muted: unmute must not pause it. */
    fun onPlaybackChanged(playing: Boolean) {
        if (playing && pausedByMute) {
            pausedByMute = false
            note("CarPlay resumed while muted, cleared resume")
        }
    }

    fun reset() {
        pausedByMute = false
        fallbackMuted = false
    }
}
