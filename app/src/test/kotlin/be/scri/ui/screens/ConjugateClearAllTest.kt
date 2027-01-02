// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import be.scri.ui.theme.ScribeTheme
import be.scri.ui.theme.clearScribeColorCache
import be.scri.ui.theme.scribeColorInt
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ConjugateClearAllTest {
    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private lateinit var application: Application
    private var activityController: ActivityController<ComponentActivity>? = null

    @Before
    fun setUp() {
        clearScribeColorCache()
        application = ApplicationProvider.getApplicationContext()
        application
            .getSharedPreferences("scribe_conjugate_search_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("recently_conjugated_list", "essere,IT;parler,FR")
            .apply()
        val dbFile = application.getDatabasePath("ENConjugateData.sqlite")
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use {
            it.execSQL("CREATE TABLE verbs (infinitive TEXT)")
        }
    }

    @After
    fun tearDown() {
        activityController?.destroy()
        activityController = null
        application.deleteDatabase("ENConjugateData.sqlite")
    }

    private fun setContent(content: @Composable () -> Unit) {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        activityController = controller
        controller.get().setContent(content = content)
        composeTestRule.waitForIdle()
    }

    @Test
    fun clearAllConfirmation_cancelPreservesHistoryAndConfirmClears() {
        val viewModel = ConjugateViewModel(application)
        val clearAllLabel = application.getString(R.string.i18n_app__global_clear_all)
        val confirmPrompt = application.getString(R.string.i18n_app_conjugate_clear_all_confirmation)
        val cancelLabel = application.getString(R.string.i18n_app_settings_option_cancel)

        setContent {
            ScribeTheme(useDarkTheme = false) {
                ConjugateScreen(
                    onNavigateToDownloadData = {},
                    isDarkTheme = false,
                    viewModel = viewModel,
                )
            }
        }

        composeTestRule.onNodeWithText(clearAllLabel).performScrollTo().performClick()
        composeTestRule.onNodeWithText(confirmPrompt).assertIsDisplayed()
        assertEquals(2, viewModel.recentlyConjugated.value.size)

        composeTestRule.onNodeWithText(cancelLabel).performClick()
        composeTestRule.onAllNodesWithText(confirmPrompt).assertCountEquals(0)
        assertEquals(2, viewModel.recentlyConjugated.value.size)

        composeTestRule.onNodeWithText(clearAllLabel).performScrollTo().performClick()
        composeTestRule.onNodeWithText(confirmPrompt).assertIsDisplayed()

        val clearAllButtons = composeTestRule.onAllNodesWithText(clearAllLabel)
        clearAllButtons.assertCountEquals(2)
        clearAllButtons[1].performClick()

        composeTestRule.onAllNodesWithText(confirmPrompt).assertCountEquals(0)
        assertTrue(viewModel.recentlyConjugated.value.isEmpty())
    }

    @Test
    fun clearAllButtonStyle_LightAndDarkThemes_MatchDeleteButton() {
        val lightClearAllColor = Color(application.scribeColorInt(R.color.scribe_clear_all, dark = false))
        val lightStyle = clearAllButtonStyle(application, isDarkTheme = false)
        assertEquals(lightClearAllColor, lightStyle.containerColor)
        assertEquals(Color.Black, lightStyle.contentColor)
        assertNull(lightStyle.borderColor)

        val darkDeleteColor = Color(application.scribeColorInt(R.color.scribe_delete, dark = true))
        val darkClearAllColor = Color(application.scribeColorInt(R.color.scribe_clear_all, dark = true))
        val darkStyle = clearAllButtonStyle(application, isDarkTheme = true)
        assertEquals(darkClearAllColor, darkStyle.containerColor)
        assertEquals(darkDeleteColor, darkStyle.contentColor)
        assertEquals(darkDeleteColor, darkStyle.borderColor)
    }
}
