package io.github.man0s.kaimaki.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.man0s.kaimaki.ui.component.PenIcon
import io.github.man0s.kaimaki.ui.component.springy
import io.github.man0s.kaimaki.ui.theme.glass
import io.github.man0s.kaimaki.ui.theme.snappy
import kotlin.math.roundToInt

/** The navigation floats over the picture: at the bottom of a phone, at the side of a wide screen. */
@Composable
fun NavPill(selected: Tab, onSelect: (Tab) -> Unit, upright: Boolean, modifier: Modifier = Modifier) {
    val at by animateFloatAsState(selected.ordinal.toFloat(), snappy(), label = "tab")
    val count = Tab.entries.size
    Surface(
        modifier,
        RoundedCornerShape(32.dp),
        MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp
    ) {
        Box(
            Modifier.padding(
                6.dp
            ).then(
                if (upright) Modifier.width(72.dp).height(68.dp * count) else Modifier.widthIn(max = 400.dp).fillMaxWidth().height(54.dp)
            )
        ) {
            Box(
                Modifier.fillMaxSize().layout { measurable, constraints ->
                    val part = if (upright) constraints.maxHeight / count else constraints.maxWidth / count
                    val placeable = measurable.measure(
                        if (upright) {
                            constraints.copy(
                                minHeight = part,
                                maxHeight = part
                            )
                        } else {
                            constraints.copy(minWidth = part, maxWidth = part)
                        }
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val way = (at * part).roundToInt()
                        placeable.placeRelative(if (upright) 0 else way, if (upright) way else 0)
                    }
                }.background(MaterialTheme.colorScheme.glass, RoundedCornerShape(26.dp))
            )
            if (upright) {
                Column(Modifier.selectableGroup()) {
                    for (tab in Tab.entries) Item(tab, tab == selected, Modifier.weight(1f).fillMaxWidth()) { onSelect(tab) }
                }
            } else {
                Row(Modifier.selectableGroup()) {
                    for (tab in Tab.entries) Item(tab, tab == selected, Modifier.weight(1f).fillMaxHeight()) { onSelect(tab) }
                }
            }
        }
    }
}

@Composable
private fun Item(tab: Tab, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val play by animateFloatAsState(if (on) 1f else 0f, snappy(), label = "play")
    val ink by animateColorAsState(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, label = "ink")
    Column(
        modifier.clip(
            RoundedCornerShape(26.dp)
        ).selectable(on, source, ripple(), role = Role.Tab, onClick = onClick).springy(source, 0.92f),
        Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally
    ) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            PenIcon(size = 25.dp, play = { play }, draw = tab.icon)
            Text(
                stringResource(tab.label),
                Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(9.sp, 12.sp, 0.5.sp)
            )
        }
    }
}
