package com.web2md.app.domain.usecase

import com.web2md.app.domain.markdown.FileNameSanitizer
import com.web2md.app.domain.markdown.FrontmatterBuilder
import com.web2md.app.domain.model.AppSettings
import com.web2md.app.domain.model.ExtractedArticle
import com.web2md.app.domain.model.NaverCategory
import com.web2md.app.domain.model.SaveMode
import com.web2md.app.domain.model.SaveOutcome
import com.web2md.app.domain.model.SearchEngine
import com.web2md.app.domain.model.SearchResultItem
import java.time.LocalDate

interface SearchRepository {
    suspend fun searchNaver(
        query: String,
        category: NaverCategory,
        clientId: String,
        clientSecret: String,
        display: Int = 10
    ): Result<List<SearchResultItem>>

    suspend fun searchGoogle(
        query: String,
        apiKey: String,
        cseId: String,
        num: Int = 10
    ): Result<List<SearchResultItem>>
}

interface ArticleExtractor {
    suspend fun extract(url: String): Result<ExtractedArticle>
}

interface MarkdownStorage {
    suspend fun listExistingFileNames(treeUriString: String): Result<Set<String>>
    suspend fun writeMarkdownFile(
        treeUriString: String,
        fileName: String,
        content: String
    ): Result<String>
}

class SearchWebUseCase(
    private val searchRepository: SearchRepository
) {
    suspend operator fun invoke(
        query: String,
        engine: SearchEngine,
        naverCategory: NaverCategory,
        settings: AppSettings
    ): Result<List<SearchResultItem>> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("검색어를 입력해 주세요."))
        }

        return when (engine) {
            SearchEngine.NAVER -> {
                if (!settings.hasNaverKeys) {
                    Result.failure(
                        IllegalStateException("네이버 검색 API 키가 설정되지 않았습니다. 설정 탭에서 Client ID와 Secret을 입력해 주세요.")
                    )
                } else {
                    searchRepository.searchNaver(
                        query = trimmed,
                        category = naverCategory,
                        clientId = settings.naverClientId,
                        clientSecret = settings.naverClientSecret
                    )
                }
            }
            SearchEngine.GOOGLE -> {
                if (!settings.hasGoogleKeys) {
                    Result.failure(
                        IllegalStateException("구글 검색 API 키가 설정되지 않았습니다. 설정 탭에서 API Key와 Search Engine ID(cx)를 입력해 주세요.")
                    )
                } else {
                    searchRepository.searchGoogle(
                        query = trimmed,
                        apiKey = settings.googleApiKey,
                        cseId = settings.googleCseId
                    )
                }
            }
        }
    }
}

class ConvertUrlToMarkdownUseCase(
    private val articleExtractor: ArticleExtractor
) {
    suspend operator fun invoke(url: String): Result<ExtractedArticle> {
        if (url.isBlank()) {
            return Result.failure(IllegalArgumentException("URL을 입력해 주세요."))
        }
        return articleExtractor.extract(url)
    }
}

class SaveMarkdownUseCase(
    private val storage: MarkdownStorage
) {
    suspend fun saveArticles(
        treeUriString: String?,
        articles: List<ExtractedArticle>,
        saveMode: SaveMode,
        query: String? = null,
        tags: List<String> = emptyList(),
        date: LocalDate = LocalDate.now()
    ): List<SaveOutcome> {
        if (treeUriString.isNullOrBlank()) {
            return listOf(
                SaveOutcome(
                    fileName = "",
                    uriString = null,
                    success = false,
                    errorMessage = "저장 폴더가 지정되지 않았습니다. 설정 탭에서 저장 폴더를 먼저 선택해 주세요."
                )
            )
        }
        if (articles.isEmpty()) {
            return listOf(
                SaveOutcome(
                    fileName = "",
                    uriString = null,
                    success = false,
                    errorMessage = "저장할 문서가 없습니다."
                )
            )
        }

        val existingResult = storage.listExistingFileNames(treeUriString)
        val existingNames = existingResult.getOrElse { err ->
            return listOf(
                SaveOutcome(
                    fileName = "",
                    uriString = null,
                    success = false,
                    errorMessage = err.message ?: "저장 폴더에 접근할 수 없습니다. 폴더를 다시 선택해 주세요."
                )
            )
        }.toMutableSet()

        return when (saveMode) {
            SaveMode.INDIVIDUAL -> {
                articles.map { article ->
                    val fileName = FileNameSanitizer.buildUniqueFileName(
                        title = article.title,
                        date = article.fetchedDate,
                        existingFileNames = existingNames
                    )
                    val markdown = FrontmatterBuilder.buildSingleDocument(
                        article = article,
                        query = query,
                        tags = tags
                    )
                    val writeResult = storage.writeMarkdownFile(treeUriString, fileName, markdown)
                    if (writeResult.isSuccess) {
                        existingNames.add(fileName)
                        SaveOutcome(fileName = fileName, uriString = writeResult.getOrNull(), success = true)
                    } else {
                        SaveOutcome(
                            fileName = fileName,
                            uriString = null,
                            success = false,
                            errorMessage = writeResult.exceptionOrNull()?.message ?: "파일 저장 실패"
                        )
                    }
                }
            }
            SaveMode.MERGED -> {
                val mergedTitle = query?.takeIf { it.isNotBlank() } ?: articles.first().title
                val fileName = FileNameSanitizer.buildUniqueFileName(
                    title = mergedTitle,
                    date = date,
                    existingFileNames = existingNames
                )
                val markdown = FrontmatterBuilder.buildMergedDocument(
                    title = mergedTitle,
                    articles = articles,
                    query = query,
                    tags = tags,
                    date = date
                )
                val writeResult = storage.writeMarkdownFile(treeUriString, fileName, markdown)
                listOf(
                    if (writeResult.isSuccess) {
                        SaveOutcome(fileName = fileName, uriString = writeResult.getOrNull(), success = true)
                    } else {
                        SaveOutcome(
                            fileName = fileName,
                            uriString = null,
                            success = false,
                            errorMessage = writeResult.exceptionOrNull()?.message ?: "병합 파일 저장 실패"
                        )
                    }
                )
            }
        }
    }
}
