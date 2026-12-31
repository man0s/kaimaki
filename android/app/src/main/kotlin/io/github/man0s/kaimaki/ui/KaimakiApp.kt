package io.github.man0s.kaimaki.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.scenes.BackgroundScene
import io.github.man0s.kaimaki.scenes.SceneCanvas
import io.github.man0s.kaimaki.ui.beans.BeansScreen
import io.github.man0s.kaimaki.ui.beans.ReceivedSheet
import io.github.man0s.kaimaki.ui.brew.BrewScreen
import io.github.man0s.kaimaki.ui.component.Choice
import io.github.man0s.kaimaki.ui.component.LocalStages
import io.github.man0s.kaimaki.ui.freddo.FreddoScreen
import io.github.man0s.kaimaki.ui.greek.GreekScreen
import io.github.man0s.kaimaki.ui.guide.GuideScreen
import io.github.man0s.kaimaki.ui.intro.IntroScreen
import io.github.man0s.kaimaki.ui.navigation.Beans
import io.github.man0s.kaimaki.ui.navigation.Brew
import io.github.man0s.kaimaki.ui.navigation.Cups
import io.github.man0s.kaimaki.ui.navigation.Freddo
import io.github.man0s.kaimaki.ui.navigation.Greek
import io.github.man0s.kaimaki.ui.navigation.Guide
import io.github.man0s.kaimaki.ui.navigation.NavPill
import io.github.man0s.kaimaki.ui.navigation.Senses
import io.github.man0s.kaimaki.ui.navigation.Setup
import io.github.man0s.kaimaki.ui.navigation.Tab
import io.github.man0s.kaimaki.ui.navigation.back
import io.github.man0s.kaimaki.ui.navigation.show
import io.github.man0s.kaimaki.ui.setup.SetupScreen
import io.github.man0s.kaimaki.ui.training.CupsScreen
import io.github.man0s.kaimaki.ui.training.SensesScreen

/** Everything on the screen: the background, the screen you are on, and the navigation over it. */
@Composable
fun KaimakiApp(state: AppUiState, backStack: NavBackStack<NavKey>, viewModel: AppViewModel) {
    val here = backStack.last()
    val tab = Tab.entries.first { here in it.screens }
    var busy by remember { mutableStateOf(false) }
    // A screen that leaves while it is busy cannot say so any more.
    val away = busy && (tab == Tab.BREW || here == Cups)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints {
            val wide = maxWidth / maxHeight > 0.9f
            val background = remember { BackgroundScene() }
            SceneCanvas(background, Modifier.fillMaxSize(), covered = LocalStages.current.intValue > 0)
            Screens(backStack, contentPadding(wide)) { busy = it }
            // Text that scrolls past does not get in the way of the clock or the navigation.
            if (here !in Tab.BREW.screens && here != Cups) Edges(if (wide) 0.dp else 84.dp)
            AnimatedVisibility(
                !away,
                Modifier.align(if (wide) Alignment.CenterStart else Alignment.BottomCenter),
                enter = if (wide) slideInHorizontally { -it } + fadeIn() else slideInVertically { it } + fadeIn(),
                exit = if (wide) slideOutHorizontally { -it } + fadeOut() else slideOutVertically { it } + fadeOut()
            ) {
                val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
                val place = if (wide) {
                    Modifier.padding(start = bars.calculateStartPadding(LocalLayoutDirection.current) + 10.dp)
                } else {
                    Modifier.padding(start = 14.dp, end = 14.dp, bottom = bars.calculateBottomPadding() + 8.dp)
                }
                NavPill(tab, { backStack.show(it.screens.first()) }, wide, place)
            }
            if (state.failing) Warning(viewModel::closeWarning)
            if (state.intro != Intro.OVER) IntroScreen(state.intro == Intro.LONG, viewModel::endIntro)
        }
    }
    if (state.intro != Intro.OVER) return
    state.received?.let {
        ReceivedSheet(it.recipe, onAdd = { viewModel.addReceived().also { backStack.show(Brew) } }, onClose = viewModel::closeReceived)
    }
}

/** @param below Height of the navigation */
@Composable
private fun BoxScope.Edges(below: Dp) {
    val color = MaterialTheme.colorScheme.background
    val bars = WindowInsets.systemBars.asPaddingValues()
    val top = Brush.verticalGradient(0.6f to color.copy(alpha = 0.94f), 1f to color.copy(alpha = 0f))
    val bottom = Brush.verticalGradient(0f to color.copy(alpha = 0f), 0.45f to color.copy(alpha = 0.94f))
    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(bars.calculateTopPadding() + 12.dp).background(top))
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bars.calculateBottomPadding() + below + 16.dp).background(bottom))
}

/** The room that the system bars and the navigation need */
@Composable
private fun contentPadding(wide: Boolean): PaddingValues {
    val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = bars.calculateStartPadding(direction) + if (wide) 100.dp else 0.dp,
        top = bars.calculateTopPadding(),
        end = bars.calculateEndPadding(direction),
        bottom = bars.calculateBottomPadding() + if (wide) 0.dp else 84.dp
    )
}

@Composable
private fun Screens(backStack: NavBackStack<NavKey>, padding: PaddingValues, onBusy: (Boolean) -> Unit) {
    val drinks = @Composable { Drinks(backStack) }
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.back() },
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        transitionSpec = { (fadeIn(tween(260)) + scaleIn(tween(260), 0.985f)) togetherWith fadeOut(tween(160)) },
        popTransitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(160)) },
        predictivePopTransitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(260)) + slideOutHorizontally { it / 6 } },
        entryProvider = entryProvider {
            entry<Brew> { BrewScreen(padding, drinks, onBusy, { backStack.show(Beans) }) }
            entry<Freddo> { FreddoScreen(padding, drinks, onBusy, { backStack.show(Beans) }) }
            entry<Greek> { GreekScreen(padding, drinks, onBusy) }
            entry<Beans> { BeansScreen(padding, onBrew = { drink -> backStack.show(if (drink == null) Brew else Freddo) }) }
            entry<Guide> { GuideScreen(padding, { backStack.add(Cups) }, { backStack.add(Senses) }) }
            entry<Cups> {
                CupsScreen(
                    padding,
                    onBusy,
                    onBack = { backStack.back() },
                    onBrew = { backStack.show(Brew) },
                    onOpenSenses = {
                        backStack.back()
                        backStack.add(Senses)
                    }
                )
            }
            entry<Senses> { SensesScreen(padding, onBack = { backStack.back() }, onBrew = { backStack.show(Brew) }) }
            entry<Setup> { SetupScreen(padding) }
        }
    )
}

@Composable
private fun Drinks(backStack: NavBackStack<NavKey>) {
    val drinks = listOf(
        Brew to stringResource(R.string.drinks_espresso),
        Freddo to stringResource(R.string.drinks_freddo),
        Greek to stringResource(R.string.drinks_greek)
    )
    Choice(drinks, backStack.last(), { backStack.show(it) }, label = stringResource(R.string.drinks_label))
}

@Composable
private fun Warning(onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(contentPadding(false)).padding(12.dp), Alignment.TopCenter) {
        Surface(
            Modifier.widthIn(max = 520.dp),
            RoundedCornerShape(16.dp),
            MaterialTheme.colorScheme.inverseSurface,
            shadowElevation = 6.dp
        ) {
            Row(Modifier.padding(start = 16.dp, top = 6.dp, bottom = 6.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                Text(stringResource(R.string.not_stored), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Assertive })
                TextButton(onClose) { Text(stringResource(R.string.close), color = MaterialTheme.colorScheme.inverseOnSurface) }
            }
        }
    }
}
