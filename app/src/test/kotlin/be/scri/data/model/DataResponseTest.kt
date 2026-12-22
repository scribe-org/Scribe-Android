// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.data.model

import com.google.gson.Gson
import com.google.gson.JsonParseException
import org.junit.Assert.assertThrows
import org.junit.Test

class DataResponseTest {
    private val contract = """"contract":{"version":"1.0.0","fields":{"verbs":{"infinitive":"TEXT"}}}"""
    private val data = """"data":{"verbs":[{"infinitive":"gehen"}]}"""

    @Test
    fun completeResponseIsAccepted() {
        parse("""{"language":"de",$contract,$data}""").requireComplete("de")
    }

    @Test
    fun missingOrMismatchedFieldsAreRejected() {
        listOf(
            """{$contract,$data}""",
            """{"language":"fr",$contract,$data}""",
            """{"language":"de",$data}""",
            """{"language":"de","contract":{"version":"1.0.0"},$data}""",
            """{"language":"de",$contract}""",
            """{"language":"de",$contract,"data":{"verbs":null}}""",
        ).forEach { json ->
            assertThrows(json, JsonParseException::class.java) { parse(json).requireComplete("de") }
        }
    }

    private fun parse(json: String) = Gson().fromJson(json, DataResponse::class.java)
}
