package com.abelcrvg.newsrss.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.abelcrvg.newsrss.core.model.Article
import com.abelcrvg.newsrss.core.model.ArticleBlock
import com.abelcrvg.newsrss.ui.common.cleanNewsTitle
import com.abelcrvg.newsrss.ui.common.publishedLabel
import com.abelcrvg.newsrss.ui.common.readerSourceColor
import com.abelcrvg.newsrss.ui.common.sourceLabel
import com.abelcrvg.newsrss.ui.theme.LocalAppSettings
import com.abelcrvg.newsrss.ui.theme.NewsRSSSettingsButton

@Composable
fun ReaderContent(
    article: Article,
    articleUrl: String,
    saved: Boolean,
    onBack: () -> Unit,
    onToggleSaved: () -> Unit,
    onOpenExternal: () -> Unit,
    onShare: () -> Unit,
    canTranslate: Boolean,
    translated: Boolean,
    translating: Boolean,
    translateError: String?,
    onTranslate: () -> Unit
) {
    val listState = rememberLazyListState()
    val readerScale = LocalAppSettings.current.readerFontScale
    val sourceColor = readerSourceColor(article.sourceId)
    val progress by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount.coerceAtLeast(1)
            (listState.firstVisibleItemIndex.toFloat() / (total - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
        }
    }
    val cleanTitle = cleanNewsTitle(article.title, article.sourceId)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().height(3.dp), color = sourceColor)
                TopAppBar(
                    title = { Text("Leitura", fontWeight = FontWeight.SemiBold) },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.semantics { contentDescription = "Voltar" }
                        ) { Text("‹", fontSize = 32.sp) }
                    },
                    actions = {
                        NewsRSSSettingsButton()
                        if (canTranslate) {
                            TextButton(
                                onClick = onTranslate,
                                enabled = !translating,
                                modifier = Modifier.semantics {
                                    contentDescription = if (translated) "Mostrar texto original" else "Traduzir notícia"
                                }
                            ) { Text(if (translating) "…" else if (translated) "Original" else "Traduzir") }
                        }
                        TextButton(
                            onClick = onShare,
                            modifier = Modifier.semantics { contentDescription = "Compartilhar notícia" }
                        ) { Text("↗", fontSize = 20.sp) }
                        TextButton(
                            onClick = onOpenExternal,
                            modifier = Modifier.semantics { contentDescription = "Abrir no navegador" }
                        ) { Text("🌐", fontSize = 18.sp) }
                        TextButton(
                            onClick = onToggleSaved,
                            modifier = Modifier.semantics {
                                contentDescription = if (saved) "Remover dos salvos" else "Salvar para ler depois"
                            }
                        ) { Text(if (saved) "★" else "☆", fontSize = 24.sp) }
                    }
                )
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 56.dp)
        ) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.size(8.dp).clip(MaterialTheme.shapes.small).background(sourceColor))
                        Text(sourceLabel(article.sourceId), color = sourceColor, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        cleanTitle,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = (36f * readerScale).sp,
                        lineHeight = (42f * readerScale).sp
                    )
                    article.subtitle?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.titleLarge,
                            fontSize = (22f * readerScale).sp,
                            lineHeight = (29f * readerScale).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        article.author?.takeIf { it.isNotBlank() }?.let {
                            Text("Por $it", fontWeight = FontWeight.SemiBold)
                        }
                        article.publishedAt?.let {
                            Text(publishedLabel(it), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    translateError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    if (article.extraction.warnings.any { it == "short_article" || it == "low_confidence" }) {
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
                            Text(
                                "A página pode ter fornecido conteúdo parcial. O NewsRSS não limita o tamanho do texto; a extração depende do site.",
                                Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            if (!article.heroImageUrl.isNullOrBlank()) {
                item {
                    AsyncImage(
                        article.heroImageUrl,
                        cleanTitle,
                        Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        contentScale = ContentScale.Crop
                    )
                }
            }
            article.blocks.forEachIndexed { index, block ->
                item(key = "reader-$index") { ReaderBlock(block, sourceColor, cleanTitle, readerScale) }
            }
        }
    }
}

@Composable
private fun ReaderBlock(block: ArticleBlock, accent: Color, title: String, scale: Float) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (block) {
            is ArticleBlock.Paragraph -> Text(
                block.text,
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyLarge,
                fontSize = (19f * scale).sp,
                lineHeight = (32f * scale).sp
            )

            is ArticleBlock.Heading -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.height(14.dp))
                Text(
                    block.text,
                    style = if (block.level <= 2) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = (32f * scale).sp
                )
                Box(Modifier.width(42.dp).height(3.dp).clip(MaterialTheme.shapes.small).background(accent))
            }

            is ArticleBlock.Image -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                AsyncImage(
                    block.url,
                    block.altText ?: title,
                    Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(MaterialTheme.shapes.large),
                    contentScale = ContentScale.Crop
                )
                block.caption?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Start
                    )
                }
            }

            is ArticleBlock.Quote -> Row(Modifier.fillMaxWidth()) {
                Box(Modifier.width(4.dp).heightIn(min = 60.dp).clip(MaterialTheme.shapes.small).background(accent))
                Column(Modifier.padding(start = 16.dp)) {
                    Text(
                        "“${block.text}”",
                        style = MaterialTheme.typography.titleLarge,
                        fontStyle = FontStyle.Italic,
                        lineHeight = (30f * scale).sp
                    )
                    block.author?.let { Text("— $it", style = MaterialTheme.typography.labelMedium) }
                }
            }

            is ArticleBlock.ListBlock -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                block.items.forEachIndexed { i, text ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            if (block.ordered) "${i + 1}." else "•",
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = (20f * scale).sp
                        )
                        Text(text, style = MaterialTheme.typography.bodyLarge, fontSize = (19f * scale).sp, lineHeight = (31f * scale).sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
