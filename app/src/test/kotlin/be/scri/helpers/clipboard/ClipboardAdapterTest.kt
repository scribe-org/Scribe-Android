// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.clipboard

import android.content.Context
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowApplication

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClipboardAdapterTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun longPress_unpinnedItem_showsPopupWithPinFirst() {
        val item = ClipboardItem(id = 1L, text = "hello", timestamp = 1000L, isPinned = false)
        val adapter =
            ClipboardAdapter(
                items = listOf(item),
                onItemClick = {},
                onItemDelete = {},
                onItemPinToggle = {},
            )
        val parent = FrameLayout(context)
        val holder = adapter.onCreateViewHolder(parent, ClipboardAdapter.VIEW_TYPE_CLIP)
        adapter.onBindViewHolder(holder, 1)

        val handled = holder.itemView.performLongClick()
        assertTrue(handled)

        val popup = ShadowApplication.getInstance().latestPopupWindow
        assertNotNull(popup)
        val pinLabel = popup!!.contentView.findViewById<TextView>(R.id.clipboard_popup_pin)
        assertEquals(context.getString(R.string.i18n_app_clipboard_pin), pinLabel.text.toString())
        assertNotNull(pinLabel.compoundDrawablesRelative[0])
        val deleteLabel = popup.contentView.findViewById<TextView>(R.id.clipboard_popup_delete)
        assertNotNull(deleteLabel.compoundDrawablesRelative[0])
        popup.dismiss()
    }

    @Test
    fun longPress_pinnedItem_showsPopupWithUnpinFirst() {
        val item = ClipboardItem(id = 2L, text = "pinned", timestamp = 1000L, isPinned = true)
        val adapter =
            ClipboardAdapter(
                items = listOf(item),
                onItemClick = {},
                onItemDelete = {},
                onItemPinToggle = {},
            )
        val parent = FrameLayout(context)
        val holder = adapter.onCreateViewHolder(parent, ClipboardAdapter.VIEW_TYPE_CLIP)
        adapter.onBindViewHolder(holder, 1)

        val handled = holder.itemView.performLongClick()
        assertTrue(handled)

        val popup = ShadowApplication.getInstance().latestPopupWindow
        assertNotNull(popup)
        val pinLabel = popup!!.contentView.findViewById<TextView>(R.id.clipboard_popup_pin)
        assertEquals(context.getString(R.string.i18n_app_clipboard_unpin), pinLabel.text.toString())
        popup.dismiss()
    }
}
