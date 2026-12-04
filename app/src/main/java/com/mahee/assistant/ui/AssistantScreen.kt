package com.mahee.assistant.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.mahee.assistant.command.CommandExecutor
import com.mahee.assistant.command.CommandParser
import com.mahee.assistant.media.YouTubeMusicPlayer
import com.mahee.assistant.speech.AndroidSpeechInput
import com.mahee.assistant.speech.SpeechInput
import com.mahee.assistant.ui.theme.MaheeAssistantTheme

/**
 * The main screen: a big mic button, a status message, and the words heard.
 *
 * Tap the mic -> (ask permission if needed) -> listen -> show what was said.
 */
@Composable
fun AssistantScreen(
    hasMusicControl: Boolean,
    hasAutoPlay: Boolean,
    onAllowMusicControl: () -> Unit,
    onAllowAutoPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // "remember" keeps these values while the screen is shown.
    // When they change, Compose redraws the screen automatically.
    var isListening by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Tap to speak") }
    var heardText by remember { mutableStateOf("") }
    var commandText by remember { mutableStateOf("") }

    // The voice-to-text engine. Created once and kept for this screen.
    val speechInput: SpeechInput = remember { AndroidSpeechInput(context) }

    // Carries out commands (play song, pause, ...). Created once.
    val executor = remember { CommandExecutor(YouTubeMusicPlayer(context)) }

    // When this screen goes away, release the microphone.
    DisposableEffect(Unit) {
        onDispose { speechInput.destroy() }
    }

    // Start listening and handle what comes back.
    fun startListening() {
        isListening = true
        statusText = "Listening..."
        heardText = ""
        commandText = ""
        speechInput.startListening(object : SpeechInput.Listener {
            override fun onPartialText(text: String) {
                heardText = text                 // words appear while you speak
            }

            override fun onResult(text: String) {
                isListening = false
                heardText = text
                statusText = "Tap to speak"
                // Understand the words, then do it.
                val command = CommandParser.parse(text)
                commandText = executor.execute(command)
            }

            override fun onError(message: String) {
                isListening = false
                statusText = message
            }
        })
    }

    fun stopListening() {
        speechInput.stopListening()
        isListening = false
        statusText = "Tap to speak"
    }

    // Shows Android's "Allow Mahee Assistant to record audio?" popup,
    // then gives us the user's answer (true = Allow, false = Don't allow).
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startListening()
        } else {
            statusText = "Microphone permission is needed so I can hear you."
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Mahee Assistant",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(48.dp))

        // Big round mic button.
        Button(
            onClick = {
                when {
                    // Already listening: stop.
                    isListening -> stopListening()
                    // Permission already given: start listening.
                    hasMicPermission(context) -> startListening()
                    // No permission yet: ask the user.
                    else -> micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isListening) {
                    MaterialTheme.colorScheme.error      // red while listening
                } else {
                    MaterialTheme.colorScheme.primary
                }
            ),
            modifier = Modifier
                .size(160.dp)
                // Read aloud by TalkBack, for blind users later.
                .semantics {
                    contentDescription =
                        if (isListening) "Stop listening" else "Start listening"
                }
        ) {
            Text(text = "🎤", fontSize = 64.sp)
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = statusText,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )

        // What the user said (only shown once we heard something).
        if (heardText.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "You said: \"$heardText\"",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
        }

        // What the app understood.
        if (commandText.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = commandText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }

        // One-time setup, shown only until the user has turned these on.
        if (!hasAutoPlay || !hasMusicControl) {
            Spacer(modifier = Modifier.height(40.dp))
            Text(
                text = "One-time setup",
                style = MaterialTheme.typography.titleSmall
            )
        }
        if (!hasAutoPlay) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "So I can press Play on songs: Settings → MaheeAssistant → turn on.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            OutlinedButton(onClick = onAllowAutoPlay) {
                Text("Turn on auto-play")
            }
        }
        if (!hasMusicControl) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "So I can pause, resume and skip songs: allow MaheeAssistant.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            OutlinedButton(onClick = onAllowMusicControl) {
                Text("Allow music control")
            }
        }
    }
}

/** True if the user has already allowed this app to use the microphone. */
private fun hasMicPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

@Preview(showBackground = true)
@Composable
fun AssistantScreenPreview() {
    MaheeAssistantTheme {
        AssistantScreen(
            hasMusicControl = false,
            hasAutoPlay = false,
            onAllowMusicControl = {},
            onAllowAutoPlay = {}
        )
    }
}
