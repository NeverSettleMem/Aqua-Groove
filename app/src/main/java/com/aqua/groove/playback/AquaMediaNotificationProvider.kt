package com.aqua.groove.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.aqua.groove.R
import com.google.common.collect.ImmutableList

/**
 * Standards-compliant Android Media3 notification provider extending [DefaultMediaNotificationProvider].
 * Strictly follows Android native MediaStyle specifications (no RemoteViews, CATEGORY_TRANSPORT,
 * VISIBILITY_PUBLIC, compact 3-button transport controls) for maximum compatibility across
 * stock Android, Xiaomi HyperOS, OPPO ColorOS, vivo OriginOS, Samsung OneUI, and Bluetooth/Car.
 */
@OptIn(UnstableApi::class)
class AquaMediaNotificationProvider(
    context: Context
) : DefaultMediaNotificationProvider(
    context,
    NotificationIdProvider { NOTIFICATION_ID },
    PlaybackService.CHANNEL_MEDIA_PLAYBACK,
    R.string.notification_channel_playback
) {

    companion object {
        const val NOTIFICATION_ID = 1001
    }

    init {
        setSmallIcon(R.drawable.ic_music_note_notification)
    }

    override fun getNotificationContentTitle(metadata: MediaMetadata): CharSequence {
        return metadata.title?.takeIf { it.isNotBlank() }
            ?: metadata.displayTitle?.takeIf { it.isNotBlank() }
            ?: "Aqua Groove"
    }

    override fun getNotificationContentText(metadata: MediaMetadata): CharSequence {
        return metadata.artist?.takeIf { it.isNotBlank() }
            ?: metadata.subtitle?.takeIf { it.isNotBlank() }
            ?: metadata.albumTitle?.takeIf { it.isNotBlank() }
            ?: "未知艺术家"
    }

    override fun getMediaButtons(
        session: MediaSession,
        playerCommands: Player.Commands,
        customLayout: ImmutableList<CommandButton>,
        showPauseButton: Boolean
    ): ImmutableList<CommandButton> {
        // Keep the standard 3 transport controls (Previous, Play/Pause, Next) crisp and consistent
        // so vivo OriginOS / Xiaomi HyperOS / OPPO ColorOS never clip or reject the media card.
        return super.getMediaButtons(session, playerCommands, ImmutableList.of(), showPauseButton)
    }

    override fun addNotificationActions(
        mediaSession: MediaSession,
        mediaButtons: ImmutableList<CommandButton>,
        builder: NotificationCompat.Builder,
        actionFactory: MediaNotification.ActionFactory
    ): IntArray {
        val compactIndices = super.addNotificationActions(mediaSession, mediaButtons, builder, actionFactory)
        val isActivelyPlaying = mediaSession.player.playWhenReady &&
            mediaSession.player.playbackState != Player.STATE_ENDED &&
            mediaSession.player.playbackState != Player.STATE_IDLE

        // Enforce official Android native media transport flags for lock screen & OEM islands
        builder
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(isActivelyPlaying)

        return if (mediaButtons.size >= 3) {
            intArrayOf(0, 1, 2)
        } else {
            compactIndices
        }
    }
}
