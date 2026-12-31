package io.github.man0s.kaimaki.ui.brew

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.GRIND_STEPS
import io.github.man0s.kaimaki.domain.Recipe
import io.github.man0s.kaimaki.domain.round
import io.github.man0s.kaimaki.domain.scale
import io.github.man0s.kaimaki.scenes.Camera
import io.github.man0s.kaimaki.scenes.PourScene
import io.github.man0s.kaimaki.scenes.Slosh
import io.github.man0s.kaimaki.scenes.StageSize
import io.github.man0s.kaimaki.ui.beans.BeanForm
import io.github.man0s.kaimaki.ui.common.containerViewModel
import io.github.man0s.kaimaki.ui.common.grams
import io.github.man0s.kaimaki.ui.common.grinderName
import io.github.man0s.kaimaki.ui.common.label
import io.github.man0s.kaimaki.ui.common.ltr
import io.github.man0s.kaimaki.ui.common.ratio
import io.github.man0s.kaimaki.ui.common.text
import io.github.man0s.kaimaki.ui.common.watch
import io.github.man0s.kaimaki.ui.component.Counter
import io.github.man0s.kaimaki.ui.component.Glance
import io.github.man0s.kaimaki.ui.component.LastShot
import io.github.man0s.kaimaki.ui.component.Line
import io.github.man0s.kaimaki.ui.component.Logo
import io.github.man0s.kaimaki.ui.component.MainButton
import io.github.man0s.kaimaki.ui.component.Menu
import io.github.man0s.kaimaki.ui.component.Page
import io.github.man0s.kaimaki.ui.component.PenIcon
import io.github.man0s.kaimaki.ui.component.PenIcons
import io.github.man0s.kaimaki.ui.component.QuietButton
import io.github.man0s.kaimaki.ui.component.Running
import io.github.man0s.kaimaki.ui.component.Scale
import io.github.man0s.kaimaki.ui.component.SideButton
import io.github.man0s.kaimaki.ui.component.Stage
import io.github.man0s.kaimaki.ui.component.StepperRow
import io.github.man0s.kaimaki.ui.component.Subtitle
import io.github.man0s.kaimaki.ui.component.Title
import io.github.man0s.kaimaki.ui.review.ReviewSheet
import kotlin.math.roundToInt

/**
 * Espresso: the recipe, the timer, and then how it tastes.
 * @param drinks The choice between the drinks
 * @param onBusy A shot is running, so the rest of the app steps back
 */
@Composable
fun BrewScreen(
    contentPadding: PaddingValues,
    drinks: @Composable () -> Unit,
    onBusy: (Boolean) -> Unit,
    onOpenBeans: () -> Unit,
    viewModel: BrewViewModel = containerViewModel { BrewViewModel(journal, signals) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val brew = state.bean
    if (brew == null) {
        Page(contentPadding) {
            Logo(Modifier.padding(bottom = 8.dp))
            Title(stringResource(R.string.brew_welcome))
            Text(stringResource(R.string.brew_how))
            Subtitle(stringResource(R.string.brew_which), Modifier.padding(top = 8.dp))
            BeanForm(viewModel::addBean)
        }
        return
    }

    val timer = viewModel.timer
    var open by rememberSaveable { mutableStateOf(false) }
    val slosh = remember { Slosh() }
    val scene = remember { PourScene(timer, slosh) }
    scene.usual = brew.usual.first - state.pre to brew.usual.second - state.pre
    scene.pre = state.pre
    LaunchedEffect(timer.running) { onBusy(timer.running) }
    BackHandler(timer.running, viewModel::stop)
    BackHandler(open && !timer.running) { open = false }

    Stage(
        scene,
        contentPadding,
        busy = timer.running,
        onSize = { scene.goal = pourCamera(it, timer.running, open) },
        slosh = slosh,
        side = { InHopper(state, brew, viewModel) },
        drinks = drinks
    ) {
        if (timer.running) {
            val time by timer.watch { "%.1f".format(java.util.Locale.ROOT, it) }
            val due by timer.watch(brew.usual) { it >= brew.usual.first }
            Running(
                time,
                stringResource(R.string.brew_usually, brew.usual.first.toDouble().text, brew.usual.second.toDouble().text),
                due,
                stringResource(R.string.brew_stop),
                stringResource(R.string.brew_at, brew.bean.next.out.text),
                viewModel::stop
            )
        } else {
            Counter(open, { open = it }, glances(state, brew), flow = true) { RecipeForm(state, brew, viewModel) }
            if (!open) News(brew, viewModel, onOpenBeans)
            MainButton(
                stringResource(R.string.brew_start),
                {
                    open = false
                    viewModel.start()
                },
                Modifier.fillMaxWidth().padding(top = 4.dp),
                height = 60.dp
            )
            QuietButton(
                stringResource(R.string.brew_already),
                viewModel::alreadyPulled,
                Modifier.fillMaxWidth(),
                MaterialTheme.colorScheme.onSurface
            )
        }
    }
    ReviewSheet(viewModel.reviewer)
}

/** The glass moves up to make room when the tray opens, and to the side on a wide screen. */
private fun pourCamera(size: StageSize, running: Boolean, open: Boolean) = when {
    size.wide -> if (running) Camera(0.68f, -0.22f, -0.42f, -0.09f) else Camera(0.95f, 0.04f, -0.42f, 0.3f)
    running -> if (size.small) Camera(0.74f, 0.14f, 0f, -0.09f) else Camera(0.94f, 0f, 0f, -0.09f)
    open -> Camera(if (size.small) 0.5f else 0.72f, if (size.small) 0.6f else 0.44f, 0f, 0.36f)
    else -> Camera(if (size.small) 0.72f else 0.9f, if (size.small) 0.2f else 0.13f, 0f, 0.325f)
}

@Composable
private fun glances(state: BrewUiState, brew: BrewBean): List<Glance> {
    val next = brew.bean.next
    return listOfNotNull(
        Glance(stringResource(R.string.coffee_in), grams(next.dose)),
        Glance(stringResource(R.string.espresso_out), grams(next.out)),
        // Four fit on a small phone. The ratio is also in the open recipe.
        if (state.gear.hasTemp) null else Glance(stringResource(R.string.guide_ratio), ratio(next.out / next.dose)),
        Glance(stringResource(R.string.grinder), next.grind?.text ?: stringResource(R.string.brew_add)),
        if (state.gear.hasTemp) Glance(stringResource(R.string.water), ltr("${(next.temp ?: brew.warmth).text}°")) else null
    )
}

/** The beans in use, next to the logo */
@Composable
private fun RowScope.InHopper(state: BrewUiState, brew: BrewBean, viewModel: BrewViewModel) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
        Menu(state.beans.map { it to it.name }, brew.bean, viewModel::choose, stringResource(R.string.brew_beans)) { name ->
            Row(Modifier.padding(start = 6.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
                Text(
                    name,
                    Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                PenIcon(size = 18.dp, draw = PenIcons.Down)
            }
        }
        val age = brew.days?.let { ", " + pluralStringResource(R.plurals.brew_age, it, "$it") }.orEmpty()
        val resting = if (brew.resting) ", " + stringResource(R.string.brew_resting) else ""
        Text(
            stringResource(brew.bean.roast.label) + age + resting,
            Modifier.padding(horizontal = 6.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End
        )
        if (brew.left != null) {
            val shots = brew.left.shots
            Text(
                if (shots > 0) pluralStringResource(R.plurals.beans_few, shots, "$shots") else stringResource(R.string.beans_empties),
                Modifier.padding(horizontal = 6.dp),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.End
            )
        }
    }
}

/** The one thing worth saying above the button */
@Composable
private fun News(brew: BrewBean, viewModel: BrewViewModel, onOpenBeans: () -> Unit) {
    val accent = SpanStyle(MaterialTheme.colorScheme.primary, fontWeight = FontWeight(700))
    val bean = brew.bean
    when {
        brew.drift != null -> Line(
            buildAnnotatedString {
                append(stringResource(R.string.brew_faster, "${brew.drift.seconds}") + " ")
                withStyle(accent) { append(stringResource(R.string.brew_grind_at, brew.drift.grind.text)) }
            },
            { viewModel.followDrift(bean, brew.drift) }
        )

        brew.best != null -> Line(AnnotatedString(stringResource(R.string.brew_back), accent), { viewModel.goBack(bean, brew.best) })

        brew.unsaved != null -> Line(
            AnnotatedString(pluralStringResource(R.plurals.backup_remind, brew.unsaved, "${brew.unsaved}")),
            onOpenBeans
        )

        brew.last != null -> LastShot(brew.last, onOpenBeans) { viewModel.reviewer.open(brew.last) }
    }
}

@Composable
fun TrayLine() = HorizontalDivider(color = LocalContentColor.current.copy(alpha = 0.12f))

@Composable
private fun ColumnScope.RecipeForm(state: BrewUiState, brew: BrewBean, viewModel: BrewViewModel) {
    val next = brew.bean.next
    val set = { recipe: Recipe -> viewModel.setNext(brew.bean, recipe) }
    var keepRatio by rememberSaveable { mutableStateOf(true) }
    StepperRow(stringResource(R.string.coffee_in), next.dose, Scale(0.5, 5.0, 30.0, "g"), {
        set(if (keepRatio) scale(next, it) else next.copy(dose = it))
    })
    TrayLine()
    StepperRow(stringResource(R.string.in_cup), next.out, Scale(1.0, 5.0, 120.0, "g"), { set(next.copy(out = it)) })
    TrayLine()
    val many = state.grinders.size > 1
    val grinder = stringResource(R.string.grinder)
    if (many) {
        InputRow(grinder) {
            Menu(
                state.grinders.map {
                    it.id to grinderName(it, state.grinders)
                },
                state.grinder.id,
                viewModel::useGrinder,
                grinder
            ) { Picked(it) }
        }
        TrayLine()
    }
    val label = if (many) stringResource(R.string.guide_grind) else grinder
    val grind = next.grind
    if (grind == null) {
        InputRow(label) { SideButton(stringResource(R.string.brew_add_number), { set(next.copy(grind = 10.0)) }) }
    } else {
        val step = state.gear.grindStep
        StepperRow(label, grind, Scale(step), { set(next.copy(grind = it)) }) {
            Menu(
                (GRIND_STEPS + step).distinct().sorted().map {
                    it to ltr("± ${it.text}")
                },
                step,
                viewModel::setGrindStep,
                stringResource(R.string.setup_step)
            ) { Picked(it) }
        }
    }
    TrayLine()
    if (state.gear.hasTemp) {
        StepperRow(stringResource(R.string.water), next.temp ?: brew.warmth, Scale(1.0, 80.0, 100.0, "°C"), { set(next.copy(temp = it)) })
        TrayLine()
    }
    Row(
        Modifier.fillMaxWidth().toggleable(keepRatio, role = Role.Checkbox) { keepRatio = it }.heightIn(min = 48.dp),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically
    ) {
        Checkbox(keepRatio, onCheckedChange = null)
        Text(stringResource(R.string.brew_keep_ratio, round(next.out / next.dose, 0.1).text))
    }
    if (brew.expected != null) {
        TrayLine()
        Text(
            stringResource(R.string.brew_expected, "${brew.expected.roundToInt()}"),
            Modifier.fillMaxWidth().padding(vertical = 10.dp),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun InputRow(label: String, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        content()
    }
}

@Composable
private fun Picked(text: String) {
    Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 8.dp), Arrangement.spacedBy(2.dp), Alignment.CenterVertically) {
        Text(text, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
        PenIcon(size = 16.dp, draw = PenIcons.Down)
    }
}
