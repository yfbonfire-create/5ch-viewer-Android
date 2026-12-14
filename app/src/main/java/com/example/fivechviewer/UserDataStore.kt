package com.example.fivechviewer

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * お気に入り・履歴・既読位置・NGルール・設定の保持と永続化。
 * 保存形式はエクスポート形式 (muse-5ch-viewer/1) そのもの。iOS版 UserDataStore.swift のミラー。
 * 等幅表示 (AA用) のみ Android 追加設定として SharedPreferences に別保存する。
 */
object UserDataStore {

    var favorites: MutableList<Board> = mutableListOf()
    var threadFavorites: MutableList<ThreadFavorite> = mutableListOf()
    var history: MutableList<HistoryEntry> = mutableListOf()
    var readPositions: MutableList<ReadPosition> = mutableListOf()
    var ngRules: MutableList<NGRule> = mutableListOf()
    var settings: ViewerSettings = ViewerSettings()
    var monospace: Boolean = false

    private var file: File? = null
    private var appContext: Context? = null
    private var initialized = false

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        appContext = context.applicationContext
        file = File(context.filesDir, "userdata.json")
        monospace = context.getSharedPreferences("viewer", Context.MODE_PRIVATE)
            .getBoolean("monospace", false)
        try {
            val f = file
            if (f != null && f.exists()) {
                importJson(f.readText(Charsets.UTF_8), saveAfter = false)
            }
        } catch (e: Exception) {
            // 壊れた保存データは無視して初期状態で開始する
        }
    }

    fun updateMonospace(value: Boolean) {
        monospace = value
        appContext?.getSharedPreferences("viewer", Context.MODE_PRIVATE)
            ?.edit()?.putBoolean("monospace", value)?.apply()
    }

    // MARK: 永続化 / エクスポート / インポート

    @Synchronized
    fun save() {
        try {
            file?.writeText(exportJson(), Charsets.UTF_8)
        } catch (e: Exception) {
            // 保存失敗は致命的ではないため無視
        }
    }

    fun exportJson(): String {
        val root = JSONObject()
        root.put("format", "muse-5ch-viewer/1")
        root.put("exportedAt", ISODate.nowString())

        val favs = JSONArray()
        for (b in favorites) {
            favs.put(JSONObject()
                .put("site", b.site.raw)
                .put("server", b.server)
                .put("dir", b.dir)
                .put("name", b.name))
        }
        root.put("favorites", favs)

        val tfavs = JSONArray()
        for (t in threadFavorites) {
            tfavs.put(JSONObject()
                .put("site", t.site.raw)
                .put("server", t.server)
                .put("dir", t.dir)
                .put("boardName", t.boardName)
                .put("threadKey", t.threadKey)
                .put("title", t.title)
                .put("lastResCount", t.lastResCount)
                .put("createdAt", t.createdAt))
        }
        root.put("threadFavorites", tfavs)

        val hist = JSONArray()
        for (h in history) {
            hist.put(JSONObject()
                .put("site", h.site.raw)
                .put("server", h.server)
                .put("dir", h.dir)
                .put("boardName", h.boardName)
                .put("threadKey", h.threadKey)
                .put("title", h.title)
                .put("lastResCount", h.lastResCount)
                .put("viewedAt", h.viewedAt))
        }
        root.put("history", hist)

        val reads = JSONArray()
        for (r in readPositions) {
            reads.put(JSONObject()
                .put("site", r.site.raw)
                .put("server", r.server)
                .put("dir", r.dir)
                .put("threadKey", r.threadKey)
                .put("lastReadRes", r.lastReadRes)
                .put("totalRes", r.totalRes))
        }
        root.put("readPositions", reads)

        val ngs = JSONArray()
        for (n in ngRules) {
            ngs.put(JSONObject()
                .put("id", n.id)
                .put("kind", n.kind.raw)
                .put("pattern", n.pattern))
        }
        root.put("ngRules", ngs)

        root.put("settings", JSONObject()
            .put("fontSize", settings.fontSize)
            .put("hideNg", settings.hideNg))

        return root.toString(2)
    }

    /** インポートは現在のデータをすべて置き換える (iOS版・プロトタイプと同じ)。 */
    @Synchronized
    fun importJson(text: String, saveAfter: Boolean = true) {
        val root = JSONObject(text)

        val newFavorites = mutableListOf<Board>()
        val favs = root.optJSONArray("favorites") ?: JSONArray()
        for (i in 0 until favs.length()) {
            val o = favs.optJSONObject(i) ?: continue
            newFavorites.add(Board(
                Site.fromRaw(o.optString("site")),
                o.optString("server"),
                o.optString("dir"),
                o.optString("name")
            ))
        }

        val newThreadFavorites = mutableListOf<ThreadFavorite>()
        val tfavs = root.optJSONArray("threadFavorites") ?: JSONArray()
        for (i in 0 until tfavs.length()) {
            val o = tfavs.optJSONObject(i) ?: continue
            newThreadFavorites.add(ThreadFavorite(
                Site.fromRaw(o.optString("site")),
                o.optString("server"),
                o.optString("dir"),
                o.optString("boardName"),
                o.optString("threadKey"),
                o.optString("title"),
                o.optInt("lastResCount"),
                o.optString("createdAt")
            ))
        }

        val newHistory = mutableListOf<HistoryEntry>()
        val hist = root.optJSONArray("history") ?: JSONArray()
        for (i in 0 until hist.length()) {
            val o = hist.optJSONObject(i) ?: continue
            newHistory.add(HistoryEntry(
                Site.fromRaw(o.optString("site")),
                o.optString("server"),
                o.optString("dir"),
                o.optString("boardName"),
                o.optString("threadKey"),
                o.optString("title"),
                o.optInt("lastResCount"),
                o.optString("viewedAt")
            ))
        }

        val newReadPositions = mutableListOf<ReadPosition>()
        val reads = root.optJSONArray("readPositions") ?: JSONArray()
        for (i in 0 until reads.length()) {
            val o = reads.optJSONObject(i) ?: continue
            newReadPositions.add(ReadPosition(
                Site.fromRaw(o.optString("site")),
                o.optString("server"),
                o.optString("dir"),
                o.optString("threadKey"),
                o.optInt("lastReadRes"),
                o.optInt("totalRes")
            ))
        }

        val newNgRules = mutableListOf<NGRule>()
        val ngs = root.optJSONArray("ngRules") ?: JSONArray()
        for (i in 0 until ngs.length()) {
            val o = ngs.optJSONObject(i) ?: continue
            val id = o.optString("id").ifEmpty { UUID.randomUUID().toString() }
            newNgRules.add(NGRule(id, NGKind.fromRaw(o.optString("kind")), o.optString("pattern")))
        }

        val s = root.optJSONObject("settings")
        val newSettings = ViewerSettings(
            fontSize = s?.optInt("fontSize", 15) ?: 15,
            hideNg = s?.optBoolean("hideNg", true) ?: true
        )

        favorites = newFavorites
        threadFavorites = newThreadFavorites
        history = newHistory
        readPositions = newReadPositions
        ngRules = newNgRules
        settings = newSettings
        if (saveAfter) save()
    }

    // MARK: お気に入り板

    fun isFavoriteBoard(board: Board): Boolean = favorites.any { it.id == board.id }

    fun toggleFavoriteBoard(board: Board) {
        val index = favorites.indexOfFirst { it.id == board.id }
        if (index >= 0) favorites.removeAt(index) else favorites.add(board)
        save()
    }

    fun addFavoriteBoard(board: Board) {
        if (!isFavoriteBoard(board)) {
            favorites.add(board)
            save()
        }
    }

    // MARK: お気に入りスレッド

    fun isThreadFavorite(target: ThreadTarget): Boolean =
        threadFavorites.any { it.identity == target.identity }

    fun toggleThreadFavorite(target: ThreadTarget, resCount: Int) {
        val index = threadFavorites.indexOfFirst { it.identity == target.identity }
        if (index >= 0) {
            threadFavorites.removeAt(index)
        } else {
            threadFavorites.add(0, ThreadFavorite(
                target.site, target.server, target.dir, target.boardName,
                target.threadKey, target.title, resCount, ISODate.nowString()
            ))
        }
        save()
    }

    // MARK: 履歴

    fun recordHistory(target: ThreadTarget, resCount: Int) {
        history.removeAll { it.identity == target.identity }
        history.add(0, HistoryEntry(
            target.site, target.server, target.dir, target.boardName,
            target.threadKey, target.title, resCount, ISODate.nowString()
        ))
        while (history.size > 200) history.removeAt(history.size - 1)
        val index = threadFavorites.indexOfFirst { it.identity == target.identity }
        if (index >= 0) {
            threadFavorites[index].lastResCount = resCount
            threadFavorites[index].title = target.title
        }
        save()
    }

    fun removeHistory(entry: HistoryEntry) {
        history.removeAll { it.identity == entry.identity }
        save()
    }

    fun clearHistory() {
        history.clear()
        save()
    }

    // MARK: 既読位置 / 未読数

    fun readPosition(identity: String): ReadPosition? =
        readPositions.firstOrNull { it.identity == identity }

    fun saveReadPosition(target: ThreadTarget, lastReadRes: Int, totalRes: Int) {
        val clamped = lastReadRes.coerceIn(0, totalRes)
        val index = readPositions.indexOfFirst { it.identity == target.identity }
        if (index >= 0) {
            // 既読位置は後退させない
            readPositions[index].lastReadRes =
                maxOf(readPositions[index].lastReadRes, clamped)
            readPositions[index].totalRes = totalRes
        } else {
            readPositions.add(ReadPosition(
                target.site, target.server, target.dir, target.threadKey, clamped, totalRes
            ))
        }
        save()
    }

    /** 未読数。既読位置が無ければ全レス未読として扱う。 */
    fun unreadCount(identity: String, lastResCount: Int): Int {
        val position = readPosition(identity) ?: return lastResCount
        return maxOf(0, lastResCount - position.lastReadRes)
    }

    // MARK: NGルール

    fun addNGRule(kind: NGKind, pattern: String) {
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) return
        if (ngRules.any { it.kind == kind && it.pattern == trimmed }) return
        ngRules.add(NGRule(UUID.randomUUID().toString(), kind, trimmed))
        save()
    }

    fun removeNGRule(rule: NGRule) {
        ngRules.removeAll { it.id == rule.id }
        save()
    }

    fun isNG(post: Post): Boolean {
        for (rule in ngRules) {
            when (rule.kind) {
                NGKind.WORD -> if (post.body.contains(rule.pattern) ||
                    post.name.contains(rule.pattern)) return true
                NGKind.ID -> if (post.posterId == rule.pattern) return true
                NGKind.NAME -> if (post.name.contains(rule.pattern)) return true
            }
        }
        return false
    }

    fun updateSettings(newSettings: ViewerSettings) {
        settings = newSettings
        save()
    }
}
