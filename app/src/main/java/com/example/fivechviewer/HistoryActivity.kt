package com.example.fivechviewer

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/** 履歴: 新しい順に最大200件。長押しで削除。 */
class HistoryActivity : Activity() {

    private lateinit var listView: ListView
    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UserDataStore.init(this)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL

        root.addView(Ui.titleBar(this, "履歴",
            "⌂" to { Ui.goHome(this) },
            "全削除" to { confirmClear() }
        ))

        statusView = TextView(this)
        statusView.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4))
        root.addView(statusView)

        listView = ListView(this)
        root.addView(listView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        listView.setOnItemClickListener { _, _, position, _ ->
            val entry = UserDataStore.history.getOrNull(position) ?: return@setOnItemClickListener
            Ui.openThread(this, entry.target())
        }
        listView.setOnItemLongClickListener { _, _, position, _ ->
            val entry = UserDataStore.history.getOrNull(position)
                ?: return@setOnItemLongClickListener false
            AlertDialog.Builder(this)
                .setTitle("履歴から削除")
                .setMessage(entry.title)
                .setPositiveButton("削除") { _, _ ->
                    UserDataStore.removeHistory(entry)
                    rebuild()
                }
                .setNegativeButton("キャンセル", null)
                .show()
            true
        }

        setContentView(root)
        rebuild()
    }

    override fun onResume() {
        super.onResume()
        if (::listView.isInitialized) rebuild()
    }

    private fun confirmClear() {
        if (UserDataStore.history.isEmpty()) return
        AlertDialog.Builder(this)
            .setTitle("履歴を全削除")
            .setMessage("履歴 ${UserDataStore.history.size}件をすべて削除しますか？")
            .setPositiveButton("全削除") { _, _ ->
                UserDataStore.clearHistory()
                rebuild()
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }

    private fun rebuild() {
        val entries = UserDataStore.history.toList()
        statusView.text = if (entries.isEmpty()) "履歴はありません（長押しで個別削除）"
        else "${entries.size}件（長押しで個別削除）"

        listView.adapter = SimpleAdapter(entries, makeView = { entry ->
            val target = entry.target()
            val fav = UserDataStore.isThreadFavorite(target)
            val unread = UserDataStore.unreadCount(entry.identity, entry.lastResCount)
            val sub = buildString {
                append(entry.boardName)
                append(" / ").append(entry.lastResCount).append("レス")
                if (unread > 0) append(" / 未読").append(unread)
            }
            Ui.row(this, entry.title, sub, if (fav) "★" else "☆", onAction = {
                UserDataStore.toggleThreadFavorite(target, entry.lastResCount)
                rebuild()
            })
        })
    }
}
