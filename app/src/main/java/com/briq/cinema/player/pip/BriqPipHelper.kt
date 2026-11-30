package com.briq.cinema.player.pip

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import com.briq.cinema.R
import com.briq.cinema.player.model.FramingMode

/**
 * Helper for building Picture-in-Picture parameters and RemoteActions for [com.briq.cinema.player.PlayerActivity].
 */
object BriqPipHelper {

    const val ACTION_PIP_CONTROL = "com.briq.cinema.ACTION_PIP_CONTROL"
    const val EXTRA_PIP_COMMAND = "pip_command"

    const val COMMAND_REWIND = "rewind"
    const val COMMAND_TOGGLE_PLAY = "toggle_play"
    const val COMMAND_FORWARD = "forward"
    const val COMMAND_STOP = "stop"

    private const val REQUEST_CODE_REWIND = 101
    private const val REQUEST_CODE_TOGGLE_PLAY = 102
    private const val REQUEST_CODE_FORWARD = 103

    fun buildPipParams(
        context: Context,
        isPlaying: Boolean,
        autoEnterEnabled: Boolean,
        framingMode: FramingMode,
        sourceRect: Rect?,
    ): PictureInPictureParams {
        val aspectRatio = if (framingMode == FramingMode.IMAX_190) {
            Rational(190, 100)
        } else {
            Rational(16, 9)
        }

        val actions = listOf(
            createRemoteAction(
                context = context,
                iconRes = R.drawable.ic_pip_rewind_10,
                title = "Rewind 10s",
                contentDescription = "Rewind 10 seconds",
                command = COMMAND_REWIND,
                requestCode = REQUEST_CODE_REWIND,
            ),
            createRemoteAction(
                context = context,
                iconRes = if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play,
                title = if (isPlaying) "Pause" else "Play",
                contentDescription = if (isPlaying) "Pause playback" else "Play playback",
                command = COMMAND_TOGGLE_PLAY,
                requestCode = REQUEST_CODE_TOGGLE_PLAY,
            ),
            createRemoteAction(
                context = context,
                iconRes = R.drawable.ic_pip_forward_10,
                title = "Forward 10s",
                contentDescription = "Forward 10 seconds",
                command = COMMAND_FORWARD,
                requestCode = REQUEST_CODE_FORWARD,
            ),
        )

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(aspectRatio)
            .setActions(actions)

        sourceRect?.takeIf { !it.isEmpty }?.let(builder::setSourceRectHint)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnterEnabled && isPlaying)
            builder.setSeamlessResizeEnabled(true)
        }

        return builder.build()
    }

    private fun createRemoteAction(
        context: Context,
        iconRes: Int,
        title: String,
        contentDescription: String,
        command: String,
        requestCode: Int,
    ): RemoteAction {
        val intent = Intent(ACTION_PIP_CONTROL).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_PIP_COMMAND, command)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return RemoteAction(
            Icon.createWithResource(context, iconRes),
            title,
            contentDescription,
            pendingIntent,
        )
    }
}
