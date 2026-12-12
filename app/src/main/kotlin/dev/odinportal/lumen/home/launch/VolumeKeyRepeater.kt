package dev.odinportal.lumen.home.launch

import android.view.KeyEvent

/** Supplies Android-style press-and-hold repeats when the accessibility key filter only delivers the initial down. */
internal class VolumeKeyRepeater(
    private val schedule: (Runnable, Long) -> Unit,
    private val cancelCallback: (Runnable) -> Unit,
    private val adjust: (VolumeKeyAction) -> Unit,
) {
    private var held: VolumeKeyAction? = null

    private val repeat = object : Runnable {
        override fun run() {
            val action = held ?: return
            adjust(action)
            schedule(this, REPEAT_INTERVAL_MS)
        }
    }

    fun onKey(action: VolumeKeyAction, eventAction: Int, repeatCount: Int) {
        when (eventAction) {
            KeyEvent.ACTION_UP -> if (held == action) stopRepeating()
            KeyEvent.ACTION_DOWN -> onDown(action, repeatCount)
        }
    }

    fun cancel() = stopRepeating()

    private fun onDown(action: VolumeKeyAction, repeatCount: Int) {
        if (action == VolumeKeyAction.TOGGLE_MUTE) {
            if (repeatCount == 0) adjust(action)
            return
        }
        if (repeatCount > 0) {
            if (held == action) stopRepeating()
            adjust(action)
            return
        }
        stopRepeating()
        held = action
        adjust(action)
        schedule(repeat, INITIAL_REPEAT_DELAY_MS)
    }

    private fun stopRepeating() {
        held = null
        cancelCallback(repeat)
    }

    companion object {
        const val INITIAL_REPEAT_DELAY_MS = 450L
        const val REPEAT_INTERVAL_MS = 120L
    }
}
