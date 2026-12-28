// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.content.Context
import be.scri.helpers.data.AutocompletionDataManager
import be.scri.helpers.english.ENInterfaceVariables.ALREADY_PLURAL_MSG
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class KeyboardDataHandlerTest {
    private val context = mockk<Context>(relaxed = true)
    private val autocompletionManager = mockk<AutocompletionDataManager>(relaxed = true)
    private val dbManagers = mockk<DatabaseManagers>(relaxed = true)
    private lateinit var dataHandler: KeyboardDataHandler

    @Before
    fun setUp() {
        dataHandler = KeyboardDataHandler()
        every { dbManagers.autocompletionManager } returns autocompletionManager
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun initialState_isNotInitialized() {
        assertFalse(dataHandler.isInitialized)
        assertFalse(dataHandler.hasLanguageData)
        assertNull(dataHandler.dataContract)
        assertNull(dataHandler.emojiKeywords)
        assertNull(dataHandler.pluralWords)
    }

    @Test
    fun getPluralRepresentation_whenNullOrEmpty_returnsNull() {
        assertNull(dataHandler.getPluralRepresentation("en", null))
        assertNull(dataHandler.getPluralRepresentation("en", ""))
    }

    @Test
    fun getPluralRepresentation_whenAlreadyPlural_returnsAlreadyPluralMsg() {
        dataHandler.pluralWords = setOf("books")
        assertEquals(ALREADY_PLURAL_MSG, dataHandler.getPluralRepresentation("en", "books"))
    }

    @Test
    fun loadLanguageData_sameLanguageAndUnchangedData_loadsOnce() {
        every { dbManagers.getLanguageDataVersion("EN") } returns "v1"
        every { dbManagers.hasLanguageData("EN") } returns true
        dataHandler.initialize(dbManagers)

        dataHandler.loadLanguageData("English")
        assertTrue(dataHandler.hasLanguageData)
        dataHandler.loadLanguageData("English")
        assertTrue(dataHandler.hasLanguageData)

        verify(exactly = 1) { dbManagers.hasLanguageData("EN") }
        verify(exactly = 1) { dbManagers.getProfanity("EN") }
        verify(exactly = 1) { autocompletionManager.loadWords("EN", any(), any()) }
    }

    @Test
    fun loadLanguageData_dataFilesChanged_reloads() {
        every { dbManagers.getLanguageDataVersion("EN") } returnsMany listOf("v1", "v2")
        dataHandler.initialize(dbManagers)

        dataHandler.loadLanguageData("English")
        dataHandler.loadLanguageData("English")

        verify(exactly = 2) { dbManagers.hasLanguageData("EN") }
        verify(exactly = 2) { dbManagers.getProfanity("EN") }
    }

    @Test
    fun loadLanguageData_whenDataDownloadedOrDeleted_refreshesAvailability() {
        every { dbManagers.getLanguageDataVersion("EN") } returnsMany listOf("v1", "v1", "v2", "v2", "v3", "v3")
        every { dbManagers.hasLanguageData("EN") } returnsMany listOf(false, true, false)
        dataHandler.initialize(dbManagers)

        repeat(2) {
            dataHandler.loadLanguageData("English")
            assertFalse(dataHandler.hasLanguageData)
        }
        repeat(2) {
            dataHandler.loadLanguageData("English")
            assertTrue(dataHandler.hasLanguageData)
        }
        repeat(2) {
            dataHandler.loadLanguageData("English")
            assertFalse(dataHandler.hasLanguageData)
        }

        verify(exactly = 3) { dbManagers.hasLanguageData("EN") }
    }

    @Test
    fun loadLanguageData_languageChanged_reloads() {
        every { dbManagers.getLanguageDataVersion(any()) } returns "v1"
        dataHandler.initialize(dbManagers)

        dataHandler.loadLanguageData("English")
        dataHandler.loadLanguageData("German")

        verify(exactly = 1) { dbManagers.hasLanguageData("EN") }
        verify(exactly = 1) { dbManagers.hasLanguageData("DE") }
        verify(exactly = 1) { dbManagers.getProfanity("EN") }
        verify(exactly = 1) { dbManagers.getProfanity("DE") }
    }

    @Test
    fun loadLanguageData_doesNotQueryPlaceholderConjugations() {
        every { dbManagers.getLanguageDataVersion("EN") } returns "v1"
        dataHandler.initialize(dbManagers)

        dataHandler.loadLanguageData("English")

        verify(exactly = 0) { dbManagers.conjugateDataManager.getStructuredConjugations(any(), any(), any()) }
        verify(exactly = 0) { dbManagers.conjugateDataManager.extractConjugateHeadings(any(), any()) }
        assertNull(dataHandler.conjugateOutput)
    }
}
