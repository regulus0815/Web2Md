package com.web2md.app.domain.markdown

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlToMarkdownConverterTest {

    @Test
    fun `converts headings paragraphs links images and code blocks`() {
        val html = """
            <article>
                <h1>제목 테스트</h1>
                <p>이것은 <strong>굵은</strong> 텍스트와 <a href="/docs/guide">상대 링크</a>입니다.</p>
                <img data-src="https://cdn.example.com/pic.png" alt="예시 이미지" />
                <pre><code class="language-kotlin">fun main() = println("Hi")</code></pre>
                <script>alert('ignore me')</script>
            </article>
        """.trimIndent()

        val md = HtmlToMarkdownConverter.convert(html, baseUrl = "https://example.com/blog/post")

        assertTrue(md.contains("# 제목 테스트"))
        assertTrue(md.contains("**굵은**"))
        assertTrue(md.contains("[상대 링크](https://example.com/docs/guide)"))
        assertTrue(md.contains("![예시 이미지](https://cdn.example.com/pic.png)"))
        assertTrue(md.contains("```kotlin\nfun main() = println(\"Hi\")\n```"))
        assertFalse(md.contains("alert("))
    }

    @Test
    fun `converts nested lists and gfm table`() {
        val html = """
            <ul>
                <li>첫째
                    <ul>
                        <li>하위 항목</li>
                    </ul>
                </li>
                <li>둘째</li>
            </ul>
            <table>
                <tr><th>이름</th><th>값</th></tr>
                <tr><td>A</td><td>100</td></tr>
            </table>
        """.trimIndent()

        val md = HtmlToMarkdownConverter.convert(html)

        assertTrue(md.contains("- 첫째"))
        assertTrue(md.contains("  - 하위 항목"))
        assertTrue(md.contains("| 이름 | 값 |"))
        assertTrue(md.contains("| --- | --- |"))
        assertTrue(md.contains("| A | 100 |"))
    }
}
