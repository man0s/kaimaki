package io.github.man0s.kaimaki

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.man0s.kaimaki.domain.Bean
import io.github.man0s.kaimaki.domain.Journal
import io.github.man0s.kaimaki.domain.Recipe
import io.github.man0s.kaimaki.domain.Roast
import io.github.man0s.kaimaki.domain.Shared
import io.github.man0s.kaimaki.domain.toLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The app as you use it, on a device. Only for the debug build: it replaces the journal. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val journal get() = (compose.activity.application as KaimakiApplication).container.journal

    private fun word(id: Int, vararg values: Any) = compose.activity.getString(id, *values)
    private fun wait(text: String) = compose.waitUntilAtLeastOneExists(hasText(text, substring = true), 8_000)
    private fun tap(id: Int) {
        val button = hasText(word(id)) and hasClickAction()
        compose.waitUntilAtLeastOneExists(button, 8_000)
        val inPage = compose.onAllNodes(button and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()
        compose.onNode(button).run { if (inPage) performScrollTo() else this }.performClick()
    }

    /** The navigation has the same words as some titles. */
    private fun open(tab: Int) {
        val isTab = SemanticsMatcher("tab") { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab }
        compose.waitUntilAtLeastOneExists(isTab and hasText(word(tab)), 8_000)
        compose.onNode(isTab and hasText(word(tab))).performClick()
    }

    @Before fun start() {
        val bean = Bean("b", "Pacamara", Roast.MEDIUM, null, 1, Recipe(18.0, 36.0, 10.0, null))
        journal.update { Journal().addBean(bean) }
        wait("Pacamara")
    }

    @Test fun ratingAShotGivesAdviceAndShowsItAtOnce() {
        val lines = listOf("Sour to bitter", "Thin to strong").map { half ->
            tap(R.string.brew_already)
            wait(word(R.string.review_title))
            compose.onNode(isFocused() and hasSetTextAction()).assertDoesNotExist()
            // The left half of the map is sour, the right one bitter.
            compose.onNodeWithContentDescription(half).performScrollTo().performTouchInput { click(center) }
            tap(R.string.review_advise)
            tap(R.string.review_keep)
            val line = hasText(word(R.string.brew_last), substring = true)
            compose.waitUntilAtLeastOneExists(line, 8_000)
            compose.waitForIdle()
            compose.onNode(line).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString()
        }
        assertEquals(2, journal.journal.value.shots.size)
        assertTrue(lines[0], "sour" in lines[0])
        assertTrue(lines[1], "bitter" in lines[1])
    }

    @Test fun everyScreenOpensAndBackLeadsHome() {
        for (tab in listOf(R.string.nav_beans, R.string.nav_guide, R.string.nav_setup, R.string.nav_brew)) open(tab)
        open(R.string.nav_setup)
        wait(word(R.string.setup_language))
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntilAtLeastOneExists(hasText(word(R.string.brew_start)), 8_000)
        tap(R.string.drinks_freddo)
        tap(R.string.freddo_start)
        tap(R.string.cancel)
        tap(R.string.drinks_greek)
        wait(word(R.string.greek_start))
    }

    @Test fun aSharedRecipeArrives() {
        val link = toLink(Shared("From a friend", Roast.LIGHT, Recipe(17.0, 40.0, null, null), null, ""))
        compose.runOnUiThread {
            compose.activity.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(link),
                    compose.activity,
                    MainActivity::class.java
                ).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            )
        }
        wait("From a friend")
        tap(R.string.share_add)
        compose.waitUntil(8_000) { journal.journal.value.bean?.name == "From a friend" }
        compose.waitUntilAtLeastOneExists(hasContentDescription("40 g", substring = true), 8_000)
    }

    @Test fun turningThePhoneKeepsTheRating() {
        tap(R.string.brew_already)
        wait(word(R.string.review_title))
        compose.runOnUiThread { compose.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
        wait(word(R.string.review_title))
        compose.runOnUiThread { compose.activity.recreate() }
        wait(word(R.string.review_title))
    }
}
