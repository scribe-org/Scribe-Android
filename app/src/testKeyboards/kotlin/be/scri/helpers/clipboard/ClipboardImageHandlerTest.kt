// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import be.scri.databinding.InputMethodViewBinding
import be.scri.helpers.KeyboardIMEContext
import be.scri.helpers.PreferencesHelper
import be.scri.helpers.ui.KeyboardUIManager
import be.scri.models.ScribeState
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClipboardImageHandlerTest {
    private lateinit var context: Context
    private lateinit var clipboard: ClipboardManager
    private lateinit var resolver: ContentResolver
    private lateinit var binding: InputMethodViewBinding
    private lateinit var ime: KeyboardIMEContext
    private lateinit var manager: KeyboardUIManager
    private lateinit var handler: ClipboardHandler
    private lateinit var input: InputConnection
    private var editorChecked = false
    private val imageUri = Uri.parse("content://clipboard-test/image.png")

    @Before
    fun setUp() {
        val application = ApplicationProvider.getApplicationContext<Context>()
        clipboard = mockk(relaxed = true)
        resolver = mockk()
        context =
            object : ContextWrapper(application) {
                override fun getSystemService(name: String): Any? = if (name == CLIPBOARD_SERVICE) clipboard else super.getSystemService(name)

                override fun getContentResolver(): ContentResolver = resolver
            }
        PreferencesHelper.setClipboardEnabled(context, true)
        every { clipboard.primaryClip } returns ClipData(ClipDescription("Image", arrayOf("image/png")), ClipData.Item(imageUri))
        every { resolver.getType(imageUri) } returns "image/png"
        binding = InputMethodViewBinding.inflate(LayoutInflater.from(application))
        val listener = mockk<KeyboardUIManager.KeyboardUIListener>(relaxed = true)
        every { listener.getCurrentKeyboardLayoutXML() } returns R.xml.keys_letters_english
        every { listener.getKeyboardLayoutXML() } returns R.xml.keys_letters_english
        manager = KeyboardUIManager(binding, application, listener)
        ime = mockk(relaxed = true)
        input = mockk(relaxed = true)
        every { input.commitContent(any(), any(), any()) } returns true
        every { ime.imeContext } returns context
        every { ime.binding } returns binding
        every { ime.uiManager } returns manager
        every { ime.isUiManagerInitialized } returns true
        every { ime.currentState } returns ScribeState.IDLE
        every { ime.getInputConnection() } returns input
        handler = ClipboardHandler(ime)
        handler.initClipboardMonitor()
        every { listener.onClipboardSuggestionClicked() } answers { handler.onClipboardSuggestionClicked() }
        every { listener.onClipboardImageSuggestionDismissed() } answers { handler.onClipboardImageSuggestionDismissed() }
    }

    @After
    fun tearDown() {
        handler.release()
    }

    private fun supportedTypes(vararg types: String) {
        every { ime.getEditorInfo() } answers {
            editorChecked = true
            EditorInfo().apply { contentMimeTypes = arrayOf(*types) }
        }
    }

    private fun awaitCondition(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 2000L
        while (!condition() && System.currentTimeMillis() < deadline) {
            shadowOf(context.mainLooper).idle()
            Thread.sleep(10)
        }
        assertTrue("Clipboard lookup did not complete", condition())
    }

    private fun showImage() {
        supportedTypes("image/*")
        handler.startMonitoring()
        awaitCondition { binding.clipboardImageSuggestion.visibility == View.VISIBLE }
    }

    @Test
    fun pasteImage_commitsCorrectMimeTypeAndTemporaryReadPermission() {
        showImage()
        binding.clipboardImageSuggestion.performClick()

        val content = slot<InputContentInfo>()
        verify(exactly = 1) { input.finishComposingText() }
        verify(exactly = 1) {
            input.commitContent(capture(content), InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
        }
        assertEquals(imageUri, content.captured.contentUri)
        assertEquals("image/png", content.captured.description.getMimeType(0))
        assertEquals(View.GONE, binding.clipboardImageSuggestion.visibility)
        assertFalse(handler.hasNewClip)
    }

    @Test
    fun pastedImage_isSkippedOnReopenUntilCopiedAgain() {
        showImage()
        binding.clipboardImageSuggestion.performClick()
        handler.stopMonitoring()
        handler.startMonitoring()
        shadowOf(context.mainLooper).idle()
        verify(exactly = 2) { resolver.getType(imageUri) }
        assertEquals(View.GONE, binding.clipboardImageSuggestion.visibility)

        val description = mockk<ClipDescription>(relaxed = true)
        every { description.timestamp } returns 1234L
        every { description.extras } returns null
        every { clipboard.primaryClip } returns ClipData(description, ClipData.Item(imageUri))
        showImage()
        assertTrue(handler.hasNewClip)
    }

    @Test
    fun dismissedImage_isSkippedOnReopen() {
        showImage()
        handler.hideClipboardSuggestionChip()
        handler.stopMonitoring()
        handler.startMonitoring()
        shadowOf(context.mainLooper).idle()

        verify(exactly = 1) { resolver.getType(imageUri) }
        assertEquals(View.GONE, binding.clipboardImageSuggestion.visibility)
    }

    @Test
    fun closingKeyboardWithoutPasting_preservesSuggestion() {
        showImage()
        handler.stopMonitoring()
        showImage()
        assertTrue(handler.hasNewClip)
    }

    @Test
    fun failedPaste_allowsRetryOnReopen() {
        showImage()
        every { input.commitContent(any(), any(), any()) } returns false
        binding.clipboardImageSuggestion.performClick()
        assertPasteFailed()
        handler.stopMonitoring()
        showImage()
        assertTrue(handler.hasNewClip)
    }

    @Test
    fun imageLookup_resolvesProviderMimeTypeOffMainThread() {
        var resolvedOnMainThread = true
        every { resolver.getType(imageUri) } answers {
            resolvedOnMainThread = Looper.myLooper() == Looper.getMainLooper()
            "image/png"
        }

        showImage()

        assertFalse(resolvedOnMainThread)
    }

    @Test
    fun imageLookup_discardsImageIfClipboardExpiresDuringLookup() {
        val clip = ClipData(ClipDescription("Image", arrayOf("image/png")), ClipData.Item(imageUri))
        var clipboardReads = 0
        every { clipboard.primaryClip } answers {
            clipboardReads++
            if (clipboardReads == 1) clip else null
        }
        supportedTypes("image/png")
        handler.startMonitoring()
        awaitCondition { clipboardReads >= 2 }

        assertEquals(View.GONE, binding.clipboardImageSuggestion.visibility)
        assertFalse(handler.hasNewClip)
    }

    @Test
    fun canPasteImage_rejectsIncompatibleAndMissingEditorMimeTypes() {
        supportedTypes("image/jpeg")
        handler.startMonitoring()
        awaitCondition { editorChecked }
        assertEquals(View.GONE, binding.clipboardImageSuggestion.visibility)

        editorChecked = false
        supportedTypes()
        handler.startMonitoring()
        awaitCondition { editorChecked }
        assertEquals(View.GONE, binding.clipboardImageSuggestion.visibility)
        verify(exactly = 0) { input.commitContent(any(), any(), any()) }
    }

    @Test
    fun pasteImage_rechecksEditorMimeTypesBeforeCommitting() {
        showImage()
        supportedTypes("image/jpeg")
        binding.clipboardImageSuggestion.performClick()

        assertPasteFailed()
        verify(exactly = 0) { input.commitContent(any(), any(), any()) }
    }

    @Test
    fun pasteImage_doesNotCommitExpiredClipEvenBeforeListenerRuns() {
        showImage()
        every { clipboard.primaryClip } returns null
        binding.clipboardImageSuggestion.performClick()

        assertPasteFailed()
        verify(exactly = 0) { input.commitContent(any(), any(), any()) }
    }

    @Test
    fun pasteImage_doesNotCommitReplacedClipEvenBeforeListenerRuns() {
        showImage()
        every { clipboard.primaryClip } returns ClipData.newPlainText("Text", "New clipboard content")
        binding.clipboardImageSuggestion.performClick()

        assertPasteFailed()
        verify(exactly = 0) { input.commitContent(any(), any(), any()) }
    }

    @Test
    fun pasteImage_doesNotCommitWhenProviderPermissionIsRevoked() {
        showImage()
        every { resolver.getType(imageUri) } throws SecurityException("Image denied")
        binding.clipboardImageSuggestion.performClick()

        assertPasteFailed()
        verify(exactly = 0) { input.commitContent(any(), any(), any()) }
    }

    @Test
    fun pasteImage_handlesSecurityExceptionFromEditor() {
        showImage()
        every { input.commitContent(any(), any(), any()) } throws SecurityException("Paste denied")
        binding.clipboardImageSuggestion.performClick()

        assertPasteFailed()
        verify(exactly = 1) { input.commitContent(any(), any(), any()) }
    }

    @Test
    fun idleSuggestionUpdate_dismissesImageBeforeChangingButtonVisibility() {
        binding.commandOptionsBar.visibility = View.VISIBLE
        binding.pluralBtn.visibility = View.VISIBLE
        showImage()
        assertEquals(View.INVISIBLE, binding.pluralBtn.visibility)

        manager.updateButtonVisibility(ScribeState.IDLE, true, mutableListOf("😀"))

        assertEquals(View.GONE, binding.clipboardImageSuggestion.visibility)
        assertFalse(handler.hasNewClip)
        assertEquals(View.VISIBLE, binding.emojiBtnPhone1.visibility)
        assertEquals(View.INVISIBLE, binding.pluralBtn.visibility)
        handler.hideClipboardSuggestionChip()
        assertEquals(View.INVISIBLE, binding.pluralBtn.visibility)
    }

    private fun assertPasteFailed() {
        assertEquals(context.getString(R.string.i18n_app_clipboard_image_paste_failed), ShadowToast.getTextOfLatestToast())
        assertEquals(View.GONE, binding.clipboardImageSuggestion.visibility)
        assertFalse(handler.hasNewClip)
    }
}
