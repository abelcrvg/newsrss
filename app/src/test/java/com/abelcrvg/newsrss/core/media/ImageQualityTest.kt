package com.abelcrvg.newsrss.core.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageQualityTest {
    @Test
    fun `rejects UOL columnist portrait by url and context`() {
        val url = "https://conteudo.imguol.com.br/c/home/1e/2026/01/07/leonardo-sakamoto---colunista-1767818290321_v2_100x100.png.webp"
        assertFalse(ImageQuality.isUsable(url))
        assertTrue(ImageQuality.mentionsAuthor(url))
        assertTrue(ImageQuality.mentionsAuthor("photograph__container photograph__container--avatar"))
    }

    @Test
    fun `rejects small decorative and social images`() {
        assertFalse(ImageQuality.isUsable("https://site.example/img/share-icon.png"))
        assertFalse(ImageQuality.isUsable("https://site.example/img/avatar-80x80.jpg"))
        assertFalse(ImageQuality.isUsable("https://site.example/photo?w=96"))
    }

    @Test
    fun `accepts a large editorial photo`() {
        assertTrue(ImageQuality.isUsable("https://s2-g1.glbimg.com/abc/1500x844/smart/foto-noticia.jpg"))
    }
}
