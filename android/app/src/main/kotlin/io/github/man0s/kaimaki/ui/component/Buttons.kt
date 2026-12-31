package io.github.man0s.kaimaki.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.man0s.kaimaki.ui.theme.card
import io.github.man0s.kaimaki.ui.theme.snappy

/** Gives way under your finger. */
@Composable
fun Modifier.springy(source: InteractionSource, to: Float = 0.96f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) to else 1f, snappy(), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
private fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    color: Color,
    ink: Color,
    border: BorderStroke?,
    height: Dp
) {
    val source = remember { MutableInteractionSource() }
    val alpha by animateFloatAsState(if (enabled) 1f else 0.45f, label = "enabled")
    Surface(
        onClick = onClick,
        modifier = modifier.springy(source).graphicsLayer { this.alpha = alpha }.semantics { role = Role.Button },
        enabled = enabled,
        shape = CircleShape,
        color = color,
        contentColor = ink,
        border = border,
        interactionSource = source
    ) {
        Box(Modifier.defaultMinSize(minHeight = height).padding(horizontal = 20.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

/** The one thing to do next */
@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, height: Dp = 56.dp) =
    PillButton(text, onClick, modifier, enabled, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, null, height)

@Composable
fun SideButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) = PillButton(
    text,
    onClick,
    modifier,
    enabled,
    MaterialTheme.colorScheme.card,
    MaterialTheme.colorScheme.onSurface,
    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    48.dp
)

@Composable
fun QuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) = PillButton(text, onClick, modifier, true, Color.Transparent, color, null, 48.dp)

/** A round button with an icon from the family */
@Composable
fun RoundButton(
    icon: Pen.(Float) -> Unit,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    source: MutableInteractionSource = remember { MutableInteractionSource() },
    color: Color = Color.Transparent
) {
    val ink by animateColorAsState(MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.3f), label = "ink")
    Surface(
        onClick = onClick,
        modifier = modifier.springy(source, 0.82f).semantics {
            contentDescription = label
            role = Role.Button
        },
        enabled = enabled,
        shape = CircleShape,
        color = color,
        contentColor = ink,
        interactionSource = source
    ) {
        Box(Modifier.defaultMinSize(48.dp, 48.dp), contentAlignment = Alignment.Center) { PenIcon(size = 22.dp, draw = icon) }
    }
}
