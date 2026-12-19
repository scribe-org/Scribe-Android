// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers

import android.os.Looper
import be.scri.models.ScribeState
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SuggestionHandlerTest {
    private val ime = mockk<KeyboardIMEContext>(relaxed = true)
    private lateinit var suggestionHandler: SuggestionHandler

    @Before
    fun setUp() {
        every { ime.currentState } returns ScribeState.IDLE
        every { ime.profanity } returns emptySet()
        every { ime.emojiAutoSuggestionEnabled } returns true
        suggestionHandler = SuggestionHandler(ime)
    }

    private fun runPendingTasks() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))

    @Test
    fun processEmojiSuggestions_regularField_looksUpEmojis() {
        every { ime.isSensitiveInput } returns false

        suggestionHandler.processEmojiSuggestions("happy")
        runPendingTasks()

        verify { ime.findEmojisForLastWord(any(), "happy") }
    }

    @Test
    fun processEmojiSuggestions_sensitiveField_doesNothing() {
        every { ime.isSensitiveInput } returns true

        suggestionHandler.processEmojiSuggestions("secret")
        runPendingTasks()

        verify(exactly = 0) { ime.findEmojisForLastWord(any(), any()) }
        verify(exactly = 0) { ime.updateEmojiSuggestion(any(), any()) }
    }

    @Test
    fun processLinguisticSuggestions_sensitiveField_doesNothing() {
        every { ime.isSensitiveInput } returns true

        suggestionHandler.processLinguisticSuggestions("secret")
        runPendingTasks()

        verify(exactly = 0) { ime.findGenderForLastWord(any(), any()) }
        verify(exactly = 0) { ime.updateAutoSuggestText(any(), any(), any(), any()) }
    }

    @Test
    fun processWordSuggestions_sensitiveField_doesNothing() {
        every { ime.isSensitiveInput } returns true

        suggestionHandler.processWordSuggestions("secret")
        runPendingTasks()

        verify(exactly = 0) { ime.getNextWordSuggestions(any(), any()) }
        verify(exactly = 0) { ime.updateAutoSuggestText(any(), any(), any(), any()) }
    }

    @Test
    fun processEmojiSuggestions_fieldBecomesSensitiveBeforeTaskRuns_doesNothing() {
        every { ime.isSensitiveInput } returns false
        suggestionHandler.processEmojiSuggestions("happy")

        every { ime.isSensitiveInput } returns true
        runPendingTasks()

        verify(exactly = 0) { ime.findEmojisForLastWord(any(), any()) }
    }

    @Test
    fun processWordSuggestions_fieldBecomesSensitiveBeforeTaskRuns_doesNothing() {
        every { ime.isSensitiveInput } returns false
        suggestionHandler.processWordSuggestions("happy")

        every { ime.isSensitiveInput } returns true
        runPendingTasks()

        verify(exactly = 0) { ime.getNextWordSuggestions(any(), any()) }
    }
}
