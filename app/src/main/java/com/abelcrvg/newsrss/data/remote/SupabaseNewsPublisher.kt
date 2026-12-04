package com.abelcrvg.newsrss.data.remote

import com.abelcrvg.newsrss.BuildConfig
import com.abelcrvg.newsrss.core.feed.FeedItem
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object SupabaseNewsPublisher {
    // Configured from local.properties / environment / Gradle properties so the
    // deploy target and keys are not hardcoded in source.
    private val functionUrl: String = BuildConfig.SUPABASE_FUNCTION_URL.trim()
    private val publishableKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim()

    fun publish(items: List<FeedItem>) {
        if (items.isEmpty() || functionUrl.isBlank() || publishableKey.isBlank()) return
        runCatching {
            val connection = (URL(functionUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 20_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $publishableKey")
                setRequestProperty("apikey", publishableKey)
                setRequestProperty("Content-Type", "application/json")
            }
            val payload = JSONArray().apply {
                items.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("sourceId", item.sourceId)
                        put("title", item.title)
                        put("url", item.url)
                        put("summary", item.summary ?: JSONObject.NULL)
                        put("publishedAt", item.publishedAt?.toString() ?: JSONObject.NULL)
                        put("imageUrl", item.imageUrl ?: JSONObject.NULL)
                    })
                }
            }
            connection.outputStream.use { output ->
                output.write(JSONObject().put("items", payload).toString().toByteArray(Charsets.UTF_8))
            }
            connection.inputStream.use { it.readBytes() }
            connection.disconnect()
        }
    }
}
