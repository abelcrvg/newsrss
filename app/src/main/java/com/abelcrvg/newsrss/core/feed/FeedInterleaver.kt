package com.abelcrvg.newsrss.core.feed

import java.time.Instant

/**
 * Mixes sources inside a recency window so the feed does not show long blocks
 * from a single publisher. The result is deterministic: newer stories still
 * come first, and a story from another source is only pulled forward when it
 * was published within [windowMinutes] of the skipped one.
 */
object FeedInterleaver {
    fun arrange(
        items: List<FeedItem>,
        maxConsecutive: Int = DEFAULT_MAX_CONSECUTIVE,
        windowMinutes: Long = DEFAULT_WINDOW_MINUTES
    ): List<FeedItem> {
        if (items.size < 2) return FeedDates.inferMissing(items)

        val remaining = FeedDates.inferMissing(items)
            .sortedWith(compareByDescending<FeedItem> { it.publishedAt ?: Instant.EPOCH })
            .toMutableList()
        val arranged = ArrayList<FeedItem>(remaining.size)
        val windowMs = windowMinutes.coerceIn(MIN_WINDOW_MINUTES, MAX_WINDOW_MINUTES) * 60_000L
        val limit = maxConsecutive.coerceIn(1, MAX_CONSECUTIVE)

        var lastSource: String? = null
        var streak = 0
        while (remaining.isNotEmpty()) {
            val newest = (remaining.first().publishedAt ?: Instant.EPOCH).toEpochMilli()
            var pick = 0
            if (streak >= limit) {
                val alternative = remaining.indexOfFirst { candidate ->
                    candidate.sourceId != lastSource &&
                        newest - (candidate.publishedAt ?: Instant.EPOCH).toEpochMilli() <= windowMs
                }
                if (alternative > 0) pick = alternative
            }
            val chosen = remaining.removeAt(pick)
            streak = if (chosen.sourceId == lastSource) streak + 1 else 1
            lastSource = chosen.sourceId
            arranged += chosen
        }
        return arranged
    }

    private const val DEFAULT_MAX_CONSECUTIVE = 2
    private const val DEFAULT_WINDOW_MINUTES = 30L
    private const val MIN_WINDOW_MINUTES = 5L
    private const val MAX_WINDOW_MINUTES = 120L
    private const val MAX_CONSECUTIVE = 5
}
