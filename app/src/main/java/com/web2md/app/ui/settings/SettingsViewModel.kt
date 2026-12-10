package com.web2md.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.web2md.app.AppContainer
import com.web2md.app.domain.model.SearchEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val naverClientId: String = "",
    val naverClientSecret: String = "",
    val googleApiKey: String = "",
    val googleCseId: String = "",
    val defaultEngine: SearchEngine = SearchEngine.NAVER,
    val folderLabel: String = "선택되지 않음",
    val defaultTagsInput: String = "webclip",
    val savedBanner: String? = null
)

class SettingsViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private var initializedFromStore = false

    init {
        viewModelScope.launch {
            container.settingsRepository.settingsFlow.collect { settings ->
                _uiState.update { current ->
                    val folderLabel = container.safFileRepository.getReadableFolderLabel(settings.safTreeUri)
                    if (!initializedFromStore) {
                        initializedFromStore = true
                        current.copy(
                            naverClientId = settings.naverClientId,
                            naverClientSecret = settings.naverClientSecret,
                            googleApiKey = settings.googleApiKey,
                            googleCseId = settings.googleCseId,
                            defaultEngine = settings.defaultEngine,
                            folderLabel = folderLabel,
                            defaultTagsInput = settings.defaultTags.joinToString(", ")
                        )
                    } else {
                        current.copy(
                            defaultEngine = settings.defaultEngine,
                            folderLabel = folderLabel
                        )
                    }
                }
            }
        }
    }

    fun updateNaverClientId(value: String) = _uiState.update { it.copy(naverClientId = value, savedBanner = null) }
    fun updateNaverClientSecret(value: String) = _uiState.update { it.copy(naverClientSecret = value, savedBanner = null) }
    fun updateGoogleApiKey(value: String) = _uiState.update { it.copy(googleApiKey = value, savedBanner = null) }
    fun updateGoogleCseId(value: String) = _uiState.update { it.copy(googleCseId = value, savedBanner = null) }
    fun updateDefaultTags(value: String) = _uiState.update { it.copy(defaultTagsInput = value, savedBanner = null) }

    fun onFolderSelected(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                container.safFileRepository.persistTreePermission(uri)
                container.settingsRepository.saveSafTreeUri(uri.toString())
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        folderLabel = container.safFileRepository.getReadableFolderLabel(uri.toString()),
                        savedBanner = "저장 폴더가 설정되었습니다."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(savedBanner = "폴더 권한 저장 실패: ${err.message}")
                }
            }
        }
    }

    fun saveAllSettings() {
        val state = _uiState.value
        viewModelScope.launch {
            container.settingsRepository.saveApiKeys(
                naverClientId = state.naverClientId,
                naverClientSecret = state.naverClientSecret,
                googleApiKey = state.googleApiKey,
                googleCseId = state.googleCseId
            )
            container.settingsRepository.saveDefaultTags(state.defaultTagsInput)
            _uiState.update { it.copy(savedBanner = "설정이 기기에 암호화 저장되었습니다.") }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(container) as T
    }
}
