package io.github.man0s.kaimaki.ui.setup

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.data.LanguageRepository
import io.github.man0s.kaimaki.data.ThemeMode
import io.github.man0s.kaimaki.domain.Finer
import io.github.man0s.kaimaki.domain.GRIND_STEPS
import io.github.man0s.kaimaki.ui.beans.BACKUP_TYPE
import io.github.man0s.kaimaki.ui.beans.backupName
import io.github.man0s.kaimaki.ui.common.containerViewModel
import io.github.man0s.kaimaki.ui.common.grinderName
import io.github.man0s.kaimaki.ui.component.Choice
import io.github.man0s.kaimaki.ui.component.Confirm
import io.github.man0s.kaimaki.ui.component.Field
import io.github.man0s.kaimaki.ui.component.Logo
import io.github.man0s.kaimaki.ui.component.Menu
import io.github.man0s.kaimaki.ui.component.Muted
import io.github.man0s.kaimaki.ui.component.Page
import io.github.man0s.kaimaki.ui.component.Pair
import io.github.man0s.kaimaki.ui.component.QuietButton
import io.github.man0s.kaimaki.ui.component.Scale
import io.github.man0s.kaimaki.ui.component.SideButton
import io.github.man0s.kaimaki.ui.component.StepperCard
import io.github.man0s.kaimaki.ui.component.StepperRow
import io.github.man0s.kaimaki.ui.component.Subtitle
import io.github.man0s.kaimaki.ui.component.SwitchRow
import io.github.man0s.kaimaki.ui.component.TextBox
import io.github.man0s.kaimaki.ui.component.Title

private const val SOURCE = "https://github.com/man0s/kaimaki"

@Composable
fun SetupScreen(
    contentPadding: PaddingValues,
    viewModel: SetupViewModel = containerViewModel { SetupViewModel(journal, preferences, language, files, signals) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Page(contentPadding) {
        Title(stringResource(R.string.setup_title))
        Look(state, viewModel)
        GrinderPart(state, viewModel)
        Section(R.string.setup_machine)
        SwitchRow(stringResource(R.string.setup_can_heat), state.gear.hasTemp, viewModel::setHasTemp)
        SwitchRow(stringResource(R.string.setup_sound), state.sound, viewModel::setSound)
        StepperRow(stringResource(R.string.setup_pre), state.pre, Scale(1.0, 0.0, 30.0, "s"), viewModel::setPre)
        Muted(stringResource(R.string.setup_pre_text))
        DataPart(state, viewModel)
        About()
    }
}

@Composable
private fun Section(text: Int) = Subtitle(stringResource(text), Modifier.padding(top = 12.dp))

@Composable
private fun Look(state: SetupUiState, viewModel: SetupViewModel) {
    val activity = LocalActivity.current
    val label = stringResource(R.string.setup_language)
    LaunchedEffect(Unit) { viewModel.refreshLanguage() }
    Field(label) {
        Menu(
            listOf<kotlin.Pair<String?, String>>(null to stringResource(R.string.setup_auto)) + LanguageRepository.ALL,
            LanguageRepository.ALL.find { it.first == state.language?.substringBefore('-') }?.first,
            { if (viewModel.setLanguage(it)) activity?.recreate() },
            label
        )
    }
    Choice(
        listOf(
            ThemeMode.SYSTEM to stringResource(R.string.setup_auto),
            ThemeMode.LIGHT to stringResource(R.string.setup_light),
            ThemeMode.DARK to stringResource(R.string.setup_dark)
        ),
        state.theme,
        viewModel::setTheme,
        title = stringResource(R.string.setup_look)
    )
}

@Composable
private fun GrinderPart(state: SetupUiState, viewModel: SetupViewModel) {
    val (grinder, grinders) = state.grinder to state.grinders
    val name = grinderName(grinder, grinders)
    var asking by remember { mutableStateOf(false) }
    Section(R.string.grinder)
    if (grinders.size > 1) {
        Choice(
            grinders.map { it.id to grinderName(it, grinders) },
            grinder.id,
            viewModel::useGrinder,
            label = stringResource(R.string.grinder),
            wrap = true
        )
        val label = stringResource(R.string.setup_grinder_name)
        Field(label) { TextBox(grinder.name, { typed -> viewModel.editGrinder { copy(name = typed.take(30)) } }, label, name) }
    }
    Choice(
        listOf(Finer.LOWER to stringResource(R.string.setup_down), Finer.HIGHER to stringResource(R.string.setup_up)),
        grinder.finer,
        { viewModel.editGrinder { copy(finer = it) } },
        title = stringResource(R.string.setup_finer)
    )
    Pair(
        { place ->
            StepperCard(stringResource(R.string.setup_step), grinder.grindStep, Scale(0.1, 0.05, 10.0, choices = GRIND_STEPS), {
                viewModel.editGrinder { copy(grindStep = it) }
            }, place)
        },
        { StepperCard(stringResource(R.string.setup_dose), state.dose, Scale(0.5, 5.0, 30.0, "g"), viewModel::setDose, it) }
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SideButton(stringResource(R.string.setup_add_grinder), viewModel::addGrinder)
        if (grinders.size > 1) QuietButton(stringResource(R.string.setup_remove_grinder), { asking = true })
    }
    if (asking) {
        Confirm(
            stringResource(R.string.setup_confirm_grinder, name),
            stringResource(R.string.setup_remove_grinder),
            stringResource(R.string.cancel),
            { viewModel.removeGrinder(grinder) }
        ) { asking = false }
    }
}

@Composable
private fun DataPart(state: SetupUiState, viewModel: SetupViewModel) {
    val backUp = rememberLauncherForActivityResult(CreateDocument(BACKUP_TYPE)) { uri -> uri?.let(viewModel::backUp) }
    val restore = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let(viewModel::restore) }
    Section(R.string.setup_data)
    Muted(stringResource(R.string.setup_local))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SideButton(stringResource(R.string.setup_backup), { backUp.launch(backupName()) })
        // Some file apps call a backup plain text, or do not know what it is.
        SideButton(stringResource(R.string.setup_restore), {
            restore.launch(arrayOf(BACKUP_TYPE, "text/plain", "application/octet-stream"))
        })
    }
    val message = when (val result = state.result) {
        is FileResult.Imported ->
            if (result.beans == 1) {
                pluralStringResource(R.plurals.setup_imported_one, result.shots, "${result.shots}")
            } else {
                pluralStringResource(R.plurals.setup_imported, result.shots, "${result.beans}", "${result.shots}")
            }

        FileResult.Foreign -> stringResource(R.string.setup_foreign)

        FileResult.Damaged -> stringResource(R.string.setup_damaged)

        FileResult.Failed -> stringResource(R.string.setup_failed)

        null -> return
    }
    Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleSmall)
}

@Composable
private fun About() {
    val links = LocalUriHandler.current
    val accent = MaterialTheme.colorScheme.primary
    Logo(Modifier.padding(top = 16.dp))
    Muted(stringResource(R.string.setup_about))
    val (before, after) = stringResource(R.string.setup_love).split('♥').let { it.first() to it.getOrElse(1) { "" } }
    Text(
        buildAnnotatedString {
            append(before)
            withStyle(SpanStyle(accent)) { append("♥\uFE0E") }
            append(after)
        },
        style = MaterialTheme.typography.titleMedium
    )
    // Its text lines up with the rest.
    QuietButton(stringResource(R.string.setup_source), { links.openUri(SOURCE) }, Modifier.offset(x = (-20).dp), accent)
}
