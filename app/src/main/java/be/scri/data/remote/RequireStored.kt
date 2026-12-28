// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.data.remote

import android.database.sqlite.SQLiteException

internal fun requireStored(
    isStored: Boolean,
    message: String,
) {
    if (!isStored) throw SQLiteException(message)
}
