package com.example.fivechviewer

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/**
 * 設定: 文字サイズ / NG表示方法 / 等幅表示(AA用) / NGルール管理 /
 * JSONエクスポート・インポート (muse-5ch-viewer/1)。
 */
class SettingsActivity : Activity() {

    private lateinit var ngListView: ListView
    private lateinit var fontSizeLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UserDataStore.init(this)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.addView(Ui.titleBar(this, "設定", "⌂" to { Ui.goHome(this) }))

        val scroll = ScrollView(this)
        val content = LinearLayout(this)
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 24))

        // 文字サイズ 11〜24
        fontSizeLabel = TextView(this)
        fontSizeLabel.textSize = 16f
        updateFontLabel()
        content.addView(fontSizeLabel)

        val seek = SeekBar(this)
        seek.max = 13 // 11 + 13 = 24
        seek.progress = (UserDataStore.settings.fontSize - 11).coerceIn(0, 13)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                val settings = UserDataStore.settings.copy(fontSize = 11 + progress)
                UserDataStore.updateSettings(settings)
                updateFontLabel()
            }
            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        })
        content.addView(seek)

        // NG表示方法
        val hideNgSwitch = Switch(this)
        hideNgSwitch.text = "NGレスを完全に隠す（OFF: 折りたたんでタップ表示）"
        hideNgSwitch.textSize = 15f
        hideNgSwitch.isChecked = UserDataStore.settings.hideNg
        hideNgSwitch.setOnCheckedChangeListener { _, checked ->
            UserDataStore.updateSettings(UserDataStore.settings.copy(hideNg = checked))
        }
        content.addView(hideNgSwitch)

        // 等幅表示 (AA用、Android追加)
        val monoSwitch = Switch(this)
        monoSwitch.text = "本文を等幅フォントで表示（AA向け）"
        monoSwitch.textSize = 15f
        monoSwitch.isChecked = UserDataStore.monospace
        monoSwitch.setOnCheckedChangeListener { _, checked ->
            UserDataStore.updateMonospace(checked)
        }
        content.addView(monoSwitch)

        // NGルール
        val ngTitle = TextView(this)
        ngTitle.text = "NGルール（タップで削除）"
        ngTitle.textSize = 16f
        ngTitle.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 4))
        content.addView(ngTitle)

        ngListView = ListView(this)
        content.addView(ngListView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 220)))
        ngListView.setOnItemClickListener { _, _, position, _ ->
            val rule = UserDataStore.ngRules.getOrNull(position)
                ?: return@setOnItemClickListener
            AlertDialog.Builder(this)
                .setTitle("NGルールを削除")
                .setMessage("${rule.kind.label}: ${rule.pattern}")
                .setPositiveButton("削除") { _, _ ->
                    UserDataStore.removeNGRule(rule)
                    rebuildNg()
                }
                .setNegativeButton("キャンセル", null)
                .show()
        }

        val addWord = Button(this)
        addWord.text = "NGワードを追加"
        addWord.setOnClickListener { showAddNgDialog(NGKind.WORD) }
        content.addView(addWord)

        val addId = Button(this)
        addId.text = "NG IDを追加"
        addId.setOnClickListener { showAddNgDialog(NGKind.ID) }
        content.addView(addId)

        val addName = Button(this)
        addName.text = "NG名前を追加"
        addName.setOnClickListener { showAddNgDialog(NGKind.NAME) }
        content.addView(addName)

        // JSON入出力
        val ioTitle = TextView(this)
        ioTitle.text = "データのエクスポート / インポート"
        ioTitle.textSize = 16f
        ioTitle.setPadding(0, Ui.dp(this, 20), 0, Ui.dp(this, 4))
        content.addView(ioTitle)

        val ioNote = TextView(this)
        ioNote.text = "形式は muse-5ch-viewer/1（iOS版・プロトタイプと互換）。" +
            "インポートは現在のデータをすべて置き換えます。"
        ioNote.textSize = 13f
        content.addView(ioNote)

        val exportButton = Button(this)
        exportButton.text = "JSONをエクスポート"
        exportButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
            intent.addCategory(Intent.CATEGORY_OPENABLE)
            intent.type = "application/json"
            intent.putExtra(Intent.EXTRA_TITLE, "fivechviewer-export.json")
            try {
                startActivityForResult(intent, REQUEST_EXPORT)
            } catch (e: Exception) {
                Ui.toast(this, "ファイル保存先を開けませんでした")
            }
        }
        content.addView(exportButton)

        val importButton = Button(this)
        importButton.text = "JSONをインポート"
        importButton.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            intent.addCategory(Intent.CATEGORY_OPENABLE)
            intent.type = "*/*"
            try {
                startActivityForResult(intent, REQUEST_IMPORT)
            } catch (e: Exception) {
                Ui.toast(this, "ファイル選択を開けませんでした")
            }
        }
        content.addView(importButton)

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
        rebuildNg()
    }

    private fun updateFontLabel() {
        fontSizeLabel.text = "本文の文字サイズ: ${UserDataStore.settings.fontSize}"
    }

    private fun rebuildNg() {
        val rules = UserDataStore.ngRules.toList()
        ngListView.adapter = SimpleAdapter(rules, makeView = { rule ->
            Ui.row(this, rule.pattern, rule.kind.label, "✕",
                actionColor = android.graphics.Color.rgb(200, 40, 40))
        })
    }

    private fun showAddNgDialog(kind: NGKind) {
        val input = EditText(this)
        input.hint = kind.label
        AlertDialog.Builder(this)
            .setTitle("${kind.label}を追加")
            .setView(input)
            .setPositiveButton("追加") { _, _ ->
                UserDataStore.addNGRule(kind, input.text.toString())
                rebuildNg()
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }

    @Deprecated("startActivityForResult は互換のため使用（AndroidX不使用）")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri: Uri = data?.data ?: return
        try {
            when (requestCode) {
                REQUEST_EXPORT -> {
                    val stream = contentResolver.openOutputStream(uri)
                        ?: throw Exception("書き込めません")
                    stream.use { it.write(UserDataStore.exportJson().toByteArray(Charsets.UTF_8)) }
                    Ui.toast(this, "エクスポートしました")
                }
                REQUEST_IMPORT -> {
                    val stream = contentResolver.openInputStream(uri)
                        ?: throw Exception("読み込めません")
                    val text = stream.use { String(it.readBytes(), Charsets.UTF_8) }
                    AlertDialog.Builder(this)
                        .setTitle("インポート確認")
                        .setMessage("現在のデータをすべて置き換えます。よろしいですか？")
                        .setPositiveButton("置き換える") { _, _ ->
                            try {
                                UserDataStore.importJson(text)
                                Ui.toast(this, "インポートしました")
                                recreate()
                            } catch (e: Exception) {
                                Ui.toast(this, "インポート失敗: ${e.message}")
                            }
                        }
                        .setNegativeButton("キャンセル", null)
                        .show()
                }
            }
        } catch (e: Exception) {
            Ui.toast(this, "失敗: ${e.message}")
        }
    }

    companion object {
        private const val REQUEST_EXPORT = 1001
        private const val REQUEST_IMPORT = 1002
    }
}
