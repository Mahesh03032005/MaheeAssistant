package com.mahee.assistant.command

/**
 * Everything the assistant knows how to do.
 *
 * A "sealed interface" is a closed list of types: a Command can ONLY be one
 * of the types below. In Java you might use an enum, but an enum can't carry
 * different data per item (PlaySong needs a song name, Pause needs nothing).
 *
 * To add a new feature later (e.g. "volume up"), add a new type here.
 */
sealed interface Command {

    /** "play believer" -> PlaySong(query = "believer") */
    data class PlaySong(val query: String) : Command

    /** "pause", "stop" */
    data object Pause : Command

    /** "resume", "continue" */
    data object Resume : Command

    /** "next", "skip" */
    data object Next : Command

    /** Anything we don't understand yet. Keeps the original words. */
    data class Unknown(val text: String) : Command
}
