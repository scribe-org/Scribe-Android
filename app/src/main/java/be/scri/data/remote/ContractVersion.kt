// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.data.remote

internal object ContractVersion {
    private const val SUPPORTED_MAJOR_VERSION = 1

    fun requiresAppUpdate(version: String?): Boolean {
        val major = version?.substringBefore('.')?.toIntOrNull() ?: return false
        return major > SUPPORTED_MAJOR_VERSION
    }
}
