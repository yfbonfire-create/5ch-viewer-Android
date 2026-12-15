package com.example.fivechviewer

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/** 板一覧: お気に入りスレッド / お気に入り板 / pink殿堂入り / 5ch板メニュー。 */
class MainActivity : Activity() {

    private sealed class Item {
        data class Header(val text: String) : Item()
        data class BoardItem(val board: Board) : Item()
        data class ThreadItem(val favorite: ThreadFavorite) : Item()
        data class Message(val text: String) : Item()
    }

    private lateinit var listView: ListView
    private lateinit var statusView: TextView
    private var categories: List<BoardCategory> = emptyList()
    private var menuError: String? = null
    private var query: String = ""
    private var items: List<Item> = emptyList()
    private var refreshingFavorites = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UserDataStore.init(this)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL

        root.addView(Ui.titleBar(this, "5chビューア",
            "一括更新" to { refreshFavoriteThreads() },
            "＋板" to { showAddBoardDialog() },
            "履歴" to { startActivity(Intent(this, HistoryActivity::class.java)) },
            "設定" to { startActivity(Intent(this, SettingsActivity::class.java)) }
        ))

        val search = EditText(this)
        search.hint = "板名検索"
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                query = s?.toString()?.trim() ?: ""
                rebuild()
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        root.addView(search, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        statusView = TextView(this)
        statusView.text = "板一覧を取得中…"
        statusView.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4))
        root.addView(statusView)

        listView = ListView(this)
        root.addView(listView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        listView.setOnItemClickListener { _, _, position, _ ->
            when (val item = items.getOrNull(position)) {
                is Item.BoardItem -> Ui.openBoard(this, item.board)
                is Item.ThreadItem -> Ui.openThread(this, item.favorite.target())
                else -> {}
            }
        }

        setContentView(root)
        rebuild()
        loadMenu()
    }

    override fun onResume() {
        super.onResume()
        // お気に入り・未読数の変化を反映
        if (::listView.isInitialized) rebuild()
    }

    private fun loadMenu() {
        BBSClient.async(
            work = { BBSClient.fetchBoardMenu() },
            onSuccess = { result ->
                categories = result
                menuError = null
                val boardCount = result.sumOf { it.boards.size }
                statusView.text = "5ch ${result.size}カテゴリ / ${boardCount}板"
                rebuild()
            },
            onError = { message ->
                menuError = message
                statusView.text = "板一覧の取得に失敗: $message（タップで再試行）"
                statusView.setOnClickListener {
                    statusView.text = "板一覧を取得中…"
                    loadMenu()
                }
                rebuild()
            }
        )
    }

    /**
     * お気に入りスレを一括更新する。板ごとに subject.txt を1回だけ取得し、
     * レス数とタイトルを追随させる。subject.txt に無いスレは dat落ちとして数える。
     */
    private fun refreshFavoriteThreads() {
        val favorites = UserDataStore.threadFavorites.toList()
        if (favorites.isEmpty()) {
            Ui.toast(this, "お気に入りスレがありません")
            return
        }
        if (refreshingFavorites) return
        refreshingFavorites = true
        statusView.text = "お気に入りスレを更新中…（${favorites.size}件）"
        BBSClient.async(
            work = {
                var updated = 0
                var missing = 0
                var failedBoards = 0
                val byBoard = favorites.groupBy { it.target().board().id }
                for ((_, favs) in byBoard) {
                    val board = favs.first().target().board()
                    val summaries = try {
                        BBSClient.fetchThreads(board)
                    } catch (e: Exception) {
                        failedBoards++
                        continue
                    }
                    val byKey = summaries.associateBy { it.threadKey }
                    for (fav in favs) {
                        val summary = byKey[fav.threadKey]
                        if (summary == null) {
                            missing++
                        } else {
                            fav.lastResCount = summary.resCount
                            fav.title = summary.title
                            updated++
                        }
                    }
                }
                Triple(updated, missing, failedBoards)
            },
            onSuccess = { (updated, missing, failedBoards) ->
                refreshingFavorites = false
                UserDataStore.save()
                val parts = mutableListOf("更新${updated}件")
                if (missing > 0) parts.add("dat落ち${missing}件")
                if (failedBoards > 0) parts.add("取得失敗${failedBoards}板")
                statusView.text = "一括更新: " + parts.joinToString(" / ")
                rebuild()
            },
            onError = { message ->
                refreshingFavorites = false
                statusView.text = "一括更新に失敗: $message"
            }
        )
    }

    private fun matches(name: String): Boolean =
        query.isEmpty() || name.contains(query, ignoreCase = true)

    private fun rebuild() {
        val result = mutableListOf<Item>()

        val favThreads = UserDataStore.threadFavorites.filter { matches(it.title) }
        if (favThreads.isNotEmpty()) {
            result.add(Item.Header("お気に入りスレッド"))
            for (fav in favThreads) result.add(Item.ThreadItem(fav))
        }

        val favBoards = UserDataStore.favorites.filter { matches(it.name) }
        if (favBoards.isNotEmpty()) {
            result.add(Item.Header("お気に入り板"))
            for (board in favBoards) result.add(Item.BoardItem(board))
        }

        val pink = BBSClient.pinkHallOfFame.filter { matches(it.name) }
        if (pink.isNotEmpty()) {
            result.add(Item.Header("pinkチャンネル（殿堂入り）"))
            for (board in pink) result.add(Item.BoardItem(board))
        }

        if (categories.isEmpty()) {
            result.add(Item.Header("5ch"))
            result.add(Item.Message(menuError?.let { "取得失敗: $it" } ?: "取得中…"))
        } else {
            for (category in categories) {
                val boards = category.boards.filter { matches(it.name) }
                if (boards.isEmpty()) continue
                result.add(Item.Header(category.name))
                for (board in boards) result.add(Item.BoardItem(board))
            }
        }

        items = result
        val pos = listView.firstVisiblePosition
        val top = listView.getChildAt(0)?.top ?: 0
        listView.adapter = SimpleAdapter(items, makeView = { item ->
            when (item) {
                is Item.Header -> Ui.sectionHeader(this, item.text)
                is Item.Message -> Ui.row(this, item.text, null, null)
                is Item.BoardItem -> {
                    val board = item.board
                    val fav = UserDataStore.isFavoriteBoard(board)
                    Ui.row(
                        this,
                        board.name,
                        "${board.site.raw} / ${board.server}/${board.dir}",
                        if (fav) "★" else "☆",
                        onAction = {
                            UserDataStore.toggleFavoriteBoard(board)
                            rebuild()
                        }
                    )
                }
                is Item.ThreadItem -> {
                    val fav = item.favorite
                    val unread = UserDataStore.unreadCount(fav.identity, fav.lastResCount)
                    val sub = buildString {
                        append(fav.boardName)
                        append(" / ").append(fav.lastResCount).append("レス")
                        if (unread > 0) append(" / 未読").append(unread)
                    }
                    Ui.row(this, fav.title, sub, "★", onAction = {
                        UserDataStore.toggleThreadFavorite(fav.target(), fav.lastResCount)
                        rebuild()
                    })
                }
            }
        }, isEnabledItem = { it is Item.BoardItem || it is Item.ThreadItem })
        listView.setSelectionFromTop(pos, top)
    }

    private fun showAddBoardDialog() {
        val input = EditText(this)
        input.hint = "https://mercury.bbspink.com/avideo/"
        AlertDialog.Builder(this)
            .setTitle("板URLを追加")
            .setMessage("5ch / bbspink の板URLを貼り付けてください。お気に入り板に追加されます。")
            .setView(input)
            .setPositiveButton("追加") { _, _ ->
                val url = input.text.toString().trim()
                if (url.isEmpty()) return@setPositiveButton
                Ui.toast(this, "板名を確認中…")
                BBSClient.async(
                    work = { BBSClient.resolveBoard(url) },
                    onSuccess = { board ->
                        UserDataStore.addFavoriteBoard(board)
                        Ui.toast(this, "「${board.name}」を追加しました")
                        rebuild()
                    },
                    onError = { message -> Ui.toast(this, message) }
                )
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }
}
