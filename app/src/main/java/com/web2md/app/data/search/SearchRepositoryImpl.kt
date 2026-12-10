package com.web2md.app.data.search

import com.web2md.app.domain.markdown.UrlNormalizer
import com.web2md.app.domain.model.NaverCategory
import com.web2md.app.domain.model.SearchResultItem
import com.web2md.app.domain.usecase.SearchRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup

class SearchRepositoryImpl(
    private val httpClient: OkHttpClient,
    private val naverBaseUrl: String = "https://openapi.naver.com",
    private val googleBaseUrl: String = "https://www.googleapis.com"
) : SearchRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override suspend fun searchNaver(
        query: String,
        category: NaverCategory,
        clientId: String,
        clientSecret: String,
        display: Int
    ): Result<List<SearchResultItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "${naverBaseUrl.trimEnd('/')}/v1/search/${category.apiPath}.json"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("query", query)
                .addQueryParameter("display", display.coerceIn(1, 30).toString())
                .build()

            val request = Request.Builder()
                .url(url)
                .header("X-Naver-Client-Id", clientId.trim())
                .header("X-Naver-Client-Secret", clientSecret.trim())
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("네이버 검색 API 오류 (HTTP ${response.code}): ${extractErrorSnippet(body)}")
                }
                val parsed = json.decodeFromString<NaverSearchResponse>(body)
                parsed.items.mapNotNull { item ->
                    val targetUrl = item.originallink?.takeIf { it.isNotBlank() } ?: item.link
                    if (targetUrl.isBlank()) return@mapNotNull null
                    SearchResultItem(
                        title = stripHtml(item.title).ifBlank { targetUrl },
                        url = targetUrl,
                        snippet = stripHtml(item.description),
                        source = item.bloggername?.takeIf { it.isNotBlank() } ?: UrlNormalizer.extractHost(targetUrl),
                        publishedDate = item.postdate ?: item.pubDate
                    )
                }
            }
        }
    }

    override suspend fun searchGoogle(
        query: String,
        apiKey: String,
        cseId: String,
        num: Int
    ): Result<List<SearchResultItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "${googleBaseUrl.trimEnd('/')}/customsearch/v1"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("key", apiKey.trim())
                .addQueryParameter("cx", cseId.trim())
                .addQueryParameter("q", query)
                .addQueryParameter("num", num.coerceIn(1, 10).toString())
                .build()

            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("구글 검색 API 오류 (HTTP ${response.code}): ${extractErrorSnippet(body)}")
                }
                val parsed = json.decodeFromString<GoogleSearchResponse>(body)
                parsed.items.mapNotNull { item ->
                    if (item.link.isBlank()) return@mapNotNull null
                    SearchResultItem(
                        title = item.title.ifBlank { item.link },
                        url = item.link,
                        snippet = item.snippet.replace("\n", " ").trim(),
                        source = item.displayLink?.takeIf { it.isNotBlank() } ?: UrlNormalizer.extractHost(item.link)
                    )
                }
            }
        }
    }

    private fun stripHtml(raw: String): String = Jsoup.parse(raw).text().trim()

    private fun extractErrorSnippet(body: String): String {
        return body.replace(Regex("""\s+"""), " ").take(160).ifBlank { "응답 본문 없음" }
    }
}

@Serializable
internal data class NaverSearchResponse(
    val items: List<NaverSearchItem> = emptyList()
)

@Serializable
internal data class NaverSearchItem(
    val title: String = "",
    val link: String = "",
    val originallink: String? = null,
    val description: String = "",
    val bloggername: String? = null,
    val postdate: String? = null,
    val pubDate: String? = null
)

@Serializable
internal data class GoogleSearchResponse(
    val items: List<GoogleSearchItem> = emptyList()
)

@Serializable
internal data class GoogleSearchItem(
    val title: String = "",
    val link: String = "",
    val snippet: String = "",
    @SerialName("displayLink") val displayLink: String? = null
)
