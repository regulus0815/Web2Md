package com.web2md.app.domain.markdown

import org.junit.Assert.assertEquals
import org.junit.Test

class UrlNormalizerTest {

    @Test
    fun `extracts first url from shared text`() {
        val shared = "좋은 글 공유합니다! https://example.com/posts/42?lang=ko 확인해보세요."
        assertEquals("https://example.com/posts/42?lang=ko", UrlNormalizer.extractFirstUrl(shared))
    }

    @Test
    fun `converts desktop naver blog url to mobile url`() {
        assertEquals(
            "https://m.blog.naver.com/myblog/2233445566",
            UrlNormalizer.toFetchableUrl("https://blog.naver.com/myblog/2233445566")
        )
        assertEquals(
            "https://m.blog.naver.com/myblog/2233445566",
            UrlNormalizer.toFetchableUrl("https://blog.naver.com/PostView.naver?blogId=myblog&logNo=2233445566")
        )
    }
}
