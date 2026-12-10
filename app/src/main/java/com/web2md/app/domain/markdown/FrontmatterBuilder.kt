package com.web2md.app.domain.markdown

import com.web2md.app.domain.model.ExtractedArticle
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Obsidian 호환 YAML Frontmatter와 본문을 조합해 최종 Markdown 문서를 생성합니다.
 */
object FrontmatterBuilder {

    private val isoDateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun buildSingleDocument(
        article: ExtractedArticle,
        query: String? = null,
        tags: List<String> = emptyList()
    ): String {
        val cleanTags = normalizeTags(tags)
        val sb = StringBuilder()
        sb.appendLine("---")
        sb.appendLine("title: ${yamlString(article.title)}")
        sb.appendLine("source: ${yamlString(article.url)}")
        sb.appendLine("date: ${article.fetchedDate.format(isoDateFormatter)}")
        if (!query.isNullOrBlank()) {
            sb.appendLine("query: ${yamlString(query.trim())}")
        }
        if (!article.author.isNullOrBlank()) {
            sb.appendLine("author: ${yamlString(article.author.trim())}")
        }
        if (cleanTags.isNotEmpty()) {
            sb.appendLine("tags:")
            cleanTags.forEach { tag -> sb.appendLine("  - $tag") }
        }
        sb.appendLine("---")
        sb.appendLine()
        sb.appendLine("# ${article.title.trim()}")
        sb.appendLine()
        sb.append(article.contentMarkdown.trim())
        sb.appendLine()
        return sb.toString()
    }

    fun buildMergedDocument(
        title: String,
        articles: List<ExtractedArticle>,
        query: String? = null,
        tags: List<String> = emptyList(),
        date: LocalDate = LocalDate.now()
    ): String {
        val cleanTags = normalizeTags(tags)
        val sb = StringBuilder()
        sb.appendLine("---")
        sb.appendLine("title: ${yamlString(title)}")
        sb.appendLine("date: ${date.format(isoDateFormatter)}")
        if (!query.isNullOrBlank()) {
            sb.appendLine("query: ${yamlString(query.trim())}")
        }
        sb.appendLine("count: ${articles.size}")
        sb.appendLine("sources:")
        articles.forEach { article ->
            sb.appendLine("  - ${yamlString(article.url)}")
        }
        if (cleanTags.isNotEmpty()) {
            sb.appendLine("tags:")
            cleanTags.forEach { tag -> sb.appendLine("  - $tag") }
        }
        sb.appendLine("---")
        sb.appendLine()
        sb.appendLine("# ${title.trim()}")
        sb.appendLine()

        articles.forEachIndexed { idx, article ->
            sb.appendLine("## ${idx + 1}. ${article.title.trim()}")
            sb.appendLine()
            sb.appendLine("- 출처: ${article.url}")
            sb.appendLine()
            sb.appendLine(article.contentMarkdown.trim())
            if (idx < articles.lastIndex) {
                sb.appendLine()
                sb.appendLine("---")
                sb.appendLine()
            }
        }
        return sb.toString()
    }

    private fun normalizeTags(tags: List<String>): List<String> {
        return tags
            .map { it.trim().removePrefix("#").replace(Regex("""\s+"""), "-") }
            .filter { it.isNotBlank() }
            .distinct()
    }

    /**
     * 콜론, 따옴표, 줄바꿈 등이 포함된 문자열도 YAML 파싱 오류 없이 안전하게 감쌉니다.
     */
    fun yamlString(value: String): String {
        val singleLine = value.replace("\r\n", " ").replace("\n", " ").trim()
        val escaped = singleLine.replace("\\", "\\\\").replace("\"", "\\\"")
        return "\"$escaped\""
    }
}
