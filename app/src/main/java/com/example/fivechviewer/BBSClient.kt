package com.example.fivechviewer

import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class BBSException(message: String) : Exception(message)

/** 5ch / bbspink への読み取り専用アクセス。iOS版 BBSClient.swift のミラー。 */
object BBSClient {

    private const val USER_AGENT = "Monazilla/1.00 (FiveChViewer/1.0)"
    private val executor = Executors.newCachedThreadPool()
    private val mainHandler = Handler(Looper.getMainLooper())

    /** pink殿堂入り16板（iOS版と同一）。それ以外は板URL手動追加で対応。 */
    val pinkHallOfFame: List<Board> = listOf(
        Board(Site.PINK, "mercury.bbspink.com", "avideo", "AV総合"),
        Board(Site.PINK, "mercury.bbspink.com", "avideo2", "AV女優"),
        Board(Site.PINK, "phoebe.bbspink.com", "nuki", "へるす"),
        Board(Site.PINK, "phoebe.bbspink.com", "soap", "ソープ"),
        Board(Site.PINK, "mercury.bbspink.com", "adultsite", "アダルトサイト"),
        Board(Site.PINK, "phoebe.bbspink.com", "pinkplus", "PINKニュース速報＋"),
        Board(Site.PINK, "mercury.bbspink.com", "801", "801"),
        Board(Site.PINK, "phoebe.bbspink.com", "gaysaloon", "同性愛サロン"),
        Board(Site.PINK, "mercury.bbspink.com", "news4pink", "ニュース速報ピンク"),
        Board(Site.PINK, "phoebe.bbspink.com", "mobpink", "大人のモバイル"),
        Board(Site.PINK, "mercury.bbspink.com", "erodoujin", "エロ同人掲示板"),
        Board(Site.PINK, "mercury.bbspink.com", "eromog2", "PINKのなんでも"),
        Board(Site.PINK, "mercury.bbspink.com", "xvideos", "Xvideo"),
        Board(Site.PINK, "mercury.bbspink.com", "erocomic", "エロ漫画小説"),
        Board(Site.PINK, "mercury.bbspink.com", "pinkqa", "pink初心者"),
        Board(Site.PINK, "phoebe.bbspink.com", "801saloon", "801サロン")
    )

    /** バックグラウンド実行し、結果をメインスレッドで返す。 */
    fun <T> async(work: () -> T, onSuccess: (T) -> Unit, onError: (String) -> Unit) {
        executor.execute {
            try {
                val result = work()
                mainHandler.post { onSuccess(result) }
            } catch (e: Exception) {
                val msg = e.message ?: "通信エラー"
                mainHandler.post { onError(msg) }
            }
        }
    }

    fun fetchBoardMenu(): List<BoardCategory> {
        val candidates = listOf(
            "https://menu.5ch.net/bbsmenu.html",
            "https://menu.5ch.io/bbsmenu.html"
        )
        var lastError: Exception = BBSException("データを取得できませんでした")
        for (url in candidates) {
            try {
                val html = fetchText(url)
                val categories = BBSParser.parseBoardMenu(html)
                if (categories.isNotEmpty()) return categories
                lastError = BBSException("データを取得できませんでした")
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError
    }

    fun fetchThreads(board: Board): List<ThreadSummary> {
        val text = fetchText("https://${board.server}/${board.dir}/subject.txt")
        return BBSParser.parseSubject(text)
    }

    fun fetchThread(target: ThreadTarget): BBSParser.DatResult {
        val text = fetchText(
            "https://${target.server}/${target.dir}/dat/${target.threadKey}.dat"
        )
        val parsed = BBSParser.parseDat(text)
        if (parsed.posts.isEmpty()) throw BBSException("データを取得できませんでした")
        return parsed
    }

    /** 貼り付けられた板URLを解決し、SETTING.TXT から正式な板名を読む。 */
    fun resolveBoard(urlString: String): Board {
        val board = BBSParser.boardFromUrl(urlString.trim(), "板")
            ?: throw BBSException("5ch / bbspink の板URLではありません")
        try {
            val setting = fetchText("https://${board.server}/${board.dir}/SETTING.TXT")
            for (line in setting.split("\n")) {
                if (line.startsWith("BBS_TITLE=")) {
                    val name = line.removePrefix("BBS_TITLE=").trim()
                    if (name.isNotEmpty()) board.name = name
                    break
                }
            }
        } catch (e: Exception) {
            // 板名が読めなくても dir 名で追加する
        }
        if (board.name == "板") board.name = board.dir
        return board
    }

    private fun fetchText(urlString: String): String {
        val url = try {
            URL(urlString)
        } catch (e: Exception) {
            throw BBSException("URLが不正です: $urlString")
        }
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.connectTimeout = 30000
            conn.readTimeout = 30000
            conn.instanceFollowRedirects = true
            val code = conn.responseCode
            if (code != 200) throw BBSException("サーバーエラー (HTTP $code)")
            val bytes = conn.inputStream.readBytes()
            if (bytes.isEmpty()) throw BBSException("データを取得できませんでした")
            return BBSParser.decodeShiftJIS(bytes)
        } finally {
            conn.disconnect()
        }
    }
}
