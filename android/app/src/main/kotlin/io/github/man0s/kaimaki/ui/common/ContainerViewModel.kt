package io.github.man0s.kaimaki.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.man0s.kaimaki.AppContainer
import io.github.man0s.kaimaki.KaimakiApplication

/** A ViewModel of this screen, made with what the app has. */
@Composable
inline fun <reified VM : ViewModel> containerViewModel(crossinline create: AppContainer.() -> VM): VM {
    val container = (LocalContext.current.applicationContext as KaimakiApplication).container
    return viewModel { container.create() }
}
