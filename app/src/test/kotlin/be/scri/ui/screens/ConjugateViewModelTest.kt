// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ConjugateViewModelTest {
    private lateinit var application: Application
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var sharedPreferencesEditor: SharedPreferences.Editor

    @BeforeTest
    fun setUp() {
        application = mockk(relaxed = true)
        sharedPreferences = mockk(relaxed = true)
        sharedPreferencesEditor = mockk(relaxed = true)

        every { application.getSharedPreferences("scribe_conjugate_search_prefs", Context.MODE_PRIVATE) } returns sharedPreferences
        every { sharedPreferences.edit() } returns sharedPreferencesEditor
        every { sharedPreferencesEditor.putString(any(), any()) } returns sharedPreferencesEditor
        every { sharedPreferencesEditor.remove(any()) } returns sharedPreferencesEditor
        every { sharedPreferences.getString("recently_conjugated_list", null) } returns null
    }

    @Test
    fun testInitialState() {
        val viewModel = ConjugateViewModel(application)
        assertEquals("", viewModel.searchQuery.value)
        assertTrue(viewModel.searchResults.value.isEmpty())
        assertTrue(viewModel.recentlyConjugated.value.isEmpty())
    }

    @Test
    fun testSearchQueryChangedToEmptyClearsResults() {
        val viewModel = ConjugateViewModel(application)
        viewModel.onSearchQueryChanged("test")
        viewModel.onSearchQueryChanged("")
        assertEquals("", viewModel.searchQuery.value)
        assertTrue(viewModel.searchResults.value.isEmpty())
    }

    @Test
    fun testClearSearchQuery() {
        val viewModel = ConjugateViewModel(application)
        viewModel.onSearchQueryChanged("test")
        viewModel.clearSearchQuery()
        assertEquals("", viewModel.searchQuery.value)
        assertTrue(viewModel.searchResults.value.isEmpty())
    }

    @Test
    fun testOnVerbSelectedAddsToRecentlyConjugatedAndClearsSearch() {
        val viewModel = ConjugateViewModel(application)
        val result = ConjugateSearchResult("essere", "IT")
        viewModel.onSearchQueryChanged("ess")
        viewModel.onVerbSelected(result)

        assertEquals("", viewModel.searchQuery.value)
        assertEquals(1, viewModel.recentlyConjugated.value.size)
        assertEquals(result, viewModel.recentlyConjugated.value[0])

        verify {
            sharedPreferencesEditor.putString("recently_conjugated_list", "essere,IT")
            sharedPreferencesEditor.apply()
        }
    }

    @Test
    fun testClearAllRecentlyConjugated() {
        val viewModel = ConjugateViewModel(application)
        val result = ConjugateSearchResult("essere", "IT")
        viewModel.onVerbSelected(result)
        viewModel.clearAllRecentlyConjugated()

        assertTrue(viewModel.recentlyConjugated.value.isEmpty())
        verify {
            sharedPreferencesEditor.remove("recently_conjugated_list")
            sharedPreferencesEditor.apply()
        }
    }

    @Test
    fun testLoadRecentlyConjugated() {
        every { sharedPreferences.getString("recently_conjugated_list", null) } returns "essere,IT;parler,FR"

        val testViewModel = ConjugateViewModel(application)
        val list = testViewModel.recentlyConjugated.value
        assertEquals(2, list.size)
        assertEquals(ConjugateSearchResult("essere", "IT"), list[0])
        assertEquals(ConjugateSearchResult("parler", "FR"), list[1])
    }

    @Test
    fun removeFromRecentlyConjugated_removesMiddleAndPreservesOrderOnReload() {
        var stored: String? = "essere,IT;parler,FR;gehen,DE"
        every { sharedPreferences.getString("recently_conjugated_list", null) } answers { stored }
        every { sharedPreferencesEditor.putString("recently_conjugated_list", any()) } answers {
            stored = secondArg<String>()
            sharedPreferencesEditor
        }
        every { sharedPreferencesEditor.remove("recently_conjugated_list") } answers {
            stored = null
            sharedPreferencesEditor
        }

        val viewModel = ConjugateViewModel(application)
        viewModel.removeFromRecentlyConjugated(ConjugateSearchResult("parler", "FR"))

        val expected =
            listOf(
                ConjugateSearchResult("essere", "IT"),
                ConjugateSearchResult("gehen", "DE"),
            )
        assertEquals(expected, viewModel.recentlyConjugated.value)
        assertEquals("essere,IT;gehen,DE", stored)

        val reloadedViewModel = ConjugateViewModel(application)
        assertEquals(expected, reloadedViewModel.recentlyConjugated.value)
    }

    @Test
    fun removeFromRecentlyConjugated_distinguishesSameVerbInDifferentLanguages() {
        var stored: String? = "dire,FR;dire,IT"
        every { sharedPreferences.getString("recently_conjugated_list", null) } answers { stored }
        every { sharedPreferencesEditor.putString("recently_conjugated_list", any()) } answers {
            stored = secondArg<String>()
            sharedPreferencesEditor
        }

        val viewModel = ConjugateViewModel(application)
        viewModel.removeFromRecentlyConjugated(ConjugateSearchResult("dire", "FR"))

        assertEquals(listOf(ConjugateSearchResult("dire", "IT")), viewModel.recentlyConjugated.value)
        assertEquals("dire,IT", stored)
    }

    @Test
    fun removeFromRecentlyConjugated_lastEntryRemovesPreferenceKey() {
        var stored: String? = "gehen,DE"
        every { sharedPreferences.getString("recently_conjugated_list", null) } answers { stored }
        every { sharedPreferencesEditor.remove("recently_conjugated_list") } answers {
            stored = null
            sharedPreferencesEditor
        }

        val viewModel = ConjugateViewModel(application)
        viewModel.removeFromRecentlyConjugated(ConjugateSearchResult("gehen", "DE"))

        assertTrue(viewModel.recentlyConjugated.value.isEmpty())
        assertEquals(null, stored)
        verify {
            sharedPreferencesEditor.remove("recently_conjugated_list")
            sharedPreferencesEditor.apply()
        }
    }

    @Test
    fun getDownloadedLanguages_AllDatabasesExist_ReturnsAllEightAliasesInExpectedOrder() {
        // Arrange
        val expectedAliases = listOf("EN", "FR", "DE", "IT", "PT", "RU", "ES", "SV")
        every { application.getDatabasePath(any()) } answers {
            val file = mockk<File>()
            every { file.exists() } returns true
            file
        }
        val viewModel = ConjugateViewModel(application)

        // Act
        val actualLanguages = viewModel.getDownloadedLanguages()

        // Assert
        assertEquals(expectedAliases, actualLanguages)
        assertEquals(8, actualLanguages.size)
    }

    @Test
    fun getDownloadedLanguages_PartialDatabasesExist_ReturnsMatchingAliases() {
        // Arrange
        every { application.getDatabasePath(any()) } answers {
            val dbName = firstArg<String>()
            val file = mockk<File>()
            every { file.exists() } returns (dbName == "ENConjugateData.sqlite" || dbName == "ESConjugateData.sqlite")
            file
        }
        val viewModel = ConjugateViewModel(application)

        // Act
        val actualLanguages = viewModel.getDownloadedLanguages()

        // Assert
        assertEquals(listOf("EN", "ES"), actualLanguages)
    }

    @Test
    fun getDownloadedLanguages_NoDatabasesExist_ReturnsEmptyList() {
        // Arrange
        every { application.getDatabasePath(any()) } answers {
            val file = mockk<File>()
            every { file.exists() } returns false
            file
        }
        val viewModel = ConjugateViewModel(application)

        // Act
        val actualLanguages = viewModel.getDownloadedLanguages()

        // Assert
        assertTrue(actualLanguages.isEmpty())
    }

    @Test
    fun getDownloadedLanguages_UnrecognizedDatabasesPresent_OnlyReturnsSupportedAliases() {
        // Arrange
        every { application.getDatabasePath(any()) } answers {
            val dbName = firstArg<String>()
            val file = mockk<File>()
            every { file.exists() } returns (
                dbName == "ENConjugateData.sqlite" ||
                    dbName == "XYZConjugateData.sqlite" ||
                    dbName == "UNKNOWNConjugateData.sqlite"
            )
            file
        }
        val viewModel = ConjugateViewModel(application)

        // Act
        val actualLanguages = viewModel.getDownloadedLanguages()

        // Assert
        assertEquals(listOf("EN"), actualLanguages)
    }

    @Test
    fun getDownloadedLanguagesFormatted_FormatsCorrectlyForVariousCounts() {
        // Arrange
        val viewModel = ConjugateViewModel(application)

        // 0 languages
        every { application.getDatabasePath(any()) } answers {
            val file = mockk<File>()
            every { file.exists() } returns false
            file
        }
        assertEquals("", viewModel.getDownloadedLanguagesFormatted())

        // 1 language
        every { application.getDatabasePath(any()) } answers {
            val dbName = firstArg<String>()
            val file = mockk<File>()
            every { file.exists() } returns (dbName == "ENConjugateData.sqlite")
            file
        }
        assertEquals("English", viewModel.getDownloadedLanguagesFormatted())

        // 2 languages
        every { application.getDatabasePath(any()) } answers {
            val dbName = firstArg<String>()
            val file = mockk<File>()
            every { file.exists() } returns (dbName == "ENConjugateData.sqlite" || dbName == "FRConjugateData.sqlite")
            file
        }
        assertEquals("English and Français", viewModel.getDownloadedLanguagesFormatted())

        // 3 languages
        every { application.getDatabasePath(any()) } answers {
            val dbName = firstArg<String>()
            val file = mockk<File>()
            every { file.exists() } returns (
                dbName == "ENConjugateData.sqlite" ||
                    dbName == "FRConjugateData.sqlite" ||
                    dbName == "DEConjugateData.sqlite"
            )
            file
        }
        assertEquals("English, Français and Deutsch", viewModel.getDownloadedLanguagesFormatted())
    }

    @Test
    fun testLoadRecentlyConjugatedWithUnrecognizedLanguageAlias() {
        every { sharedPreferences.getString("recently_conjugated_list", null) } returns "parler,XYZ;mangiare,INVALID_ALIAS;speak,EN"

        val testViewModel = ConjugateViewModel(application)
        val list = testViewModel.recentlyConjugated.value
        assertEquals(3, list.size)
        assertEquals(ConjugateSearchResult("parler", "XYZ"), list[0])
        assertEquals(ConjugateSearchResult("mangiare", "INVALID_ALIAS"), list[1])
        assertEquals(ConjugateSearchResult("speak", "EN"), list[2])
    }

    @Test
    fun refreshDownloadedLanguages_UpdatesFlowAndClearsSearchWhenEmpty() {
        val existingFile = mockk<File>(relaxed = true)
        every { existingFile.exists() } returns true
        val missingFile = mockk<File>(relaxed = true)
        every { missingFile.exists() } returns false
        val hasEnglishDb = AtomicBoolean(true)

        every { application.getDatabasePath(any()) } answers {
            val dbName = firstArg<String>()
            if (hasEnglishDb.get() && dbName == "ENConjugateData.sqlite") existingFile else missingFile
        }

        val viewModel = ConjugateViewModel(application)
        assertEquals(listOf("EN"), viewModel.downloadedLanguages.value)

        viewModel.onSearchQueryChanged("gehen")
        assertEquals("gehen", viewModel.searchQuery.value)

        hasEnglishDb.set(false)
        viewModel.refreshDownloadedLanguages()

        assertTrue(viewModel.downloadedLanguages.value.isEmpty())
        assertEquals("", viewModel.searchQuery.value)
    }

    @Test
    fun buildLikePattern_foldsNonAsciiCaseAndEscapesWildcards() {
        assertEquals("быть%", ConjugateViewModel.buildLikePattern("Быть", "RU"))
        assertEquals("быть%", ConjugateViewModel.buildLikePattern("БЫТЬ", "RU"))
        assertEquals("être%", ConjugateViewModel.buildLikePattern("Être", "FR"))
        assertEquals("öffnen%", ConjugateViewModel.buildLikePattern("Öffnen", "DE"))
        assertEquals("åka%", ConjugateViewModel.buildLikePattern("Åka", "SV"))
        assertEquals("a\\%b\\_c\\\\%", ConjugateViewModel.buildLikePattern("A%B_C\\", "EN"))
    }
}
