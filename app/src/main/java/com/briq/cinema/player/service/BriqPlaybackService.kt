package com.briq.cinema.player.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.briq.cinema.R
import com.briq.cinema.player.PlayerActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Background-capable Media3 [MediaSessionService] with Coil-backed media notification artwork
 * and foreground keep-alive support for Vidy WebView background audio.
 */
@OptIn(UnstableApi::class)
class BriqPlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private lateinit var bitmapLoader: CoilBitmapLoader

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var vidyArtworkJob: Job? = null
    private var isVidyForegroundActive = false

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel(this)
        bitmapLoader = CoilBitmapLoader(this)

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setNotificationId(NOTIFICATION_ID)
            .setChannelId(NOTIFICATION_CHANNEL_ID)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_launcher_foreground)
            }
        setMediaNotificationProvider(notificationProvider)

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player = exoPlayer

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setBitmapLoader(bitmapLoader)
            .setSessionActivity(createPlayerContentPendingIntent(this))
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val result = super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START_VIDY_BG,
            ACTION_UPDATE_VIDY_BG,
            -> {
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                val subtitle = intent.getStringExtra(EXTRA_SUBTITLE).orEmpty()
                val artworkUrl = intent.getStringExtra(EXTRA_ARTWORK_URL).orEmpty()
                val isPlaying = intent.getBooleanExtra(EXTRA_IS_PLAYING, true)
                startOrUpdateVidyNotification(
                    title = title,
                    subtitle = subtitle,
                    artworkUrl = artworkUrl,
                    isPlaying = isPlaying,
                )
            }

            ACTION_STOP_VIDY_BG -> {
                stopVidyForegroundInternal()
                val activePlayer = mediaSession?.player
                if (activePlayer == null || activePlayer.mediaItemCount == 0) {
                    stopSelf(startId)
                }
            }
        }
        return result
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val activePlayer = mediaSession?.player
        if (activePlayer == null || !activePlayer.playWhenReady || activePlayer.mediaItemCount == 0) {
            stopVidyForegroundInternal()
            stopSelf()
        }
    }

    override fun onDestroy() {
        vidyArtworkJob?.cancel()
        vidyArtworkJob = null
        serviceScope.cancel()
        isVidyForegroundActive = false
        isVidyForegroundRunning = false

        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }

    private fun startOrUpdateVidyNotification(
        title: String,
        subtitle: String,
        artworkUrl: String,
        isPlaying: Boolean,
    ) {
        isVidyForegroundActive = true
        isVidyForegroundRunning = true

        val initialNotification = buildVidyNotification(
            title = title,
            subtitle = subtitle,
            isPlaying = isPlaying,
            artwork = null,
        )
        startForegroundMediaPlayback(initialNotification)

        vidyArtworkJob?.cancel()
        if (artworkUrl.isNotBlank()) {
            vidyArtworkJob = serviceScope.launch {
                val bitmap = bitmapLoader.loadArtworkBitmap(artworkUrl)
                if (bitmap != null && isVidyForegroundActive) {
                    val updated = buildVidyNotification(
                        title = title,
                        subtitle = subtitle,
                        isPlaying = isPlaying,
                        artwork = bitmap,
                    )
                    startForegroundMediaPlayback(updated)
                }
            }
        }
    }

    private fun startForegroundMediaPlayback(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopVidyForegroundInternal() {
        vidyArtworkJob?.cancel()
        vidyArtworkJob = null
        if (isVidyForegroundActive) {
            isVidyForegroundActive = false
            isVidyForegroundRunning = false
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    private fun buildVidyNotification(
        title: String,
        subtitle: String,
        isPlaying: Boolean,
        artwork: Bitmap?,
    ): Notification {
        val resolvedTitle = title.ifBlank { getString(R.string.app_name) }
        val resolvedSubtitle = subtitle.ifBlank {
            if (isPlaying) "Playing in background" else "Paused"
        }

        val togglePlayIntent = createPipControlPendingIntent(
            context = this,
            requestCode = REQUEST_CODE_TOGGLE_PLAY,
            command = PIP_CMD_TOGGLE_PLAY,
        )
        val stopIntent = createPipControlPendingIntent(
            context = this,
            requestCode = REQUEST_CODE_STOP,
            command = PIP_CMD_STOP,
        )

        val toggleAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            ),
            if (isPlaying) "Pause" else "Play",
            togglePlayIntent,
        ).build()

        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
            "Stop",
            stopIntent,
        ).build()

        return Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(resolvedTitle)
            .setContentText(resolvedSubtitle)
            .setContentIntent(createPlayerContentPendingIntent(this))
            .setLargeIcon(artwork)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .addAction(toggleAction)
            .addAction(stopAction)
            .setStyle(Notification.MediaStyle().setShowActionsInCompactView(0, 1))
            .build()
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "briq_playback"
        const val NOTIFICATION_ID = 4001

        const val ACTION_START_VIDY_BG = "com.briq.cinema.action.START_VIDY_BG"
        const val ACTION_UPDATE_VIDY_BG = "com.briq.cinema.action.UPDATE_VIDY_BG"
        const val ACTION_STOP_VIDY_BG = "com.briq.cinema.action.STOP_VIDY_BG"

        const val ACTION_PIP_CONTROL = "com.briq.cinema.ACTION_PIP_CONTROL"
        const val EXTRA_PIP_COMMAND = "pip_command"
        const val PIP_CMD_TOGGLE_PLAY = "toggle_play"
        const val PIP_CMD_STOP = "stop"

        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_ARTWORK_URL = "extra_artwork_url"
        const val EXTRA_IS_PLAYING = "extra_is_playing"

        private const val REQUEST_CODE_CONTENT = 4100
        private const val REQUEST_CODE_TOGGLE_PLAY = 4101
        private const val REQUEST_CODE_STOP = 4102

        @Volatile
        private var isVidyForegroundRunning = false

        fun startVidyForeground(
            context: Context,
            title: String,
            subtitle: String = "",
            artworkUrl: String = "",
            isPlaying: Boolean = true,
        ) {
            ensureNotificationChannel(context)
            val intent = buildVidyIntent(
                context = context,
                action = ACTION_START_VIDY_BG,
                title = title,
                subtitle = subtitle,
                artworkUrl = artworkUrl,
                isPlaying = isPlaying,
            )
            ContextCompat.startForegroundService(context, intent)
        }

        fun updateVidyForeground(
            context: Context,
            title: String,
            subtitle: String = "",
            artworkUrl: String = "",
            isPlaying: Boolean = true,
        ) {
            if (!isVidyForegroundRunning) return
            ensureNotificationChannel(context)
            val intent = buildVidyIntent(
                context = context,
                action = ACTION_UPDATE_VIDY_BG,
                title = title,
                subtitle = subtitle,
                artworkUrl = artworkUrl,
                isPlaying = isPlaying,
            )
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopVidyForeground(context: Context) {
            if (!isVidyForegroundRunning) return
            val stopIntent = Intent(context, BriqPlaybackService::class.java).apply {
                action = ACTION_STOP_VIDY_BG
            }
            val started = runCatching {
                context.startService(stopIntent)
            }.isSuccess
            if (!started) {
                runCatching {
                    context.stopService(Intent(context, BriqPlaybackService::class.java))
                }
                isVidyForegroundRunning = false
            }
        }

        private fun buildVidyIntent(
            context: Context,
            action: String,
            title: String,
            subtitle: String,
            artworkUrl: String,
            isPlaying: Boolean,
        ): Intent = Intent(context, BriqPlaybackService::class.java).apply {
            this.action = action
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_SUBTITLE, subtitle)
            putExtra(EXTRA_ARTWORK_URL, artworkUrl)
            putExtra(EXTRA_IS_PLAYING, isPlaying)
        }

        private fun ensureNotificationChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "briq. Playback",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Background playback and media controls"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }

        private fun createPlayerContentPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, PlayerActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                REQUEST_CODE_CONTENT,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        private fun createPipControlPendingIntent(
            context: Context,
            requestCode: Int,
            command: String,
        ): PendingIntent {
            val intent = Intent(ACTION_PIP_CONTROL).apply {
                setPackage(context.packageName)
                putExtra(EXTRA_PIP_COMMAND, command)
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
