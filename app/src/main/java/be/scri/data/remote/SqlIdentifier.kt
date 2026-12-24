// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.data.remote

internal object SqlIdentifier {
    private val VALID_IDENTIFIER = Regex("^[A-Za-z_][A-Za-z0-9_]*$")

    fun isValid(name: String): Boolean = VALID_IDENTIFIER.matches(name)

    /**
     * Wraps [name] in double quotes for use as an SQL identifier.
     * Embedded double quotes are doubled, as SQL requires, so the name can never end the quoted identifier early.
     */
    fun quote(name: String): String = "\"" + name.replace("\"", "\"\"") + "\""
}
