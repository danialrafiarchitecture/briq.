package com.briq.cinema.player.display

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ExternalDisplayState(
    val availableDisplays: List<Display> = emptyList(),
    val activeDisplayId: Int? = null,
    val activeDisplayName: String? = null,
)

/**
 * Tracks wired USB-C HDMI and wireless secondary presentation displays via [DisplayManager]
 * and manages [BriqExternalPresentation] lifecycle safely.
 */
class ExternalDisplayController(context: Context) {

    private val appContext = context.applicationContext
    private val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(ExternalDisplayState())
    val state: StateFlow<ExternalDisplayState> = _state.asStateFlow()

    private var activePresentation: BriqExternalPresentation? = null
    private var released = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            refreshDisplays()
        }

        override fun onDisplayRemoved(displayId: Int) {
            if (_state.value.activeDisplayId == displayId) {
                stopPresentation()
            }
            refreshDisplays()
        }

        override fun onDisplayChanged(displayId: Int) {
            refreshDisplays()
        }
    }

    init {
        runCatching {
            displayManager?.registerDisplayListener(displayListener, mainHandler)
        }
        refreshDisplays()
    }

    fun startPresentation(
        activityContext: Context,
        display: Display,
        player: ExoPlayer?,
        title: String,
        subtitle: String,
    ) {
        if (released) return
        stopPresentation()

        val displayName = display.name?.takeIf { it.isNotBlank() } ?: "External Display"
        runCatching {
            val presentation = BriqExternalPresentation(activityContext, display).apply {
                setOnDismissListener { dismissed ->
                    if (activePresentation === dismissed) {
                        activePresentation = null
                        _state.update {
                            it.copy(
                                activeDisplayId = null,
                                activeDisplayName = null,
                            )
                        }
                    }
                }
            }
            presentation.show()
            presentation.bindPlayer(player = player, title = title, subtitle = subtitle)
            activePresentation = presentation
            _state.update {
                it.copy(
                    activeDisplayId = display.displayId,
                    activeDisplayName = displayName,
                )
            }
        }.onFailure {
            stopPresentation()
        }
    }

    fun stopPresentation() {
        val presentation = activePresentation
        activePresentation = null
        if (presentation != null) {
            runCatching { presentation.detachPlayer() }
            runCatching {
                if (presentation.isShowing) {
                    presentation.dismiss()
                }
            }
        }
        _state.update {
            it.copy(
                activeDisplayId = null,
                activeDisplayName = null,
            )
        }
    }

    fun release() {
        if (released) return
        released = true
        runCatching {
            displayManager?.unregisterDisplayListener(displayListener)
        }
        stopPresentation()
    }

    private fun refreshDisplays() {
        val displays = runCatching {
            displayManager?.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)?.toList()
        }.getOrNull().orEmpty()

        _state.update { current ->
            val active = displays.firstOrNull { it.displayId == current.activeDisplayId }
            current.copy(
                availableDisplays = displays,
                activeDisplayId = active?.displayId,
                activeDisplayName = active?.let { d ->
                    d.name?.takeIf { it.isNotBlank() } ?: "External Display"
                },
            )
        }
    }
}
