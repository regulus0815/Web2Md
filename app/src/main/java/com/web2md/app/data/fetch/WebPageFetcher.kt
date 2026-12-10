package com.web2md.app.data.fetch

import com.web2md.app.domain.markdown.HtmlToMarkdownConverter
import com.web2md.app.domain.markdown.UrlNormalizer
import com.web2md.app.domain.model.ExtractedArticle
import com.web2md.app.domain.usecase.ArticleExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.dankito.readability4j.Readability4J
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.time.LocalDate

/**
 * OkHttp로 웹페이지 HTML을 가져온 뒤 Readability4J로 광고·메뉴를 제거하고
 * 로컬 HtmlToMarkdownConverter로 Markdown 본문을 생성합니다.
 */
class WebPageFetcher(
    private val httpClient: OkHttpClient
) : ArticleExtractor {

    companion object {
        private const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    }

    override suspend fun extract(url: String): Result<ExtractedArticle> = withContext(Dispatchers.IO) {
        runCatching {
            val originalNormalized = UrlNormalizer.normalizeInputUrl(url)
            val fetchUrl = UrlNormalizer.toFetchableUrl(originalNormalized)

            val request = Request.Builder()
                .url(fetchUrl)
                .header("User-Agent", MOBILE_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "ko-KR,ko;q=0.9,en-US;q=0.8,en;q=0.7")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("페이지를 불러오지 못했습니다 (HTTP ${response.code})")
                }
                val finalUrl = response.request.url.toString()
                val html = response.body?.string().orEmpty()
                if (html.isBlank()) {
                    throw IllegalStateException("페이지 내용이 비어 있습니다.")
                }

                parseHtmlToArticle(
                    html = html,
                    sourceUrl = originalNormalized,
                    baseUrl = finalUrl
                )
            }
        }
    }

    internal fun parseHtmlToArticle(
        html: String,
        sourceUrl: String,
        baseUrl: String
    ): ExtractedArticle {
        val doc = Jsoup.parse(html, baseUrl)
        val readability = Readability4J(baseUrl, html)
        val article = readability.parse()

        val title = article.title?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst("meta[property=og:title]")?.attr("content")?.takeIf { it.isNotBlank() }
            ?: doc.title().takeIf { it.isNotBlank() }
            ?: UrlNormalizer.extractHost(sourceUrl)

        val contentHtml = article.content?.takeIf { it.isNotBlank() }
            ?: doc.selectFirst(".se-main-container, article, main, #content, .post-content, .entry-content")?.html()
            ?: doc.body().html()

        val markdown = HtmlToMarkdownConverter.convert(contentHtml, baseUrl)
            .ifBlank { doc.body().text().trim() }

        if (markdown.isBlank()) {
            throw IllegalStateException("본문 텍스트를 추출하지 못했습니다. (로그인 필요 또는 자바스크립트 전용 페이지일 수 있습니다)")
        }

        return ExtractedArticle(
            title = title.trim(),
            url = sourceUrl,
            contentMarkdown = markdown,
            excerpt = article.excerpt?.takeIf { it.isNotBlank() },
            author = article.byline?.takeIf { it.isNotBlank() },
            fetchedDate = LocalDate.now()
        )
    }
}
