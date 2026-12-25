// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import be.scri.ui.theme.ScribeTheme
import be.scri.ui.theme.clearScribeColorCache
import be.scri.ui.theme.scribeColorScheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

/**
 * Verifies Conjugate verb search bar controls and clear CTA theme colors.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConjugateScreenTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private lateinit var context: Context
    private lateinit var viewModel: ConjugateViewModel
    private var activityController: ActivityController<ComponentActivity>? = null

    @Before
    fun setUp() {
        clearScribeColorCache()
        context = ApplicationProvider.getApplicationContext<Application>()
        context
            .getSharedPreferences("scribe_conjugate_search_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        viewModel = ConjugateViewModel(context as Application)
    }

    @After
    fun tearDown() {
        activityController?.destroy()
        activityController = null
    }

    private fun setContent(content: @Composable () -> Unit) {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        activityController = controller
        controller.get().setContent(content = content)
        composeTestRule.waitForIdle()
    }

    @Test
    fun playButtonIsRemovedAndClearButtonResetsSearchQuery() {
        val playDesc = context.getString(R.string.i18n_app_accessibility_play_button)
        val clearDesc = context.getString(R.string.i18n_app_accessibility_clear)

        setContent {
            ScribeTheme(useDarkTheme = false) {
                ConjugateScreen(
                    onNavigateToDownloadData = {},
                    viewModel = viewModel,
                )
            }
        }

        composeTestRule.onNodeWithContentDescription(playDesc).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(clearDesc).assertDoesNotExist()

        composeTestRule.runOnUiThread {
            viewModel.onSearchQueryChanged("essen")
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription(playDesc).assertDoesNotExist()
        composeTestRule
            .onNodeWithContentDescription(clearDesc)
            .assertIsDisplayed()
            .assertHasClickAction()
            .performClick()

        composeTestRule.waitForIdle()
        assertEquals("", viewModel.searchQuery.value)
        composeTestRule.onNodeWithContentDescription(clearDesc).assertDoesNotExist()
    }

    @Test
    fun clearCtaWorksInDarkThemeAndThemeColorsMatchSpec() {
        val playDesc = context.getString(R.string.i18n_app_accessibility_play_button)
        val clearDesc = context.getString(R.string.i18n_app_accessibility_clear)

        setContent {
            ScribeTheme(useDarkTheme = true) {
                ConjugateScreen(
                    onNavigateToDownloadData = {},
                    viewModel = viewModel,
                )
            }
        }

        composeTestRule.runOnUiThread {
            viewModel.onSearchQueryChanged("gehen")
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription(playDesc).assertDoesNotExist()
        composeTestRule
            .onNodeWithContentDescription(clearDesc)
            .assertIsDisplayed()
            .assertHasClickAction()
            .performClick()

        composeTestRule.waitForIdle()
        assertEquals("", viewModel.searchQuery.value)

        val light = context.scribeColorScheme(dark = false)
        assertEquals(0xFFFDAD0D.toInt(), light.surfaceContainer.toArgb())
        assertEquals(0xFFFDAD0D.toInt(), light.outline.toArgb())
        assertEquals(0xFF000000.toInt(), light.onPrimary.toArgb())

        val dark = context.scribeColorScheme(dark = true)
        assertEquals(0xFF2A1903.toInt(), dark.surfaceContainer.toArgb())
        assertEquals(0xFFD17B0F.toInt(), dark.outline.toArgb())
        assertEquals(0xFFD17B0F.toInt(), dark.onPrimary.toArgb())
    }
}
