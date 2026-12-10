package com.web2md.app.domain.markdown

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * YYYYMMDD_제목.md 규칙으로 안전한 파일명을 생성하고,
 * 기존 파일명 집합과 충돌할 경우 _2, _3 번호를 부여해 덮어쓰기를 방지합니다.
 */
object FileNameSanitizer {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val illegalCharsRegex = Regex("""[\\/:*?"<>|\r\n\t]+""")
    private val multiSpaceRegex = Regex("""\s+""")

    fun buildUniqueFileName(
        title: String,
        date: LocalDate = LocalDate.now(),
        existingFileNames: Set<String> = emptySet(),
        maxBaseLength: Int = 80
    ): String {
        val datePrefix = date.format(dateFormatter)
        val sanitizedTitle = sanitizeTitle(title, maxBaseLength)
        val baseName = "${datePrefix}_${sanitizedTitle}"

        val normalizedExisting = existingFileNames.map { it.lowercase() }.toSet()
        var candidate = "$baseName.md"
        if (candidate.lowercase() !in normalizedExisting) {
            return candidate
        }

        var counter = 2
        while (true) {
            candidate = "${baseName}_${counter}.md"
            if (candidate.lowercase() !in normalizedExisting) {
                return candidate
            }
            counter++
        }
    }

    fun sanitizeTitle(title: String, maxLength: Int = 80): String {
        val cleaned = title
            .replace(illegalCharsRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
            .trim('.')
            .replace(' ', '_')

        if (cleaned.isBlank()) return "untitled"
        return if (cleaned.length > maxLength) {
            cleaned.take(maxLength).trimEnd('_', '.')
        } else {
            cleaned
        }
    }
}
