package com.abelcrvg.newsrss.core.media

/** Shared URL/context filters for tiny, social, author-profile and decorative images. */
object ImageQuality {
    private const val MIN_WIDTH = 240
    private const val MIN_HEIGHT = 120

    private val AUTHOR_TERMS = listOf(
        "avatar", "author", "autor", "byline", "reporter", "journalist", "jornalista",
        "colunista", "columnist", "headshot", "portrait", "retrato", "profile", "perfil",
        "user-photo", "user_photo", "foto-autor", "foto_do_autor"
    )

    private val NOISE = AUTHOR_TERMS + listOf(
        "logo", "icon", "sprite", "pixel", "tracking", "placeholder", "favicon", "1x1",
        "transparent", "whatsapp", "twitter", "facebook", "linkedin", "telegram", "instagram",
        "youtube", "tiktok", "qrcode", "qr-code", "compartilhar", "share-icon", "share_icon",
        "social-share", "social_share", "btn-share", "btn_share"
    )

    fun sanitize(url: String?): String? = url?.trim()?.takeIf(::isUsable)

    /** Detects author/reporter portraits from element classes, alt text, URL and containers. */
    fun mentionsAuthor(context: String): Boolean {
        val lower = context.lowercase()
        return AUTHOR_TERMS.any(lower::contains)
    }

    fun isUsable(url: String): Boolean {
        val lower = url.trim().lowercase()
        if (lower.isBlank() || (!lower.startsWith("http://") && !lower.startsWith("https://"))) return false
        if (NOISE.any(lower::contains)) return false

        Regex("(?:^|[^0-9])([0-9]{2,4})[xX]([0-9]{2,4})(?:[^0-9]|$)").find(lower)?.let { match ->
            val width = match.groupValues[1].toIntOrNull() ?: return false
            val height = match.groupValues[2].toIntOrNull() ?: return false
            if (width < MIN_WIDTH || height < MIN_HEIGHT) return false
        }
        Regex("(?:[?&](?:w|width)=)(\\d{2,4})", RegexOption.IGNORE_CASE).find(lower)?.groupValues?.get(1)?.toIntOrNull()?.let {
            if (it < MIN_WIDTH) return false
        }
        Regex("(?:[?&](?:h|height)=)(\\d{2,4})", RegexOption.IGNORE_CASE).find(lower)?.groupValues?.get(1)?.toIntOrNull()?.let {
            if (it < MIN_HEIGHT) return false
        }
        return true
    }
}
