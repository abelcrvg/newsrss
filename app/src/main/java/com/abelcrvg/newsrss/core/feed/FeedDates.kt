package com.abelcrvg.newsrss.core.feed

import java.time.Instant

/**
 * Publication-time fallback for stories whose source does not expose a date.
 *
 * Previously undated items were sorted as [Instant.EPOCH], which pushed them to the
 * very bottom of the feed and could hide fresh stories from sources that do not
 * publish machine-readable dates. Instead we anchor them to the newest dated story
 * in the same batch (or to "now" when the whole batch is undated), preserving the
 * discovery order. Once the item is cached it keeps this timestamp and drifts down
 * naturally as newer stories arrive.
 */
object FeedDates {
    private const val STEP_SECONDS = 60L

    fun inferMissing(items: List<FeedItem>, now: Instant = Instant.now()): List<FeedItem> {
        if (items.none { it.publishedAt == null }) return items
        val anchor = items.mapNotNull { it.publishedAt }.maxOrNull() ?: now
        var offset = 0L
        return items.map { item ->
            if (item.publishedAt != null) item
            else {
                offset += 1
                item.copy(publishedAt = anchor.minusSeconds(offset * STEP_SECONDS))
            }
        }
    }
}
