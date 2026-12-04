package com.mahee.assistant.command

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests: small automatic checks that the parser understands commands.
 * Run them in Android Studio: right-click this file -> Run 'CommandParserTest'.
 */
class CommandParserTest {

    @Test
    fun playWithSongName() {
        assertEquals(Command.PlaySong("believer"), CommandParser.parse("play believer"))
    }

    @Test
    fun playIgnoresCaseAndPunctuation() {
        assertEquals(Command.PlaySong("shape of you"), CommandParser.parse("Play Shape of You!"))
    }

    @Test
    fun playRemovesYouTubeMusicSuffix() {
        assertEquals(
            Command.PlaySong("believer"),
            CommandParser.parse("play believer on YouTube Music")
        )
    }

    @Test
    fun pauseAndStop() {
        assertEquals(Command.Pause, CommandParser.parse("pause"))
        assertEquals(Command.Pause, CommandParser.parse("Stop the music"))
    }

    @Test
    fun resumeAndContinue() {
        assertEquals(Command.Resume, CommandParser.parse("resume"))
        assertEquals(Command.Resume, CommandParser.parse("continue"))
        assertEquals(Command.Resume, CommandParser.parse("play"))
    }

    @Test
    fun nextAndSkip() {
        assertEquals(Command.Next, CommandParser.parse("next"))
        assertEquals(Command.Next, CommandParser.parse("skip this song"))
        assertEquals(Command.Next, CommandParser.parse("play next song"))
    }

    @Test
    fun politePrefixIsIgnored() {
        assertEquals(Command.Pause, CommandParser.parse("please pause"))
        assertEquals(Command.Next, CommandParser.parse("Hey Mahee, next"))
    }

    @Test
    fun unknownKeepsOriginalText() {
        assertEquals(Command.Unknown("hello"), CommandParser.parse("hello"))
    }
}
