// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ContentResolver
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.PersistableBundle
import androidx.test.core.app.ApplicationProvider
import be.scri.helpers.PreferencesHelper
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClipboardMonitorTest {
    private lateinit var context: Context
    private lateinit var clipboard: ClipboardManager
    private lateinit var resolver: ContentResolver
    private lateinit var monitor: ClipboardMonitor
    private val imageUri = Uri.parse("content://clipboard-test/image")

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
        monitor = ClipboardMonitor(context, onImageClip = {}) {}
    }

    @After
    fun tearDown() {
        monitor.release()
    }

    private fun imageClip(mimeType: String): ClipData = ClipData(ClipDescription("Image", arrayOf(mimeType)), ClipData.Item(imageUri))

    @Test
    fun getClipboardImage_prefersConcreteProviderMimeType() {
        val clip = imageClip("image/jpeg")
        every { clipboard.primaryClip } returns clip
        every { resolver.getType(imageUri) } returns "image/png"

        assertEquals(ClipboardImage(imageUri, "image/png", clip.description.timestamp), monitor.currentImage())
    }

    @Test
    fun getClipboardImage_usesConcreteClipMimeTypeWhenProviderReturnsNull() {
        val clip = imageClip("image/webp")
        every { clipboard.primaryClip } returns clip
        every { resolver.getType(imageUri) } returns null

        assertEquals(ClipboardImage(imageUri, "image/webp", clip.description.timestamp), monitor.currentImage())
    }

    @Test
    fun getClipboardImage_rejectsNonImageAndWildcardProviderTypes() {
        every { clipboard.primaryClip } returns imageClip("image/png")
        for (type in listOf("text/plain", "image/*")) {
            every { resolver.getType(imageUri) } returns type
            assertNull(monitor.currentImage())
        }
    }

    @Test
    fun getClipboardImage_rejectsWildcardClipTypeWhenProviderReturnsNull() {
        every { clipboard.primaryClip } returns imageClip("image/*")
        every { resolver.getType(imageUri) } returns null

        assertNull(monitor.currentImage())
    }

    @Test
    fun getClipboardImage_rejectsTextAndNonContentUrisWithoutQueryingProvider() {
        every { clipboard.primaryClip } returns ClipData.newPlainText("Text", "Hello")
        assertNull(monitor.currentImage())

        every { clipboard.primaryClip } returns
            ClipData(ClipDescription("Image", arrayOf("image/png")), ClipData.Item(Uri.parse("file:///image.png")))
        assertNull(monitor.currentImage())
        verify(exactly = 0) { resolver.getType(any()) }
    }

    @Test
    fun getClipboardImage_ignoresSensitiveAndDisabledClipboard() {
        val sensitiveClip = imageClip("image/png")
        sensitiveClip.description.extras =
            PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        every { clipboard.primaryClip } returns sensitiveClip
        assertNull(monitor.currentImage())

        PreferencesHelper.setClipboardEnabled(context, false)
        every { clipboard.primaryClip } returns imageClip("image/png")
        assertNull(monitor.currentImage())
        verify(exactly = 0) { resolver.getType(any()) }
    }

    @Test
    fun getClipboardImage_returnsNullWhenClipboardExpiresOrAccessIsDenied() {
        every { clipboard.primaryClip } returns null
        assertNull(monitor.currentImage())

        every { clipboard.primaryClip } throws SecurityException("Clipboard denied")
        assertNull(monitor.currentImage())
        verify(exactly = 0) { resolver.getType(any()) }
    }

    @Test
    fun getClipboardImage_returnsNullWhenProviderRejectsUri() {
        every { clipboard.primaryClip } returns imageClip("image/png")
        every { resolver.getType(imageUri) } throws SecurityException("Image denied")
        assertNull(monitor.currentImage())

        every { resolver.getType(imageUri) } throws IllegalArgumentException("Invalid URI")
        assertNull(monitor.currentImage())
    }
}
