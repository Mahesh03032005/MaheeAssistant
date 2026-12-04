package com.mahee.assistant.media

import android.service.notification.NotificationListenerService

/**
 * An empty "notification listener".
 *
 * We don't read notifications. Android simply requires an app to have
 * "notification access" before it may control other apps' music players
 * (MediaSessionManager.getActiveSessions). The user turns this on once in
 * Settings, and this class is the ID card Android checks.
 */
class MediaListenerService : NotificationListenerService()
