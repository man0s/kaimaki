package io.github.man0s.kaimaki

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import io.github.man0s.kaimaki.data.LanguageRepository
import io.github.man0s.kaimaki.data.ThemeMode
import io.github.man0s.kaimaki.scenes.BACKGROUND
import io.github.man0s.kaimaki.scenes.BRIKI
import io.github.man0s.kaimaki.scenes.Engine
import io.github.man0s.kaimaki.scenes.FREDDO
import io.github.man0s.kaimaki.scenes.GLASS
import io.github.man0s.kaimaki.scenes.Light
import io.github.man0s.kaimaki.scenes.Motion
import io.github.man0s.kaimaki.ui.AppViewModel
import io.github.man0s.kaimaki.ui.KaimakiApp
import io.github.man0s.kaimaki.ui.navigation.Brew
import io.github.man0s.kaimaki.ui.navigation.Freddo
import io.github.man0s.kaimaki.ui.navigation.Greek
import io.github.man0s.kaimaki.ui.navigation.show
import io.github.man0s.kaimaki.ui.theme.KaimakiTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels {
        val container = (application as KaimakiApplication).container
        viewModelFactory { initializer { AppViewModel(container.journal, container.preferences) } }
    }

    /** A drink picked from the launcher icon, until it is shown */
    private var picked by mutableStateOf<NavKey?>(null)

    override fun attachBaseContext(base: Context) = super.attachBaseContext(LanguageRepository.wrap(base))

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        splash.setKeepOnScreenCondition { viewModel.uiState.value.theme == null }
        // No fade: the intro starts with the same picture in the same place.
        splash.setOnExitAnimationListener { it.remove() }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        Engine.prepare(listOf(BACKGROUND, GLASS, FREDDO, BRIKI))
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val dark = when (state.theme) {
                null -> return@setContent
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SideEffect { Light.dark = dark }
            DisposableEffect(dark) {
                val bars = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(bars, bars)
                onDispose {}
            }
            val backStack = rememberNavBackStack(Brew)
            LaunchedEffect(picked) {
                picked?.let { backStack.show(it) }
                picked = null
            }
            KaimakiTheme(dark) { KaimakiApp(state, backStack, viewModel) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        Motion.calm = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    override fun onStop() {
        super.onStop()
        // The timer goes on when you leave, but a phone in a pocket should not sound like a machine.
        if (isChangingConfigurations) return
        with((application as KaimakiApplication).container.signals) {
            stopMachine()
            stopFrother()
        }
    }

    private fun handle(intent: Intent) {
        val link = intent.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return
        if (link.scheme == "https") return viewModel.open(link.toString())
        picked = when (link.schemeSpecificPart) {
            "freddo" -> Freddo
            "greek" -> Greek
            else -> Brew
        }
    }
}
