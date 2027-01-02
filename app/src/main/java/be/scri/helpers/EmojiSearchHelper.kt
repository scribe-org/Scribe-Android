// SPDX-License-Identifier: GPL-3.0-or-later
package be.scri.helpers

/**
 * Pure helper for searching emojis by keyword.
 */
object EmojiSearchHelper {
    /**
     * Searches [emojiKeywords] for emojis matching [query].
     *
     * Matching order:
     * 1. Exact keyword match
     * 2. Prefix keyword match
     * 3. Substring keyword match
     *
     * Results are deduplicated while preserving match priority.
     * When [query] is blank, [recentEmojis] are returned (filtered by [supportedEmojis]).
     */
    fun searchEmojis(
        query: String,
        emojiKeywords: Map<String, List<String>>?,
        supportedEmojis: Set<String>,
        recentEmojis: List<String> = emptyList(),
    ): List<String> {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) {
            return recentEmojis
                .filter { it in supportedEmojis }
                .distinct()
        }

        if (emojiKeywords.isNullOrEmpty()) return emptyList()

        val exactMatches = LinkedHashSet<String>()
        val prefixMatches = LinkedHashSet<String>()
        val substringMatches = LinkedHashSet<String>()

        for ((rawKeyword, emojis) in emojiKeywords) {
            val keyword = rawKeyword.lowercase()
            val bucket =
                when {
                    keyword == trimmed -> exactMatches
                    keyword.startsWith(trimmed) -> prefixMatches
                    keyword.contains(trimmed) -> substringMatches
                    else -> continue
                }
            for (emoji in emojis) {
                if (emoji in supportedEmojis) {
                    bucket.add(emoji)
                }
            }
        }

        val combined = LinkedHashSet<String>(exactMatches.size + prefixMatches.size + substringMatches.size)
        combined.addAll(exactMatches)
        combined.addAll(prefixMatches)
        combined.addAll(substringMatches)
        return combined.toList()
    }
}
