package io.github.man0s.kaimaki.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.Shot
import io.github.man0s.kaimaki.domain.round
import io.github.man0s.kaimaki.ui.common.locale
import io.github.man0s.kaimaki.ui.common.ltr
import io.github.man0s.kaimaki.ui.common.tasteWords
import io.github.man0s.kaimaki.ui.common.text

/** The running clock, and a button that is easy to hit without looking. @param urgent It is time */
@Composable
fun Running(time: String, note: String, urgent: Boolean, stop: String, at: String?, onStop: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(time, style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"), maxLines = 1)
            val ink by animateColorAsState(if (urgent) MaterialTheme.colorScheme.primary else LocalContentColor.current, label = "ink")
            Text(
                note,
                Modifier.semantics { if (urgent) liveRegion = LiveRegionMode.Assertive },
                color = ink,
                fontWeight = if (urgent) FontWeight(750) else null,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
            )
        }
        val source = remember { MutableInteractionSource() }
        Surface(
            onClick = onStop,
            modifier = Modifier.size(124.dp).springy(source, 0.93f).semantics { role = Role.Button },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            interactionSource = source
        ) {
            Column(Modifier.padding(12.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                Text(
                    stop,
                    style = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
                    maxLines = 2,
                    autoSize = TextAutoSize.StepBased(12.sp, 20.sp)
                )
                if (at != null) Text(at, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

/** One line about the last shot. Not tasted yet? Then it asks. */
@Composable
fun LastShot(shot: Shot, onOpen: () -> Unit, onRate: () -> Unit) {
    val taste = tasteWords(shot)?.lowercase(locale())
    val accent = SpanStyle(MaterialTheme.colorScheme.primary, fontWeight = FontWeight(700))
    val text = buildAnnotatedString {
        append("${stringResource(R.string.brew_last)}: ${ltr("${round(shot.time, 1.0).text} s")}")
        append(if (taste == null) ". " else ", ")
        withStyle(accent) { append(taste ?: stringResource(R.string.review_title)) }
    }
    Line(text, onClick = if (taste == null) onRate else onOpen)
}

/** A quiet line in the tray that does something */
@Composable
fun Line(text: AnnotatedString, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick, modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
    }
}
