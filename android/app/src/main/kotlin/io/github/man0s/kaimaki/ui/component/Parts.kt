package io.github.man0s.kaimaki.ui.component

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.man0s.kaimaki.ui.theme.card

@Composable
fun Modifier.cardFrame(): Modifier =
    clip(MaterialTheme.shapes.large).border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)

@Composable
fun Title(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)

@Composable
fun Subtitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) = Text(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** A page that scrolls, in a column of a readable width */
@Composable
fun Page(contentPadding: PaddingValues, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(contentPadding), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(20.dp), Arrangement.spacedBy(16.dp), content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        sheetMaxWidth = 560.dp,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        // Before Android 9 a new window gives its focus to the first text field, and the keyboard jumps up. This takes it instead.
        val calm = if (Build.VERSION.SDK_INT < 28) Modifier.focusTarget() else Modifier
        Column(
            calm.fillMaxWidth().verticalScroll(
                rememberScrollState()
            ).padding(start = 20.dp, end = 20.dp, bottom = 20.dp).navigationBarsPadding(),
            Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}

@Composable
fun Field(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        content()
    }
}

@Composable
fun TextBox(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardOptions = KeyboardOptions.Default
) {
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().cardFrame().semantics { contentDescription = label },
        placeholder = { Text(placeholder) },
        singleLine = true,
        keyboardOptions = keyboard,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.card,
            unfocusedContainerColor = MaterialTheme.colorScheme.card,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}

/** Shows the choice, and a menu with the others */
@Composable
fun <T> Menu(
    options: List<kotlin.Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    trigger: @Composable (String) -> Unit = { MenuBox(it) }
) {
    var open by remember { mutableStateOf(false) }
    val text = options.find { it.first == selected }?.second.orEmpty()
    Box(modifier) {
        Box(
            Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.DropdownList) { open = true }.semantics {
                contentDescription = label
                stateDescription = text
            }
        ) { trigger(text) }
        DropdownMenu(open, {
            open = false
        }, shape = MaterialTheme.shapes.large, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            for ((value, name) in options) {
                DropdownMenuItem(
                    text = { Text(name, color = if (value == selected) MaterialTheme.colorScheme.primary else Color.Unspecified) },
                    onClick = {
                        open = false
                        onSelect(value)
                    }
                )
            }
        }
    }
}

@Composable
fun MenuBox(text: String) {
    Row(
        Modifier.fillMaxWidth().cardFrame().background(MaterialTheme.colorScheme.card).heightIn(min = 54.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        PenIcon(size = 20.dp, draw = PenIcons.Down)
    }
}

@Composable
fun SwitchRow(text: String, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 52.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically
    ) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Switch(on, onCheckedChange = null)
    }
}

/** A slider with a name at each end. @param words What screen readers say about the value */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToySlider(
    value: Float,
    onChange: (Float) -> Unit,
    label: String,
    from: String,
    to: String,
    words: String,
    modifier: Modifier = Modifier,
    range: ClosedFloatingPointRange<Float> = 0f..1f
) {
    val colors = MaterialTheme.colorScheme
    val state = remember(range) { SliderState(value = value, trackRange = range) }
    SideEffect { state.value = value }
    Column(modifier) {
        Slider(
            state = state,
            onValueChange = onChange,
            modifier = Modifier.semantics {
                contentDescription = label
                stateDescription = words
            },
            thumb = {
                Box(
                    Modifier.size(
                        30.dp
                    ).shadow(3.dp, CircleShape).background(colors.primary, CircleShape).border(4.dp, colors.card, CircleShape)
                )
            },
            track = { Box(Modifier.fillMaxWidth().height(6.dp).background(colors.onSurface, CircleShape)) }
        )
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(from, style = MaterialTheme.typography.labelMedium)
            Text(to, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun Confirm(text: String, yes: String, no: String, onYes: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        text = { Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface) },
        confirmButton = {
            TextButton(onClick = {
                onClose()
                onYes()
            }) { Text(yes, color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(no) } },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    )
}
