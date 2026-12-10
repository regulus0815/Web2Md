package com.web2md.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.web2md.app.AppContainer
import com.web2md.app.domain.model.AppSettings
import com.web2md.app.domain.model.ExtractedArticle
import com.web2md.app.domain.model.NaverCategory
import com.web2md.app.domain.model.SaveMode
import com.web2md.app.domain.model.SearchEngine
import com.web2md.app.domain.model.SearchResultItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val engine: SearchEngine = SearchEngine.NAVER,
    val naverCategory: NaverCategory = NaverCategory.WEBKR,
    val results: List<SearchResultItem> = emptyList(),
    val selectedUrls: Set<String> = emptySet(),
    val saveMode: SaveMode = SaveMode.INDIVIDUAL,
    val extraTagsInput: String = "",
    val isSearching: Boolean = false,
    val isSaving: Boolean = false,
    val saveProgressText: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val settings: AppSettings = AppSettings()
)

class SearchViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            container.settingsRepository.settingsFlow.collect { settings ->
                _uiState.update { state ->
                    // 현재 선택된 엔진에 키가 없고 다른 엔진에 키가 있으면 자동 전환
                    val autoEngine = when {
                        state.engine == SearchEngine.NAVER && !settings.hasNaverKeys && settings.hasGoogleKeys -> SearchEngine.GOOGLE
                        state.engine == SearchEngine.GOOGLE && !settings.hasGoogleKeys && settings.hasNaverKeys -> SearchEngine.NAVER
                        else -> state.engine
                    }
                    state.copy(settings = settings, engine = autoEngine)
                }
            }
        }
    }

    fun updateQuery(query: String) {
        _uiState.update { it.copy(query = query, errorMessage = null) }
    }

    fun selectEngine(engine: SearchEngine) {
        _uiState.update { it.copy(engine = engine, errorMessage = null) }
    }

    fun selectNaverCategory(category: NaverCategory) {
        _uiState.update { it.copy(naverCategory = category) }
    }

    fun updateSaveMode(mode: SaveMode) {
        _uiState.update { it.copy(saveMode = mode) }
    }

    fun updateExtraTags(tags: String) {
        _uiState.update { it.copy(extraTagsInput = tags) }
    }

    fun toggleSelect(url: String) {
        _uiState.update { state ->
            val next = if (url in state.selectedUrls) state.selectedUrls - url else state.selectedUrls + url
            state.copy(selectedUrls = next)
        }
    }

    fun toggleSelectAll() {
        _uiState.update { state ->
            val allUrls = state.results.map { it.url }.toSet()
            val next = if (state.selectedUrls.size == allUrls.size) emptySet() else allUrls
            state.copy(selectedUrls = next)
        }
    }

    fun clearStatus() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun search() {
        val state = _uiState.value
        if (state.isSearching) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(isSearching = true, errorMessage = null, statusMessage = null)
            }
            val result = container.searchWebUseCase(
                query = state.query,
                engine = state.engine,
                naverCategory = state.naverCategory,
                settings = state.settings
            )
            result.onSuccess { items ->
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        results = items,
                        selectedUrls = emptySet(),
                        statusMessage = if (items.isEmpty()) "검색 결과가 없습니다." else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        errorMessage = err.message ?: "검색 중 오류가 발생했습니다."
                    )
                }
            }
        }
    }

    fun saveSelected() {
        val state = _uiState.value
        if (state.isSaving) return
        val targets = state.results.filter { it.url in state.selectedUrls }
        if (targets.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "저장할 항목을 하나 이상 선택해 주세요.") }
            return
        }
        if (state.settings.safTreeUri.isNullOrBlank()) {
            _uiState.update { it.copy(errorMessage = "저장 폴더가 설정되지 않았습니다. 설정 탭에서 폴더를 먼저 선택해 주세요.") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSaving = true,
                    errorMessage = null,
                    statusMessage = null,
                    saveProgressText = "0 / ${targets.size} 변환 중..."
                )
            }

            val extracted = mutableListOf<ExtractedArticle>()
            val failedUrls = mutableListOf<String>()

            targets.forEachIndexed { idx, item ->
                _uiState.update {
                    it.copy(saveProgressText = "${idx + 1} / ${targets.size} 본문 추출 중...")
                }
                val articleResult = container.convertUrlToMarkdownUseCase(item.url)
                articleResult.onSuccess { article ->
                    extracted.add(article)
                }.onFailure {
                    failedUrls.add(item.title)
                }
            }

            if (extracted.isEmpty()) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveProgressText = null,
                        errorMessage = "선택한 페이지에서 본문을 추출하지 못했습니다."
                    )
                }
                return@launch
            }

            _uiState.update { it.copy(saveProgressText = "Markdown 파일 저장 중...") }

            val tags = buildList {
                addAll(state.settings.defaultTags)
                addAll(
                    state.extraTagsInput.split(",")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                )
            }

            val outcomes = container.saveMarkdownUseCase.saveArticles(
                treeUriString = state.settings.safTreeUri,
                articles = extracted,
                saveMode = state.saveMode,
                query = state.query,
                tags = tags
            )

            val savedCount = outcomes.count { it.success }
            val firstError = outcomes.firstOrNull { !it.success }?.errorMessage
            val summary = buildString {
                if (savedCount > 0) {
                    append("${savedCount}개 파일 저장 완료")
                    val names = outcomes.filter { it.success }.joinToString(", ") { it.fileName }
                    append(" ($names)")
                }
                if (failedUrls.isNotEmpty()) {
                    if (isNotEmpty()) append("\n")
                    append("추출 실패 ${failedUrls.size}건")
                }
                if (firstError != null && savedCount == 0) {
                    append(firstError)
                }
            }

            _uiState.update {
                it.copy(
                    isSaving = false,
                    saveProgressText = null,
                    statusMessage = if (savedCount > 0) summary else null,
                    errorMessage = if (savedCount == 0) summary else null
                )
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SearchViewModel(container) as T
    }
}
