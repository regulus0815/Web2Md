package com.web2md.app.domain.markdown

import java.net.URI

/**
 * URL 정규화, 네이버 블로그 모바일 URL 전환 및 공유 텍스트에서 URL 추출을 담당합니다.
 */
object UrlNormalizer {

    private val urlRegex = Regex("""https?://[^\s<>"'\]\)]+""")
    private val naverBlogPostRegex = Regex(
        pattern = """^https?://(?:www\.)?blog\.naver\.com/([^/?#]+)/(\d+).*$""",
        option = RegexOption.IGNORE_CASE
    )
    private val naverPostViewRegex = Regex(
        pattern = """^https?://(?:www\.)?blog\.naver\.com/PostView\.(?:naver|nhn)\?(.*)$""",
        option = RegexOption.IGNORE_CASE
    )

    /**
     * 공유 시트 등으로 전달된 임의의 텍스트에서 첫 번째 http(s) URL을 추출합니다.
     */
    fun extractFirstUrl(rawText: String): String? {
        val match = urlRegex.find(rawText.trim()) ?: return null
        return match.value.trimEnd('.', ',', ';', ')', ']')
    }

    /**
     * 사용자가 입력한 URL에 스킴이 빠진 경우 https:// 를 보정합니다.
     */
    fun normalizeInputUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    /**
     * 데스크톱 네이버 블로그는 본문이 iframe 내부에 있어 정적 파싱이 실패하므로
     * 모바일 URL(m.blog.naver.com)로 변환해 본문을 직접 가져올 수 있게 합니다.
     */
    fun toFetchableUrl(url: String): String {
        val normalized = normalizeInputUrl(url)

        naverBlogPostRegex.matchEntire(normalized)?.let { match ->
            val blogId = match.groupValues[1]
            val logNo = match.groupValues[2]
            return "https://m.blog.naver.com/$blogId/$logNo"
        }

        naverPostViewRegex.matchEntire(normalized)?.let { match ->
            val query = match.groupValues[1]
            val params = query.split("&").mapNotNull { pair ->
                val parts = pair.split("=", limit = 2)
                if (parts.size == 2) parts[0] to parts[1] else null
            }.toMap()
            val blogId = params["blogId"]
            val logNo = params["logNo"]
            if (!blogId.isNullOrBlank() && !logNo.isNullOrBlank()) {
                return "https://m.blog.naver.com/$blogId/$logNo"
            }
        }

        return normalized
    }

    fun extractHost(url: String): String {
        return try {
            URI(normalizeInputUrl(url)).host?.removePrefix("www.") ?: url
        } catch (_: Exception) {
            url
        }
    }
}
