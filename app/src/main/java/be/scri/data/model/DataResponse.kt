// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.data.model

import com.google.gson.JsonParseException
import com.google.gson.annotations.SerializedName

/**
 * Represents the complete data response for a specific language,
 * including its contract and associated data tables.
 */
data class DataResponse(
    @SerializedName("language")
    val language: String,
    @SerializedName("contract")
    val contract: Contract,
    @SerializedName("data")
    val data: Map<String, List<Map<String, Any>>>,
)

/**
 * Represents the contract details for the data response,
 * including version, update timestamp, and field definitions.
 */
data class Contract(
    @SerializedName("version")
    val version: String,
    @SerializedName("updated_at")
    val updatedAt: String?,
    @SerializedName("fields")
    val fields: Map<String, Map<String, String>>,
)

/**
 * Checks a parsed response for fields that Gson can leave `null` and for the wrong language.
 *
 * @param requestedLanguage The language code that was requested.
 * @return This response if it is complete.
 * @throws JsonParseException If the response cannot be used.
 */
fun DataResponse.requireComplete(requestedLanguage: String): DataResponse {
    val receivedLanguage: String? = language
    val receivedContract: Contract? = contract
    val fields: Map<String, Map<String, String>?>? = receivedContract?.fields
    val tables: Map<String, List<Map<String, Any>?>?>? = data
    val problem =
        when {
            !requestedLanguage.equals(receivedLanguage, ignoreCase = true) -> "unexpected language"
            fields.isNullOrEmpty() || fields.values.any { it.isNullOrEmpty() } -> "missing contract fields"
            tables.isNullOrEmpty() || tables.values.any { rows -> rows == null || rows.any { it == null } } -> "missing data"
            else -> null
        }
    if (problem != null) throw JsonParseException("Invalid data response: $problem")
    return this
}
