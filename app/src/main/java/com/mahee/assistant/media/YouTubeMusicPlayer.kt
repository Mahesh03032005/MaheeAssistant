package com.mahee.assistant.media

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import com.mahee.assistant.accessibility.MaheeAccessibilityService

/**
 * Controls the YouTube Music app.
 *
 * Three tools are used:
 *  1. Intent: a message to Android ("open YouTube Music and search X").
 *  2. MaheeAccessibilityService: presses the Play button on the results.
 *  3. MediaController: a remote control for YouTube Music's player
 *     (pause / resume / next), the same thing lock-screen music controls use.
 *     It needs "notification access" (see MediaListenerService).
 */
class YouTubeMusicPlayer(private val context: Context) : MusicPlayer {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun play(query: String): String {
        // YouTube Music ignores "auto-play" requests from apps that are not
        // Google's own, so: open the search, then our accessibility service
        // presses the Play button for us.
        val autoPlay = MaheeAccessibilityService.isEnabled(context)
        if (autoPlay) MaheeAccessibilityService.requestAutoPlay(query)

        if (!openSearch(query)) {
            return "YouTube Music is not installed. Please install it from the Play Store."
        }

        return if (autoPlay) {
            "🎵 Playing \"$query\" on YouTube Music"
        } else {
            "🔎 Showing \"$query\" in YouTube Music. Tap Play.\n" +
                "(Turn on auto-play below so I can press Play for you.)"
        }
    }

    override fun pause(): String {
        val controller = youTubeMusicController()
        if (controller != null) controller.transportControls.pause()
        else sendMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
        return "⏸ Paused"
    }

    override fun resume(): String {
        // Free YouTube Music only plays while it is on screen, so show it first.
        showYouTubeMusicThen {
            val controller = youTubeMusicController()
            if (controller != null) controller.transportControls.play()
            else sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
        }
        return "▶ Resumed"
    }

    override fun next(): String {
        showYouTubeMusicThen {
            val controller = youTubeMusicController()
            if (controller != null) controller.transportControls.skipToNext()
            else sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
        return "⏭ Next song"
    }

    /**
     * Bring YouTube Music to the screen, wait a moment for it to appear,
     * then run [action]. (Without YouTube Music Premium, it refuses to play
     * in the background.)
     */
    private fun showYouTubeMusicThen(action: () -> Unit) {
        val launch = context.packageManager.getLaunchIntentForPackage(musicPackage)
        if (launch == null || !tryStart(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) {
            action()        // can't open it; try anyway
            return
        }
        mainHandler.postDelayed(action, SHOW_APP_DELAY_MS)
    }

    /** YouTube Music's remote control, or null if not available. */
    private fun youTubeMusicController(): MediaController? {
        if (!hasNotificationAccess(context)) return null
        val sessionManager = context.getSystemService(MediaSessionManager::class.java)
        val listener = ComponentName(context, MediaListenerService::class.java)
        return try {
            sessionManager.getActiveSessions(listener)
                .firstOrNull { it.packageName in YOUTUBE_MUSIC_PACKAGES }
        } catch (e: SecurityException) {
            null    // access was turned off
        }
    }

    /**
     * Fallback without notification access: act like the play/pause button
     * on headphones. Goes to whichever app played music last.
     */
    private fun sendMediaKey(keyCode: Int) {
        val audio = context.getSystemService(AudioManager::class.java)
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    /** Open YouTube Music with the song searched. False if it can't be opened. */
    private fun openSearch(query: String): Boolean {
        val searchLink = Uri.parse("https://music.youtube.com/search?q=" + Uri.encode(query))

        // 1st try: open the YouTube Music search link inside the app.
        // Works with both the official app and ReVanced (which ignores the
        // "play from search" request below and just shows its Home page).
        val linkIntent = Intent(Intent.ACTION_VIEW, searchLink).apply {
            setPackage(musicPackage)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStart(linkIntent)) return true

        // 2nd try: the standard "play from search" request.
        val searchIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            setPackage(musicPackage)
            putExtra(SearchManager.QUERY, query)
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStart(searchIntent)) return true

        // Last try: open the link in any app (e.g. the browser).
        return tryStart(Intent(Intent.ACTION_VIEW, searchLink).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun tryStart(intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }

    /** The YouTube Music app installed on this phone (official one preferred). */
    private val musicPackage: String
        get() = YOUTUBE_MUSIC_PACKAGES.firstOrNull {
            context.packageManager.getLaunchIntentForPackage(it) != null
        } ?: OFFICIAL_PACKAGE

    companion object {
        /** YouTube Music's unique app ID (like our com.mahee.assistant). */
        private const val OFFICIAL_PACKAGE = "com.google.android.apps.youtube.music"

        /**
         * YouTube Music apps we can control: the official one first, then
         * ReVanced (a modified version some people use).
         */
        val YOUTUBE_MUSIC_PACKAGES = listOf(
            OFFICIAL_PACKAGE,
            "app.revanced.android.apps.youtube.music",
        )

        /** Time for YouTube Music to come to the screen before we press a button. */
        private const val SHOW_APP_DELAY_MS = 1000L

        /** True if the user turned on notification access for our app. */
        fun hasNotificationAccess(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
    }
}
