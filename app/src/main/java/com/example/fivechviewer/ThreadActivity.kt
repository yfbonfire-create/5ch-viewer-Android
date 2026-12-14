package com.example.fivechviewer

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/**
 * スレッド表示 (dat)。>>N アンカーはタップでポップアップ、URLはブラウザで開く。
 * 既読位置を保存し、次回は未読の先頭から表示する。長押しでNG追加。
 */
class ThreadActivity : Activity() {

    private lateinit var target: ThreadTarget
    private lateinit var listView: ListView
    private lateinit var statusView: TextView
    private lateinit var titleView: TextView
    private var posts: List<Post> = emptyList()
    private var visiblePosts: List<Post> = emptyList()
    private val revealedNg = mutableSetOf<Int>()
    private var initialUnreadHead: Int = 0 // レス番号 (0 = なし)
    private var scrolledToUnread = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UserDataStore.init(this)
        target = Ui.targetFromIntent(intent)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL

        root.addView(Ui.titleBar(this, target.boardName,
            "⌂" to { Ui.goHome(this) },
            "未読へ" to { jumpToUnread() },
            "最後へ" to { jumpToLast() },
            "更新" to { load() }
        ))

        titleView = TextView(this)
        titleView.text = target.title
        titleView.textSize = 16f
        titleView.setTypeface(null, Typeface.BOLD)
        titleView.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 2))
        root.addView(titleView)

        statusView = TextView(this)
        statusView.text = "取得中…"
        statusView.setPadding(Ui.dp(this, 12), Ui.dp(this, 2), Ui.dp(this, 12), Ui.dp(this, 4))
        root.addView(statusView)

        listView = ListView(this)
        root.addView(listView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        listView.setOnScrollListener(object : AbsListView.OnScrollListener {
            override fun onScrollStateChanged(view: AbsListView?, state: Int) {
                if (state == AbsListView.OnScrollListener.SCROLL_STATE_IDLE) {
                    saveReadFromVisible()
                }
            }
            override fun onScroll(
                view: AbsListView?, first: Int, visibleCount: Int, totalCount: Int
            ) {}
        })

        listView.setOnItemLongClickListener { _, _, position, _ ->
            val post = visiblePosts.getOrNull(position) ?: return@setOnItemLongClickListener false
            showNgDialog(post)
            true
        }

        setContentView(root)
        load()
    }

    override fun onPause() {
        super.onPause()
        saveReadFromVisible()
    }

    private fun load() {
        statusView.text = "取得中…"
        BBSClient.async(
            work = { BBSClient.fetchThread(target) },
            onSuccess = { result ->
                posts = result.posts
                if (!result.title.isNullOrEmpty()) {
                    target.title = result.title
                    titleView.text = result.title
                }
                val previous = UserDataStore.readPosition(target.identity)
                initialUnreadHead = if (previous != null &&
                    previous.lastReadRes in 1 until posts.size
                ) previous.lastReadRes + 1 else 0
                statusView.text = "${posts.size}レス" +
                    if (initialUnreadHead > 0) " / 未読 ${posts.size - initialUnreadHead + 1}" else ""
                UserDataStore.recordHistory(target, posts.size)
                rebuild()
                if (!scrolledToUnread) {
                    scrolledToUnread = true
                    if (initialUnreadHead > 0) jumpToPost(initialUnreadHead)
                }
            },
            onError = { message ->
                statusView.text = "取得失敗: $message（「更新」で再試行）"
            }
        )
    }

    private fun rebuild() {
        val hideNg = UserDataStore.settings.hideNg
        visiblePosts = if (hideNg) {
            posts.filter { !UserDataStore.isNG(it) || revealedNg.contains(it.number) }
        } else {
            posts
        }
        val pos = listView.firstVisiblePosition
        val top = listView.getChildAt(0)?.top ?: 0
        listView.adapter = SimpleAdapter(visiblePosts, makeView = { post -> postView(post) })
        if (pos > 0) listView.setSelectionFromTop(pos, top)
    }

    private fun postView(post: Post): View {
        val isNg = UserDataStore.isNG(post)
        val collapsed = isNg && !UserDataStore.settings.hideNg &&
            !revealedNg.contains(post.number)

        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8))

        val header = TextView(this)
        val fontSize = UserDataStore.settings.fontSize.toFloat()
        header.textSize = maxOf(fontSize - 2f, 11f)
        header.setTextColor(Color.rgb(90, 90, 90))
        header.text = buildString {
            append(post.number).append(" ")
            append(post.name)
            if (post.mail.isNotEmpty()) append(" [").append(post.mail).append("]")
            append(" ").append(post.dateText)
            if (!post.posterId.isNullOrEmpty()) append(" ID:").append(post.posterId)
            if (post.number == initialUnreadHead) append("  ←未読ここから")
        }
        layout.addView(header)

        val body = TextView(this)
        body.textSize = fontSize
        body.setTextColor(Color.rgb(20, 20, 20))
        if (UserDataStore.monospace) body.typeface = Typeface.MONOSPACE
        if (collapsed) {
            body.text = "NGレス（タップで表示）"
            body.setTextColor(Color.rgb(150, 150, 150))
            layout.setOnClickListener {
                revealedNg.add(post.number)
                rebuild()
            }
        } else {
            body.text = linkify(post.body)
            body.movementMethod = LinkMovementMethod.getInstance()
        }
        layout.addView(body)
        return layout
    }

    /** >>N アンカーとURLをリンク化する。 */
    private fun linkify(text: String): SpannableStringBuilder {
        val builder = SpannableStringBuilder(text)
        val pattern = Regex(""">>(\d+)(?:-\d+)?|https?://[^\s<>"]+""")
        for (match in pattern.findAll(text)) {
            val anchorNumber = match.groupValues[1].toIntOrNull()
            val span = object : ClickableSpan() {
                override fun onClick(widget: View) {
                    if (anchorNumber != null) {
                        showAnchor(anchorNumber)
                    } else {
                        openUrl(match.value)
                    }
                }
            }
            builder.setSpan(span, match.range.first, match.range.last + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return builder
    }

    private fun showAnchor(number: Int) {
        val post = posts.firstOrNull { it.number == number }
        if (post == null) {
            Ui.toast(this, ">>$number は見つかりません")
            return
        }
        val message = buildString {
            append(post.name)
            append(" ").append(post.dateText)
            if (!post.posterId.isNullOrEmpty()) append(" ID:").append(post.posterId)
            append("\n\n").append(post.body)
        }
        AlertDialog.Builder(this)
            .setTitle(">>$number")
            .setMessage(message)
            .setPositiveButton("このレスへ") { _, _ -> jumpToPost(number) }
            .setNegativeButton("閉じる", null)
            .show()
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Ui.toast(this, "URLを開けませんでした")
        }
    }

    private fun showNgDialog(post: Post) {
        val options = mutableListOf<String>()
        if (!post.posterId.isNullOrEmpty()) options.add("このIDをNGに追加 (${post.posterId})")
        if (post.name.isNotEmpty()) options.add("この名前をNGに追加 (${post.name})")
        if (options.isEmpty()) return
        AlertDialog.Builder(this)
            .setTitle("${post.number} のNG設定")
            .setItems(options.toTypedArray()) { _, which ->
                val chosen = options[which]
                if (chosen.startsWith("このID") && !post.posterId.isNullOrEmpty()) {
                    UserDataStore.addNGRule(NGKind.ID, post.posterId)
                    Ui.toast(this, "NG IDに追加しました")
                } else {
                    UserDataStore.addNGRule(NGKind.NAME, post.name)
                    Ui.toast(this, "NG名前に追加しました")
                }
                rebuild()
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }

    private fun jumpToPost(number: Int) {
        val index = visiblePosts.indexOfFirst { it.number >= number }
        if (index >= 0) listView.setSelection(index)
    }

    private fun jumpToUnread() {
        if (initialUnreadHead > 0) jumpToPost(initialUnreadHead)
        else Ui.toast(this, "未読はありません")
    }

    private fun jumpToLast() {
        if (visiblePosts.isNotEmpty()) listView.setSelection(visiblePosts.size - 1)
    }

    /** 表示中の最下段レスまでを既読として保存する。末尾まで読めば未読0。 */
    private fun saveReadFromVisible() {
        if (posts.isEmpty() || visiblePosts.isEmpty()) return
        val lastVisible = listView.lastVisiblePosition
        if (lastVisible < 0) return
        val index = minOf(lastVisible, visiblePosts.size - 1)
        val lastRead = if (index >= visiblePosts.size - 1) {
            posts.size
        } else {
            visiblePosts[index].number
        }
        UserDataStore.saveReadPosition(target, lastRead, posts.size)
    }
}
