package io.github.man0s.kaimaki.ui.beans

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.Bean
import io.github.man0s.kaimaki.domain.BeanDetails
import io.github.man0s.kaimaki.domain.Roast
import io.github.man0s.kaimaki.ui.common.label
import io.github.man0s.kaimaki.ui.common.locale
import io.github.man0s.kaimaki.ui.common.text
import io.github.man0s.kaimaki.ui.component.Choice
import io.github.man0s.kaimaki.ui.component.Field
import io.github.man0s.kaimaki.ui.component.MainButton
import io.github.man0s.kaimaki.ui.component.PenIcon
import io.github.man0s.kaimaki.ui.component.PenIcons
import io.github.man0s.kaimaki.ui.component.RoundButton
import io.github.man0s.kaimaki.ui.component.TextBox
import io.github.man0s.kaimaki.ui.component.cardFrame
import io.github.man0s.kaimaki.ui.theme.card
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** @param left Grams left in the bag of [bean] */
@Composable
fun BeanForm(onSave: (BeanDetails) -> Unit, modifier: Modifier = Modifier, bean: Bean? = null, left: Double? = null) {
    var name by rememberSaveable { mutableStateOf(bean?.name.orEmpty()) }
    var roast by rememberSaveable { mutableStateOf(bean?.roast ?: Roast.MEDIUM) }
    var roastedOn by rememberSaveable { mutableStateOf(bean?.roastedOn) }
    var bag by rememberSaveable { mutableStateOf(left?.text.orEmpty()) }
    Column(modifier, Arrangement.spacedBy(16.dp)) {
        val nameLabel = stringResource(R.string.beans_name)
        Field(nameLabel) {
            TextBox(
                name,
                { name = it.take(60) },
                nameLabel,
                "El Salvador Pacamara",
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next)
            )
        }
        Choice(Roast.entries.map { it to stringResource(it.label) }, roast, { roast = it }, title = stringResource(R.string.beans_roast))
        Field(stringResource(R.string.beans_roasted_on)) { DateBox(roastedOn) { roastedOn = it } }
        val bagLabel = stringResource(R.string.beans_bag)
        Field(bagLabel) {
            TextBox(
                bag,
                { bag = it.replace(',', '.').take(6) },
                bagLabel,
                "250",
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done)
            )
        }
        MainButton(
            stringResource(if (bean == null) R.string.beans_add else R.string.beans_save),
            { onSave(BeanDetails(name.trim(), roast, roastedOn, bag.toDoubleOrNull()?.coerceIn(0.0, 5000.0))) },
            Modifier.fillMaxWidth(),
            enabled = name.isNotBlank()
        )
    }
}

/** @param date ISO */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateBox(date: String?, onChange: (String?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val parsed = date?.let(LocalDate::parse)
    val format = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale())
    Row(
        Modifier.fillMaxWidth().cardFrame().background(MaterialTheme.colorScheme.card).clickable(role = Role.Button) { open = true }
            .heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(parsed?.let(format::format).orEmpty(), Modifier.weight(1f))
        if (parsed == null) {
            PenIcon(Modifier.padding(end = 12.dp), draw = PenIcons.Calendar)
        } else {
            RoundButton(PenIcons.Close, stringResource(R.string.close), { onChange(null) })
        }
    }
    if (!open) return
    val state = rememberDatePickerState(
        initialSelectedDateMillis = parsed?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
        selectableDates = object : SelectableDates {
            private val end = LocalDate.now().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis < end
            override fun isSelectableYear(year: Int) = year in LocalDate.now().year - 2..LocalDate.now().year
        }
    )
    DatePickerDialog(
        onDismissRequest = { open = false },
        confirmButton = {
            TextButton(onClick = {
                open = false
                state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
            }) { Text(stringResource(R.string.done)) }
        },
        dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } }
    ) { DatePicker(state, showModeToggle = false) }
}
