// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers

import android.os.Handler
import be.scri.models.ScribeState
import io.mockk.MockKAnnotations
import io.mockk.every
import io.mockk.impl.annotations.MockK
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.Executor

class AutocompletionHandlerTest {
    private lateinit var handler: Handler

    @MockK(relaxed = true)
    private lateinit var ime: KeyboardIMEContext
    private lateinit var autocompletionHandler: AutocompletionHandler

    @BeforeEach
    fun setUp() {
        MockKAnnotations.init(this)
        handler = mockk<Handler>(relaxed = true)
        every { handler.post(any()) } answers {
            firstArg<Runnable>().run()
            true
        }
        every { ime.decideAutocompleteStrip(any()) } returns null
        autocompletionHandler =
            AutocompletionHandler(
                ime = ime,
                handler = handler,
                lookupExecutor = Executor { it.run() },
            )
    }

    @Test
    fun buildCompletions_completionsMatchTypedWord_emptyResponse() {
        val typedWord = "word"
        val completions = listOf("word", "word")

        val result = AutocompletionHandler.buildCompletions(typedWord, completions)

        assertTrue(result.isEmpty())
    }

    @Test
    fun buildCompletions_completionsContainTypedWord_removesIt() {
        val typedWord = "word"
        val completions = listOf("word", "wordy")

        val result = AutocompletionHandler.buildCompletions(typedWord, completions)

        assertTrue(result.size == 1)
        assertTrue(result[0] == "wordy")
    }

    @Test
    fun buildCompletions_completionsContainManyMore_returnsOnlyTwo() {
        val typedWord = "word"
        val completions = List(10) { "word$it" }

        val result = AutocompletionHandler.buildCompletions(typedWord, completions)

        assertTrue(result.size == 2)
        assertTrue(result[0] == "word0")
        assertTrue(result[1] == "word1")
    }

    @Test
    fun processAutocomplete_emptyWord_clearsAutocomplete() {
        every { ime.currentState } returns ScribeState.IDLE

        autocompletionHandler.processAutocomplete("")

        verify { ime.clearAutocomplete() }
    }

    @Test
    fun processAutocomplete_inWrongState_clearsAutocomplete() {
        every { ime.currentState } returns ScribeState.PLURAL

        autocompletionHandler.processAutocomplete("word")

        verify { ime.clearAutocomplete() }
    }

    @Test
    fun processAutocomplete_sensitiveField_showsNothingAndSkipsLookup() {
        every { ime.currentState } returns ScribeState.IDLE
        every { ime.isSensitiveInput } returns true

        autocompletionHandler.processAutocomplete("secret")

        verify { ime.clearAutocomplete() }
        verify(exactly = 0) { ime.updateTypedWordSuggestion(any()) }
        verify(exactly = 0) { handler.postDelayed(any<Runnable>(), any()) }
        verify(exactly = 0) { ime.getAutocompletions(any(), any(), any()) }
    }

    @Test
    fun processAutocomplete_withWord_updatesTypedWordSuggestion() {
        val runnableSlot = slot<Runnable>()
        every { handler.postDelayed(capture(runnableSlot), any()) } returns true

        every { ime.currentState } returns ScribeState.IDLE

        val currentWord = "word"
        autocompletionHandler.processAutocomplete(currentWord)

        runnableSlot.captured.run()
        verify { ime.updateTypedWordSuggestion(currentWord) }
    }

    @Test
    fun processAutocomplete_withWord_updatesAutocompleteCompletions() {
        val runnableSlot = slot<Runnable>()
        every { handler.postDelayed(capture(runnableSlot), any()) } returns true

        every { ime.currentState } returns ScribeState.IDLE

        val currentWord = "word"
        autocompletionHandler.processAutocomplete(currentWord)

        runnableSlot.captured.run()

        verify { ime.updateAutocompleteCompletions(any()) }
    }

    @Test
    fun processAutocomplete_calledMultipleTimes_removesPreviousCallbacks() {
        every { ime.currentState } returns ScribeState.IDLE

        autocompletionHandler.processAutocomplete("first")

        autocompletionHandler.processAutocomplete("second")

        verify(exactly = 1) { handler.removeCallbacks(any<Runnable>()) }
    }

    @Test
    fun processAutocomplete_staleLookup_isDiscardedBySequenceNumber() {
        val queued = mutableListOf<Runnable>()
        val manualExecutor = Executor { queued.add(it) }
        val delayedSlots = mutableListOf<Runnable>()
        every { handler.postDelayed(capture(delayedSlots), any()) } returns true
        every { ime.currentState } returns ScribeState.IDLE
        every { ime.getAutocompletions("first", any(), any()) } returns listOf("firstly")
        every { ime.getAutocompletions("second", any(), any()) } returns listOf("secondly")

        val asyncHandler = AutocompletionHandler(ime, handler, lookupExecutor = manualExecutor)
        asyncHandler.processAutocomplete("first")
        delayedSlots[0].run() // enqueues "first" lookup on background executor

        asyncHandler.processAutocomplete("second") // increments sequence number
        delayedSlots[1].run() // enqueues "second" lookup on background executor

        queued[0].run() // stale "first" lookup must be discarded
        verify(exactly = 0) { ime.updateAutocompleteCompletions(listOf("firstly"), any()) }

        queued[1].run() // current "second" lookup must apply
        verify(exactly = 1) { ime.updateAutocompleteCompletions(listOf("secondly"), any()) }
    }

    @Test
    fun clearAutocomplete_cancelsPendingTaskAndClearsIme() {
        every { ime.currentState } returns ScribeState.IDLE

        autocompletionHandler.processAutocomplete("word")

        autocompletionHandler.clearAutocomplete()

        verify { handler.removeCallbacks(any<Runnable>()) }
        verify { ime.clearAutocomplete() }
    }

    @Test
    fun processAutocomplete_stateChangesBeforeRunnableExecutes_abortsExecution() {
        val runnableSlot = slot<Runnable>()
        every { handler.postDelayed(capture(runnableSlot), any()) } returns true

        every { ime.currentState } returns ScribeState.IDLE
        autocompletionHandler.processAutocomplete("word")

        every { ime.currentState } returns ScribeState.PLURAL

        runnableSlot.captured.run()

        verify(exactly = 0) { ime.getAutocompletions(any(), any(), any()) }
        verify(exactly = 0) { ime.updateAutocompleteCompletions(any()) }
    }

    @Test
    fun processAutocomplete_whenPrefixMatchesProfanity_doesNotBlockCompletions() {
        val runnableSlot = slot<Runnable>()
        every { handler.postDelayed(capture(runnableSlot), any()) } returns true
        every { ime.currentState } returns ScribeState.IDLE
        every { ime.profanity } returns setOf("hell")
        every { ime.getPreviousWordBeforeCursor() } returns null
        every { ime.getAutocompletions("hell", null, any()) } returns listOf("hello", "helmet")

        autocompletionHandler.processAutocomplete("hell")

        verify { ime.updateTypedWordSuggestion("hell") }

        runnableSlot.captured.run()

        verify { ime.getAutocompletions("hell", null, any()) }
        verify { ime.updateAutocompleteCompletions(listOf("hello", "helmet")) }
    }

    @Test
    fun clearAutocompleteIfActive_whenActive_clearsIme() {
        every { ime.currentState } returns ScribeState.IDLE
        autocompletionHandler.processAutocomplete("word")

        autocompletionHandler.clearAutocompleteIfActive()

        verify { ime.clearAutocomplete() }
    }

    @Test
    fun clearAutocompleteIfActive_whenMarkedInactive_doesNotClearIme() {
        every { ime.currentState } returns ScribeState.IDLE
        autocompletionHandler.processAutocomplete("word")
        autocompletionHandler.markAutocompleteInactive()

        autocompletionHandler.clearAutocompleteIfActive()

        verify(exactly = 0) { ime.clearAutocomplete() }
    }

    @Test
    fun processAutocomplete_fieldBecomesSensitiveBeforeRunnableExecutes_abortsLookup() {
        val runnableSlot = slot<Runnable>()
        every { handler.postDelayed(capture(runnableSlot), any()) } returns true
        every { ime.currentState } returns ScribeState.IDLE
        every { ime.isSensitiveInput } returns false
        autocompletionHandler.processAutocomplete("word")

        every { ime.isSensitiveInput } returns true
        runnableSlot.captured.run()

        verify(exactly = 0) { ime.getAutocompletions(any(), any(), any()) }
        verify(exactly = 0) { ime.updateAutocompleteCompletions(any()) }
    }
}
