// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.ui.screens

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ConjugateViewModelSearchTest {
    private lateinit var context: Context
    private lateinit var viewModel: ConjugateViewModel
    private val dbFiles = mutableListOf<File>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context
            .getSharedPreferences("scribe_conjugate_search_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        viewModel = ConjugateViewModel(context as Application)
    }

    @After
    fun tearDown() {
        dbFiles.forEach { it.delete() }
    }

    private fun createConjugateDatabase(
        alias: String,
        verbs: List<String>,
    ) {
        val file = context.getDatabasePath("${alias}ConjugateData.sqlite")
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.execSQL("CREATE TABLE IF NOT EXISTS verbs (id INTEGER PRIMARY KEY AUTOINCREMENT, infinitive TEXT)")
        db.execSQL("DELETE FROM verbs")
        verbs.forEach { verb ->
            db.execSQL("INSERT INTO verbs (infinitive) VALUES (?)", arrayOf(verb))
        }
        db.close()
        dbFiles.add(file)
    }

    private fun searchFor(query: String): List<ConjugateSearchResult> {
        viewModel.clearSearchQuery()
        viewModel.onSearchQueryChanged(query)
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val results = viewModel.searchResults.value
            if (results.isNotEmpty()) return results
            Thread.sleep(10)
        }
        return viewModel.searchResults.value
    }

    @Test
    fun searchFindsCapitalizedAndUppercaseNonAsciiVerbs() {
        createConjugateDatabase("RU", listOf("быть", "делать"))
        createConjugateDatabase("FR", listOf("être", "écrire"))
        createConjugateDatabase("DE", listOf("öffnen", "ändern"))
        createConjugateDatabase("SV", listOf("åka", "älska"))

        val cases =
            listOf(
                "RU" to "быть",
                "FR" to "être",
                "DE" to "öffnen",
                "SV" to "åka",
            )
        for ((alias, verb) in cases) {
            val queries = listOf(verb.replaceFirstChar { it.titlecase() }, verb.uppercase())
            for (query in queries) {
                val results = searchFor(query)
                assertTrue("No results for $query", results.isNotEmpty())
                assertEquals(alias, results.first().languageAlias)
                assertEquals(verb, results.first().verb)
            }
        }
    }
}
