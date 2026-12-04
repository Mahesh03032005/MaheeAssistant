package com.mahee.assistant.media

/**
 * A music app that the assistant can control.
 *
 * Today there is one implementation: YouTubeMusicPlayer. Later we could add
 * SpotifyPlayer etc. without changing the rest of the app.
 *
 * Each function returns a short message to show (and later speak) to the user.
 */
interface MusicPlayer {

    /** Search for [query] and play it. */
    fun play(query: String): String

    fun pause(): String

    fun resume(): String

    fun next(): String
}
