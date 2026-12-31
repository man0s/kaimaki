package io.github.man0s.kaimaki.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.ui.theme.snappy
import kotlin.math.abs

/** A name and its value, both ready to read */
data class Glance(val label: String, val text: String)

/**
 * The recipe at a glance, and a drawer to change it. Tap it, or pull it up and down.
 * @param flow The first number turns into the second: coffee in, espresso out
 */
@Composable
fun Counter(
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    values: List<Glance>,
    flow: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val threshold = with(LocalDensity.current) { 24.dp.toPx() }
    var pulled by remember { mutableFloatStateOf(0f) }
    val words = if (open) {
        stringResource(R.string.brew_close_recipe)
    } else {
        values.joinToString { "${it.label} ${it.text}" } + ". " + stringResource(R.string.brew_open_recipe)
    }
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .draggable(
                rememberDraggableState { pulled += it },
                Orientation.Vertical,
                onDragStarted = { pulled = 0f },
                onDragStopped = { if (abs(pulled) > threshold) onOpen(pulled < 0) }
            )
            .clickable(role = Role.Button) { onOpen(!open) }
            .clearAndSetSemantics {
                contentDescription = words
                role = Role.Button
                onClick {
                    onOpen(!open)
                    true
                }
            }
            .heightIn(min = 32.dp).padding(bottom = 10.dp),
        Arrangement.spacedBy(6.dp),
        Alignment.CenterHorizontally
    ) {
        Box(Modifier.padding(top = 4.dp).size(40.dp, 5.dp).background(LocalContentColor.current.copy(alpha = 0.28f), CircleShape))
        AnimatedVisibility(!open, enter = expandVertically(snappy()) + fadeIn(), exit = shrinkVertically(snappy()) + fadeOut()) {
            Row(values, flow)
        }
    }
    AnimatedVisibility(open, enter = expandVertically(snappy()) + fadeIn(), exit = shrinkVertically(snappy()) + fadeOut()) {
        Column(content = content)
    }
}

@Composable
private fun Row(values: List<Glance>, flow: Boolean) {
    val many = values.size > 3
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        values.forEachIndexed { i, (label, text) ->
            if (flow && i == 1) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
                    PenIcon(Modifier.padding(bottom = 18.dp), 18.dp, draw = PenIcons.arrow())
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val style = MaterialTheme.typography.headlineSmall
                Text(
                    text,
                    style = style.copy(fontFeatureSettings = "tnum", textAlign = TextAlign.Center),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(13.sp, if (many) 21.sp else 25.sp, 0.5.sp)
                )
                Text(
                    label,
                    style = MaterialTheme.typography.bodySmall.copy(textAlign = TextAlign.Center),
                    fontWeight = FontWeight(550),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(9.sp, 13.5.sp, 0.5.sp)
                )
            }
        }
    }
}
