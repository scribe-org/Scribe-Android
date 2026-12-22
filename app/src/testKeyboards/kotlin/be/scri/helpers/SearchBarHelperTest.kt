// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.text.InputType.TYPE_CLASS_NUMBER
import android.text.InputType.TYPE_CLASS_TEXT
import android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
import android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
import android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
import android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_SUBJECT
import android.text.InputType.TYPE_TEXT_VARIATION_FILTER
import android.text.InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE
import android.text.InputType.TYPE_TEXT_VARIATION_NORMAL
import android.text.InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS
import android.text.InputType.TYPE_TEXT_VARIATION_URI
import android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
import android.text.InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
import android.view.inputmethod.EditorInfo.IME_ACTION_DONE
import android.view.inputmethod.EditorInfo.IME_ACTION_GO
import android.view.inputmethod.EditorInfo.IME_ACTION_NONE
import android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
import android.view.inputmethod.EditorInfo.IME_FLAG_NO_ENTER_ACTION
import be.scri.helpers.SearchBarHelper.isSearchBar
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchBarHelperTest {
    private val text = TYPE_CLASS_TEXT

    @Test
    fun isSearchBar_searchAction_returnsTrue() {
        assertTrue(isSearchBar(text, IME_ACTION_SEARCH, null))
    }

    @Test
    fun isSearchBar_searchActionWithNoEnterActionFlag_returnsTrue() {
        assertTrue(isSearchBar(text, IME_ACTION_SEARCH or IME_FLAG_NO_ENTER_ACTION, null))
    }

    @Test
    fun isSearchBar_uriTextField_returnsTrue() {
        assertTrue(isSearchBar(text or TYPE_TEXT_VARIATION_URI, IME_ACTION_GO, null))
    }

    @Test
    fun isSearchBar_searchHint_returnsTrue() {
        assertTrue(isSearchBar(text, IME_ACTION_NONE, "Search or type web address"))
        assertTrue(isSearchBar(text, IME_ACTION_NONE, "SEARCH"))
        assertTrue(isSearchBar(text, IME_ACTION_NONE, "Search…"))
    }

    @Test
    fun isSearchBar_browserHint_returnsTrue() {
        assertTrue(isSearchBar(text, IME_ACTION_GO, "Search or enter address"))
        assertTrue(isSearchBar(text, IME_ACTION_GO, "Enter URL"))
        assertTrue(isSearchBar(text, IME_ACTION_GO, "Type a web address"))
    }

    @Test
    fun isSearchBar_searchInsideAnotherWord_returnsFalse() {
        assertFalse(isSearchBar(text, IME_ACTION_DONE, "Research notes"))
        assertFalse(isSearchBar(text, IME_ACTION_DONE, "Researcher name"))
    }

    @Test
    fun isSearchBar_variationsSharingTheUriBit_returnsFalse() {
        val variations =
            listOf(
                TYPE_TEXT_VARIATION_EMAIL_SUBJECT,
                TYPE_TEXT_VARIATION_LONG_MESSAGE,
                TYPE_TEXT_VARIATION_POSTAL_ADDRESS,
                TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                TYPE_TEXT_VARIATION_FILTER,
                TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            )
        variations.forEach { variation ->
            assertFalse("variation $variation", isSearchBar(text or variation, IME_ACTION_DONE, null))
        }
    }

    @Test
    fun isSearchBar_longMessageWithFlags_returnsFalse() {
        val inputType = text or TYPE_TEXT_VARIATION_LONG_MESSAGE or TYPE_TEXT_FLAG_MULTI_LINE or TYPE_TEXT_FLAG_CAP_SENTENCES
        assertFalse(isSearchBar(inputType, IME_ACTION_NONE, null))
    }

    @Test
    fun isSearchBar_addressHintWithoutSearch_returnsFalse() {
        assertFalse(isSearchBar(text or TYPE_TEXT_VARIATION_EMAIL_ADDRESS, IME_ACTION_NONE, "Email address"))
        assertFalse(isSearchBar(text or TYPE_TEXT_VARIATION_POSTAL_ADDRESS, IME_ACTION_NONE, "Address"))
    }

    @Test
    fun isSearchBar_normalTextField_returnsFalse() {
        assertFalse(isSearchBar(text or TYPE_TEXT_VARIATION_NORMAL, IME_ACTION_DONE, "Message"))
        assertFalse(isSearchBar(0, IME_ACTION_NONE, null))
    }

    @Test
    fun isSearchBar_numberFieldWithUriBit_returnsFalse() {
        assertFalse(isSearchBar(TYPE_CLASS_NUMBER or TYPE_TEXT_VARIATION_URI, IME_ACTION_DONE, null))
    }
}
