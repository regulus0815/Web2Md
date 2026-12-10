package com.web2md.app.ui.url

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.web2md.app.AppContainer
import com.web2md.app.domain.markdown.FrontmatterBuilder
import com.web2md.app.domain.model.AppSettings
import com.web2md.app.domain.model.ExtractedArticle
import com.web2md.app.domain.model.SaveMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UrlConvertUiState(
    val urlInput: String = "",
    val extraTagsInput: String = "",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val extractedArticle: ExtractedArticle? = null,
    val previewMarkdown: String = "",
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val settings: AppSettings = AppSettings()
)

class UrlConvertViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _uiState = MutableStateFlow(UrlConvertUiState())
    val uiState: StateFlow<UrlConvertUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            container.settingsRepository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
    }

    fun updateUrl(url: String) {
        _uiState.update { it.copy(urlInput = url, errorMessage = null) }
    }

    fun updateExtraTags(tags: String) {
        _uiState.update { state ->
            val updated = state.copy(extraTagsInput = tags)
            val article = updated.extractedArticle
            if (article != null) {
                updated.copy(
                    previewMarkdown = FrontmatterBuilder.buildSingleDocument(
                        article = article,
                        tags = collectTags(updated)
                    )
                )
            } else {
                updated
            }
        }
    }

    fun fetchAndPreview(overrideUrl: String? = null) {
        val targetUrl = (overrideUrl ?: _uiState.value.urlInput).trim()
        if (targetUrl.isBlank()) {
            _uiState.update { it.copy(errorMessage = "변환할 URL을 입력해 주세요.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    urlInput = targetUrl,
                    isLoading = true,
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val result = container.convertUrlToMarkdownUseCase(targetUrl)
            result.onSuccess { article ->
                val state = _uiState.value
                val preview = FrontmatterBuilder.buildSingleDocument(
                    article = article,
                    tags = collectTags(state)
                )
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        extractedArticle = article,
                        previewMarkdown = preview
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        extractedArticle = null,
                        previewMarkdown = "",
                        errorMessage = err.message ?: "페이지 변환에 실패했습니다."
                    )
                }
            }
        }
    }

    fun savePreviewedArticle() {
        val state = _uiState.value
        val article = state.extractedArticle ?: return
        if (state.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
            val outcomes = container.saveMarkdownUseCase.saveArticles(
                treeUriString = state.settings.safTreeUri,
                articles = listOf(article),
                saveMode = SaveMode.INDIVIDUAL,
                tags = collectTags(state)
            )
            val outcome = outcomes.firstOrNull()
            if (outcome?.success == true) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        statusMessage = "저장 완료: ${outcome.fileName}"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = outcome?.errorMessage ?: "저장에 실패했습니다."
                    )
                }
            }
        }
    }

    private fun collectTags(state: UrlConvertUiState): List<String> = buildList {
        addAll(state.settings.defaultTags)
        addAll(state.extraTagsInput.split(",").map { it.trim() }.filter { it.isNotBlank() })
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = UrlConvertViewModel(container) as T
    }
}
