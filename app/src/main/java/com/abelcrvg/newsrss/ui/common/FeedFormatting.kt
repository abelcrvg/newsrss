package com.abelcrvg.newsrss.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.Color
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Presentation helpers shared by the feed and reader screens. */

fun cleanNewsTitle(title: String, sourceId: String): String {
    if (!sourceId.contains("cnn", true)) return title.trim()
    return title.trim().replace(Regex("(?i)^imagem\\s+representando\\s+a\\s+mat[ée]ria\\s*:\\s*"), "").trim()
}

fun publishedLabel(instant: Instant): String =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR"))
        .withZone(ZoneId.systemDefault())
        .format(instant)

fun timeLabel(instant: Instant): String =
    DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("pt-BR"))
        .withZone(ZoneId.systemDefault())
        .format(instant)

fun sourceShortName(sourceId: String): String = when {
    sourceId.contains("g1", true) -> "G1"
    sourceId.contains("cnn", true) -> "CNN Brasil"
    sourceId.contains("uol", true) -> "UOL"
    sourceId.contains("reuters", true) -> "Reuters"
    sourceId.contains("ap-news", true) -> "AP"
    sourceId.contains("guardian", true) -> "The Guardian"
    sourceId.contains("bbc", true) -> "BBC"
    sourceId.contains("globo", true) -> "Globo"
    else -> sourceId.substringAfterLast('.').ifBlank { "NewsRSS" }.replaceFirstChar { it.uppercase() }
}

fun readerSourceColor(sourceId: String): Color = when {
    sourceId.contains("g1", true) || sourceId.contains("globo", true) -> Color(0xFFE51B23)
    sourceId.contains("verge", true) -> Color(0xFF111111)
    sourceId.contains("sky", true) -> Color(0xFF0072CE)
    sourceId.contains("espn", true) -> Color(0xFFCC0000)
    else -> Color(0xFF6750A4)
}

fun sourceLabel(sourceId: String): String = sourceShortName(sourceId)

fun openExternal(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
}

fun shareArticle(context: Context, title: String, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, "$title\n$url")
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Compartilhar notícia")) }
}
