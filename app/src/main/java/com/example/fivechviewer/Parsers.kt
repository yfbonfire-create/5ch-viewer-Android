package com.example.fivechviewer

import java.net.URI
import java.nio.charset.Charset

/** 5ch / bbspink の Shift_JIS (Windows-31J) テキスト解析。iOS版 Parsers.swift のミラー。 */
object BBSParser {

    fun decodeShiftJIS(bytes: ByteArray): String {
        // Windows-31J は NEC特殊文字などを含む。Android の ICU は windows-31j に対応。
        return try {
            String(bytes, Charset.forName("windows-31j"))
        } catch (e: Exception) {
            try {
                String(bytes, Charset.forName("Shift_JIS"))
            } catch (e2: Exception) {
                String(bytes, Charsets.UTF_8)
            }
        }
    }

    // MARK: 板一覧 (bbsmenu.html)

    private val menuRegex = Regex(
        """<B>([^<]+)</B>|<A\s+HREF="?([^"\s>]+)"?[^>]*>([^<]+)</A>""",
        RegexOption.IGNORE_CASE
    )

    fun parseBoardMenu(html: String): List<BoardCategory> {
        val categories = mutableListOf<BoardCategory>()
        var currentName: String? = null
        var currentBoards = mutableListOf<Board>()
        var seen = mutableSetOf<String>()

        fun flush() {
            val name = currentName
            if (name != null && currentBoards.isNotEmpty()) {
                categories.add(BoardCategory(name, currentBoards.toList()))
            }
            currentBoards = mutableListOf()
            seen = mutableSetOf()
        }

        for (match in menuRegex.findAll(html)) {
            val cat = match.groupValues[1]
            if (cat.isNotEmpty()) {
                flush()
                currentName = decodeEntities(cat).trim()
                continue
            }
            if (currentName == null) continue
            val href = match.groupValues[2]
            val name = decodeEntities(match.groupValues[3]).trim()
            val board = boardFromUrl(href, name) ?: continue
            if (seen.contains(board.id)) continue
            seen.add(board.id)
            currentBoards.add(board)
        }
        flush()
        return categories
    }

    /** "https://egg.5ch.io/android/" 形式のURLから板を作る。5ch/bbspink以外は null。 */
    fun boardFromUrl(urlString: String, name: String): Board? {
        val uri = try {
            URI(urlString.trim())
        } catch (e: Exception) {
            return null
        }
        val host = uri.host ?: return null
        val site = when {
            host.endsWith(".bbspink.com") || host == "bbspink.com" -> Site.PINK
            host.contains(".5ch.") || host.endsWith("5ch.io") || host.endsWith("5ch.net") -> Site.FIVE_CH
            else -> return null
        }
        val parts = (uri.path ?: "").split("/").filter { it.isNotEmpty() }
        val dir = parts.firstOrNull() ?: return null
        if (name.isEmpty()) return null
        return Board(site, host, dir, name)
    }

    // MARK: スレッド一覧 (subject.txt)

    fun parseSubject(text: String): List<ThreadSummary> {
        val result = mutableListOf<ThreadSummary>()
        for (rawLine in text.split("\n")) {
            if (rawLine.isEmpty()) continue
            val parts = rawLine.split("<>")
            if (parts.size < 2) continue
            var key = parts[0].trim()
            if (key.endsWith(".dat")) key = key.dropLast(4)
            if (key.isEmpty() || !key.all { it.isDigit() }) continue

            var rest = parts.drop(1).joinToString("<>")
            var resCount = 0
            if (rest.endsWith(")")) {
                val open = rest.lastIndexOf(" (")
                if (open >= 0) {
                    val countText = rest.substring(open + 2, rest.length - 1)
                    val count = countText.toIntOrNull()
                    if (count != null) {
                        resCount = count
                        rest = rest.substring(0, open)
                    }
                }
            }
            val title = decodeEntities(rest).trim()
            result.add(ThreadSummary(key, title, resCount))
        }
        return result
    }

    // MARK: スレッド本文 (dat)

    data class DatResult(val title: String?, val posts: List<Post>)

    fun parseDat(text: String): DatResult {
        var title: String? = null
        val posts = mutableListOf<Post>()
        var number = 0
        for (rawLine in text.split("\n")) {
            if (rawLine.isEmpty()) continue
            number += 1
            val fields = rawLine.split("<>")
            if (fields.size < 4) continue
            val name = cleanInline(fields[0])
            val mail = cleanInline(fields[1])
            val dateAndId = cleanInline(fields[2])
            val body = cleanBody(fields[3])
            if (number == 1 && fields.size >= 5) {
                val t = cleanInline(fields[4])
                if (t.isNotEmpty()) title = t
            }
            var dateText = dateAndId
            var posterId: String? = null
            val idIndex = dateAndId.indexOf("ID:")
            if (idIndex >= 0) {
                dateText = dateAndId.substring(0, idIndex).trim()
                val rest = dateAndId.substring(idIndex + 3)
                val idText = rest.split(" ").firstOrNull() ?: rest
                posterId = if (idText.isEmpty()) null else idText
            }
            posts.add(Post(number, name, mail, dateText, posterId, body))
        }
        return DatResult(title, posts)
    }

    // MARK: HTML断片の掃除

    fun cleanInline(raw: String): String = decodeEntities(stripTags(raw)).trim()

    fun cleanBody(raw: String): String {
        var text = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE).replace(raw, "\n")
        text = decodeEntities(stripTags(text))
        val lines = text.split("\n").map { it.trim() }
        val collapsed = mutableListOf<String>()
        for (line in lines) {
            if (line.isEmpty() && collapsed.lastOrNull()?.isEmpty() == true) continue
            collapsed.add(line)
        }
        return collapsed.joinToString("\n").trim()
    }

    fun stripTags(raw: String): String = Regex("<[^>]+>").replace(raw, "")

    fun decodeEntities(raw: String): String {
        var text = Regex("""&#(x[0-9A-Fa-f]+|\d+);""").replace(raw) { m ->
            val code = m.groupValues[1]
            val value = try {
                if (code.startsWith("x") || code.startsWith("X")) {
                    code.drop(1).toInt(16)
                } else {
                    code.toInt()
                }
            } catch (e: Exception) {
                -1
            }
            if (value in 0..0x10FFFF) {
                try {
                    String(Character.toChars(value))
                } catch (e: Exception) {
                    m.value
                }
            } else {
                m.value
            }
        }
        text = text
            .replace("&nbsp;", " ")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&gt;", ">")
            .replace("&lt;", "<")
            .replace("&amp;", "&")
        return text
    }
}
