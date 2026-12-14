package com.example.fivechviewer

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** プログラムUI用の小道具。レイアウトXMLを使わず、依存なしで組む。 */
object Ui {

    fun dp(context: Context, value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, value.toFloat(),
            context.resources.displayMetrics
        ).toInt()

    fun titleBar(activity: Activity, title: String, vararg actions: Pair<String, () -> Unit>): LinearLayout {
        val bar = LinearLayout(activity)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setBackgroundColor(Color.rgb(33, 33, 33))
        bar.setPadding(dp(activity, 12), dp(activity, 8), dp(activity, 8), dp(activity, 8))

        val label = TextView(activity)
        label.text = title
        label.setTextColor(Color.WHITE)
        label.textSize = 18f
        label.setTypeface(null, Typeface.BOLD)
        label.maxLines = 2
        bar.addView(label, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        for ((text, action) in actions) {
            val button = Button(activity)
            button.text = text
            button.textSize = 13f
            button.setOnClickListener { action() }
            bar.addView(button, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        return bar
    }

    fun sectionHeader(context: Context, text: String): TextView {
        val tv = TextView(context)
        tv.text = text
        tv.textSize = 14f
        tv.setTypeface(null, Typeface.BOLD)
        tv.setTextColor(Color.rgb(33, 33, 33))
        tv.setBackgroundColor(Color.rgb(224, 224, 224))
        tv.setPadding(dp(context, 12), dp(context, 6), dp(context, 12), dp(context, 6))
        return tv
    }

    /**
     * 1行セル: 左に本文 (title + subtitle)、右に星などのアクション文字。
     * actionText が null なら右側なし。
     */
    fun row(
        context: Context,
        title: String,
        subtitle: String?,
        actionText: String?,
        actionColor: Int = Color.rgb(255, 160, 0),
        onAction: (() -> Unit)? = null
    ): View {
        val layout = LinearLayout(context)
        layout.orientation = LinearLayout.HORIZONTAL
        layout.gravity = Gravity.CENTER_VERTICAL
        layout.setPadding(dp(context, 12), dp(context, 8), dp(context, 8), dp(context, 8))

        val texts = LinearLayout(context)
        texts.orientation = LinearLayout.VERTICAL
        val titleView = TextView(context)
        titleView.text = title
        titleView.textSize = 16f
        titleView.setTextColor(Color.rgb(20, 20, 20))
        texts.addView(titleView)
        if (!subtitle.isNullOrEmpty()) {
            val sub = TextView(context)
            sub.text = subtitle
            sub.textSize = 12f
            sub.setTextColor(Color.rgb(110, 110, 110))
            texts.addView(sub)
        }
        layout.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        if (actionText != null) {
            val action = TextView(context)
            action.text = actionText
            action.textSize = 22f
            action.setTextColor(actionColor)
            action.gravity = Gravity.CENTER
            action.setPadding(dp(context, 10), dp(context, 4), dp(context, 10), dp(context, 4))
            if (onAction != null) action.setOnClickListener { onAction() }
            layout.addView(action, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        return layout
    }

    fun toast(context: Context, message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    fun goHome(activity: Activity) {
        val intent = Intent(activity, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        activity.startActivity(intent)
    }

    fun openBoard(activity: Activity, board: Board) {
        val intent = Intent(activity, ThreadListActivity::class.java)
        intent.putExtra("site", board.site.raw)
        intent.putExtra("server", board.server)
        intent.putExtra("dir", board.dir)
        intent.putExtra("boardName", board.name)
        activity.startActivity(intent)
    }

    fun openThread(activity: Activity, target: ThreadTarget) {
        val intent = Intent(activity, ThreadActivity::class.java)
        intent.putExtra("site", target.site.raw)
        intent.putExtra("server", target.server)
        intent.putExtra("dir", target.dir)
        intent.putExtra("boardName", target.boardName)
        intent.putExtra("threadKey", target.threadKey)
        intent.putExtra("title", target.title)
        activity.startActivity(intent)
    }

    fun boardFromIntent(intent: Intent): Board = Board(
        Site.fromRaw(intent.getStringExtra("site") ?: "5ch"),
        intent.getStringExtra("server") ?: "",
        intent.getStringExtra("dir") ?: "",
        intent.getStringExtra("boardName") ?: ""
    )

    fun targetFromIntent(intent: Intent): ThreadTarget = ThreadTarget(
        Site.fromRaw(intent.getStringExtra("site") ?: "5ch"),
        intent.getStringExtra("server") ?: "",
        intent.getStringExtra("dir") ?: "",
        intent.getStringExtra("boardName") ?: "",
        intent.getStringExtra("threadKey") ?: "",
        intent.getStringExtra("title") ?: ""
    )
}

/** ListView 用の汎用アダプタ。セル生成はラムダに委譲する。 */
class SimpleAdapter<T>(
    private val items: List<T>,
    private val makeView: (T) -> View,
    private val isEnabledItem: (T) -> Boolean = { true }
) : BaseAdapter() {
    override fun getCount(): Int = items.size
    override fun getItem(position: Int): T = items[position]
    override fun getItemId(position: Int): Long = position.toLong()
    override fun isEnabled(position: Int): Boolean = isEnabledItem(items[position])
    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View =
        makeView(items[position])
}
