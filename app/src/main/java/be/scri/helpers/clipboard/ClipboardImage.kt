// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.clipboard

import android.net.Uri

/** Represents an image available in the Android clipboard. */
data class ClipboardImage(
    val uri: Uri,
    val mimeType: String,
    val timestamp: Long,
)
