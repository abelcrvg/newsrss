package com.abelcrvg.newsrss.core.feed

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class FeedInterleaverTest {
    private fun item(source: String, url: String, published: String) = FeedItem(
        id = url,
        sourceId = source,
        title = url,
        url = url,
        publishedAt = Instant.parse(published)
    )

    @Test
    fun `pulls a recent story from another source after two consecutive stories`() {
        val items = listOf(
            item("g1", "g1-old", "2026-11-29T10:00:00Z"),
            item("g1", "g1-1", "2026-11-29T10:01:00Z"),
            item("g1", "g1-2", "2026-11-29T10:02:00Z"),
            item("g1", "g1-new", "2026-11-29T10:03:00Z"),
            item("uol", "uol", "2026-11-29T09:55:00Z")
        )

        val arranged = FeedInterleaver.arrange(items)

        assertEquals(listOf("g1-new", "g1-2", "uol", "g1-1", "g1-old"), arranged.map { it.url })
    }

    @Test
    fun `does not pull a stale story forward`() {
        val items = listOf(
            item("g1", "g1-new", "2026-11-29T10:03:00Z"),
            item("g1", "g1-2", "2026-11-29T10:02:00Z"),
            item("g1", "g1-1", "2026-11-29T10:01:00Z"),
            item("uol", "uol-stale", "2026-11-29T08:00:00Z")
        )

        val arranged = FeedInterleaver.arrange(items)

        assertEquals(listOf("g1-new", "g1-2", "g1-1", "uol-stale"), arranged.map { it.url })
    }

    @Test
    fun `already alternating sources keep their chronological order`() {
        val items = listOf(
            item("g1", "g1-new", "2026-11-29T10:03:00Z"),
            item("uol", "uol", "2026-11-29T10:02:00Z"),
            item("ge", "ge", "2026-11-29T10:01:00Z"),
            item("g1", "g1-old", "2026-11-29T10:00:00Z")
        )

        assertEquals(items.map { it.url }, FeedInterleaver.arrange(items).map { it.url })
    }

    @Test
    fun `stories without date do not sink below older dated stories`() {
        val newest = item("g1", "newest", "2026-11-29T10:00:00Z")
        val older = item("g1", "older", "2026-11-29T08:00:00Z")
        val unknown = newest.copy(id = "unknown", sourceId = "uol", title = "unknown", url = "unknown", publishedAt = null)

        val arranged = FeedInterleaver.arrange(listOf(newest, older, unknown))

        assertEquals(listOf("newest", "unknown", "older"), arranged.map { it.url })
    }
}
