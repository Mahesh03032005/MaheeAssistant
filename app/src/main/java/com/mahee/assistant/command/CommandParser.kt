package com.mahee.assistant.command

/**
 * Turns spoken text into a [Command].
 *
 * This is plain Kotlin with no Android code, so it is easy to unit test
 * (see CommandParserTest) and easy to replace later with something smarter.
 *
 * "object" = a class with exactly one instance (like a Java singleton /
 * a class with only static methods). Call it as CommandParser.parse("...").
 */
object CommandParser {

    private val PAUSE_PHRASES = setOf(
        "pause", "pause music", "pause the music", "pause song", "pause the song",
        "stop", "stop music", "stop the music", "stop song", "stop the song",
    )

    private val RESUME_PHRASES = setOf(
        "resume", "resume music", "resume the music", "resume song",
        "continue", "continue music", "continue playing",
        "play", "play music",
    )

    private val NEXT_PHRASES = setOf(
        "next", "next song", "next track", "play next", "play next song",
        "play the next song", "skip", "skip song", "skip this song",
    )

    // Words people often say before the command: "please pause", "hey mahee pause".
    private val PREFIXES = listOf("hey mahee ", "mahee ", "please ")

    // Words people often say after a song name: "play believer on youtube music".
    private val PLAY_SUFFIXES = listOf(
        " on youtube music", " in youtube music", " on youtube", " in youtube",
        " song", " please",
    )

    fun parse(spokenText: String): Command {
        val text = normalize(spokenText)

        return when {
            text in PAUSE_PHRASES -> Command.Pause
            text in RESUME_PHRASES -> Command.Resume
            text in NEXT_PHRASES -> Command.Next
            text.startsWith("play ") -> {
                var song = text.removePrefix("play ")
                for (suffix in PLAY_SUFFIXES) song = song.removeSuffix(suffix)
                song = song.trim()
                if (song.isEmpty()) Command.Resume else Command.PlaySong(song)
            }
            else -> Command.Unknown(spokenText)
        }
    }

    /** "  Please, PLAY Believer! " -> "play believer" */
    private fun normalize(input: String): String {
        var text = input
            .lowercase()
            .replace(Regex("[.,!?]"), " ")      // remove punctuation
            .replace(Regex("\\s+"), " ")         // many spaces -> one space
            .trim()
        for (prefix in PREFIXES) text = text.removePrefix(prefix)
        return text.trim()
    }
}
