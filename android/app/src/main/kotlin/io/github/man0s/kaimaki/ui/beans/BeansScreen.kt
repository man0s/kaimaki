package io.github.man0s.kaimaki.ui.beans

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.Bean
import io.github.man0s.kaimaki.domain.Best
import io.github.man0s.kaimaki.domain.Drink
import io.github.man0s.kaimaki.domain.Shared
import io.github.man0s.kaimaki.domain.Shot
import io.github.man0s.kaimaki.domain.round
import io.github.man0s.kaimaki.ui.common.atGrind
import io.github.man0s.kaimaki.ui.common.containerViewModel
import io.github.man0s.kaimaki.ui.common.moment
import io.github.man0s.kaimaki.ui.common.shotWords
import io.github.man0s.kaimaki.ui.common.tasteWords
import io.github.man0s.kaimaki.ui.common.text
import io.github.man0s.kaimaki.ui.component.Choice
import io.github.man0s.kaimaki.ui.component.Confirm
import io.github.man0s.kaimaki.ui.component.MainButton
import io.github.man0s.kaimaki.ui.component.Muted
import io.github.man0s.kaimaki.ui.component.QuietButton
import io.github.man0s.kaimaki.ui.component.Sheet
import io.github.man0s.kaimaki.ui.component.SideButton
import io.github.man0s.kaimaki.ui.component.Subtitle
import io.github.man0s.kaimaki.ui.component.TasteMap
import io.github.man0s.kaimaki.ui.component.Title
import io.github.man0s.kaimaki.ui.component.cardFrame
import io.github.man0s.kaimaki.ui.review.AdviceView
import io.github.man0s.kaimaki.ui.review.ReviewSheet
import io.github.man0s.kaimaki.ui.theme.card
import io.github.man0s.kaimaki.ui.theme.good
import java.time.LocalDate

/** What a backup is called and what it is */
const val BACKUP_TYPE = "application/json"
fun backupName() = "kaimaki-${LocalDate.now()}.json"

private const val NEW = "new"

/** The journal: beans, how they tasted, and every shot. @param onBrew Shows the drink that was set up */
@Composable
fun BeansScreen(
    contentPadding: PaddingValues,
    onBrew: (Drink?) -> Unit,
    viewModel: BeansViewModel = containerViewModel { BeansViewModel(journal, files) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bean = state.bean
    // Ids and not the things themselves, so they are up to date and survive the app being closed.
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var sharing by remember { mutableStateOf<Shared?>(null) }
    val backUp = rememberLauncherForActivityResult(CreateDocument(BACKUP_TYPE)) { uri -> uri?.let(viewModel::backUp) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        fun part(key: String, content: @Composable () -> Unit) = item(key, key) {
            Column(Modifier.column().padding(top = 16.dp).animateItem()) { content() }
        }
        part("title") {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Title(stringResource(R.string.beans_title))
                SideButton(stringResource(R.string.beans_add), { editing = NEW })
            }
        }
        state.unsaved?.let { unsaved ->
            part("backup") {
                Column(
                    Modifier.fillMaxWidth().cardFrame().background(MaterialTheme.colorScheme.card).padding(16.dp),
                    Arrangement.spacedBy(10.dp)
                ) {
                    Text(pluralStringResource(R.plurals.backup_remind, unsaved, "$unsaved"))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MainButton(stringResource(R.string.setup_backup), { backUp.launch(backupName()) }, height = 48.dp)
                        QuietButton(stringResource(R.string.backup_later), viewModel::markSaved)
                    }
                }
            }
        }
        if (bean == null) {
            part("empty") { Muted(stringResource(R.string.beans_empty)) }
            return@LazyColumn
        }
        part("beans") {
            Choice(
                state.journal.beans.map {
                    it.id to it.name
                },
                bean.id,
                viewModel::choose,
                label = stringResource(R.string.beans_title),
                wrap = true
            )
        }
        state.left?.let { (grams, shots) ->
            part("left") {
                Text(
                    if (shots >
                        0
                    ) {
                        pluralStringResource(R.plurals.beans_left, shots, "$shots", grams.text)
                    } else {
                        stringResource(R.string.beans_empties)
                    }
                )
            }
        }
        if (state.tasted.isNotEmpty()) part("map") { TasteMap(null, null, state.tasted) }
        if (state.tasted.size >= 3) part("progress") { Progress(state.tasted) { opened = it.id } }
        state.perStep?.let { part("step") { Text(stringResource(R.string.beans_per_step, round(it, if (it < 3) 0.1 else 1.0).text)) } }
        bean.best?.let { best ->
            part("best") {
                BestCard(
                    state,
                    best,
                    onBrew = {
                        viewModel.brewAgain(bean, best.recipe, best.grinderId)
                        onBrew(null)
                    },
                    onShare = { sharing = Shared(bean.name, bean.roast, best.recipe, best.time, state.journal.grinder.name) }
                )
            }
        }
        part("shots") {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Subtitle(stringResource(R.string.beans_shots))
                QuietButton(stringResource(R.string.beans_edit), { editing = bean.id })
            }
        }
        if (state.shots.isEmpty()) {
            part("none") {
                Muted(stringResource(R.string.beans_no_shots))
                QuietButton(stringResource(R.string.beans_first), { onBrew(null) }, color = MaterialTheme.colorScheme.primary)
            }
        }
        itemsIndexed(state.shots, { _, shot -> shot.id }, { _, _ -> "shot" }) { i, shot ->
            Column(Modifier.column().animateItem()) {
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ShotRow(state, shot, isBest = shot.id == bean.best?.shotId) { opened = shot.id }
            }
        }
        item("end") { Column(Modifier.padding(10.dp)) {} }
    }

    editing?.let { id ->
        val edited = state.journal.beans.find { it.id == id }
        if (id == NEW || edited != null) EditSheet(state, edited, viewModel) { editing = null }
    }
    val shot = state.shots.find { it.id == opened }
    if (shot != null && bean != null) {
        ShotSheet(
            state,
            bean,
            shot,
            viewModel,
            onBrew = { onBrew(shot.drink) },
            onShare = { sharing = Shared(bean.name, bean.roast, shot.recipe, shot.time, state.journal.grinder.name) },
            onClose = { opened = null }
        )
    }
    sharing?.let { ShareSheet(it) { sharing = null } }
    ReviewSheet(viewModel.reviewer)
}

/** A readable width in the middle, with room at the sides */
private fun Modifier.column() = fillMaxWidth().wrapContentWidth().widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 20.dp)

@Composable
private fun BestCard(state: BeansUiState, best: Best, onBrew: () -> Unit, onShare: () -> Unit) {
    Column(Modifier.fillMaxWidth().cardFrame().background(MaterialTheme.colorScheme.card).padding(16.dp), Arrangement.spacedBy(4.dp)) {
        Subtitle(stringResource(R.string.beans_best))
        Text(
            shotWords(best.recipe, best.time) +
                best.recipe.grind?.let { atGrind(it, best.grinderId, state.journal.settings.grinders) }.orEmpty()
        )
        Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
            MainButton(stringResource(R.string.beans_brew_best), onBrew, height = 48.dp)
            SideButton(stringResource(R.string.share_title), onShare)
        }
    }
}

@Composable
private fun ShotRow(state: BeansUiState, shot: Shot, isBest: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(vertical = 12.dp)) {
        val drink = if (shot.drink != null) ", " + stringResource(R.string.drinks_freddo) else ""
        Text(shotWords(shot.recipe, shot.time) + drink, style = MaterialTheme.typography.titleSmall)
        Muted(moment(shot.at) + shot.recipe.grind?.let { atGrind(it, shot.grinderId, state.journal.settings.grinders) }.orEmpty())
        Text(
            buildAnnotatedString {
                append(tasteWords(shot) ?: stringResource(R.string.beans_not_tasted))
                if (isBest) {
                    withStyle(SpanStyle(MaterialTheme.colorScheme.good, fontWeight = FontWeight.Bold)) {
                        append("  ${stringResource(R.string.beans_best)}")
                    }
                }
            }
        )
    }
}

@Composable
private fun EditSheet(state: BeansUiState, bean: Bean?, viewModel: BeansViewModel, onClose: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    Sheet(onClose) {
        Title(stringResource(if (bean == null) R.string.beans_new_title else R.string.beans_edit_title))
        BeanForm(
            {
                viewModel.save(bean, it)
                onClose()
            },
            bean = bean,
            left = bean?.let(state.journal::left)?.grams
        )
        QuietButton(stringResource(R.string.cancel), onClose, Modifier.fillMaxWidth())
        if (bean != null) {
            QuietButton(stringResource(R.string.beans_delete_beans), {
                asking = true
            }, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.error)
        }
    }
    if (asking && bean != null) {
        val count = state.journal.shotsOf(bean.id).size
        Confirm(
            pluralStringResource(R.plurals.beans_confirm_beans, count, bean.name, "$count"),
            stringResource(R.string.beans_delete_beans),
            stringResource(R.string.cancel),
            {
                onClose()
                viewModel.remove(bean)
            }
        ) { asking = false }
    }
}

@Composable
private fun ShotSheet(
    state: BeansUiState,
    bean: Bean,
    shot: Shot,
    viewModel: BeansViewModel,
    onBrew: () -> Unit,
    onShare: () -> Unit,
    onClose: () -> Unit
) {
    var asking by remember { mutableStateOf(false) }
    val advice = remember(shot, state.journal) { state.journal.advise(shot) }
    val wide = Modifier.fillMaxWidth()
    fun closing(action: () -> Unit): () -> Unit = {
        onClose()
        action()
    }
    Sheet(onClose) {
        Muted("${moment(shot.at)}: ${shotWords(shot.recipe, shot.time)}")
        if (advice != null) AdviceView(advice) else Text(stringResource(R.string.beans_no_advice))
        if (shot.taste == null) MainButton(stringResource(R.string.review_title), closing { viewModel.reviewer.open(shot) }, wide)
        val again = closing {
            viewModel.brewAgain(bean, shot.recipe, shot.grinderId, shot.drink)
            onBrew()
        }
        if (shot.taste != null) {
            MainButton(stringResource(R.string.beans_again), again, wide)
        } else {
            SideButton(stringResource(R.string.beans_again), again, wide)
        }
        if (shot.drink == null) {
            val isBest = shot.id == bean.best?.shotId
            SideButton(
                stringResource(if (isBest) R.string.beans_forget_best else R.string.beans_save_best),
                closing { viewModel.setBest(bean, if (isBest) null else shot) },
                wide
            )
        }
        SideButton(stringResource(R.string.share_title), closing(onShare), wide)
        QuietButton(stringResource(R.string.beans_delete_shot), { asking = true }, wide, MaterialTheme.colorScheme.error)
    }
    if (asking) {
        Confirm(
            stringResource(R.string.beans_confirm_shot),
            stringResource(R.string.beans_delete_shot),
            stringResource(R.string.cancel),
            closing { viewModel.remove(shot) }
        ) { asking = false }
    }
}
