package com.web2md.app.domain.markdown

import com.web2md.app.domain.model.ExtractedArticle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FrontmatterAndFileNameTest {

    @Test
    fun `sanitizes illegal characters and avoids duplicate file names`() {
        val date = LocalDate.of(2026, 12, 10)
        val first = FileNameSanitizer.buildUniqueFileName(
            title = "Kotlin: 안드로이드 / Markdown? 정리*",
            date = date,
            existingFileNames = emptySet()
        )
        assertEquals("20261210_Kotlin_안드로이드_Markdown_정리.md", first)

        val second = FileNameSanitizer.buildUniqueFileName(
            title = "Kotlin: 안드로이드 / Markdown? 정리*",
            date = date,
            existingFileNames = setOf(first)
        )
        assertEquals("20261210_Kotlin_안드로이드_Markdown_정리_2.md", second)
    }

    @Test
    fun `builds single and merged frontmatter with safe yaml escaping`() {
        val date = LocalDate.of(2026, 12, 10)
        val article = ExtractedArticle(
            title = """가이드: "Markdown" 정리""",
            url = "https://example.com/1",
            contentMarkdown = "본문 내용입니다.",
            fetchedDate = date
        )

        val single = FrontmatterBuilder.buildSingleDocument(
            article = article,
            query = "코틀린 가이드",
            tags = listOf("#webclip", "android study")
        )
        assertTrue(single.contains("""title: "가이드: \"Markdown\" 정리""""))
        assertTrue(single.contains("date: 2026-12-10"))
        assertTrue(single.contains("  - webclip"))
        assertTrue(single.contains("  - android-study"))

        val merged = FrontmatterBuilder.buildMergedDocument(
            title = "검색 모음",
            articles = listOf(article),
            query = "코틀린",
            tags = listOf("webclip"),
            date = date
        )
        assertTrue(merged.contains("count: 1"))
        assertTrue(merged.contains("## 1. 가이드: \"Markdown\" 정리"))
    }
}
