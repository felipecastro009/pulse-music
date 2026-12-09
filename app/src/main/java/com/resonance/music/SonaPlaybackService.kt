package com.resonance.music

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * Shared bridge between [Media3Transport] / [MusicModel] and [SonaPlaybackService].
 * Keeps a single ExoPlayer instance so notification, lock screen, Bluetooth, and in-app UI stay in lockstep.
 */
internal object PlaybackServiceBridge {
    @Volatile var onSkipNext: (() -> Unit)? = null
    @Volatile var onSkipPrevious: (() -> Unit)? = null
    @Volatile var onSetPlaying: ((Boolean) -> Unit)? = null
    @Volatile private var sharedPlayer: ExoPlayer? = null

    fun player(context: Context): ExoPlayer {
        sharedPlayer?.let { return it }
        return synchronized(this) {
            sharedPlayer ?: ExoPlayer.Builder(context.applicationContext)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    true
                )
                .setHandleAudioBecomingNoisy(true)
                .build()
                .also { sharedPlayer = it }
        }
    }

    fun releasePlayer() {
        synchronized(this) {
            sharedPlayer?.release()
            sharedPlayer = null
        }
    }
}

@OptIn(UnstableApi::class)
class SonaPlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val provider = DefaultMediaNotificationProvider.Builder(this).build().apply {
            setSmallIcon(R.drawable.ic_sona_notification)
        }
        setMediaNotificationProvider(provider)

        val basePlayer = PlaybackServiceBridge.player(this)
        val forwarding = object : ForwardingPlayer(basePlayer) {
            override fun getAvailableCommands(): Player.Commands = super.getAvailableCommands()
                .buildUpon()
                .add(COMMAND_SEEK_TO_NEXT)
                .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(COMMAND_SEEK_TO_PREVIOUS)
                .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .build()

            override fun isCommandAvailable(command: Int): Boolean = when (command) {
                COMMAND_SEEK_TO_NEXT,
                COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                COMMAND_SEEK_TO_PREVIOUS,
                COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> true
                else -> super.isCommandAvailable(command)
            }

            override fun hasNextMediaItem(): Boolean = true
            override fun hasPreviousMediaItem(): Boolean = true

            override fun play() {
                val cb = PlaybackServiceBridge.onSetPlaying
                if (cb != null) cb(true) else super.play()
            }

            override fun pause() {
                val cb = PlaybackServiceBridge.onSetPlaying
                if (cb != null) cb(false) else super.pause()
            }

            override fun seekToNext() {
                PlaybackServiceBridge.onSkipNext?.invoke()
            }

            override fun seekToNextMediaItem() {
                PlaybackServiceBridge.onSkipNext?.invoke()
            }

            override fun seekToPrevious() {
                PlaybackServiceBridge.onSkipPrevious?.invoke()
            }

            override fun seekToPreviousMediaItem() {
                PlaybackServiceBridge.onSkipPrevious?.invoke()
            }
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val isSelf = controller.packageName == packageName
                val isSystem = session.isMediaNotificationController(controller) ||
                    session.isAutoCompanionController(controller) ||
                    session.isAutomotiveController(controller)
                if (!isSelf && !isSystem) {
                    return MediaSession.ConnectionResult.reject()
                }
                val baseCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                val restricted = if (isSelf) baseCommands else baseCommands.buildUpon()
                    .remove(Player.COMMAND_SET_MEDIA_ITEM)
                    .remove(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                    .remove(Player.COMMAND_SET_PLAYLIST_METADATA)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailablePlayerCommands(restricted)
                    .build()
            }
        }

        mediaSession = MediaSession.Builder(this, forwarding)
            .setSessionActivity(contentIntent)
            .setCallback(callback)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
