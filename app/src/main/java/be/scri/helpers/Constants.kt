// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

/**
 * Constants that are used throughout helper classes and objects.
 */
const val SHIFT_OFF = 0
const val SHIFT_ON_ONE_CHAR = 1
const val SHIFT_ON_PERMANENT = 2

// Limit the count of alternative characters that show up at long pressing a key.
const val MAX_KEYS_PER_MINI_ROW = 9

// Characters treated as punctuation for auto-spacing logic.
val punctuationToCheck = setOf('.', ',', '!', '?')

// Characters followed by auto-capitalization of the next letter.
val punctuationFollowedByCapitalization = setOf('.', '!', '?')
