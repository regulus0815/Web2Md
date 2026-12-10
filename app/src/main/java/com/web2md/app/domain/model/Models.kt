package com.web2md.app.domain.model

import java.time.LocalDate

enum class SearchEngine(val displayName: String) {
    NAVER("네이버"),
    GOOGLE("구글")
}

enum class NaverCategory(val apiPath: String, val displayName: String) {
    WEBKR("webkr", "웹문서"),
    BLOG("blog", "블로그"),
    NEWS("news", "뉴스"),
    ENCYC("encyc", "백과")
}

enum class SaveMode {
    INDIVIDUAL,
    MERGED
}

data class SearchResultItem(
    val title: String,
    val url: String,
    val snippet: String,
    val source: String,
    val publishedDate: String? = null
)

data class ExtractedArticle(
    val title: String,
    val url: String,
    val contentMarkdown: String,
    val excerpt: String? = null,
    val author: String? = null,
    val fetchedDate: LocalDate = LocalDate.now()
)

data class SaveOutcome(
    val fileName: String,
    val uriString: String?,
    val success: Boolean,
    val errorMessage: String? = null
)

data class AppSettings(
    val naverClientId: String = "",
    val naverClientSecret: String = "",
    val googleApiKey: String = "",
    val googleCseId: String = "",
    val defaultEngine: SearchEngine = SearchEngine.NAVER,
    val safTreeUri: String? = null,
    val defaultTags: List<String> = listOf("webclip")
) {
    val hasNaverKeys: Boolean
        get() = naverClientId.isNotBlank() && naverClientSecret.isNotBlank()

    val hasGoogleKeys: Boolean
        get() = googleApiKey.isNotBlank() && googleCseId.isNotBlank()
}
