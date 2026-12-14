package com.example.fivechviewer

import android.app.Activity
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/** スレッド一覧 (subject.txt)。 */
class ThreadListActivity : Activity() {

    private lateinit var board: Board
    private lateinit var listView: ListView
    private lateinit var statusView: TextView
    private var threads: List<ThreadSummary> = emptyList()
    private var shown: List<ThreadSummary> = emptyList()
    private var query: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UserDataStore.init(this)
        board = Ui.boardFromIntent(intent)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL

        root.addView(Ui.titleBar(this, board.name,
            "⌂" to { Ui.goHome(this) },
            "更新" to { load() }
        ))

        val search = EditText(this)
        search.hint = "スレ名検索"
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
        statusView.text = "取得中…"
        statusView.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4))
        root.addView(statusView)

        listView = ListView(this)
        root.addView(listView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        listView.setOnItemClickListener { _, _, position, _ ->
            val thread = shown.getOrNull(position) ?: return@setOnItemClickListener
            Ui.openThread(this, targetOf(thread))
        }

        setContentView(root)
        load()
    }

    override fun onResume() {
        super.onResume()
        if (::listView.isInitialized && threads.isNotEmpty()) rebuild()
    }

    private fun targetOf(thread: ThreadSummary): ThreadTarget = ThreadTarget(
        board.site, board.server, board.dir, board.name, thread.threadKey, thread.title
    )

    private fun load() {
        statusView.text = "取得中…"
        BBSClient.async(
            work = { BBSClient.fetchThreads(board) },
            onSuccess = { result ->
                threads = result
                statusView.text = "${result.size}スレッド"
                rebuild()
            },
            onError = { message ->
                statusView.text = "取得失敗: $message（「更新」で再試行）"
            }
        )
    }

    private fun rebuild() {
        shown = if (query.isEmpty()) threads
        else threads.filter { it.title.contains(query, ignoreCase = true) }

        val pos = listView.firstVisiblePosition
        val top = listView.getChildAt(0)?.top ?: 0
        listView.adapter = SimpleAdapter(shown, makeView = { thread ->
            val target = targetOf(thread)
            val fav = UserDataStore.isThreadFavorite(target)
            val position = UserDataStore.readPosition(target.identity)
            val sub = buildString {
                append(thread.resCount).append("レス")
                if (position != null) {
                    val unread = maxOf(0, thread.resCount - position.lastReadRes)
                    if (unread > 0) append(" / 未読").append(unread)
                    else append(" / 既読")
                }
            }
            Ui.row(this, thread.title, sub, if (fav) "★" else "☆", onAction = {
                UserDataStore.toggleThreadFavorite(target, thread.resCount)
                rebuild()
            })
        })
        listView.setSelectionFromTop(pos, top)
    }
}
