package io.github.man0s.kaimaki.ui.training

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.domain.CupsRead
import io.github.man0s.kaimaki.domain.Match
import io.github.man0s.kaimaki.domain.Sense
import io.github.man0s.kaimaki.scenes.Camera
import io.github.man0s.kaimaki.scenes.PourScene
import io.github.man0s.kaimaki.scenes.Slosh
import io.github.man0s.kaimaki.scenes.StageSize
import io.github.man0s.kaimaki.ui.beans.BeanForm
import io.github.man0s.kaimaki.ui.common.containerViewModel
import io.github.man0s.kaimaki.ui.common.label
import io.github.man0s.kaimaki.ui.common.text
import io.github.man0s.kaimaki.ui.common.title
import io.github.man0s.kaimaki.ui.common.watch
import io.github.man0s.kaimaki.ui.component.Choice
import io.github.man0s.kaimaki.ui.component.MainButton
import io.github.man0s.kaimaki.ui.component.Muted
import io.github.man0s.kaimaki.ui.component.Page
import io.github.man0s.kaimaki.ui.component.QuietButton
import io.github.man0s.kaimaki.ui.component.Running
import io.github.man0s.kaimaki.ui.component.Sheet
import io.github.man0s.kaimaki.ui.component.SideButton
import io.github.man0s.kaimaki.ui.component.Stage
import io.github.man0s.kaimaki.ui.component.Subtitle
import io.github.man0s.kaimaki.ui.component.Title
import io.github.man0s.kaimaki.ui.component.cardFrame
import io.github.man0s.kaimaki.ui.review.AdviceView
import io.github.man0s.kaimaki.ui.theme.card
import kotlin.math.ceil

/** Three small cups under one shot: what comes first, next and last */
@Composable
fun CupsScreen(
    contentPadding: PaddingValues,
    onBusy: (Boolean) -> Unit,
    onBack: () -> Unit,
    onBrew: () -> Unit,
    onOpenSenses: () -> Unit,
    viewModel: CupsViewModel = containerViewModel { CupsViewModel(journal, signals) }
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bean = state.bean
    if (bean == null) {
        Page(contentPadding) {
            Title(stringResource(R.string.cups_title))
            Subtitle(stringResource(R.string.brew_which))
            BeanForm(viewModel::addBean)
        }
        return
    }
    val timer = viewModel.timer
    val times = state.times
    val slosh = remember { Slosh() }
    // The scene asks for the swaps on its own thread, so it gets them once for each shot.
    val scene = remember(times) { PourScene(timer, slosh) { times.take(2) } }
    scene.usual = state.usual
    scene.pre = state.pre
    LaunchedEffect(timer.running) { onBusy(timer.running) }
    BackHandler(timer.running, viewModel::stop)

    Stage(scene, contentPadding, timer.running, { scene.goal = camera(it, timer.running) }, slosh = slosh) {
        if (timer.running) {
            val time by timer.watch { "%.1f".format(java.util.Locale.ROOT, it) }
            val cup by timer.watch(times) { now -> times.take(2).count { now >= it } }
            val left by timer.watch(times) { now -> ceil(times[times.take(2).count { now >= it }] - now).toInt() }
            val what = when {
                cup < 2 -> stringResource(R.string.cups_swap_in, "$left")
                left > 0 -> stringResource(R.string.cups_stop_in, "$left")
                else -> stringResource(R.string.cups_stop_now)
            }
            Running(
                time,
                "${stringResource(R.string.cups_cup, "${cup + 1}")}. $what",
                left <= 3,
                stringResource(R.string.cups_stop),
                stringResource(R.string.brew_at, bean.next.out.text),
                viewModel::stop
            )
        } else {
            Title(stringResource(R.string.cups_title), Modifier.padding(top = 8.dp))
            Text(stringResource(R.string.cups_intro), Modifier.padding(top = 6.dp, bottom = 14.dp))
            MainButton(stringResource(R.string.cups_start), viewModel::start, Modifier.fillMaxWidth(), height = 60.dp)
            QuietButton(stringResource(R.string.nav_guide), onBack, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.onSurface)
        }
    }
    if (state.short) {
        Sheet(viewModel::close) {
            Title(stringResource(R.string.cups_short))
            Text(stringResource(R.string.cups_short_text))
            MainButton(stringResource(R.string.cups_again), viewModel::close, Modifier.fillMaxWidth())
        }
    }
    state.tasting?.let { tasting ->
        Sheet(viewModel::close) {
            if (tasting.advice != null) {
                AdviceView(tasting.advice)
                Muted(stringResource(R.string.cups_saved))
                val use = {
                    viewModel.use()
                    onBrew()
                }
                MainButton(
                    stringResource(if (tasting.good) R.string.beans_save_best else R.string.review_use),
                    use,
                    Modifier.fillMaxWidth()
                )
                QuietButton(
                    stringResource(if (tasting.good) R.string.close else R.string.review_keep),
                    viewModel::close,
                    Modifier.fillMaxWidth()
                )
            } else {
                Tasting(tasting, viewModel, onOpenSenses)
            }
        }
    }
}

private fun camera(size: StageSize, running: Boolean) = when {
    size.wide -> if (running) Camera(0.68f, -0.22f, -0.42f, -0.09f) else Camera(0.85f, 0f, -0.42f, 0.3f)
    running -> if (size.small) Camera(0.74f, 0.14f, 0f, -0.09f) else Camera(0.94f, 0f, 0f, -0.09f)
    else -> Camera(if (size.small) 0.5f else 0.72f, if (size.small) 0.5f else 0.36f, 0f, 0.36f)
}

@Composable
private fun Tasting(tasting: CupsTasting, viewModel: CupsViewModel, onOpenSenses: () -> Unit) {
    Title(stringResource(R.string.cups_taste_title))
    Muted(stringResource(R.string.cups_taste_text))
    val names = listOf(R.string.cups_names_1, R.string.cups_names_2, R.string.cups_names_3)
    names.forEachIndexed { i, name ->
        Row(Modifier.padding(top = 4.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            CupPicture(COFFEE[i])
            Text(stringResource(name), style = MaterialTheme.typography.titleSmall)
        }
        Choice(
            Sense.entries.map {
                it to stringResource(it.label)
            },
            tasting.said[i],
            { viewModel.say(i, it) },
            label = stringResource(name)
        )
    }
    val read = tasting.read
    if (read == null) {
        MainButton(stringResource(R.string.cups_read), viewModel::read, Modifier.fillMaxWidth(), enabled = null !in tasting.said)
        return
    }
    Column(Modifier.fillMaxWidth().cardFrame().background(MaterialTheme.colorScheme.card).padding(16.dp), Arrangement.spacedBy(6.dp)) {
        Subtitle(stringResource(read.title))
        Text(stringResource(read.text))
        if (read == CupsRead.SWAPPED) {
            QuietButton(stringResource(R.string.cups_exercise), onOpenSenses, color = MaterialTheme.colorScheme.primary)
        }
    }
    Subtitle(stringResource(R.string.cups_mix))
    for (pair in Match.entries.chunked(2)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (match in pair) SideButton(stringResource(match.label), { viewModel.match(match) }, Modifier.weight(1f))
        }
    }
}

/** Early coffee is dark, late coffee pale. */
private val COFFEE = listOf(Color(0xFF2B1209), Color(0xFF8A4A20), Color(0xFFD9A463))

@Composable
private fun CupPicture(coffee: Color) {
    val glass = remember { PathParser().parsePathString("M4 5h30l-3 20q-1 7-8 7h-8q-7 0-8-7z").toPath() }
    val inside = remember { PathParser().parsePathString("M7 14h24l-2 11q-1 6-7 6h-6q-6 0-7-6z").toPath() }
    val line = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(40.dp, 34.dp)) {
        scale(size.width / 40, Offset.Zero) {
            drawPath(inside, coffee)
            drawPath(glass, line, style = Stroke(2f))
        }
    }
}
