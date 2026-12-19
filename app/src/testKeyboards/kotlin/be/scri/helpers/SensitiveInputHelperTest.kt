// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.text.InputType.TYPE_CLASS_NUMBER
import android.text.InputType.TYPE_CLASS_PHONE
import android.text.InputType.TYPE_CLASS_TEXT
import android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
import android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
import android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
import android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
import android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
import android.text.InputType.TYPE_TEXT_VARIATION_URI
import android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
import android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
import be.scri.helpers.SensitiveInputHelper.isSensitiveInput
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitiveInputHelperTest {
    @Test
    fun isSensitiveInput_textPasswordVariations_returnsTrue() {
        assertTrue(isSensitiveInput(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_PASSWORD))
        assertTrue(isSensitiveInput(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_WEB_PASSWORD))
        assertTrue(isSensitiveInput(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_VISIBLE_PASSWORD))
    }

    @Test
    fun isSensitiveInput_numberPassword_returnsTrue() {
        assertTrue(isSensitiveInput(TYPE_CLASS_NUMBER or TYPE_NUMBER_VARIATION_PASSWORD))
    }

    @Test
    fun isSensitiveInput_noSuggestionsFlag_returnsTrue() {
        assertTrue(isSensitiveInput(TYPE_CLASS_TEXT or TYPE_TEXT_FLAG_NO_SUGGESTIONS))
    }

    @Test
    fun isSensitiveInput_regularFields_returnsFalse() {
        assertFalse(isSensitiveInput(TYPE_CLASS_TEXT))
        assertFalse(isSensitiveInput(TYPE_CLASS_TEXT or TYPE_TEXT_FLAG_CAP_SENTENCES))
        assertFalse(isSensitiveInput(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_EMAIL_ADDRESS))
        assertFalse(isSensitiveInput(TYPE_CLASS_TEXT or TYPE_TEXT_VARIATION_URI))
        assertFalse(isSensitiveInput(TYPE_CLASS_NUMBER))
        assertFalse(isSensitiveInput(TYPE_CLASS_PHONE))
    }

    @Test
    fun isSensitiveInput_passwordVariationValueOnNonTextClass_returnsFalse() {
        // Variations only have meaning within their class, so a text variation value on a phone field is not a password.
        assertFalse(isSensitiveInput(TYPE_CLASS_PHONE or TYPE_TEXT_VARIATION_PASSWORD))
    }
}
