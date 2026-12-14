# 5chビューア（Android版）

5ch と pinkチャンネル (bbspink) の閲覧専用 Android アプリです。
iOS版（`5ch-viewer-ios`）の Android 移植で、画面構成・通信仕様・
データ形式（`muse-5ch-viewer/1`）は iOS版／Muse スペース版プロトタイプに
合わせています。書き込み機能はありません。

- 対応: Android 8.0 (API 26) 以上 / Kotlin / 外部依存なし
  （Android フレームワークのみ、AndroidX・Compose 不使用）
- パッケージ名: `com.example.fivechviewer`（初期値。必要なら変更してください）

> **正直な状態メモ**
> - このコードは作成環境に Android SDK / Gradle が無いため**未コンパイル検証**です。
> - 実サーバーへの取得（板一覧・subject.txt・dat）も**未テスト**です。
> - 初回の GitHub Actions ビルドでエラーが出る可能性があります。
>   その場合は Actions のログ（赤くなったステップのエラー部分）を
>   Muse に送ってください。ログを基に修正します。

## 機能

- **板一覧**: 5ch の板メニュー (`menu.5ch.net/bbsmenu.html`、Shift_JIS) を取得して
  カテゴリ別に表示（失敗時は `menu.5ch.io`）。pink は公式殿堂入り16板を内蔵。
  板名検索付き。画面上部にお気に入りスレッド（未読数付き）・お気に入り板を表示。
- **お気に入り板**: ☆／★タップで登録／解除。
- **板URL手動追加**: 右上「＋板」から板URLを貼ると `SETTING.TXT` から板名を読んで
  お気に入り板に追加（pink の殿堂入り以外の板はこれで追加）。
- **スレッド一覧**: `subject.txt` を取得しタイトル＋レス数表示。☆でお気に入り、
  「更新」ボタンで再取得、スレ名検索、既読スレには未読数表示。
- **スレッド表示**: dat を取得してレス表示（名前・日付・ID・本文）。
  `>>N` アンカーはタップでポップアップ表示（「このレスへ」でジャンプも可）、
  URL はブラウザで開く。既読位置を保存し、次回は未読の先頭から表示。
  「未読へ」「最後へ」ジャンプボタン付き。末尾まで読むと未読数は0になる。
  レス長押しで「このID／名前をNGに追加」。
- **NGルール**: NGワード／NG ID／NG名前。設定で「完全に隠す」か
  「折りたたんでタップ表示」か切り替え可能。
- **履歴**: 開いたスレッドを新しい順に最大200件、未読数と☆付き。
  長押しで個別削除、「全削除」ボタンあり。
- **設定**: 本文の文字サイズ (11〜24)、NG表示方法、等幅フォント表示（AA向け）、
  NGルール管理、JSON エクスポート／インポート。
- **ホームボタン**: スレッド一覧・スレッド・履歴・設定画面の「⌂」で板一覧へ戻る。

### iOS版との違い

- お気に入り板の並び替え（ドラッグ）は未実装（追加順に表示）。
- 引っ張って更新は無く、「更新」ボタンで再取得。
- 等幅フォント表示（AA向け）は Android版のみの追加設定。
  エクスポート JSON には含まれません（端末内設定として別保存）。
- 画像のインライン表示・ID抽出・レス検索は iOS版同様に未実装。

## GitHub でビルドして APK を入手する手順

Windows だけで完結する手順です（Android Studio 不要）。

### 1. 新しいリポジトリを作る

1. GitHub にログインし、右上「＋」→「New repository」。
2. Repository name に例として `FiveChViewer-Android` と入力。
3. Public / Private はどちらでも可（Private でも Actions は使えます）。
4. 「Add a README file」などの初期化オプションは**すべてオフ**のまま
   「Create repository」。

### 2. zip の中身をアップロードする

1. `5ch-viewer-android.zip` を解凍する。
2. リポジトリのページで「uploading an existing file」リンク、
   または「Add file」→「Upload files」を開く。
3. 解凍した中身（`app` フォルダ、`settings.gradle`、`build.gradle`、
   `gradle.properties`、`README.md`、`.gitignore`、そして **`.github` フォルダ**）を
   まとめてドラッグ＆ドロップする。
   - **`.github/workflows/build.yml` が入っていることが重要です。**
     これが無いと Actions でビルドできません。
     Windows のエクスプローラーで `.github` が見えない場合は、
     「表示」→「隠しファイル」にチェックを入れてください。
   - フォルダごとドロップすれば中の階層は保たれます。
4. 「Commit changes」で確定する。

### 3. Actions でビルドする

- `main` ブランチへ push（アップロード）すると自動でビルドが始まります。
- 手動で実行する場合は、リポジトリの「Actions」タブ →
  左の「Build APK」→「Run workflow」→「Run workflow」。
- ビルドには数分かかります。緑のチェックが付けば成功です。
  赤くなったら、その実行を開いてエラーログを Muse に送ってください。

### 4. APK をダウンロードしてインストールする

1. 成功した Actions 実行のページ下部「Artifacts」から
   **`FiveChViewer-apk`** をダウンロードする（zip が落ちてきます）。
2. zip を解凍すると `app-debug.apk` が入っています。
3. その APK を Android 端末へ送る（USB、クラウドストレージ等）か、
   端末のブラウザで GitHub を開いて直接ダウンロードする。
4. APK をタップしてインストールする。
   初回は「提供元不明のアプリ」の許可を求められるので、
   使っているファイルアプリ／ブラウザに対して許可してください。
5. ホーム画面の「5chビューア」を起動する。

これはデバッグ署名の APK です。個人利用には問題ありませんが、
Google Play への公開には使えません。

## ローカルでビルドする場合（任意）

Android Studio でこのフォルダを開くか、JDK 17 + Gradle 8.9 で:

```
gradle assembleDebug
```

APK は `app/build/outputs/apk/debug/app-debug.apk` に出力されます。
Gradle wrapper（`gradlew`）は同梱していないため、CI では
`gradle/actions/setup-gradle` で Gradle 8.9 を入れてビルドしています。

- AGP 8.5.2 / Kotlin 1.9.24 / Gradle 8.9 / JDK 17
- compileSdk / targetSdk 34、minSdk 26

## データ形式 (JSON エクスポート／インポート)

Muse スペース版プロトタイプ／iOS版の `muse-5ch-viewer/1` 形式と
フィールドを一致させてあります。iOS版やプロトタイプでエクスポートした
JSON をそのままインポートでき、このアプリのエクスポートも戻せます。

```json
{
  "format": "muse-5ch-viewer/1",
  "exportedAt": "2026-12-14T07:00:03.405Z",
  "favorites": [
    { "site": "pink", "server": "mercury.bbspink.com", "dir": "avideo", "name": "AV総合" }
  ],
  "threadFavorites": [
    { "site": "5ch", "server": "egg.5ch.io", "dir": "android", "boardName": "Android",
      "threadKey": "1786500971", "title": "…", "lastResCount": 503,
      "createdAt": "2026-11-10T09:49:26.736Z" }
  ],
  "history": [
    { "site": "pink", "server": "mercury.bbspink.com", "dir": "avideo", "boardName": "AV総合",
      "threadKey": "1793021178", "title": "…", "lastResCount": 164,
      "viewedAt": "2026-12-13T06:33:06.007Z" }
  ],
  "readPositions": [
    { "site": "pink", "server": "mercury.bbspink.com", "dir": "avideo",
      "threadKey": "1769951735", "lastReadRes": 135, "totalRes": 904 }
  ],
  "ngRules": [
    { "id": "…", "kind": "word", "pattern": "NGワード" }
  ],
  "settings": { "fontSize": 15, "hideNg": true }
}
```

- `site` は `"5ch"` か `"pink"`、`server` はホスト名そのもの。
- NGルールの `kind` は `"word"` / `"id"` / `"name"`（`id` は省略可）。
- インポートは現在のデータをすべて置き換えます（確認ダイアログあり）。
- 未読数は「最後に確認したレス数 (lastResCount) − 既読位置 (lastReadRes)」で計算。
- 端末内の保存も同じ形式の JSON（アプリ専用領域の `userdata.json`）です。

## 通信仕様メモ

- 板メニュー: `https://menu.5ch.net/bbsmenu.html`（失敗時は `menu.5ch.io`）
- スレッド一覧: `https://{server}/{dir}/subject.txt`
- スレッド本文: `https://{server}/{dir}/dat/{threadKey}.dat`
- 板名解決: `https://{server}/{dir}/SETTING.TXT` の `BBS_TITLE`
- すべて Shift_JIS (Windows-31J) としてデコード。
  User-Agent は専用ブラウザ形式 `Monazilla/1.00 (FiveChViewer/1.0)`。

## 構成

```
settings.gradle / build.gradle / gradle.properties
app/
  build.gradle
  src/main/
    AndroidManifest.xml
    res/values/strings.xml
    java/com/example/fivechviewer/
      MainActivity.kt        板一覧・お気に入り・板URL追加・板名検索
      ThreadListActivity.kt  スレッド一覧
      ThreadActivity.kt      スレッド表示・アンカー・ジャンプ・NG表示
      HistoryActivity.kt     履歴
      SettingsActivity.kt    文字サイズ・NGルール・JSON入出力
      Models.kt              板・スレッド・レス・NGルール等のモデル
      Parsers.kt             Shift_JIS デコードと各形式の解析
      BBSClient.kt           板メニュー / subject.txt / dat / SETTING.TXT 取得
      UserDataStore.kt       お気に入り・履歴・既読位置・NG・設定の保存
      Ui.kt                  プログラムUI用ヘルパー
.github/workflows/build.yml  GitHub Actions（手動実行 + main への push）
```

## 制限事項・既知の問題

- **未コンパイル検証・実取得未テスト**（上記メモ参照）。
- dat は毎回全文取得（差分取得なし）。
- pink は殿堂入り16板のみ内蔵。それ以外は板URL手動追加で対応。
- お気に入りスレッド／履歴の未読数は、スレッドを開いた時点のレス数が基準。
  開いていない間の新着は反映されない。
- アプリアイコンは未設定（Android 標準アイコンになります）。
- 画面回転時は再取得が走ります（状態保持は最小限）。
