package io.github.man0s.kaimaki.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.Advice
import io.github.man0s.kaimaki.domain.Kind
import io.github.man0s.kaimaki.domain.Lever
import io.github.man0s.kaimaki.ui.common.Change
import io.github.man0s.kaimaki.ui.common.change
import io.github.man0s.kaimaki.ui.common.label
import io.github.man0s.kaimaki.ui.common.text
import io.github.man0s.kaimaki.ui.component.Muted
import io.github.man0s.kaimaki.ui.component.PenIcon
import io.github.man0s.kaimaki.ui.component.PenIcons
import io.github.man0s.kaimaki.ui.theme.good

/** One change, why it helps, and what it looks like */
@Composable
fun AdviceView(advice: Advice, modifier: Modifier = Modifier) {
    val (diagnosis, from) = advice
    val undo = advice.undo
    Column(modifier, Arrangement.spacedBy(14.dp)) {
        if (undo != null) {
            val back =
                stringResource(R.string.share_recipe, from.dose.text, from.out.text) +
                    (from.grind?.let { stringResource(R.string.beans_at_grind, it.text) }.orEmpty())
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(stringResource(undo.label)) }
                    append(": ${stringResource(R.string.review_undo, back)}")
                }
            )
        }
        Text(
            stringResource(diagnosis.lever.label),
            Modifier.semantics { heading() },
            color = if (diagnosis.kind == Kind.GOOD) MaterialTheme.colorScheme.good else MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.headlineLarge
        )
        val change = change(from, diagnosis.next)
        if (change != null) ChangeView(change)
        if (diagnosis.lever == Lever.PREP) BasketToy() else Compare(diagnosis.lever, from, diagnosis.next, change)
        Text(stringResource(diagnosis.why.text))
        for (note in diagnosis.notes) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Muted("•")
                Muted(stringResource(note.text))
            }
        }
    }
}

@Composable
private fun ChangeView(change: Change) {
    val words = "${change.label} ${stringResource(R.string.from)} ${change.from} ${stringResource(R.string.to)} ${change.to}"
    FlowRow(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = words },
        Arrangement.spacedBy(10.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Muted(change.label)
        Text(
            change.from,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleLarge,
            textDecoration = TextDecoration.LineThrough
        )
        PenIcon(size = 22.dp, draw = PenIcons.arrow())
        Text(change.to, style = MaterialTheme.typography.headlineLarge)
    }
}
