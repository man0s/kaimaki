package io.github.man0s.kaimaki.ui.common

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import io.github.man0s.kaimaki.device.Signals
import io.github.man0s.kaimaki.scenes.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Something that happens while the timer runs. @property at Seconds */
class Mark(val at: Float, val action: () -> Unit)

/**
 * Times a shot, and rings the bells on the way. It follows the system clock, so it stays right whatever the app does.
 * @param time Milliseconds
 */
class ShotTimer(
    private val signals: Signals,
    private val scope: CoroutineScope,
    private val time: () -> Long = SystemClock::elapsedRealtime
) : Clock {
    override var running by mutableStateOf(false)
        private set

    // Also read on the graphics thread
    @Volatile private var began = 0L

    @Volatile private var ended = 0f
    private var marks: Job? = null
    private var silence: (() -> Unit)? = null

    override val elapsed: Float get() = if (running) (time() - began) / 1000f else ended

    /**
     * @param machine Seconds of pre-infusion when the machine should be heard, or null for silence
     * @param frother Whether there is ice in the cup when the frother should be heard, or null for silence
     */
    fun start(machine: Float? = null, frother: Boolean? = null, marks: List<Mark> = emptyList()) {
        cancel()
        began = time()
        running = true
        signals.started()
        if (machine != null) {
            signals.startMachine(machine)
            silence = signals::stopMachine
        } else if (frother != null) {
            signals.startFrother(frother)
            silence = signals::stopFrother
        }
        this.marks = scope.launch {
            for (mark in marks.sortedBy { it.at }) {
                delay(began + (mark.at * 1000).toLong() - time())
                mark.action()
            }
        }
    }

    /**
     * @param quiet When something else already says that it is over
     * @return the seconds it ran
     */
    fun stop(quiet: Boolean = false): Float {
        if (running) {
            cancel()
            if (!quiet) signals.stopped()
        }
        return ended
    }

    fun cancel() {
        if (!running) return
        ended = elapsed
        running = false
        silence?.invoke()
        silence = null
        marks?.cancel()
    }
}

/** What the timer shows. Recomposes only when [read] gives something new, not on every frame. */
@Composable
fun <T> Clock.watch(vararg keys: Any?, read: (Float) -> T): State<T> = produceState(read(elapsed), running, *keys) {
    value = read(elapsed)
    while (running) withFrameNanos { value = read(elapsed) }
}
