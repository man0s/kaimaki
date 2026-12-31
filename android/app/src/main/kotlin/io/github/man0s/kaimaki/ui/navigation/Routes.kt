package io.github.man0s.kaimaki.ui.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import io.github.man0s.kaimaki.R
import io.github.man0s.kaimaki.ui.component.Pen
import io.github.man0s.kaimaki.ui.component.PenIcons
import kotlinx.serialization.Serializable

@Serializable data object Brew : NavKey

@Serializable data object Freddo : NavKey

@Serializable data object Greek : NavKey

@Serializable data object Beans : NavKey

@Serializable data object Guide : NavKey

@Serializable data object Cups : NavKey

@Serializable data object Senses : NavKey

@Serializable data object Setup : NavKey

/** The entries in the navigation. @property screens Those that belong to it, the first one is where it leads. */
enum class Tab(val label: Int, val icon: Pen.(Float) -> Unit, val screens: List<NavKey>) {
    BREW(R.string.nav_brew, PenIcons.Cup, listOf(Brew, Freddo, Greek)),
    BEANS(R.string.nav_beans, PenIcons.Bean, listOf(Beans)),
    GUIDE(R.string.nav_guide, PenIcons.Book, listOf(Guide, Cups, Senses)),
    SETUP(R.string.nav_setup, PenIcons.Sliders, listOf(Setup))
}

/** Shows a main screen. Espresso stays underneath, so going back leads there and then out of the app. */
fun NavBackStack<NavKey>.show(key: NavKey) {
    if (lastOrNull() == key) return
    while (size > 1) removeAt(lastIndex)
    if (key != Brew) add(key)
}
fun NavBackStack<NavKey>.back() {
    if (size > 1) removeAt(lastIndex)
}
