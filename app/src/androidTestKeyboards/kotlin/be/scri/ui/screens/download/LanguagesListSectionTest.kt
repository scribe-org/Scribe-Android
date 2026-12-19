// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens.download

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import be.scri.R
import be.scri.helpers.dataupdate.CONJUGATE_LAST_UPDATE_PREFIX
import io.mockk.every
import io.mockk.mockk
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LanguagesListSectionTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val sharedPreferences: SharedPreferences = mockk(relaxed = true)
    private val updateAllText =
        ApplicationProvider
            .getApplicationContext<Context>()
            .getString(R.string.i18n_app_download_menu_ui_download_data_update_all)

    private fun setSection(
        languages: ImmutableList<LanguageItem>,
        states: Map<String, DownloadState>,
        onDownloadAll: () -> Unit = {},
        isDarkTheme: Boolean = false,
    ) {
        composeTestRule.setContent {
            LanguagesListSection(
                languages = languages,
                downloadStates = states,
                onLanguageSelect = null,
                onDownloadAll = onDownloadAll,
                isDarkTheme = isDarkTheme,
                onDownloadAction = { _, _ -> },
                isLanguageDownloaded = { lang ->
                    isPackDownloaded(
                        state = states[lang.key] ?: DownloadState.Ready,
                        languageKey = lang.key,
                        prefs = sharedPreferences,
                        timestampPrefix = CONJUGATE_LAST_UPDATE_PREFIX,
                    )
                },
            )
        }
    }

    @Test
    fun withNoDownloadedPacks_hidesUpdateAll() {
        every { sharedPreferences.getString(any(), any()) } returns null

        setSection(
            languages =
                persistentListOf(
                    LanguageItem("german", "German", isDark = false),
                    LanguageItem("english", "English", isDark = false),
                ),
            states = mapOf("german" to DownloadState.Ready, "english" to DownloadState.Ready),
        )

        composeTestRule.onNodeWithText(updateAllText).assertDoesNotExist()
        composeTestRule.onNodeWithText("German").assertIsDisplayed()
        composeTestRule.onNodeWithText("English").assertIsDisplayed()
    }

    @Test
    fun withDownloadingPackHavingTimestamp_groupsAboveUpdateAll() {
        every {
            sharedPreferences.getString("${CONJUGATE_LAST_UPDATE_PREFIX}de", null)
        } returns "2026-01-01"
        every {
            sharedPreferences.getString("${CONJUGATE_LAST_UPDATE_PREFIX}en", null)
        } returns null

        setSection(
            languages =
                persistentListOf(
                    LanguageItem("english", "English", isDark = false),
                    LanguageItem("german", "German", isDark = false),
                ),
            states = mapOf("english" to DownloadState.Ready, "german" to DownloadState.Downloading),
        )

        val updateAll = composeTestRule.onNodeWithText(updateAllText).assertIsDisplayed()
        val german = composeTestRule.onNodeWithText("German").assertIsDisplayed()
        val english = composeTestRule.onNodeWithText("English").assertIsDisplayed()

        assertTrue(german.getUnclippedBoundsInRoot().bottom <= updateAll.getUnclippedBoundsInRoot().top)
        assertTrue(english.getUnclippedBoundsInRoot().top >= updateAll.getUnclippedBoundsInRoot().bottom)
    }

    @Test
    fun updateAllButton_isClickableAndCallsOnDownloadAll() {
        every {
            sharedPreferences.getString("${CONJUGATE_LAST_UPDATE_PREFIX}es", null)
        } returns "2026-01-01"
        var updateAllClicks = 0

        setSection(
            languages = persistentListOf(LanguageItem("spanish", "Spanish", isDark = false)),
            states = mapOf("spanish" to DownloadState.Completed),
            onDownloadAll = { updateAllClicks++ },
        )

        composeTestRule
            .onNodeWithText(updateAllText)
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHasClickAction()
            .performClick()

        assertEquals(1, updateAllClicks)
    }

    @Test
    fun updateAllButton_isDisplayedInDarkTheme() {
        every {
            sharedPreferences.getString("${CONJUGATE_LAST_UPDATE_PREFIX}es", null)
        } returns "2026-01-01"

        setSection(
            languages = persistentListOf(LanguageItem("spanish", "Spanish", isDark = true)),
            states = mapOf("spanish" to DownloadState.Completed),
            isDarkTheme = true,
        )

        composeTestRule.onNodeWithText(updateAllText).assertIsDisplayed().assertHasClickAction()
    }
}
