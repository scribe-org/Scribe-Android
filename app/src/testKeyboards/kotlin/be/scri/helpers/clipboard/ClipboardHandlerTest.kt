// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.clipboard

import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.InputConnection
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import be.scri.R
import be.scri.databinding.InputMethodViewBinding
import be.scri.helpers.KeyboardIMEContext
import be.scri.helpers.PreferencesHelper
import be.scri.helpers.ui.KeyboardUIManager
import be.scri.helpers.ui.KeyboardUIManager.KeyboardUIListener
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClipboardHandlerTest {
    private lateinit var context: Context
    private lateinit var binding: InputMethodViewBinding
    private lateinit var uiManager: KeyboardUIManager
    private lateinit var database: ClipboardDatabase
    private lateinit var repository: ClipboardRepository
    private lateinit var ime: KeyboardIMEContext
    private lateinit var handler: ClipboardHandler

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val prefs = context.getSharedPreferences(PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE)
        prefs
            .edit()
            .clear()
            .commit()
        binding = InputMethodViewBinding.inflate(LayoutInflater.from(context))

        val listener = mockk<KeyboardUIListener>(relaxed = true)
        every { listener.getKeyboardLayoutXML() } returns be.scri.R.xml.keys_letters_english
        every { listener.getCurrentKeyboardLayoutXML() } returns be.scri.R.xml.keys_letters_english
        every { listener.onKeyboardActionListener() } returns mockk()
        uiManager = KeyboardUIManager(binding, context, listener)

        database =
            Room
                .inMemoryDatabaseBuilder(context, ClipboardDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        repository = ClipboardRepository(context, database.clipboardDao())

        ime = mockk(relaxed = true)
        every { ime.imeContext } returns context
        every { ime.binding } returns binding
        every { ime.uiManager } returns uiManager
        every { ime.isUiManagerInitialized } returns true

        handler = ClipboardHandler(ime, repository)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun awaitCondition(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 2000L
        while (!condition() && System.currentTimeMillis() < deadline) {
            shadowOf(context.mainLooper).idle()
            Thread.sleep(20)
        }
        shadowOf(context.mainLooper).idle()
    }

    @Test
    fun openClipboardPanel_whenEnabled_seedsAndShowsDefaultClipsWithoutEmptyState() {
        PreferencesHelper.setClipboardEnabled(context, true)

        handler.openClipboardPanel()
        awaitCondition { (binding.clipboardItemsList.adapter?.itemCount ?: 0) == 5 }

        assertEquals(5, binding.clipboardItemsList.adapter?.itemCount)
        assertEquals(
            ClipboardAdapter.VIEW_TYPE_HEADER,
            binding.clipboardItemsList.adapter?.getItemViewType(0),
        )
        assertTrue(binding.clipboardItemsList.layoutManager is StaggeredGridLayoutManager)
        assertEquals(View.VISIBLE, binding.clipboardItemsList.visibility)
        assertEquals(View.GONE, binding.clipboardEmptyText.visibility)
        assertTrue(PreferencesHelper.getIsClipboardDefaultsSeeded(context))
    }

    @Test
    fun openClipboardPanel_whenDisabled_doesNotSeedAndShowsOffState() {
        PreferencesHelper.setClipboardEnabled(context, false)

        handler.openClipboardPanel()
        shadowOf(context.mainLooper).idle()

        assertEquals(View.VISIBLE, binding.clipboardOffState.visibility)
        assertEquals(View.GONE, binding.clipboardItemsList.visibility)
        assertFalse(PreferencesHelper.getIsClipboardDefaultsSeeded(context))
        runBlocking {
            assertTrue(repository.getAllItems().isEmpty())
        }
    }

    @Test
    fun clearAll_afterSeeding_keepsPinnedTipsAndDeletesUnpinnedWithoutReseeding() {
        PreferencesHelper.setClipboardEnabled(context, true)

        runBlocking {
            repository.insertItem("Recent copied item")
        }

        handler.openClipboardPanel()
        // Recent header (0) + Recent item (1) + Tips header (2) + 4 tips (3..6) = 7 items.
        awaitCondition { (binding.clipboardItemsList.adapter?.itemCount ?: 0) == 7 }

        binding.clipboardClearAll.performClick()
        // Only Tips header (0) + 4 pinned tips (1..4) remain = 5 items.
        awaitCondition { (binding.clipboardItemsList.adapter?.itemCount ?: 0) == 5 }

        assertEquals(5, binding.clipboardItemsList.adapter?.itemCount)
        assertEquals(View.VISIBLE, binding.clipboardItemsList.visibility)
        assertEquals(View.GONE, binding.clipboardEmptyText.visibility)
        assertTrue(PreferencesHelper.getIsClipboardDefaultsSeeded(context))
        runBlocking {
            val remaining = repository.getAllItems()
            assertEquals(4, remaining.size)
            assertTrue(remaining.all { it.isPinned && it.tipKey != null })
        }
    }

    @Test
    fun disableThenEnable_afterSeeding_doesNotReseed() {
        PreferencesHelper.setClipboardEnabled(context, true)

        handler.openClipboardPanel()
        awaitCondition { (binding.clipboardItemsList.adapter?.itemCount ?: 0) == 5 }

        handler.setClipboardFeatureEnabled(false)
        awaitCondition {
            runBlocking { repository.getAllItems().isEmpty() }
        }
        assertEquals(View.VISIBLE, binding.clipboardOffState.visibility)

        handler.setClipboardFeatureEnabled(true)
        awaitCondition { binding.clipboardEmptyText.visibility == View.VISIBLE }

        assertEquals(0, binding.clipboardItemsList.adapter?.itemCount)
        assertTrue(PreferencesHelper.getIsClipboardDefaultsSeeded(context))
    }

    @Test
    fun clipboardAdapter_pinnedTipCards_renderInLightAndDarkModeWithinMaxLines() {
        val prefs = context.getSharedPreferences(PreferencesHelper.SCRIBE_PREFS, Context.MODE_PRIVATE)
        val tips =
            listOf(
                ClipboardItem(
                    id = 1,
                    text = context.getString(R.string.i18n_app_keyboard_clipboard_tip_copied),
                    isPinned = true,
                    tipKey = ClipboardTips.KEY_COPIED,
                ),
                ClipboardItem(
                    id = 2,
                    text = context.getString(R.string.i18n_app_keyboard_clipboard_tip_tap),
                    isPinned = true,
                    tipKey = ClipboardTips.KEY_TAP,
                ),
                ClipboardItem(
                    id = 3,
                    text = context.getString(R.string.i18n_app_keyboard_clipboard_tip_long_press),
                    isPinned = true,
                    tipKey = ClipboardTips.KEY_LONG_PRESS,
                ),
                ClipboardItem(
                    id = 4,
                    text = context.getString(R.string.i18n_app_keyboard_clipboard_tip_expiry),
                    isPinned = true,
                    tipKey = ClipboardTips.KEY_EXPIRY,
                ),
            )
        val adapter =
            ClipboardAdapter(
                items = tips,
                onItemClick = {},
                onItemDelete = {},
                onItemPinToggle = {},
            )
        binding.clipboardItemsList.layoutManager = StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL)

        assertEquals(5, adapter.itemCount)
        assertEquals(ClipboardAdapter.VIEW_TYPE_HEADER, adapter.getItemViewType(0))

        // Verify light mode card binding
        prefs
            .edit()
            .putBoolean("dark_mode", false)
            .putBoolean("last_system_dark_mode", false)
            .commit()
        val lightHolder =
            adapter.onCreateViewHolder(
                binding.clipboardItemsList,
                ClipboardAdapter.VIEW_TYPE_CLIP,
            ) as ClipboardAdapter.ViewHolder
        adapter.onBindViewHolder(lightHolder, 4)
        assertEquals(View.VISIBLE, lightHolder.pinnedBadge.visibility)
        assertEquals(Color.BLACK, lightHolder.clipText.currentTextColor)
        assertEquals(5, lightHolder.clipText.maxLines)

        // Verify dark mode card binding
        prefs
            .edit()
            .putBoolean("dark_mode", true)
            .putBoolean("last_system_dark_mode", false)
            .commit()
        val darkHolder =
            adapter.onCreateViewHolder(
                binding.clipboardItemsList,
                ClipboardAdapter.VIEW_TYPE_CLIP,
            ) as ClipboardAdapter.ViewHolder
        adapter.onBindViewHolder(darkHolder, 4)
        assertEquals(View.VISIBLE, darkHolder.pinnedBadge.visibility)
        assertEquals(Color.WHITE, darkHolder.clipText.currentTextColor)

        // Verify all 4 tips fit cleanly without truncation at phone card width (~148dp inner width)
        val density = context.resources.displayMetrics.density
        val cardWidthPx = (164 * density).toInt()
        (1..tips.size).forEach { position ->
            val holder =
                adapter.onCreateViewHolder(
                    binding.clipboardItemsList,
                    ClipboardAdapter.VIEW_TYPE_CLIP,
                )
            adapter.onBindViewHolder(holder, position)
            holder.itemView.measure(
                View.MeasureSpec.makeMeasureSpec(cardWidthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            )
            holder.itemView.layout(0, 0, holder.itemView.measuredWidth, holder.itemView.measuredHeight)
            val clipTextView = holder.itemView.findViewById<TextView>(R.id.clip_text)
            val badge = holder.itemView.findViewById<ImageView>(R.id.pinned_badge)
            assertEquals(View.VISIBLE, badge.visibility)
            assertTrue(
                "Tip $position line count was ${clipTextView.lineCount}",
                clipTextView.lineCount in 1..clipTextView.maxLines,
            )
        }
    }

    @Test
    fun clipboardAdapter_segregatesRecentPinnedAndTipsWithFullSpanHeaders() {
        val tip1 = context.getString(R.string.i18n_app_keyboard_clipboard_tip_copied)
        val tip2 = context.getString(R.string.i18n_app_keyboard_clipboard_tip_tap)
        val items =
            listOf(
                ClipboardItem(id = 1, text = tip1, isPinned = true, tipKey = ClipboardTips.KEY_COPIED),
                ClipboardItem(id = 2, text = tip2, isPinned = true, tipKey = ClipboardTips.KEY_TAP),
                ClipboardItem(id = 3, text = "Saved note", isPinned = true, tipKey = null),
                ClipboardItem(id = 4, text = "Sisudus", isPinned = false, tipKey = null),
                ClipboardItem(id = 5, text = "S", isPinned = false, tipKey = null),
            )

        val adapter =
            ClipboardAdapter(
                items = items,
                onItemClick = {},
                onItemDelete = {},
                onItemPinToggle = {},
                sectionTitles =
                    ClipboardSectionTitles(
                        recent = "Recent",
                        pinned = "Pinned",
                        tips = "Tips",
                    ),
            )
        binding.clipboardItemsList.layoutManager = StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL)

        // Expected layout: Recent header (0), Sisudus (1), S (2), Pinned header (3), Saved note (4), Tips header (5), tip1 (6), tip2 (7)
        assertEquals(8, adapter.itemCount)

        listOf(0 to "Recent", 3 to "Pinned", 5 to "Tips").forEach { (position, expectedTitle) ->
            assertEquals(ClipboardAdapter.VIEW_TYPE_HEADER, adapter.getItemViewType(position))
            val headerHolder =
                adapter.onCreateViewHolder(
                    binding.clipboardItemsList,
                    ClipboardAdapter.VIEW_TYPE_HEADER,
                ) as ClipboardAdapter.HeaderViewHolder
            adapter.onBindViewHolder(headerHolder, position)
            assertEquals(expectedTitle, headerHolder.titleText.text.toString())
            val params = headerHolder.itemView.layoutParams as StaggeredGridLayoutManager.LayoutParams
            assertTrue("Header $expectedTitle should span full width", params.isFullSpan)
        }

        val firstRecentHolder =
            adapter.onCreateViewHolder(
                binding.clipboardItemsList,
                ClipboardAdapter.VIEW_TYPE_CLIP,
            ) as ClipboardAdapter.ViewHolder
        adapter.onBindViewHolder(firstRecentHolder, 1)
        assertEquals("Sisudus", firstRecentHolder.clipText.text.toString())
        assertEquals(View.GONE, firstRecentHolder.pinnedBadge.visibility)
    }

    @Test
    fun unpinningTip_movesItFromTipsToRecent() {
        val tip1 = context.getString(R.string.i18n_app_keyboard_clipboard_tip_copied)
        val tip2 = context.getString(R.string.i18n_app_keyboard_clipboard_tip_tap)
        val adapter =
            ClipboardAdapter(
                items =
                    listOf(
                        ClipboardItem(id = 1, text = tip1, isPinned = true, tipKey = ClipboardTips.KEY_COPIED),
                        ClipboardItem(id = 2, text = tip2, isPinned = true, tipKey = ClipboardTips.KEY_TAP),
                    ),
                onItemClick = {},
                onItemDelete = {},
                onItemPinToggle = {},
                sectionTitles =
                    ClipboardSectionTitles(
                        recent = "Recent",
                        pinned = "Pinned",
                        tips = "Tips",
                    ),
            )
        binding.clipboardItemsList.layoutManager = StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL)

        // Initially: Tips header (0), tip1 (1), tip2 (2).
        assertEquals(3, adapter.itemCount)

        // Unpin tip1 while keeping tipKey set: it must move to Recent, leaving tip2 under Tips.
        adapter.updateItems(
            listOf(
                ClipboardItem(id = 2, text = tip2, isPinned = true, tipKey = ClipboardTips.KEY_TAP),
                ClipboardItem(id = 1, text = tip1, isPinned = false, tipKey = ClipboardTips.KEY_COPIED),
            ),
        )

        // Expected layout: Recent header (0), tip1 (1), Tips header (2), tip2 (3).
        assertEquals(4, adapter.itemCount)
        assertEquals(ClipboardAdapter.VIEW_TYPE_HEADER, adapter.getItemViewType(0))
        assertEquals(ClipboardAdapter.VIEW_TYPE_CLIP, adapter.getItemViewType(1))
        assertEquals(ClipboardAdapter.VIEW_TYPE_HEADER, adapter.getItemViewType(2))
        assertEquals(ClipboardAdapter.VIEW_TYPE_CLIP, adapter.getItemViewType(3))

        val recentHeader =
            adapter.onCreateViewHolder(
                binding.clipboardItemsList,
                ClipboardAdapter.VIEW_TYPE_HEADER,
            ) as ClipboardAdapter.HeaderViewHolder
        adapter.onBindViewHolder(recentHeader, 0)
        assertEquals("Recent", recentHeader.titleText.text.toString())

        val recentClip =
            adapter.onCreateViewHolder(
                binding.clipboardItemsList,
                ClipboardAdapter.VIEW_TYPE_CLIP,
            ) as ClipboardAdapter.ViewHolder
        adapter.onBindViewHolder(recentClip, 1)
        assertEquals(tip1, recentClip.clipText.text.toString())
        assertEquals(View.GONE, recentClip.pinnedBadge.visibility)

        val tipsHeader =
            adapter.onCreateViewHolder(
                binding.clipboardItemsList,
                ClipboardAdapter.VIEW_TYPE_HEADER,
            ) as ClipboardAdapter.HeaderViewHolder
        adapter.onBindViewHolder(tipsHeader, 2)
        assertEquals("Tips", tipsHeader.titleText.text.toString())

        val remainingTip =
            adapter.onCreateViewHolder(
                binding.clipboardItemsList,
                ClipboardAdapter.VIEW_TYPE_CLIP,
            ) as ClipboardAdapter.ViewHolder
        adapter.onBindViewHolder(remainingTip, 3)
        assertEquals(tip2, remainingTip.clipText.text.toString())
        assertEquals(View.VISIBLE, remainingTip.pinnedBadge.visibility)
    }

    @Test
    fun clipboardAdapter_displaysCurrentLocaleTipTextEvenWhenStoredTextIsStale() {
        val staleTip =
            ClipboardItem(
                id = 1,
                text = "Texte copié obsolète",
                isPinned = true,
                tipKey = ClipboardTips.KEY_COPIED,
            )
        val adapter =
            ClipboardAdapter(
                items = listOf(staleTip),
                onItemClick = {},
                onItemDelete = {},
                onItemPinToggle = {},
            )
        binding.clipboardItemsList.layoutManager = StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL)

        val clipHolder =
            adapter.onCreateViewHolder(
                binding.clipboardItemsList,
                ClipboardAdapter.VIEW_TYPE_CLIP,
            ) as ClipboardAdapter.ViewHolder
        adapter.onBindViewHolder(clipHolder, 1)

        assertEquals(
            context.getString(R.string.i18n_app_keyboard_clipboard_tip_copied),
            clipHolder.clipText.text.toString(),
        )
    }

    @Test
    fun clickingTipWithStaleStoredText_commitsResolvedCurrentLocaleText() {
        PreferencesHelper.setClipboardEnabled(context, true)
        PreferencesHelper.setClipboardDefaultsSeeded(context, true)
        val inputConnection = mockk<InputConnection>(relaxed = true)
        every { ime.getInputConnection() } returns inputConnection

        runBlocking {
            database.clipboardDao().insert(
                ClipboardItem(
                    text = "Texte copié obsolète",
                    isPinned = true,
                    tipKey = ClipboardTips.KEY_COPIED,
                ),
            )
        }

        handler.openClipboardPanel()
        awaitCondition { (binding.clipboardItemsList.adapter?.itemCount ?: 0) == 2 }

        val adapter = binding.clipboardItemsList.adapter as ClipboardAdapter
        val clipHolder =
            adapter.onCreateViewHolder(
                binding.clipboardItemsList,
                ClipboardAdapter.VIEW_TYPE_CLIP,
            ) as ClipboardAdapter.ViewHolder
        adapter.onBindViewHolder(clipHolder, 1)
        clipHolder.itemView.performClick()

        verify {
            inputConnection.commitText(
                context.getString(R.string.i18n_app_keyboard_clipboard_tip_copied),
                1,
            )
        }
    }
}
