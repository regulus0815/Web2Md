package com.web2md.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import com.web2md.app.domain.markdown.UrlNormalizer
import com.web2md.app.ui.search.SearchScreen
import com.web2md.app.ui.search.SearchViewModel
import com.web2md.app.ui.settings.SettingsScreen
import com.web2md.app.ui.settings.SettingsViewModel
import com.web2md.app.ui.theme.Web2MdTheme
import com.web2md.app.ui.url.UrlConvertScreen
import com.web2md.app.ui.url.UrlConvertViewModel

private enum class MainTab(val title: String, val icon: ImageVector) {
    SEARCH("검색", Icons.Default.Search),
    URL("URL 변환", Icons.Default.Link),
    SETTINGS("설정", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {

    private var pendingSharedUrl by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShareIntent(intent)

        val container = (application as Web2MdApp).container

        setContent {
            Web2MdTheme {
                Web2MdRoot(
                    container = container,
                    sharedUrl = pendingSharedUrl,
                    onConsumeSharedUrl = { pendingSharedUrl = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val url = UrlNormalizer.extractFirstUrl(sharedText)
            if (!url.isNullOrBlank()) {
                pendingSharedUrl = url
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Web2MdRoot(
    container: AppContainer,
    sharedUrl: String?,
    onConsumeSharedUrl: () -> Unit
) {
    var currentTab by remember { mutableStateOf(MainTab.SEARCH) }

    val searchViewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory(container))
    val urlViewModel: UrlConvertViewModel = viewModel(factory = UrlConvertViewModel.Factory(container))
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(container))

    // 외부 앱 '공유하기'로 URL이 전달되면 URL 변환 탭으로 이동 후 즉시 변환·미리보기 실행
    LaunchedEffect(sharedUrl) {
        if (!sharedUrl.isNullOrBlank()) {
            currentTab = MainTab.URL
            urlViewModel.fetchAndPreview(sharedUrl)
            onConsumeSharedUrl()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Web2Md · ${currentTab.title}") }
            )
        },
        bottomBar = {
            NavigationBar {
                MainTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title) }
                    )
                }
            }
        }
    ) { innerPadding ->
        when (currentTab) {
            MainTab.SEARCH -> SearchScreen(
                viewModel = searchViewModel,
                onOpenSettings = { currentTab = MainTab.SETTINGS },
                modifier = Modifier.padding(innerPadding)
            )
            MainTab.URL -> UrlConvertScreen(
                viewModel = urlViewModel,
                onOpenSettings = { currentTab = MainTab.SETTINGS },
                modifier = Modifier.padding(innerPadding)
            )
            MainTab.SETTINGS -> SettingsScreen(
                viewModel = settingsViewModel,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
