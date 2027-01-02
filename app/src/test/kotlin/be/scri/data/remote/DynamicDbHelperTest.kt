// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.data.remote

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.test.core.app.ApplicationProvider
import be.scri.data.model.Contract
import be.scri.data.model.DataResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DynamicDbHelperTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val fields = mapOf("verbs" to mapOf("infinitive" to "TEXT"))
    private val complete = response(fields, mapOf("verbs" to listOf(mapOf("infinitive" to "gehen"))))

    @Test
    fun emptyTableKeepsTheInstalledData() {
        DynamicDbHelper(context, "de").syncDatabase(complete)

        assertThrows(SQLiteException::class.java) {
            DynamicDbHelper(context, "de").syncDatabase(response(fields, emptyMap()))
        }

        assertEquals(1, verbCount("DELanguageData.sqlite"))
    }

    @Test
    fun conjugateSyncWithoutVerbRowsKeepsTheInstalledData() {
        ConjugateDynamicDbHelper(context, "de").syncConjugateDatabase(complete)

        assertThrows(SQLiteException::class.java) {
            ConjugateDynamicDbHelper(context, "de").syncConjugateDatabase(response(fields, emptyMap()))
        }
        assertThrows(SQLiteException::class.java) {
            ConjugateDynamicDbHelper(context, "de").syncConjugateDatabase(response(emptyMap(), emptyMap()))
        }

        assertEquals(1, verbCount("DEConjugateData.sqlite"))
    }

    @Test
    fun failedFirstTimeLanguageSyncDeletesEmptyDatabase() {
        assertThrows(SQLiteException::class.java) {
            DynamicDbHelper(context, "fr").syncDatabase(response(fields, emptyMap()))
        }

        assertFalse(context.getDatabasePath("FRLanguageData.sqlite").exists())
    }

    @Test
    fun failedFirstTimeConjugateSyncDeletesEmptyDatabase() {
        assertThrows(SQLiteException::class.java) {
            ConjugateDynamicDbHelper(context, "fr").syncConjugateDatabase(response(fields, emptyMap()))
        }

        assertFalse(context.getDatabasePath("FRConjugateData.sqlite").exists())
    }

    private fun response(
        fields: Map<String, Map<String, String>>,
        data: Map<String, List<Map<String, Any>>>,
    ) = DataResponse("de", Contract("1.0.0", "2026-01-01", fields), data)

    private fun verbCount(name: String): Int =
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { db ->
            db.rawQuery("SELECT COUNT(*) FROM verbs", null).use {
                it.moveToFirst()
                it.getInt(0)
            }
        }
}
