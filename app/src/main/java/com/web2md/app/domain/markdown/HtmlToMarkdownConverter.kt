package com.web2md.app.domain.markdown

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * 정제된 본문 HTML을 깔끔한 GFM 호환 Markdown으로 변환합니다.
 * 원격 이미지 URL을 유지하며, 상대 경로 링크/이미지는 baseUrl 기준으로 절대 URL로 보정합니다.
 */
object HtmlToMarkdownConverter {

    private val ignoredTags = setOf("script", "style", "noscript", "iframe", "svg", "nav", "footer", "button", "form")
    private val excessBlankLinesRegex = Regex("""\n{3,}""")

    fun convert(html: String, baseUrl: String = ""): String {
        if (html.isBlank()) return ""
        val doc = Jsoup.parseBodyFragment(html, baseUrl)
        val sb = StringBuilder()
        renderChildren(doc.body(), sb, listDepth = 0, insidePre = false)
        return postProcess(sb.toString())
    }

    private fun renderChildren(
        parent: Element,
        sb: StringBuilder,
        listDepth: Int,
        insidePre: Boolean
    ) {
        for (child in parent.childNodes()) {
            renderNode(child, sb, listDepth, insidePre)
        }
    }

    private fun renderNode(
        node: Node,
        sb: StringBuilder,
        listDepth: Int,
        insidePre: Boolean
    ) {
        when (node) {
            is TextNode -> {
                val text = if (insidePre) node.wholeText else collapseWhitespace(node.wholeText)
                if (text.isNotEmpty()) {
                    sb.append(text)
                }
            }
            is Element -> {
                val tag = node.tagName().lowercase()
                if (tag in ignoredTags) return

                when (tag) {
                    "h1", "h2", "h3", "h4", "h5", "h6" -> {
                        val level = tag.substring(1).toInt()
                        val content = collectInline(node).trim()
                        if (content.isNotEmpty()) {
                            ensureBlankLine(sb)
                            sb.append("#".repeat(level)).append(' ').append(content).append("\n\n")
                        }
                    }
                    "p" -> {
                        val inner = StringBuilder()
                        renderChildren(node, inner, listDepth, insidePre = false)
                        val trimmed = inner.toString().trim()
                        if (trimmed.isNotEmpty()) {
                            ensureBlankLine(sb)
                            sb.append(trimmed).append("\n\n")
                        }
                    }
                    "br" -> sb.append("  \n")
                    "hr" -> {
                        ensureBlankLine(sb)
                        sb.append("---\n\n")
                    }
                    "strong", "b" -> {
                        val inner = collectInline(node).trim()
                        if (inner.isNotEmpty()) sb.append("**").append(inner).append("**")
                    }
                    "em", "i" -> {
                        val inner = collectInline(node).trim()
                        if (inner.isNotEmpty()) sb.append("*").append(inner).append("*")
                    }
                    "del", "s", "strike" -> {
                        val inner = collectInline(node).trim()
                        if (inner.isNotEmpty()) sb.append("~~").append(inner).append("~~")
                    }
                    "code" -> {
                        if (insidePre) {
                            sb.append(node.wholeText())
                        } else {
                            val codeText = node.text().trim()
                            if (codeText.isNotEmpty()) {
                                val fence = if (codeText.contains('`')) "``" else "`"
                                sb.append(fence).append(codeText).append(fence)
                            }
                        }
                    }
                    "pre" -> {
                        val codeChild = node.selectFirst("code")
                        val lang = extractCodeLanguage(codeChild ?: node)
                        val rawCode = (codeChild?.wholeText() ?: node.wholeText()).trimEnd('\n', '\r')
                        if (rawCode.isNotBlank()) {
                            ensureBlankLine(sb)
                            sb.append("```").append(lang).append('\n')
                            sb.append(rawCode).append("\n```\n\n")
                        }
                    }
                    "blockquote" -> {
                        val inner = StringBuilder()
                        renderChildren(node, inner, listDepth, insidePre = false)
                        val lines = inner.toString().trim().lines()
                        if (lines.any { it.isNotBlank() }) {
                            ensureBlankLine(sb)
                            lines.forEach { line ->
                                sb.append("> ").append(line.trimEnd()).append('\n')
                            }
                            sb.append('\n')
                        }
                    }
                    "a" -> {
                        val href = resolveUrl(node, "href")
                        val label = collectInline(node).trim()
                        when {
                            href.isNotBlank() && label.isNotBlank() -> sb.append("[").append(label).append("](").append(href).append(")")
                            href.isNotBlank() -> sb.append("<").append(href).append(">")
                            else -> sb.append(label)
                        }
                    }
                    "img" -> {
                        val src = resolveImageUrl(node)
                        if (src.isNotBlank() && !src.startsWith("data:", ignoreCase = true)) {
                            val alt = node.attr("alt").trim().replace("[", "\\[").replace("]", "\\]")
                            sb.append("![").append(alt).append("](").append(src).append(")")
                        }
                    }
                    "ul" -> renderList(node, sb, listDepth, ordered = false)
                    "ol" -> renderList(node, sb, listDepth, ordered = true)
                    "table" -> renderTable(node, sb)
                    "figure" -> {
                        ensureBlankLine(sb)
                        renderChildren(node, sb, listDepth, insidePre = false)
                        ensureBlankLine(sb)
                    }
                    "figcaption" -> {
                        val caption = collectInline(node).trim()
                        if (caption.isNotEmpty()) {
                            sb.append('\n').append('*').append(caption).append("*\n\n")
                        }
                    }
                    "div", "section", "article", "main", "header" -> {
                        val before = sb.length
                        renderChildren(node, sb, listDepth, insidePre)
                        if (sb.length > before && !sb.endsWith("\n")) {
                            sb.append('\n')
                        }
                    }
                    else -> renderChildren(node, sb, listDepth, insidePre)
                }
            }
        }
    }

    private fun renderList(listElement: Element, sb: StringBuilder, depth: Int, ordered: Boolean) {
        if (depth == 0) ensureBlankLine(sb) else if (!sb.endsWith("\n")) sb.append('\n')
        val indent = "  ".repeat(depth)
        var index = listElement.attr("start").toIntOrNull() ?: 1

        for (child in listElement.children()) {
            if (child.tagName().equals("li", ignoreCase = true)) {
                val marker = if (ordered) "${index++}. " else "- "
                val itemBuilder = StringBuilder()
                for (liChild in child.childNodes()) {
                    if (liChild is Element && (liChild.tagName().equals("ul", true) || liChild.tagName().equals("ol", true))) {
                        renderNode(liChild, itemBuilder, depth + 1, insidePre = false)
                    } else {
                        renderNode(liChild, itemBuilder, depth, insidePre = false)
                    }
                }
                val itemText = itemBuilder.toString().trim()
                if (itemText.isNotEmpty()) {
                    sb.append(indent).append(marker).append(itemText).append('\n')
                }
            }
        }
        if (depth == 0) sb.append('\n')
    }

    private fun renderTable(table: Element, sb: StringBuilder) {
        val rows = table.select("tr")
        if (rows.isEmpty()) return

        val matrix = rows.map { row ->
            row.children()
                .filter { it.tagName().equals("th", true) || it.tagName().equals("td", true) }
                .map { cell -> collectInline(cell).trim().replace("\n", " ").replace("|", "\\|") }
        }.filter { it.isNotEmpty() }

        if (matrix.isEmpty()) return
        val colCount = matrix.maxOf { it.size }
        if (colCount == 0) return

        ensureBlankLine(sb)
        val header = matrix.first()
        sb.append("| ")
            .append((0 until colCount).joinToString(" | ") { header.getOrElse(it) { "" } })
            .append(" |\n")
        sb.append("| ")
            .append((0 until colCount).joinToString(" | ") { "---" })
            .append(" |\n")

        for (row in matrix.drop(1)) {
            sb.append("| ")
                .append((0 until colCount).joinToString(" | ") { row.getOrElse(it) { "" } })
                .append(" |\n")
        }
        sb.append('\n')
    }

    private fun collectInline(element: Element): String {
        val inner = StringBuilder()
        renderChildren(element, inner, listDepth = 0, insidePre = false)
        return inner.toString()
    }

    private fun resolveUrl(element: Element, attrName: String): String {
        val abs = element.absUrl(attrName).trim()
        if (abs.isNotBlank()) return abs
        return element.attr(attrName).trim()
    }

    private fun resolveImageUrl(img: Element): String {
        val candidates = listOf("data-lazy-src", "data-src", "data-original", "src")
        for (attr in candidates) {
            val abs = img.absUrl(attr).trim()
            if (abs.isNotBlank() && !abs.startsWith("data:", ignoreCase = true)) return abs
            val raw = img.attr(attr).trim()
            if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) return raw
        }
        return ""
    }

    private fun extractCodeLanguage(element: Element): String {
        val classes = element.classNames()
        for (cls in classes) {
            when {
                cls.startsWith("language-") -> return cls.removePrefix("language-").trim()
                cls.startsWith("lang-") -> return cls.removePrefix("lang-").trim()
            }
        }
        return ""
    }

    private fun collapseWhitespace(text: String): String {
        val collapsed = text.replace(Regex("""[\t\r\n ]+"""), " ")
        return if (collapsed == " ") " " else collapsed
    }

    private fun ensureBlankLine(sb: StringBuilder) {
        if (sb.isEmpty()) return
        when {
            sb.endsWith("\n\n") -> Unit
            sb.endsWith("\n") -> sb.append('\n')
            else -> sb.append("\n\n")
        }
    }

    private fun postProcess(raw: String): String {
        return raw
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .replace(excessBlankLinesRegex, "\n\n")
            .trim()
    }
}
