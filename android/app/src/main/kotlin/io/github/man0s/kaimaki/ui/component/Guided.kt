package io.github.man0s.kaimaki.ui.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.ui.common.ShotTimer
import io.github.man0s.kaimaki.ui.common.clock
import io.github.man0s.kaimaki.ui.common.watch
import io.github.man0s.kaimaki.ui.theme.glass
import kotlin.math.ceil

/** The words of one step */
data class StepWords(val title: String, val text: String, val clock: ClockWords? = null)

/** The clock of a step. Either it counts up until you stop it, or it counts down [seconds] and moves on by itself. */
data class ClockWords(
    val start: String,
    val seconds: Int? = null,
    val note: String = "",
    val stop: String = "",
    val at: String? = null,
    val soon: Float = Float.MAX_VALUE,
    val soonNote: String = note
)

/** What you can do in a step */
class GuidedActions(
    val start: () -> Unit,
    val finish: () -> Unit,
    val skip: () -> Unit,
    val close: () -> Unit,
    val rate: (() -> Unit)? = null
)

/** Leads through a drink, one step at a time. */
@Composable
fun Guided(words: StepWords, index: Int, count: Int, timer: ShotTimer, actions: GuidedActions) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp), Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            val color by animateColorAsState(
                if (i <= index) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.glass
                },
                label = "step"
            )
            Box(Modifier.weight(1f).height(4.dp).background(color, CircleShape))
        }
    }
    AnimatedContent(words, contentKey = {
        it.title
    }, transitionSpec = { (fadeIn() + slideInHorizontally { it / 8 }) togetherWith fadeOut() }, label = "step") { step ->
        Column(
            Modifier.fillMaxWidth().padding(bottom = 14.dp).semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
            },
            Arrangement.spacedBy(5.dp)
        ) {
            Text(step.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Text(step.text)
        }
    }
    val clock = words.clock
    val last = index == count - 1
    if (timer.running && clock != null) {
        val time by timer.watch(clock.seconds) {
            clock(
                if (clock.seconds == null) {
                    it.toInt()
                } else {
                    ceil(clock.seconds - it).toInt().coerceAtLeast(0)
                }
            )
        }
        val soon by timer.watch(clock.soon) { it >= clock.soon }
        Running(
            time,
            if (soon) clock.soonNote else clock.note,
            soon,
            clock.stop.ifEmpty {
                stringResource(R.string.done)
            },
            clock.at,
            actions.finish
        )
        return
    }
    when {
        clock != null -> Big(clock.start, actions.start)

        last && actions.rate != null -> {
            Big(stringResource(R.string.review_title), actions.rate)
            QuietButton(stringResource(R.string.done), actions.close, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.onSurface)
        }

        last -> Big(stringResource(R.string.done), actions.close)

        else -> Big(stringResource(R.string.next), actions.skip)
    }
    if (!last) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceAround) {
            QuietButton(stringResource(R.string.cancel), actions.close, color = MaterialTheme.colorScheme.onSurface)
            if (clock != null) QuietButton(stringResource(R.string.greek_skip), actions.skip, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun Big(text: String, onClick: () -> Unit) = MainButton(text, onClick, Modifier.fillMaxWidth(), height = 60.dp)
