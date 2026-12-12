package dev.odinportal.lumen.home.launch

import android.view.KeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import dev.odinportal.lumen.home.theme.Lumen
import dev.odinportal.lumen.home.theme.su
import dev.odinportal.lumen.home.ui.LumenIcon
import dev.odinportal.lumen.home.ui.LumenIconImage
import kotlinx.coroutines.delay

/**
 * The media volume indicator used by Lumen's system-wide accessibility overlay. Main thread only.
 */
class CoverVolume {
    /** 0..1, 0 when muted. */
    var level by mutableFloatStateOf(0f)
        private set
    var muted by mutableStateOf(false)
        private set

    /** Counts each change to show: the indicator stays up [SHOWN_MS] after the last. */
    internal var shown by mutableIntStateOf(0)
        private set

    fun show(volume: Int, max: Int, muted: Boolean) {
        this.muted = muted
        level = if (muted || max <= 0) 0f else (volume.toFloat() / max).coerceIn(0f, 1f)
        shown++
    }

    companion object {
        const val SHOWN_MS = 1_500L
        const val FADE_IN_MS = 120
        const val FADE_OUT_MS = 250

        /** Keys the launch cover leaves to Android; volume is handled by Lumen while the service is enabled. */
        private val SYSTEM_KEYS = GameKeys.SYSTEM_KEYS - setOf(
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE,
            KeyEvent.KEYCODE_APP_SWITCH,
        )

        fun passesToSystem(keyCode: Int): Boolean = keyCode in SYSTEM_KEYS

        internal fun actionFor(keyCode: Int): VolumeKeyAction? = when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> VolumeKeyAction.RAISE
            KeyEvent.KEYCODE_VOLUME_DOWN -> VolumeKeyAction.LOWER
            KeyEvent.KEYCODE_VOLUME_MUTE -> VolumeKeyAction.TOGGLE_MUTE
            else -> null
        }

        fun isVolumeKey(keyCode: Int): Boolean = actionFor(keyCode) != null
    }
}

/**
 * A slim glass bar at the right edge, like the system's volume panel, with the level in the accent and the sound icon
 * under it. It fades in on each change and out [CoverVolume.SHOWN_MS] after the last (fades, so reduced motion keeps
 * them). The fill and fade are read in the draw and layer phases: a change recomposes nothing per frame.
 */
@Composable
fun CoverVolumeIndicator(volume: CoverVolume, modifier: Modifier = Modifier) {
    val alpha = remember { Animatable(0f) }
    val fill = remember { Animatable(volume.level) }
    var composed by remember { mutableStateOf(false) }
    LaunchedEffect(volume.shown) {
        if (volume.shown == 0) return@LaunchedEffect
        composed = true
        alpha.animateTo(1f, tween(CoverVolume.FADE_IN_MS))
        delay(CoverVolume.SHOWN_MS)
        alpha.animateTo(0f, tween(CoverVolume.FADE_OUT_MS))
        composed = false
    }
    val fillMs = Lumen.motion.micro
    LaunchedEffect(volume.level) {
        if (fill.value != volume.level) fill.animateTo(volume.level, tween(fillMs))
    }
    if (!composed) return
    val colors = Lumen.colors
    val scale = Lumen.scale
    val shape = Lumen.shapes.dialog
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 40.su)
                .graphicsLayer { this.alpha = alpha.value }
                .background(colors.glass86, shape)
                .border(Lumen.strokes.hairline, colors.ink15, shape)
                .padding(horizontal = 18.su, vertical = 22.su)
                .testTag(COVER_VOLUME_TAG),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.width(20.su).height(260.su)) {
                val w = scale.px(6f)
                val x = (size.width - w) / 2f
                val radius = CornerRadius(w / 2f)
                drawRoundRect(colors.ink25, Offset(x, 0f), Size(w, size.height), radius)
                val h = size.height * fill.value.coerceIn(0f, 1f)
                drawRoundRect(colors.accentInk, Offset(x, size.height - h), Size(w, h), radius)
            }
            LumenIconImage(
                if (volume.muted || volume.level == 0f) LumenIcon.MUTED else LumenIcon.SOUND,
                colors.ink,
                Modifier.padding(top = 16.su).size(28.su),
            )
        }
    }
}

internal enum class VolumeKeyAction { RAISE, LOWER, TOGGLE_MUTE }

internal const val COVER_VOLUME_TAG = "coverVolume"
