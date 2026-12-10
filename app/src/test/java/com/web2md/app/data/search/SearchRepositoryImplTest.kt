package com.web2md.app.data.search

import com.web2md.app.domain.model.NaverCategory
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SearchRepositoryImplTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: SearchRepositoryImpl

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val baseUrl = server.url("/").toString()
        repository = SearchRepositoryImpl(
            httpClient = OkHttpClient(),
            naverBaseUrl = baseUrl,
            googleBaseUrl = baseUrl
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `parses naver search json and strips html highlight tags`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "items": [
                    {
                      "title": "<b>코틀린</b> 마크다운 정리",
                      "link": "https://blog.naver.com/user/123",
                      "description": "안드로이드 &amp; <b>코틀린</b> 예제",
                      "bloggername": "개발블로그"
                    }
                  ]
                }
                """.trimIndent()
            )
        )

        val result = repository.searchNaver(
            query = "코틀린",
            category = NaverCategory.BLOG,
            clientId = "id",
            clientSecret = "secret"
        )

        assertTrue(result.isSuccess)
        val items = result.getOrThrow()
        assertEquals(1, items.size)
        assertEquals("코틀린 마크다운 정리", items[0].title)
        assertEquals("안드로이드 & 코틀린 예제", items[0].snippet)
        assertEquals("개발블로그", items[0].source)
    }

    @Test
    fun `parses google custom search json`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "items": [
                    {
                      "title": "Android Developers",
                      "link": "https://developer.android.com/compose",
                      "snippet": "Jetpack Compose is Android's modern toolkit.",
                      "displayLink": "developer.android.com"
                    }
                  ]
                }
                """.trimIndent()
            )
        )

        val result = repository.searchGoogle(
            query = "Jetpack Compose",
            apiKey = "key",
            cseId = "cx"
        )

        assertTrue(result.isSuccess)
        val items = result.getOrThrow()
        assertEquals(1, items.size)
        assertEquals("Android Developers", items[0].title)
        assertEquals("developer.android.com", items[0].source)
    }
}
