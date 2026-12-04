# NewsRSS

Open-source Android news reader focused on clean, comfortable reading.

## What it does

NewsRSS combines RSS/Atom feeds and source-specific homepage crawlers, normalizes discovered stories, caches them locally and publishes validated feed items to a Supabase ingestion endpoint.

When a reader opens an article, NewsRSS extracts the publicly available article content into a distraction-free reader and can translate supported English sources on-device.

The reader preserves useful editorial structure such as:

- title and subtitle;
- author and publication date;
- hero image;
- paragraphs and section headings;
- quotations;
- ordered and unordered lists;
- a short extractive quick summary when enough article text is available.

It removes page chrome such as navigation, advertising, popups, social widgets, comments and unrelated recommendations whenever the extraction strategy can identify them reliably.

## Architecture

The Android application is built with Kotlin and Jetpack Compose. Ingestion, extraction, persistence, background refresh and UI are kept as separate concerns.

```text
SourceCatalog
     ↓
SourceReaderRegistry
 ┌───┴───────────────┐
 RSS / Atom     Site crawler
 └───┬───────────────┘
     ↓
 FeedItem + canonical URL
     ↓
 Local cache + Supabase ingestion

Article URL
     ↓
ExtractionProfiles
     ↓
Generic / site-aware Jsoup extraction
     ↓
ExtractionMetadata + confidence
     ↓
Offline quick summary
     ↓
Reader UI
```

### Source ingestion

Each source has its own refresh interval. Fast-moving sources can refresh every 5 minutes, normal sources every 15 minutes and slower technology/games sources every 30 minutes. Background refresh uses bounded concurrency so a large source catalog does not create an uncontrolled number of simultaneous requests.

`SourceReaderRegistry` keeps site-specific crawler selection out of the UI and high-level feed reader. RSS remains the generic fallback while sources such as G1, GE, UOL, TecMundo, Voxel, IGN, The Verge, Sky Sports and ESPN can use dedicated strategies.

### Article extraction

`JsoupArticleExtractor` uses extraction profiles for important publishers and a generic fallback for unknown sites. Every extraction receives a confidence score and metadata including the selected strategy, word count, image count and warnings.

The reader also creates a small extractive summary locally. It does not send article text to an external AI service merely to produce the quick summary.

### Persistence and sync

The Android cache keeps recent stories locally. URLs are canonicalized to remove common tracking parameters before cache deduplication.

Opening the app is cache-first: the saved feed is displayed immediately and sources are only fetched when their per-source refresh interval has elapsed. The UI and the background worker share the same `RefreshStateStore`, so scheduled work does not cause a redundant fetch when the app is opened. A manual refresh still forces every active source to be checked. Incoming items are merged with the existing cache, so old stories remain visible while new stories are added in chronological order.

Supabase acts as the shared news ingestion layer. The mobile application only uses the publishable API key; privileged database access remains inside the Edge Function. The ingestion endpoint validates, limits and deduplicates incoming items before writing to `news_items`.

### Reader preferences and offline cache

Display settings are available from the home header and the reader: theme (system/light/dark), font family and reader text size. Text size affects article text only, leaving the app chrome untouched. Previously chosen preferences are migrated from the older dark-mode setting.

Fully extracted articles are cached locally (up to 120 items) with their blocks, inline formatting, quick summary and extraction metadata. Reopening a cached article works without a network request, and English articles keep the manual translation action available.

### Stories without a publication date

Some publishers only expose the date on the article page, so a homepage crawl can
collect stories without a timestamp. Those stories are no longer pushed to the bottom
of the feed: `FeedDates` (Android) and `inferMissingDates` (web) anchor them just below
the newest dated story of the same batch, keeping discovery order. Once an Android item
is cached it keeps the inferred timestamp and drifts down naturally as newer stories
arrive, so a date-less source cannot hide important news indefinitely.

The generic web crawler also reads the date from each card (not the homepage metadata),
using `<time>`, Open Graph, JSON-LD and URL/date patterns as fallbacks.

### Chronological feed and image quality

Stories are shown in a single list, newest first, but not in blocks grouped by publisher. `FeedInterleaver` allows at most two consecutive stories from the same source and, when that limit is reached, pulls a story from another source published within the last 30 minutes. This looks naturally mixed while still being driven by publication time; older stories are never pulled in front of recent ones. Sources that only expose the publication date in the URL (UOL among them) get a date fallback from that path, so they no longer fall to the bottom with an unknown timestamp.

`ImageQuality` is the shared filter for feed cards, article hero images, reader images and cached articles. It rejects author/reporter portraits (Portuguese and English), avatars, social icons and tiny images. This prevents columnist photos from being stored as article images, including in older cached articles.

English sources such as Reuters are normalized to English even when they were saved by an older version of the app, so the manual translation action stays available. Reuters uses a Google News mirror when its own site blocks unauthenticated crawlers.

### Validation

`FeedMerger`, `FeedInterleaver` and `ImageQuality` contain the pure feed/image rules used by the app and are covered by JVM unit tests (`gradle :app:testDebugUnitTest`). The Android APK workflow runs these tests before assembling the debug APK.

The web client has its own checks: `cd web && npm run check` runs TypeScript and the
date-inference unit tests, and `npm run lint` runs ESLint. The web build workflow runs
both before `npm run build`.

## Web client

The `web/` folder contains a Next.js version of the reader. It crawls a subset of the
Android sources, exposes `/api/news` and `/api/news/<source>` routes, and renders the
same chronological feed. Source IDs, names and categories mirror the Android
`SourceRegistry`; the web build intentionally supports fewer outlets because it crawls
homepages during build/ISR instead of on-device.

```bash
cd web
npm ci
npm run dev        # local development
npm run check      # type check + unit tests
npm run lint       # ESLint
npm run build      # production build
```

## Project status

The Android foundation, feed ingestion, source-specific crawling, article extraction, local caching, background refresh, translation, reader UI and Supabase synchronization are implemented. The project is still under active development, with additional source-specific extraction rules and richer personalization planned.

## Security notes

Publishable Supabase keys are expected to be public in mobile applications. They must never be granted privileged database permissions. The `news-sync` Edge Function is the only component that uses the project's secret key to write to the database.

The Android sync endpoint and publishable key are no longer hardcoded. Provide them via
`local.properties` (git-ignored), Gradle properties or environment variables:

```properties
# local.properties
newsrss.supabaseFunctionUrl=https://<project>.supabase.co/functions/v1/news-sync
newsrss.supabasePublishableKey=sb_publishable_...
```

Equivalent Gradle properties: `newsrssSupabaseFunctionUrl`, `newsrssSupabasePublishableKey`.
Equivalent environment variables: `NEWSRSS_SUPABASE_FUNCTION_URL`,
`NEWSRSS_SUPABASE_PUBLISHABLE_KEY`. When they are absent, publishing is skipped and the
app keeps working with the local cache.

## License

MIT. See [LICENSE](LICENSE).
