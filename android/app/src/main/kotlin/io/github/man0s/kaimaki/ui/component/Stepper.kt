package io.github.man0s.kaimaki.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.round
import io.github.man0s.kaimaki.ui.common.text
import io.github.man0s.kaimaki.ui.theme.card
import io.github.man0s.kaimaki.ui.theme.glass
import kotlinx.coroutines.delay

/** @property choices The buttons walk through these instead of adding a step */
class Scale(val step: Double, val min: Double = 0.0, val max: Double = 999.0, val unit: String = "", val choices: List<Double>? = null) {
    fun fit(value: Double) = round(value, 0.01).coerceIn(min, max)
    fun move(value: Double, up: Boolean) = fit(
        if (choices != null) {
            (if (up) choices.firstOrNull { it > value } else choices.lastOrNull { it < value }) ?: value
        } else {
            value + if (up) step else -step
        }
    )
}

/** A number with two buttons: tap for one step, hold to keep going, or tap the number to type it. Label and buttons on one line. */
@Composable
fun StepperRow(
    label: String,
    value: Double,
    scale: Scale,
    onChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    extra: @Composable () -> Unit = {}
) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmall)
            extra()
        }
        Control(label, value, scale, onChange, Modifier.width(174.dp), round = true)
    }
}

/** The same with the label above */
@Composable
fun StepperCard(label: String, value: Double, scale: Scale, onChange: (Double) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.card).padding(6.dp, 12.dp, 6.dp, 6.dp)) {
        Text(
            label,
            Modifier.padding(horizontal = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium
        )
        Control(label, value, scale, onChange, Modifier.fillMaxWidth(), round = false)
    }
}

@Composable
private fun Control(label: String, value: Double, scale: Scale, onChange: (Double) -> Unit, modifier: Modifier, round: Boolean) {
    // Less is on the left in every language, like on a machine
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier, Arrangement.SpaceBetween, Alignment.CenterVertically) {
            StepButton(false, label, value, scale, onChange, round)
            NumberField(label, value, scale, onChange, Modifier.weight(1f))
            StepButton(true, label, value, scale, onChange, round)
        }
    }
}

@Composable
private fun StepButton(up: Boolean, label: String, value: Double, scale: Scale, onChange: (Double) -> Unit, round: Boolean) {
    val source = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val now by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    val by by rememberUpdatedState(scale)
    var held by remember { mutableStateOf(false) }

    /** @return false at the end */
    fun move(): Boolean {
        val next = by.move(now, up)
        if (next == now) return false
        change(next)
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        return true
    }
    val pressed by source.collectIsPressedAsState()
    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        held = false
        delay(450)
        held = true
        while (move()) delay(80)
    }
    RoundButton(
        icon = if (up) PenIcons.Plus else PenIcons.Minus,
        label = stringResource(if (up) R.string.more else R.string.less, label),
        onClick = {
            if (!held) move()
            held = false
        },
        enabled = if (up) value < scale.max else value > scale.min,
        source = source,
        color = if (round) MaterialTheme.colorScheme.glass else Color.Transparent
    )
}

@Composable
private fun NumberField(label: String, value: Double, scale: Scale, onChange: (Double) -> Unit, modifier: Modifier) {
    val field = rememberTextFieldState(value.text)
    val focus = LocalFocusManager.current
    var typing by remember { mutableStateOf(false) }
    LaunchedEffect(value, typing) { if (!typing) field.setTextAndPlaceCursorAtEnd(value.text) }
    val style = MaterialTheme.typography.headlineSmall.copy(
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        fontFeatureSettings = "tnum"
    )
    Row(modifier, Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally)) {
        BasicTextField(
            state = field,
            modifier = Modifier.width(IntrinsicSize.Min).widthIn(min = 20.dp).alignByBaseline().semantics {
                contentDescription = label
            }.onFocusChanged {
                if (it.isFocused) {
                    field.edit { selectAll() }
                } else if (typing) {
                    field.text.toString().replace(',', '.').toDoubleOrNull()?.let { number -> onChange(scale.fit(number)) }
                }
                typing = it.isFocused
            },
            inputTransformation = InputTransformation.maxLengthReject(6),
            textStyle = style,
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            onKeyboardAction = { focus.clearFocus() },
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
        )
        if (scale.unit.isNotEmpty()) {
            Text(
                scale.unit,
                Modifier.alignByBaseline(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleSmall
            )
        }
    }
}

/** Two steppers side by side in one card */
@Composable
fun Pair(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    Box(Modifier.fillMaxWidth().cardFrame().background(MaterialTheme.colorScheme.outlineVariant)) {
        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            first(Modifier.weight(1f))
            second(Modifier.weight(1f))
        }
    }
}
