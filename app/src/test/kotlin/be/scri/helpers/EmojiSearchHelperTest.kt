// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EmojiSearchHelperTest {
    private val sampleKeywords =
        mapOf(
            "cat" to listOf("🐱", "🐈"),
            "caterpillar" to listOf("🐛"),
            "tomcat" to listOf("🐈‍⬛"),
            "happy" to listOf("😀", "😊"),
            "heart" to listOf("❤️"),
        )

    private val supported = setOf("🐱", "🐈", "🐛", "🐈‍⬛", "😀", "😊", "❤️", "🔥")

    @Test
    fun `blank query returns supported recent emojis without duplicates`() {
        val result =
            EmojiSearchHelper.searchEmojis(
                query = "   ",
                emojiKeywords = sampleKeywords,
                supportedEmojis = supported,
                recentEmojis = listOf("🔥", "UNSUPPORTED", "😀", "🔥"),
            )
        assertEquals(listOf("🔥", "😀"), result)
    }

    @Test
    fun `exact prefix and substring matches are ranked and deduplicated`() {
        val keywordsWithDupes =
            sampleKeywords + mapOf("cat_face" to listOf("🐱", "😺"))
        val result =
            EmojiSearchHelper.searchEmojis(
                query = "cat",
                emojiKeywords = keywordsWithDupes,
                supportedEmojis = supported + "😺",
            )
        assertEquals(listOf("🐱", "🐈", "🐛", "😺", "🐈‍⬛"), result)
    }

    @Test
    fun `search is case insensitive and filters unsupported emojis`() {
        val result =
            EmojiSearchHelper.searchEmojis(
                query = "HaPpY",
                emojiKeywords = sampleKeywords,
                supportedEmojis = setOf("😊"),
            )
        assertEquals(listOf("😊"), result)
    }

    @Test
    fun `no matches or null keyword map returns empty list`() {
        assertTrue(EmojiSearchHelper.searchEmojis("zzz", sampleKeywords, supported).isEmpty())
        assertTrue(EmojiSearchHelper.searchEmojis("cat", null, supported).isEmpty())
    }
}
