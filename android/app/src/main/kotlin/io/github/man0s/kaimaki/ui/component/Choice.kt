package io.github.man0s.kaimaki.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** @param tight For a row that shares its width: the text shrinks before it is cut off. */
@Composable
private fun Chip(text: String, on: Boolean, modifier: Modifier, tight: Boolean, act: Modifier.(MutableInteractionSource) -> Modifier) {
    val source = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (on) colors.secondaryContainer else colors.secondaryContainer.copy(alpha = 0f), label = "fill")
    val ink by animateColorAsState(if (on) colors.onSecondaryContainer else colors.onSurface, label = "ink")
    val line by animateColorAsState(if (on) Color.Transparent else colors.onSurface.copy(alpha = 0.16f), label = "line")
    Box(
        modifier.springy(source).clip(CircleShape).background(fill).border(1.dp, line, CircleShape).act(source)
            .heightIn(min = 48.dp).padding(horizontal = if (tight) 6.dp else 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = ink,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = if (tight) 1 else 2,
            autoSize = if (tight) TextAutoSize.StepBased(10.sp, 14.sp, 0.5.sp) else null
        )
    }
}

@Composable
private fun Label(text: String) =
    Text(text, Modifier.padding(bottom = 8.dp), color = LocalContentColor.current, style = MaterialTheme.typography.titleSmall)

/**
 * One of a few.
 * @param title Shown above. Without one, [label] tells screen readers what it is about.
 */
@Composable
fun <T> Choice(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    label: String? = title,
    wrap: Boolean = false
) {
    Column(modifier.semantics { if (title == null && label != null) contentDescription = label }) {
        if (title != null) Label(title)
        val chip: @Composable (Pair<T, String>, Modifier) -> Unit = { (value, text), place ->
            Chip(text, value == selected, place, !wrap) { source ->
                selectable(value == selected, source, ripple(), role = Role.RadioButton) { onSelect(value) }
            }
        }
        if (wrap) {
            FlowRow(Modifier.selectableGroup(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                for (option in options) chip(option, Modifier)
            }
        } else {
            Row(Modifier.selectableGroup().fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
                for (option in options) chip(option, Modifier.weight(1f))
            }
        }
    }
}

/** Any of a few */
@Composable
fun <T> Checks(options: List<Pair<T, String>>, selected: Set<T>, onChange: (Set<T>) -> Unit, label: String, modifier: Modifier = Modifier) {
    FlowRow(
        modifier.fillMaxWidth().semantics { contentDescription = label },
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Arrangement.spacedBy(8.dp)
    ) {
        for ((value, text) in options) {
            Chip(text, value in selected, Modifier, tight = false) { source ->
                toggleable(value in selected, source, ripple(), role = Role.Checkbox) {
                    onChange(
                        if (it) {
                            selected + value
                        } else {
                            selected -
                                value
                        }
                    )
                }
            }
        }
    }
}
