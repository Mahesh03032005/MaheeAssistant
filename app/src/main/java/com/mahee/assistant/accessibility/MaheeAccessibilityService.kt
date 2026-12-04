package com.mahee.assistant.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.mahee.assistant.media.YouTubeMusicPlayer

/**
 * An Accessibility Service can see what is on screen and press buttons,
 * just like TalkBack does for blind users.
 *
 * Why we need it: YouTube Music only auto-plays search results for trusted
 * Google apps. For other apps it just shows the results. So after we open
 * the search, this service finds the "Play" button and presses it.
 *
 * Later (Phase 2) this same service will power features for blind users.
 */
class MaheeAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    // Checks the screen every half second while a song request is waiting.
    // (We can't rely only on screen-change events: e.g. a popup may appear
    // after YouTube Music has stopped sending them.)
    private val checkScreen = object : Runnable {
        override fun run() {
            if (!isAutoPlayPending()) return
            tryAutoPlay()
            handler.postDelayed(this, CHECK_INTERVAL_MS)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d(TAG, "Service connected")
    }

    override fun onDestroy() {
        handler.removeCallbacks(checkScreen)
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!isAutoPlayPending()) return
        if (event?.packageName?.toString() !in YouTubeMusicPlayer.YOUTUBE_MUSIC_PACKAGES) return
        tryAutoPlay()
    }

    private fun startChecking() {
        handler.removeCallbacks(checkScreen)
        handler.postDelayed(checkScreen, CHECK_INTERVAL_MS)
    }

    /** Look at the screen once: close a popup, or press Play if we can see it. */
    private fun tryAutoPlay() {
        // After pressing Back, give the popup time to close before looking again.
        if (SystemClock.elapsedRealtime() - lastBackPressAt < AFTER_BACK_WAIT_MS) return

        val root = rootInActiveWindow
        if (root == null) {
            Log.v(TAG, "check: no active window")
            return
        }
        if (root.packageName?.toString() !in YouTubeMusicPlayer.YOUTUBE_MUSIC_PACKAGES) {
            Log.v(TAG, "check: active window is ${root.packageName}")
            return
        }
        val nodes = allNodes(root)

        // Free YouTube Music sometimes shows a "get Premium" popup that covers
        // the results. Close it with the Back button (never tap its buttons).
        if (isPremiumPopupShown(nodes)) {
            if (backPressesUsed < MAX_BACK_PRESSES) {
                backPressesUsed++
                lastBackPressAt = SystemClock.elapsedRealtime()
                Log.d(TAG, "Closing Premium popup with Back")
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
            return
        }

        // Wait until YouTube Music shows results for THIS song (its search box
        // contains our words), so we never press Play on old results.
        val query = pendingQuery
        val showsOurSearch = nodes.any {
            it.text?.toString()?.trim().equals(query, ignoreCase = true)
        }
        if (!showsOurSearch) return

        val playButton = findPlayButton(nodes) ?: return   // results still loading

        val clicked = clickNodeOrParent(playButton)
        Log.d(TAG, "Pressed '${playButton.contentDescription ?: playButton.text}': $clicked")
        if (clicked) {
            autoPlayRequestedAt = 0L                       // done
        }
    }

    override fun onInterrupt() {}

    /**
     * Find the big "Play" button on the top search result.
     *
     * In YouTube Music this button has no readable text; its label for
     * TalkBack (contentDescription) is "Play <song title>", e.g. "Play Believer".
     * We skip the small mini-player button at the bottom ("Play video"),
     * which would only resume the previous song. If several match, use the
     * one highest on the screen (the top result).
     */
    private fun findPlayButton(nodes: List<AccessibilityNodeInfo>): AccessibilityNodeInfo? =
        nodes
            .filter { isTopResultPlayButton(it) }
            .filter { it.isVisibleToUser }
            .minByOrNull { node ->
                val bounds = android.graphics.Rect()
                node.getBoundsInScreen(bounds)
                bounds.top
            }

    /** True if a YouTube Music "Premium" offer popup is on screen. */
    private fun isPremiumPopupShown(nodes: List<AccessibilityNodeInfo>): Boolean =
        nodes.any { node ->
            // The button words may be visible text or a hidden TalkBack label.
            val labels = listOfNotNull(node.text, node.contentDescription).map { it.toString().trim() }
            labels.any { label -> PREMIUM_POPUP_TEXTS.any { label.equals(it, ignoreCase = true) } }
        }

    /** Every item on the screen (the screen is a tree: items contain items). */
    private fun allNodes(root: AccessibilityNodeInfo): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        val toVisit = ArrayDeque<AccessibilityNodeInfo>()
        toVisit.add(root)
        while (toVisit.isNotEmpty()) {
            val node = toVisit.removeFirst()
            result.add(node)
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { toVisit.add(it) }
            }
        }
        return result
    }

    private fun isTopResultPlayButton(node: AccessibilityNodeInfo): Boolean {
        if (node.viewIdResourceName?.contains("mini_player") == true) return false
        val label = (node.contentDescription ?: node.text)?.toString()?.trim() ?: return false
        if (label.equals("Play video", ignoreCase = true)) return false
        // "Play" alone, or "Play Believer" (Play + song title).
        return label.equals(PLAY_LABEL, ignoreCase = true) ||
            label.startsWith("$PLAY_LABEL ", ignoreCase = true)
    }

    /** Labels are often inside the real button, so walk up until something is clickable. */
    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        while (current != null) {
            if (current.isClickable) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
        }
        return false
    }

    companion object {
        private const val PLAY_LABEL = "Play"

        /** How long we keep trying to press Play after opening the search. */
        private const val AUTO_PLAY_TIMEOUT_MS = 15_000L

        // When the last "please press Play" request was made (0 = none).
        @Volatile
        private var autoPlayRequestedAt = 0L

        private const val TAG = "MaheeAutoPlay"

        /**
         * Button texts that only appear on YouTube Music's Premium offer POPUP.
         * (Not "No thanks": that is also on a small banner that doesn't block
         * anything, and pressing Back there would leave the search results.)
         */
        private val PREMIUM_POPUP_TEXTS = listOf(
            "Reactivate now", "Don't renew", "Don’t renew",
        )

        private const val CHECK_INTERVAL_MS = 500L

        // The running service, so requestAutoPlay() can start checking the screen.
        @Volatile
        private var instance: MaheeAccessibilityService? = null

        /** Safety limit so we never press Back so often that we leave YouTube Music. */
        private const val MAX_BACK_PRESSES = 2

        @Volatile
        private var backPressesUsed = 0

        @Volatile
        private var lastBackPressAt = 0L

        private const val AFTER_BACK_WAIT_MS = 1000L

        // The song we were asked to play (what YouTube Music's search box will show).
        @Volatile
        private var pendingQuery = ""

        /** Called when opening YouTube Music's search for [query]. */
        fun requestAutoPlay(query: String) {
            pendingQuery = query.trim()
            autoPlayRequestedAt = SystemClock.elapsedRealtime()
            backPressesUsed = 0
            instance?.startChecking()
            Log.d(TAG, "Auto-play requested")
        }

        private fun isAutoPlayPending(): Boolean =
            autoPlayRequestedAt != 0L &&
                SystemClock.elapsedRealtime() - autoPlayRequestedAt < AUTO_PLAY_TIMEOUT_MS

        /** True if the user turned on our service in Settings > Accessibility. */
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val ours = ComponentName(context, MaheeAccessibilityService::class.java)
            return enabled.split(':').any {
                ComponentName.unflattenFromString(it) == ours
            }
        }
    }
}
