package com.example.fivechviewer

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

// iOS版 Models.swift のミラー。JSON形式は muse-5ch-viewer/1 と同一。

enum class Site(val raw: String) {
    FIVE_CH("5ch"),
    PINK("pink");

    companion object {
        fun fromRaw(raw: String): Site = if (raw == "pink") PINK else FIVE_CH
    }
}

data class Board(
    val site: Site,
    val server: String, // 例: egg.5ch.io / mercury.bbspink.com
    val dir: String,    // 例: android / avideo
    var name: String
) {
    val id: String get() = "${site.raw}/$server/$dir"
}

data class BoardCategory(val name: String, val boards: List<Board>)

data class ThreadSummary(val threadKey: String, val title: String, val resCount: Int)

data class ThreadTarget(
    val site: Site,
    val server: String,
    val dir: String,
    val boardName: String,
    val threadKey: String,
    var title: String
) {
    val identity: String get() = "${site.raw}/$server/$dir/$threadKey"
    fun board(): Board = Board(site, server, dir, boardName)
}

data class Post(
    val number: Int,
    val name: String,
    val mail: String,
    val dateText: String,
    val posterId: String?,
    val body: String
)

enum class NGKind(val raw: String, val label: String) {
    WORD("word", "NGワード"),
    ID("id", "NG ID"),
    NAME("name", "NG名前");

    companion object {
        fun fromRaw(raw: String): NGKind = when (raw) {
            "id" -> ID
            "name" -> NAME
            else -> WORD
        }
    }
}

data class NGRule(val id: String, val kind: NGKind, val pattern: String)

data class ThreadFavorite(
    val site: Site,
    val server: String,
    val dir: String,
    val boardName: String,
    val threadKey: String,
    var title: String,
    var lastResCount: Int,
    val createdAt: String
) {
    val identity: String get() = "${site.raw}/$server/$dir/$threadKey"
    fun target(): ThreadTarget = ThreadTarget(site, server, dir, boardName, threadKey, title)
}

data class HistoryEntry(
    val site: Site,
    val server: String,
    val dir: String,
    val boardName: String,
    val threadKey: String,
    val title: String,
    val lastResCount: Int,
    val viewedAt: String
) {
    val identity: String get() = "${site.raw}/$server/$dir/$threadKey"
    fun target(): ThreadTarget = ThreadTarget(site, server, dir, boardName, threadKey, title)
}

data class ReadPosition(
    val site: Site,
    val server: String,
    val dir: String,
    val threadKey: String,
    var lastReadRes: Int,
    var totalRes: Int
) {
    val identity: String get() = "${site.raw}/$server/$dir/$threadKey"
}

data class ViewerSettings(var fontSize: Int = 15, var hideNg: Boolean = true)

object ISODate {
    fun nowString(): String {
        val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        f.timeZone = TimeZone.getTimeZone("UTC")
        return f.format(Date())
    }
}
