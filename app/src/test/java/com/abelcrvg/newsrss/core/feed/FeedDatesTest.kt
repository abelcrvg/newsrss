package com.abelcrvg.newsrss.core.feed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class FeedDatesTest {
    private fun item(url: String, published: String?) = FeedItem(
        id = url,
        sourceId = "g1",
        title = url,
        url = url,
        publishedAt = published?.let(Instant::parse)
    )

    @Test
    fun `leaves complete batches untouched`() {
        val items = listOf(item("a", "2026-11-29T10:00:00Z"), item("b", "2026-11-29T09:00:00Z"))

        assertEquals(items, FeedDates.inferMissing(items))
    }

    @Test
    fun `anchors undated stories to the newest dated story instead of the end`() {
        val items = listOf(
            item("dated-new", "2026-11-29T10:00:00Z"),
            item("undated", null),
            item("dated-old", "2026-11-29T08:00:00Z")
        )

        val inferred = FeedDates.inferMissing(items)

        val undated = inferred.first { it.url == "undated" }
        assertNotNull(undated.publishedAt)
        assertEquals(Instant.parse("2026-11-29T09:59:00Z"), undated.publishedAt)
        // Sorted newest first the undated story lands right below the newest dated one,
        // above the older dated story, instead of sinking to the bottom.
        val order = inferred.sortedByDescending { it.publishedAt }.map { it.url }
        assertEquals(listOf("dated-new", "undated", "dated-old"), order)
    }

    @Test
    fun `uses now when the whole batch is undated and keeps discovery order`() {
        val now = Instant.parse("2026-11-29T12:00:00Z")
        val items = listOf(item("first", null), item("second", null))

        val inferred = FeedDates.inferMissing(items, now)

        assertEquals(Instant.parse("2026-11-29T11:59:00Z"), inferred[0].publishedAt)
        assertEquals(Instant.parse("2026-11-29T11:58:00Z"), inferred[1].publishedAt)
    }

    @Test
    fun `keeps real timestamps when only some stories are undated`() {
        val dated = item("dated", "2026-11-29T10:00:00Z")

        val inferred = FeedDates.inferMissing(listOf(dated, item("undated", null)))

        assertEquals(Instant.parse("2026-11-29T10:00:00Z"), inferred[0].publishedAt)
        assertEquals(Instant.parse("2026-11-29T09:59:00Z"), inferred[1].publishedAt)
    }

    @Test
    fun `empty list stays empty`() {
        val inferred = FeedDates.inferMissing(emptyList())
        assertEquals(emptyList<FeedItem>(), inferred)
        assertNull(inferred.firstOrNull()?.publishedAt)
    }
}
