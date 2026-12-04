package com.mahee.assistant

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import com.mahee.assistant.accessibility.MaheeAccessibilityService
import com.mahee.assistant.command.CommandExecutor
import com.mahee.assistant.command.CommandParser
import com.mahee.assistant.media.YouTubeMusicPlayer
import com.mahee.assistant.ui.AssistantScreen
import com.mahee.assistant.ui.theme.MaheeAssistantTheme

class MainActivity : ComponentActivity() {

    // One-time setup switches the user turns on in Settings.
    // Checked every time the app comes back to the front (onResume),
    // e.g. after the user returns from the Settings screen.
    private val hasMusicControl = mutableStateOf(false)   // pause / resume / next
    private val hasAutoPlay = mutableStateOf(false)       // press Play for songs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaheeAssistantTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AssistantScreen(
                        hasMusicControl = hasMusicControl.value,
                        hasAutoPlay = hasAutoPlay.value,
                        onAllowMusicControl = {
                            openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        },
                        onAllowAutoPlay = {
                            openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        },
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
        runDebugCommand(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        runDebugCommand(intent)
    }

    /**
     * Developer shortcut for testing without speaking (debug builds only):
     *   adb shell am start -n com.mahee.assistant/.MainActivity --es command "play believer"
     */
    private fun runDebugCommand(intent: Intent?) {
        val isDebugBuild = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        val text = intent?.getStringExtra("command") ?: return
        if (!isDebugBuild) return
        intent.removeExtra("command")
        val result = CommandExecutor(YouTubeMusicPlayer(this)).execute(CommandParser.parse(text))
        Log.d("MaheeDebug", "Command '$text' -> $result")
    }

    override fun onResume() {
        super.onResume()
        hasMusicControl.value = YouTubeMusicPlayer.hasNotificationAccess(this)
        hasAutoPlay.value = MaheeAccessibilityService.isEnabled(this)
    }

    private fun openSettings(action: String) {
        startActivity(Intent(action))
    }
}
