package com.mahee.assistant.command

import com.mahee.assistant.media.MusicPlayer

/**
 * Does the work for each Command and returns a message for the user.
 *
 * The screen doesn't need to know HOW a song is played; it just calls
 * execute(command). This keeps each class small with one job.
 */
class CommandExecutor(private val musicPlayer: MusicPlayer) {

    fun execute(command: Command): String = when (command) {
        is Command.PlaySong -> musicPlayer.play(command.query)
        Command.Pause -> musicPlayer.pause()
        Command.Resume -> musicPlayer.resume()
        Command.Next -> musicPlayer.next()
        is Command.Unknown -> "❓ Sorry, I don't know that command yet"
    }
}
