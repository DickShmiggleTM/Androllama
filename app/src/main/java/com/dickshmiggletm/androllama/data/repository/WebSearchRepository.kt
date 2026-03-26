package com.dickshmiggletm.androllama.data.repository

import com.dickshmiggletm.androllama.data.db.dao.WebSearchCacheDao
import com.dickshmiggletm.androllama.data.db.entities.WebSearchCacheEntity
import com.dickshmiggletm.androllama.data.preferences.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WebSearchRepository @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val cacheDao: WebSearchCacheDao,
    private val preferences: AppPreferences,
    private val json: Json
) {
    private val CACHE_TTL_MS = 30 * 60 * 1000L  // 30 minutes

    suspend fun search(query: String, maxResults: Int = 5): List<SearchResultItem> =
        withContext(Dispatchers.IO) {
            // Check cache first
            val cached = cacheDao.getCachedResult(query)
            if (cached != null) {
                return@withContext json.decodeFromString<List<SearchResultItem>>(cached.resultsJson)
            }

            val engine = preferences.getAllSettings()["webSearchEngine"] as? String ?: "duckduckgo"
            val results = when (engine) {
                "brave" -> searchBrave(query, maxResults)
                else -> searchDuckDuckGo(query, maxResults)
            }

            // Cache results
            val resultsJson = json.encodeToString(results)
            cacheDao.insertCache(
                WebSearchCacheEntity(
                    query = query,
                    resultsJson = resultsJson,
                    expiresAt = System.currentTimeMillis() + CACHE_TTL_MS
                )
            )

            results
        }

    private fun searchDuckDuckGo(query: String, maxResults: Int): List<SearchResultItem> {
        val encodedQuery = java.net.URLEncoder.encode(query, "UTF-8")
        val url = "https://html.duckduckgo.com/html/?q=$encodedQuery"

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android 15) AppleWebKit/537.36")
            .get()
            .build()

        val response = okHttpClient.newCall(request).execute()
        val html = response.body?.string() ?: return emptyList()
        val doc = Jsoup.parse(html)

        return doc.select(".result__body").take(maxResults).mapNotNull { element ->
            val title = element.select(".result__title").text().ifBlank { null } ?: return@mapNotNull null
            val snippet = element.select(".result__snippet").text()
            val urlElement = element.select(".result__url").text()
            SearchResultItem(
                title = title,
                snippet = snippet,
                url = urlElement
            )
        }
    }

    private fun searchBrave(query: String, maxResults: Int): List<SearchResultItem> {
        val apiKey = kotlinx.coroutines.runBlocking { preferences.getAllSettings() }["braveApiKey"] as? String
            ?: return searchDuckDuckGo(query, maxResults) // fallback

        val encodedQuery = java.net.URLEncoder.encode(query, "UTF-8")
        val url = "https://api.search.brave.com/res/v1/web/search?q=$encodedQuery&count=$maxResults"

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("X-Subscription-Token", apiKey)
            .get()
            .build()

        val response = okHttpClient.newCall(request).execute()
        if (!response.isSuccessful) return emptyList()
        val body = response.body?.string() ?: return emptyList()

        // Parse basic JSON structure
        val results = mutableListOf<SearchResultItem>()
        val regex = """"title"\s*:\s*"([^"]+)".*?"url"\s*:\s*"([^"]+)".*?"description"\s*:\s*"([^"]+)"""".toRegex(RegexOption.DOT_MATCHES_ALL)
        regex.findAll(body).take(maxResults).forEach { match ->
            results.add(
                SearchResultItem(
                    title = match.groupValues[1],
                    url = match.groupValues[2],
                    snippet = match.groupValues[3]
                )
            )
        }
        return results
    }

    suspend fun fetchWebPage(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Android 15) AppleWebKit/537.36")
            .get()
            .build()

        val response = okHttpClient.newCall(request).execute()
        val html = response.body?.string() ?: return@withContext ""
        // Strip HTML tags to get readable text
        Jsoup.parse(html).text().take(4000)  // limit to ~4k chars
    }
}

@kotlinx.serialization.Serializable
data class SearchResultItem(
    val title: String,
    val url: String,
    val snippet: String
)

