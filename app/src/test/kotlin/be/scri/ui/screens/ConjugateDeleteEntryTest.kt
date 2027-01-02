// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import be.scri.ui.theme.ScribeTheme
import be.scri.ui.theme.clearScribeColorCache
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
class ConjugateDeleteEntryTest {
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
            .putString("recently_conjugated_list", "essere,IT;parler,FR;gehen,DE")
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
    fun deleteMiddleEntry_updatesImmediatelyWithoutDialog_persistsAndPreservesRowClick() {
        val viewModel = ConjugateViewModel(application)
        val deleteLabel = application.getString(R.string.i18n_app__global_delete)
        val confirmPrompt = application.getString(R.string.i18n_app_conjugate_clear_all_confirmation)
        val recentHeader = application.getString(R.string.i18n_app_conjugate_recently_conjugated_title)
        val opened = mutableListOf<Pair<String, String>>()

        setContent {
            ScribeTheme(useDarkTheme = false) {
                ConjugateScreen(
                    onNavigateToDownloadData = {},
                    isDarkTheme = false,
                    onNavigateToConjugationSelection = { verb, alias, _ -> opened.add(verb to alias) },
                    viewModel = viewModel,
                )
            }
        }

        // Confirm three delete buttons are shown and tap the middle one (parler, FR).
        val deleteButtons = composeTestRule.onAllNodesWithContentDescription(deleteLabel)
        deleteButtons.assertCountEquals(3)
        deleteButtons[1].performScrollTo().performClick()

        // Deletion happens immediately with no confirmation dialog and no accidental navigation.
        composeTestRule.onAllNodesWithText(confirmPrompt).assertCountEquals(0)
        assertTrue(opened.isEmpty())
        assertEquals(
            listOf(
                ConjugateSearchResult("essere", "IT"),
                ConjugateSearchResult("gehen", "DE"),
            ),
            viewModel.recentlyConjugated.value,
        )
        composeTestRule.onAllNodesWithText("parler (Français)").assertCountEquals(0)
        composeTestRule.onNodeWithText("essere (Italiano)").assertIsDisplayed()
        composeTestRule.onNodeWithText("gehen (Deutsch)").assertIsDisplayed()

        // Reloading from SharedPreferences preserves the remaining entries in their original order.
        val reloaded = ConjugateViewModel(application)
        assertEquals(
            listOf(
                ConjugateSearchResult("essere", "IT"),
                ConjugateSearchResult("gehen", "DE"),
            ),
            reloaded.recentlyConjugated.value,
        )

        // Tapping a surviving row still opens its conjugation.
        composeTestRule.onNodeWithText("gehen (Deutsch)").performScrollTo().performClick()
        assertEquals(listOf("gehen" to "DE"), opened)

        // Deleting the final two entries returns to the empty state (header hidden) and clears prefs.
        composeTestRule
            .onAllNodesWithContentDescription(deleteLabel)[0]
            .performScrollTo()
            .performClick()
        composeTestRule
            .onAllNodesWithContentDescription(deleteLabel)[0]
            .performScrollTo()
            .performClick()
        assertTrue(viewModel.recentlyConjugated.value.isEmpty())
        composeTestRule.onAllNodesWithText(recentHeader).assertCountEquals(0)
        val stored =
            application
                .getSharedPreferences("scribe_conjugate_search_prefs", Context.MODE_PRIVATE)
                .getString("recently_conjugated_list", null)
        assertNull(stored)
    }

    @Test
    fun deleteButtons_renderInDarkTheme() {
        val viewModel = ConjugateViewModel(application)
        val deleteLabel = application.getString(R.string.i18n_app__global_delete)

        setContent {
            ScribeTheme(useDarkTheme = true) {
                ConjugateScreen(
                    onNavigateToDownloadData = {},
                    isDarkTheme = true,
                    viewModel = viewModel,
                )
            }
        }

        composeTestRule.onAllNodesWithContentDescription(deleteLabel).assertCountEquals(3)
    }
}
