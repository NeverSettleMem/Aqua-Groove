package com.aqua.groove.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.aqua.groove.MainActivity
import com.aqua.groove.R
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Standards-compliant Android Media3 MediaLibraryService (extending MediaSessionService).
 *
 * Key design highlights for universal Android + Tri-OEM (Xiaomi / OPPO / vivo) compatibility:
 * 1. Exposes both MediaSessionService and MediaBrowserService via MediaLibrarySession
 *    (required by vivo OriginOS Origin Player / Atomic Island, Android Auto, and WearOS).
 * 2. Wraps ExoPlayer in [AquaTransportPlayer] so PlaybackState always publishes full
 *    music transport commands (Play/Pause, Previous, Next, Seek) even when tracks are loaded
 *    individually with on-demand VIP URL resolution.
 * 3. Uses [CoilBitmapLoader] + [AquaMediaNotificationProvider] to guarantee crisp non-null
 *    album art and official Android MediaStyle + CATEGORY_TRANSPORT notifications.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {

    companion object {
        const val CHANNEL_MEDIA_PLAYBACK = "aqua_playback"
        const val EXTRA_OPEN_PLAYER = "extra_open_player"
        private const val ROOT_MEDIA_ID = "aqua_groove_root"
    }

    private var mediaLibrarySession: MediaLibrarySession? = null
    private var bitmapLoader: CoilBitmapLoader? = null

    override fun onCreate() {
        super.onCreate()
        ensurePlaybackChannel()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val transportPlayer = AquaTransportPlayer(exoPlayer)

        val sessionActivityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_PLAYER, true)
        }
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            1001,
            sessionActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val loader = CoilBitmapLoader(this).also { bitmapLoader = it }
        mediaLibrarySession = MediaLibrarySession.Builder(this, transportPlayer, libraryCallback)
            .setSessionActivity(sessionPendingIntent)
            .setBitmapLoader(loader)
            .build()

        setMediaNotificationProvider(AquaMediaNotificationProvider(this))
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootItem = MediaItem.Builder()
                .setMediaId(ROOT_MEDIA_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(getString(R.string.app_name))
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.of(), params))
        }
    }

    private fun ensurePlaybackChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_MEDIA_PLAYBACK,
            getString(R.string.notification_channel_playback),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_playback_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaLibrarySession?.player
        if (player == null || !player.playWhenReady || player.playbackState == Player.STATE_IDLE) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaLibrarySession?.run {
            player.release()
            release()
        }
        mediaLibrarySession = null
        bitmapLoader?.close()
        bitmapLoader = null
        super.onDestroy()
    }

    /**
     * ForwardingPlayer that always advertises Next/Previous transport commands when a queue
     * is loaded and forwards system/headset/island skip actions to [PlaybackServiceBridge].
     */
    private class AquaTransportPlayer(player: Player) : ForwardingPlayer(player) {

        override fun getAvailableCommands(): Player.Commands {
            return super.getAvailableCommands()
                .buildUpon()
                .addAll(
                    COMMAND_PLAY_PAUSE,
                    COMMAND_STOP,
                    COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                    COMMAND_SEEK_TO_PREVIOUS,
                    COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    COMMAND_SEEK_TO_NEXT,
                    COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    COMMAND_GET_CURRENT_MEDIA_ITEM,
                    COMMAND_GET_METADATA
                )
                .build()
        }

        override fun isCommandAvailable(command: Int): Boolean {
            return when (command) {
                COMMAND_SEEK_TO_PREVIOUS,
                COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                COMMAND_SEEK_TO_NEXT,
                COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> true

                else -> super.isCommandAvailable(command)
            }
        }

        override fun hasPreviousMediaItem(): Boolean =
            PlaybackServiceBridge.hasQueue() || super.hasPreviousMediaItem()

        override fun hasNextMediaItem(): Boolean =
            PlaybackServiceBridge.hasQueue() || super.hasNextMediaItem()

        override fun seekToNext() {
            val handler = PlaybackServiceBridge.onSkipNext
            if (handler != null) handler() else super.seekToNext()
        }

        override fun seekToNextMediaItem() {
            val handler = PlaybackServiceBridge.onSkipNext
            if (handler != null) handler() else super.seekToNextMediaItem()
        }

        override fun seekToPrevious() {
            val handler = PlaybackServiceBridge.onSkipPrevious
            if (handler != null) handler() else super.seekToPrevious()
        }

        override fun seekToPreviousMediaItem() {
            val handler = PlaybackServiceBridge.onSkipPrevious
            if (handler != null) handler() else super.seekToPreviousMediaItem()
        }
    }
}
