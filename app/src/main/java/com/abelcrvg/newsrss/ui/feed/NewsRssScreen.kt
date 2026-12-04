package com.abelcrvg.newsrss.ui.feed

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.abelcrvg.newsrss.core.feed.FeedDates
import com.abelcrvg.newsrss.core.feed.FeedInterleaver
import com.abelcrvg.newsrss.core.feed.FeedItem
import com.abelcrvg.newsrss.core.feed.NewsClusterer
import com.abelcrvg.newsrss.core.model.FeedSource
import com.abelcrvg.newsrss.core.model.NewsCategory
import com.abelcrvg.newsrss.core.model.SourceLanguage
import com.abelcrvg.newsrss.ui.common.cleanNewsTitle
import com.abelcrvg.newsrss.ui.common.openExternal
import com.abelcrvg.newsrss.ui.common.publishedLabel
import com.abelcrvg.newsrss.ui.common.shareArticle
import com.abelcrvg.newsrss.ui.common.timeLabel
import com.abelcrvg.newsrss.ui.reader.ReaderContent
import com.abelcrvg.newsrss.ui.theme.NewsRSSSettingsButton
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NewsRssApp(viewModel: FeedViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val sourceById = remember(viewModel.sources) { viewModel.sources.associateBy { it.id } }

    LaunchedEffect(Unit) { viewModel.start() }

    val viewState by produceState(
        initialValue = FeedViewState(),
        key1 = viewModel.feedItems,
        key2 = viewModel.category,
        key3 = viewModel.sources
    ) {
        value = withContext(Dispatchers.Default) {
            val byId = viewModel.sources.associateBy { it.id }
            val active = viewModel.feedItems.filter { byId[it.sourceId]?.enabled == true }
            val filtered = if (viewModel.category == null) {
                active
            } else {
                active.filter { byId[it.sourceId]?.category == viewModel.category }
            }
            FeedViewState(filtered, buildFeedRows(filtered))
        }
    }

    LaunchedEffect(viewModel.initialized) {
        if (!viewModel.initialized) return@LaunchedEffect
        while (true) {
            delay(90_000L)
            if (!viewModel.refreshing) viewModel.refresh(force = false)
        }
    }

    val currentItem = viewModel.currentItem
    val currentArticle = viewModel.article
    if (currentArticle != null && currentItem != null) {
        BackHandler { viewModel.closeArticle() }
        val itemSource = sourceById[currentItem.sourceId]
        val canTranslate = itemSource?.language == SourceLanguage.ENGLISH
        val shown = viewModel.translatedArticle ?: currentArticle
        ReaderContent(
            article = shown,
            articleUrl = currentItem.url,
            saved = currentItem.url in viewModel.savedUrls,
            onBack = viewModel::closeArticle,
            onToggleSaved = { viewModel.toggleSaved(currentItem) },
            onOpenExternal = { openExternal(context, currentItem.url) },
            onShare = { shareArticle(context, cleanNewsTitle(shown.title, shown.sourceId), currentItem.url) },
            canTranslate = canTranslate,
            translated = viewModel.translatedArticle != null,
            translating = viewModel.translating,
            translateError = viewModel.translateError,
            onTranslate = viewModel::toggleTranslation
        )
        return
    }

    if (viewModel.manageSources) {
        BackHandler { viewModel.updateSourcesOpen(false) }
        SourceManager(
            sources = viewModel.sources,
            failed = viewModel.failedSources,
            input = viewModel.urlInput,
            sourceError = viewModel.sourceError,
            onInput = viewModel::updateUrlInput,
            onAdd = viewModel::addSource,
            onBack = { viewModel.updateSourcesOpen(false) },
            onToggle = viewModel::toggleSource,
            onCategory = viewModel::cycleSourceCategory,
            onDelete = viewModel::deleteSource
        )
        return
    }

    val displayArticles = when (viewModel.tab) {
        1 -> viewModel.readItems
        2 -> viewModel.savedItems
        else -> emptyList()
    }

    Scaffold(bottomBar = {
        NavigationBar {
            NavigationBarItem(viewModel.tab == 0, { viewModel.tab = 0 }, icon = { Text("●") }, label = { Text("Notícias") })
            NavigationBarItem(viewModel.tab == 1, { viewModel.tab = 1 }, icon = { Text("✓") }, label = { Text("Lidas") })
            NavigationBarItem(viewModel.tab == 2, { viewModel.tab = 2 }, icon = { Text("★") }, label = { Text("Ler depois") })
        }
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            PullToRefreshBox(
                isRefreshing = viewModel.refreshing,
                onRefresh = { if (viewModel.tab == 0) viewModel.refresh() },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(16.dp, 14.dp, 16.dp, 96.dp)
                ) {
                    item {
                        HomeHeader(
                            loading = viewModel.refreshing,
                            initialized = viewModel.initialized,
                            newItems = viewModel.newItems,
                            active = viewModel.sources.count { it.enabled },
                            failedCount = viewModel.failedSources.size,
                            lastUpdatedAt = viewModel.lastUpdatedAt,
                            onSources = { viewModel.updateSourcesOpen(true) },
                            onRefresh = { viewModel.refresh() }
                        )
                    }
                    if (viewModel.tab == 0) {
                        item { CategoryFilter(viewModel.category) { viewModel.category = it } }
                    } else {
                        item {
                            Text(
                                if (viewModel.tab == 1) "Notícias lidas" else "Ler depois",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (viewModel.opening) item { LoadingCard("Abrindo notícia…", true) }
                    if (viewModel.refreshing) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    if (!viewModel.initialized) {
                        item { LoadingCard("Preparando seu feed…") }
                    } else if (viewModel.tab == 0 && viewState.rows.isEmpty() && !viewModel.refreshing) {
                        item { EmptyState(0) }
                    } else if (viewModel.tab != 0 && displayArticles.isEmpty()) {
                        item { EmptyState(viewModel.tab) }
                    } else if (viewModel.tab == 0) {
                        items(viewState.rows, key = { it.id }) { news ->
                            NewsCard(
                                item = news,
                                source = sourceById[news.sourceId],
                                saved = news.url in viewModel.savedUrls,
                                read = news.url in viewModel.readUrls,
                                featured = viewState.rows.firstOrNull()?.id == news.id,
                                onClick = { viewModel.openItem(news) }
                            )
                        }
                    } else {
                        items(displayArticles, key = { it.id }) { news ->
                            NewsCard(
                                item = news,
                                source = sourceById[news.sourceId],
                                saved = news.url in viewModel.savedUrls,
                                read = news.url in viewModel.readUrls,
                                featured = displayArticles.firstOrNull()?.id == news.id,
                                onClick = { viewModel.openItem(news) }
                            )
                        }
                    }
                    viewModel.error?.let { message ->
                        if (viewModel.tab != 0 || viewState.rows.isNotEmpty()) {
                            item { InlineError(message) { viewModel.refresh() } }
                        }
                    }
                }
            }
            if (listState.firstVisibleItemIndex >= 6) {
                SmallFloatingActionButton(
                    onClick = { scope.launch { listState.animateScrollToItem(0) } },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .semantics { contentDescription = "Voltar ao topo" }
                ) { Text("↑", fontSize = 21.sp) }
            }
        }
    }
}

private data class FeedViewState(
    val filtered: List<FeedItem> = emptyList(),
    val rows: List<FeedItem> = emptyList()
)

/** One mixed list for every source: newest first, but without long blocks of a single site. */
private fun buildFeedRows(items: List<FeedItem>): List<FeedItem> = FeedInterleaver
    .arrange(FeedDates.inferMissing(items.distinctBy { NewsClusterer.canonicalUrl(it.url) }))
    .take(220)

@Composable
private fun HomeHeader(
    loading: Boolean,
    initialized: Boolean,
    newItems: Int,
    active: Int,
    failedCount: Int,
    lastUpdatedAt: Long,
    onSources: () -> Unit,
    onRefresh: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("NewsRSS", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            val status = when {
                !initialized -> "Preparando seu feed"
                loading -> "Atualizando $active fontes em paralelo…"
                newItems > 0 -> "$newItems novas · $active fontes ativas"
                failedCount > 0 -> "$active fontes ativas · $failedCount com falha"
                else -> "$active fontes ativas"
            }
            val updated = if (lastUpdatedAt > 0L) " · ${timeLabel(Instant.ofEpochMilli(lastUpdatedAt))}" else ""
            Text(
                status + updated,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        NewsRSSSettingsButton()
        TextButton(onClick = onSources) { Text("Fontes") }
        FilledTonalButton(enabled = initialized && !loading, onClick = onRefresh) { Text("Atualizar") }
    }
}

@Composable
private fun CategoryFilter(selected: NewsCategory?, onSelected: (NewsCategory?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(selected == null, { onSelected(null) }, label = { Text("Todos") })
        NewsCategory.entries.forEach {
            FilterChip(selected == it, { onSelected(it) }, label = { Text(it.label) })
        }
    }
}

@Composable
private fun NewsCard(
    item: FeedItem,
    source: FeedSource?,
    saved: Boolean,
    read: Boolean,
    featured: Boolean,
    onClick: () -> Unit
) {
    val title = cleanNewsTitle(item.title, item.sourceId)
    val titleColor = if (read) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = if (read) "Abrir notícia lida" else "Abrir notícia", role = Role.Button, onClick = onClick),
        shape = MaterialTheme.shapes.large
    ) {
        if (featured) {
            Column {
                item.imageUrl?.takeIf { it.isNotBlank() }?.let {
                    AsyncImage(it, title, Modifier.fillMaxWidth().height(190.dp), contentScale = ContentScale.Crop)
                }
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            source?.name ?: "Fonte",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        item.publishedAt?.let { Text(publishedLabel(it), style = MaterialTheme.typography.labelSmall) }
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 31.sp,
                        color = titleColor
                    )
                    item.summary?.takeIf { it.isNotBlank() }?.let {
                        Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 23.sp)
                    }
                }
            }
        } else {
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                item.imageUrl?.takeIf { it.isNotBlank() }?.let {
                    AsyncImage(it, null, Modifier.size(96.dp, 76.dp), contentScale = ContentScale.Crop)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            source?.name ?: "Fonte",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        item.publishedAt?.let { Text(publishedLabel(it), style = MaterialTheme.typography.labelSmall) }
                    }
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 21.sp,
                        color = titleColor
                    )
                    if (saved) {
                        Text("★ Salvo", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                    }
                    if (read) {
                        Text("✓ Lida", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceManager(
    sources: List<FeedSource>,
    failed: Set<String>,
    input: String,
    sourceError: String?,
    onInput: (String) -> Unit,
    onAdd: () -> Unit,
    onBack: () -> Unit,
    onToggle: (FeedSource) -> Unit,
    onCategory: (FeedSource) -> Unit,
    onDelete: (FeedSource) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Fontes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            TextButton(onClick = onBack) { Text("Voltar") }
        }
        Text(
            "Atualização paralela com timeout. Fontes com falha não bloqueiam o feed.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                input,
                onInput,
                Modifier.weight(1f),
                singleLine = true,
                label = { Text("Adicionar site") }
            )
            Button(onClick = onAdd) { Text("Adicionar") }
        }
        sourceError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sources, key = { it.id }) { source ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(source.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    source.siteUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Switch(
                                checked = source.enabled,
                                onCheckedChange = { onToggle(source) },
                                modifier = Modifier.semantics {
                                    contentDescription = if (source.enabled) "Desativar ${source.name}" else "Ativar ${source.name}"
                                }
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onCategory(source) }) { Text(source.category.label) }
                            if (source.id in failed) {
                                Text("⚠ Falhou", color = MaterialTheme.colorScheme.error)
                            }
                            Spacer(Modifier.weight(1f))
                            if (source.id.startsWith("custom-")) {
                                TextButton(onClick = { onDelete(source) }) { Text("Excluir") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingCard(message: String, compact: Boolean = false) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(if (compact) 12.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(Modifier.size(if (compact) 20.dp else 26.dp), strokeWidth = 2.5.dp)
            Text(message)
        }
    }
}

@Composable
private fun EmptyState(tab: Int) {
    Box(Modifier.fillMaxWidth().padding(vertical = 72.dp), contentAlignment = Alignment.Center) {
        Text(
            if (tab == 1) "Ainda não há notícias lidas" else if (tab == 2) "Sua lista está vazia" else "Nenhuma notícia encontrada",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun InlineError(message: String, retry: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), color = MaterialTheme.colorScheme.onErrorContainer)
            TextButton(onClick = retry) { Text("Tentar") }
        }
    }
}
