package com.abelcrvg.newsrss.ui.feed

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abelcrvg.newsrss.core.feed.FeedItem
import com.abelcrvg.newsrss.core.feed.FeedMerger
import com.abelcrvg.newsrss.core.feed.NewsClusterer
import com.abelcrvg.newsrss.core.model.Article
import com.abelcrvg.newsrss.core.model.FeedSource
import com.abelcrvg.newsrss.core.model.NewsCategory
import com.abelcrvg.newsrss.core.model.SourceLanguage
import com.abelcrvg.newsrss.core.source.SourceRegistry
import com.abelcrvg.newsrss.data.background.NewsRefreshScheduler
import com.abelcrvg.newsrss.data.extraction.JsoupArticleExtractor
import com.abelcrvg.newsrss.data.feed.SmartFeedReader
import com.abelcrvg.newsrss.data.source.ArticleCacheStore
import com.abelcrvg.newsrss.data.source.FeedCacheStore
import com.abelcrvg.newsrss.data.source.ReadArticleStore
import com.abelcrvg.newsrss.data.source.RefreshStateStore
import com.abelcrvg.newsrss.data.source.SavedArticleStore
import com.abelcrvg.newsrss.data.source.SourceStore
import com.abelcrvg.newsrss.data.translation.OnDeviceTranslator
import java.net.URI
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Owns the feed state that used to live inside `MainActivity`. Keeping loading,
 * refreshing, reading, translating and source management here makes the activity a
 * thin host and keeps the configuration-change behaviour predictable.
 */
class FeedViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val sourceStore = SourceStore(app)
    private val cacheStore = FeedCacheStore(app)
    private val articleCache = ArticleCacheStore(app)
    private val readStore = ReadArticleStore(app)
    private val savedStore = SavedArticleStore(app)
    private val refreshState = RefreshStateStore(app)

    var sources by mutableStateOf<List<FeedSource>>(emptyList())
        private set
    var feedItems by mutableStateOf<List<FeedItem>>(emptyList())
        private set
    var readItems by mutableStateOf<List<FeedItem>>(emptyList())
        private set
    var savedItems by mutableStateOf<List<FeedItem>>(emptyList())
        private set
    var readUrls by mutableStateOf<Set<String>>(emptySet())
        private set
    var savedUrls by mutableStateOf<Set<String>>(emptySet())
        private set
    var initialized by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var opening by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var failedSources by mutableStateOf<Set<String>>(emptySet())
        private set
    var article by mutableStateOf<Article?>(null)
        private set
    var translatedArticle by mutableStateOf<Article?>(null)
        private set
    var translating by mutableStateOf(false)
        private set
    var translateError by mutableStateOf<String?>(null)
        private set
    var currentItem by mutableStateOf<FeedItem?>(null)
        private set
    var manageSources by mutableStateOf(false)
        private set
    var tab by mutableIntStateOf(0)
    var category by mutableStateOf<NewsCategory?>(null)
    var urlInput by mutableStateOf("")
    var sourceError by mutableStateOf<String?>(null)
        private set
    var newItems by mutableIntStateOf(0)
        private set
    var lastUpdatedAt by mutableStateOf(0L)
        private set

    private var started = false
    val sourceById: Map<String, FeedSource> get() = sources.associateBy { it.id }

    /** Loads persisted state once and starts the first background refresh. */
    fun start() {
        if (started) return
        started = true
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                InitialData(
                    sourceStore.load(SourceRegistry.defaultSources),
                    readStore.load(), readStore.loadItems(),
                    savedStore.load(), savedStore.loadItems(),
                    cacheStore.load(), cacheStore.lastUpdatedAt()
                )
            }
            sources = loaded.sources
            readUrls = loaded.readUrls
            readItems = loaded.readItems.take(300)
            savedUrls = loaded.savedUrls
            savedItems = loaded.savedItems.take(300)
            feedItems = loaded.items.take(1200)
            lastUpdatedAt = loaded.lastUpdatedAt
            initialized = true
            NewsRefreshScheduler.schedule(app)
            refresh(force = false)
        }
    }

    fun updateSourcesOpen(value: Boolean) {
        manageSources = value
    }

    fun updateUrlInput(value: String) {
        urlInput = value
        sourceError = null
    }

    fun saveSources(value: List<FeedSource>) {
        sources = value
        viewModelScope.launch(Dispatchers.IO) { sourceStore.save(value) }
    }

    fun toggleSource(source: FeedSource) {
        saveSources(sources.map { if (it.id == source.id) it.copy(enabled = !it.enabled) else it })
    }

    fun cycleSourceCategory(source: FeedSource) {
        val next = NewsCategory.entries[(NewsCategory.entries.indexOf(source.category) + 1) % NewsCategory.entries.size]
        saveSources(sources.map { if (it.id == source.id) it.copy(category = next) else it })
    }

    fun deleteSource(source: FeedSource) {
        saveSources(sources.filterNot { it.id == source.id })
    }

    fun addSource() {
        sourceError = null
        val normalized = urlInput.trim().removeSuffix("/")
        val uri = runCatching { URI(normalized) }.getOrNull()
        if (uri == null || uri.scheme !in listOf("http", "https") || uri.host.isNullOrBlank()) {
            sourceError = "Digite uma URL válida."
            return
        }
        if (sources.any { it.siteUrl.equals(normalized, true) }) {
            sourceError = "Essa fonte já está adicionada."
            return
        }
        val host = uri.host.removePrefix("www.")
        val base = "custom-" + host.replace(Regex("[^a-zA-Z0-9]+"), "-").trim('-').lowercase(Locale.ROOT)
        val id = if (sources.none { it.id == base }) base else "$base-${normalized.hashCode().toUInt().toString(16)}"
        saveSources(
            sources + FeedSource(
                id,
                host.substringBefore('.').replaceFirstChar { it.uppercase() },
                normalized,
                category = NewsCategory.NEWS
            )
        )
        urlInput = ""
    }

    fun markRead(item: FeedItem) {
        if (item.url in readUrls) return
        readUrls = readUrls + item.url
        readItems = (listOf(item) + readItems).distinctBy { NewsClusterer.canonicalUrl(it.url) }.take(300)
        viewModelScope.launch(Dispatchers.IO) { readStore.markRead(item) }
    }

    fun toggleSaved(item: FeedItem) {
        val save = item.url !in savedUrls
        savedUrls = if (save) savedUrls + item.url else savedUrls - item.url
        savedItems = if (save) {
            (listOf(item) + savedItems).distinctBy { NewsClusterer.canonicalUrl(it.url) }.take(300)
        } else {
            savedItems.filterNot { it.url == item.url }
        }
        viewModelScope.launch(Dispatchers.IO) { savedStore.setSaved(item, save) }
    }

    fun openItem(item: FeedItem) {
        currentItem = item
        article = null
        translatedArticle = null
        translating = false
        translateError = null
        markRead(item)
        opening = true
        error = null
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) { articleCache.load(item.url) }
            val result = if (cached == null) withContext(Dispatchers.IO) { JsoupArticleExtractor().extract(item.url) } else null
            if (currentItem?.url != item.url) return@launch
            val raw = cached ?: result?.getOrNull()
            val ready = raw?.copy(publishedAt = raw.publishedAt ?: item.publishedAt)
            article = ready
            if (ready != null && cached == null) withContext(Dispatchers.IO) { articleCache.save(ready) }
            error = ready?.let { null } ?: result?.exceptionOrNull()?.message ?: "Não foi possível abrir a notícia."
            opening = false
        }
    }

    fun closeArticle() {
        currentItem = null
        article = null
        translatedArticle = null
        translating = false
        translateError = null
        opening = false
    }

    fun translateCurrent() {
        val item = currentItem ?: return
        val raw = article ?: return
        if (translating || sourceById[item.sourceId]?.language != SourceLanguage.ENGLISH) return
        translating = true
        translateError = null
        viewModelScope.launch {
            val translated = withContext(Dispatchers.IO) {
                runCatching { OnDeviceTranslator(app).translateArticle(raw) }.getOrNull()
            }
            if (currentItem?.url != item.url) return@launch
            if (translated != null && translated != raw) translatedArticle = translated
            else translateError = "Não foi possível traduzir agora."
            translating = false
        }
    }

    fun toggleTranslation() {
        if (translatedArticle != null) translatedArticle = null else translateCurrent()
    }

    fun refresh(force: Boolean = true) {
        if (!initialized || refreshing) return
        val enabled = sources.filter { it.enabled }.let { all ->
            if (force) all else all.filter { refreshState.shouldRefresh(it.id, it.refreshIntervalMinutes) }
        }
        if (enabled.isEmpty()) {
            if (force) error = "Nenhuma fonte ativa."
            return
        }
        refreshing = true
        error = null
        failedSources = emptySet()
        newItems = 0
        viewModelScope.launch {
            val oldUrls = feedItems.map { NewsClusterer.canonicalUrl(it.url) }.toHashSet()
            val added = AtomicInteger(0)
            val reader = SmartFeedReader(translationContext = null)
            val semaphore = Semaphore(4)
            val batches = mutableListOf<List<FeedItem>>()
            val localFailed = mutableSetOf<String>()
            coroutineScope {
                enabled.map { source ->
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            val result = withTimeoutOrNull(25_000L) {
                                runCatching { reader.read(source) }.getOrElse { Result.failure(it) }
                            }
                            val items = result?.getOrNull()?.take(80)?.map { it.copy(sourceId = source.id) }.orEmpty()
                            synchronized(batches) {
                                if (items.isNotEmpty()) {
                                    batches += items
                                    added.addAndGet(items.count { NewsClusterer.canonicalUrl(it.url) !in oldUrls })
                                    refreshState.markRefreshed(source.id)
                                } else {
                                    localFailed += source.id
                                }
                            }
                        }
                    }
                }.awaitAll()
            }
            val mergedIncoming = batches.flatten()
            if (mergedIncoming.isNotEmpty()) {
                val updated = withContext(Dispatchers.Default) { mergeFeedItems(feedItems, mergedIncoming).take(1200) }
                val persisted = withContext(Dispatchers.IO) {
                    val storeMerged = cacheStore.mergeLists(feedItems, mergedIncoming)
                    cacheStore.save(storeMerged)
                    storeMerged
                }
                feedItems = if (persisted.size >= updated.size) persisted else updated
                lastUpdatedAt = withContext(Dispatchers.IO) { cacheStore.lastUpdatedAt() }
            }
            failedSources = localFailed
            newItems = added.get()
            if (mergedIncoming.isEmpty() && failedSources.isNotEmpty()) {
                error = "Não foi possível atualizar agora. Mostrando cache local."
            }
            refreshing = false
        }
    }

    fun clearError() {
        error = null
    }

    private fun mergeFeedItems(current: List<FeedItem>, incoming: List<FeedItem>): List<FeedItem> =
        FeedMerger.merge(current, incoming) { NewsClusterer.canonicalUrl(it.url) }

    private data class InitialData(
        val sources: List<FeedSource>,
        val readUrls: Set<String>,
        val readItems: List<FeedItem>,
        val savedUrls: Set<String>,
        val savedItems: List<FeedItem>,
        val items: List<FeedItem>,
        val lastUpdatedAt: Long
    )
}
