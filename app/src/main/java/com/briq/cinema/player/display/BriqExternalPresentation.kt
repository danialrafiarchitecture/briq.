package com.briq.cinema.player.display

import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.media3.exoplayer.ExoPlayer

/**
 * Fullscreen secondary-display [Presentation] for wired USB-C HDMI or wireless Cast/Miracast
 * displays. When an [ExoPlayer] is supplied (DirectStream mode), video renders directly onto a
 * dedicated [SurfaceView]; in Vidy WebView mode (`player == null`), a clean cinema projection slate
 * is displayed on the secondary screen.
 */
class BriqExternalPresentation(
    outerContext: Context,
    display: Display,
) : Presentation(outerContext, display) {

    private lateinit var surfaceView: SurfaceView
    private lateinit var slateContainer: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var subtitleView: TextView
    private lateinit var modeHintView: TextView

    private var boundPlayer: ExoPlayer? = null
    private var pendingTitle: String = ""
    private var pendingSubtitle: String = ""
    private var isCreated = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(context).apply {
            setBackgroundColor(Color.BLACK)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }

        surfaceView = SurfaceView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.CENTER,
            )
        }
        root.addView(surfaceView)

        slateContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            val padPx = dpToPx(48)
            setPadding(padPx, padPx, padPx, padPx)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }

        val wordmark = TextView(context).apply {
            val brand = SpannableStringBuilder("briq.")
            brand.setSpan(
                ForegroundColorSpan(COLOR_TEXT_PRIMARY),
                0,
                4,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            brand.setSpan(
                ForegroundColorSpan(COLOR_GOLD),
                4,
                5,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
            text = brand
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
            setTypeface(Typeface.DEFAULT_BOLD)
            gravity = Gravity.CENTER
        }

        titleView = TextView(context).apply {
            setTextColor(COLOR_TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setTypeface(Typeface.DEFAULT_BOLD)
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dpToPx(18), 0, dpToPx(6))
        }

        subtitleView = TextView(context).apply {
            setTextColor(COLOR_TEXT_MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }

        modeHintView = TextView(context).apply {
            setTextColor(COLOR_MINT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            setPadding(0, dpToPx(20), 0, 0)
            text = "EXTERNAL CINEMA DISPLAY • Use Direct Stream for native 4K projection or system display mirroring for WebView streams"
        }

        slateContainer.addView(wordmark)
        slateContainer.addView(titleView)
        slateContainer.addView(subtitleView)
        slateContainer.addView(modeHintView)
        root.addView(slateContainer)

        setContentView(root)
        isCreated = true
        applyBinding()
    }

    fun bindPlayer(
        player: ExoPlayer?,
        title: String,
        subtitle: String,
    ) {
        if (boundPlayer !== player) {
            detachPlayerSurface()
        }
        boundPlayer = player
        pendingTitle = title
        pendingSubtitle = subtitle
        if (isCreated) {
            applyBinding()
        }
    }

    fun detachPlayer() {
        detachPlayerSurface()
        boundPlayer = null
    }

    override fun onStop() {
        detachPlayer()
        super.onStop()
    }

    private fun applyBinding() {
        val player = boundPlayer
        titleView.text = pendingTitle.ifBlank { "Now Playing" }
        subtitleView.text = pendingSubtitle
        subtitleView.visibility = if (pendingSubtitle.isBlank()) View.GONE else View.VISIBLE

        if (player != null) {
            surfaceView.visibility = View.VISIBLE
            slateContainer.visibility = View.GONE
            runCatching {
                player.setVideoSurfaceView(surfaceView)
            }
        } else {
            surfaceView.visibility = View.GONE
            slateContainer.visibility = View.VISIBLE
        }
    }

    private fun detachPlayerSurface() {
        if (!isCreated) return
        val player = boundPlayer ?: return
        runCatching {
            player.clearVideoSurfaceView(surfaceView)
        }
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics,
        ).toInt()
    }

    private companion object {
        const val COLOR_GOLD = 0xFFFBD102.toInt()
        const val COLOR_MINT = 0xFF91D6AC.toInt()
        const val COLOR_TEXT_PRIMARY = 0xFFF4F4EF.toInt()
        const val COLOR_TEXT_MUTED = 0xFFA2A49C.toInt()
    }
}
