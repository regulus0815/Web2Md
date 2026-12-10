package com.web2md.app

import android.app.Application
import com.web2md.app.data.fetch.WebPageFetcher
import com.web2md.app.data.search.SearchRepositoryImpl
import com.web2md.app.data.settings.SecureSettingsRepository
import com.web2md.app.data.storage.SafFileRepository
import com.web2md.app.domain.usecase.ConvertUrlToMarkdownUseCase
import com.web2md.app.domain.usecase.SaveMarkdownUseCase
import com.web2md.app.domain.usecase.SearchWebUseCase
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(application: Application) {
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val settingsRepository = SecureSettingsRepository(application)
    val safFileRepository = SafFileRepository(application)
    val searchRepository = SearchRepositoryImpl(httpClient)
    val webPageFetcher = WebPageFetcher(httpClient)

    val searchWebUseCase = SearchWebUseCase(searchRepository)
    val convertUrlToMarkdownUseCase = ConvertUrlToMarkdownUseCase(webPageFetcher)
    val saveMarkdownUseCase = SaveMarkdownUseCase(safFileRepository)
}

class Web2MdApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
