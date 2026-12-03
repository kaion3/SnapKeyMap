<p align="center">
  <a href="#サポート"><img width="720" alt="SnapKey Map が役に立ったら、開発を支援してください。" src="docs/snapkeymap-svg/support-banner.svg" /></a>
</p>

<p align="center">
  <img width="128" alt="SnapKey Map のアイコン" src="docs/snapkeymap-svg/snapkeymap-icon.svg" />
</p>

<h1 align="center">SnapKey Map</h1>

<p align="center">
  OPPO の Snap Key や OnePlus の Plus Key を、好きなアプリやアクションに割り当てられます。<br>
  1 回押す・2 回押す・長押し・タップして長押しに、それぞれ別のアクションを設定できます。root 不要です。
</p>

<p align="center">
  <a href="https://github.com/heykay-47/SnapKeyMap/releases/latest"><img alt="ダウンロード数" src="https://img.shields.io/github/downloads/heykay-47/SnapKeyMap/total?style=for-the-badge&logo=android&logoColor=%23fff&labelColor=%230657EA&color=%230657EA"></a>
  <a href="https://github.com/heykay-47/SnapKeyMap/releases/latest"><img alt="最新リリース" src="https://img.shields.io/github/v/release/heykay-47/SnapKeyMap?style=for-the-badge&logo=github&logoColor=%23fff&label=release&labelColor=%23072C86&color=%23072C86"></a>
  <a href="https://github.com/heykay-47/SnapKeyMap/issues/new?template=bug_report.yml"><img alt="不具合を報告" src="https://img.shields.io/github/issues/heykay-47/SnapKeyMap/bug?style=for-the-badge&logo=openbugbounty&logoColor=%23fff&label=bugs&labelColor=%23d73a4a&color=%23d73a4a"></a>
  <a href="https://github.com/heykay-47/SnapKeyMap/issues/new?template=feature_request.yml"><img alt="機能をリクエスト" src="https://img.shields.io/github/issues/heykay-47/SnapKeyMap/enhancement?style=for-the-badge&logo=apachespark&logoColor=%23fff&label=feature%20requests&labelColor=%231499F8&color=%231499F8"></a>
  <a href="https://heykay-47.github.io/SnapKeyMap/"><img alt="ウェブサイト" src="https://img.shields.io/badge/Website-38BCFB?style=for-the-badge&logo=googlechrome&logoColor=%23072C86"></a>
  <a href="https://github.com/sponsors/heykay-47"><img alt="GitHub で支援" src="https://img.shields.io/badge/Sponsor-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=%23fff&labelColor=%23EA4AAA&color=%23EA4AAA"></a>
  <a href="https://buymeatea.in/heykay47"><img alt="Buy Me a Tea" src="https://img.shields.io/badge/Buy%20Me%20a%20Tea-C8811E?style=for-the-badge&logo=buymeacoffee&logoColor=%23fff&labelColor=%23C8811E&color=%23C8811E"></a>
</p>

---

## 目次

- [スクリーンショット](#スクリーンショット)
- [機能](#機能)
- [対応機種](#対応機種)
- [必要なもの](#必要なもの)
- [はじめに](#はじめに)
- [ドキュメント](#ドキュメント)
- [ロードマップ](#ロードマップ)
- [コントリビュート](#コントリビュート)
- [ライセンス](#ライセンス)
- [サポート](#サポート)

# スクリーンショット

<p align="center">
  <img width="32%" alt="準備完了カードと 4 つの操作が並ぶホーム画面。2 回押しにはかこって検索が割り当てられている" src="docs/screenshots/snapkeymap_ss1.jpg" />
  <img width="32%" alt="タイミング、確認を表示、アプリ内で一時停止、ヒントが並ぶホーム画面の下部" src="docs/screenshots/snapkeymap_ss2.jpg" />
  <img width="32%" alt="端末や画面とナビゲーションのアクション（かこって検索を含む）が並ぶアクション選択画面" src="docs/screenshots/snapkeymap_ss3.jpg" />
</p>
<p align="center">
  <img width="32%" alt="開くアクションと、連絡先に発信・リンクを開く・アプリのショートカットなどの「その他」が並ぶアクション選択画面" src="docs/screenshots/snapkeymap_ss4.jpg" />
  <img width="32%" alt="2 回押しの受付時間と長押しのスライダーがあるタイミングのダイアログ" src="docs/screenshots/snapkeymap_ss5.jpg" />
  <img width="32%" alt="「セットアップをやり直す」と「はじめに」があるヘルプ画面" src="docs/screenshots/snapkeymap_ss6.jpg" />
</p>

# 機能

**1回押す**、**2回押す**、**長押し**、**タップして長押し**の各操作に、アクションを 1 つずつ割り当てられます。最後の「タップして長押し」は、1 回タップしたあと 2 回目の押下を押したままにする操作です。この操作を割り当てている場合、素早い 2 回押しは、2 回目を押した瞬間ではなく離した時点で実行されます。

操作の横にある鍵をタップすると、端末のロック解除中だけ実行されるようになります。

| カテゴリ | アクション |
| --- | --- |
| 端末 | ライト、作成・編集できる着信モードのプリセット（着信音・バイブ・サイレント）、着信モードごとに異なるバイブ、サイレントモード（Do Not Disturb） |
| 画面とナビゲーション | スクリーンショット、かこって検索、画面ロック、通知、クイック設定、最近使ったアプリ、ホーム、戻る、電源メニュー |
| 音楽と動画 | 再生 / 一時停止、次の曲・前の曲、メディア音量の上げ下げ、メディアのミュート / 解除、音量スライダー |
| 開く | カメラ、ビデオカメラ、音声アシスタント、Wi-Fi パネル、Bluetooth 設定、NFC パネル、インターネットとモバイルデータのパネル |
| その他 | 連絡先に発信（相手の番号を入力した状態で電話アプリを開きます）、リンクを開く（メッセージ入力済みの `sms:` や `wa.me` のリンクにも対応）、対応アプリのショートカットを実行 |
| アプリを開く | インストール済みのあらゆるアプリ |

ホーム画面では、カメラなど選んだアプリの中でキーを一時停止したり、確認ポップアップを非表示にしたりできます。エラーは引き続き表示されます。

**アプリ別の設定** では、アプリごとに、ジェスチャー単位でアクションを上書きできます。上書きしていないジェスチャーは、デフォルトのままです。選べるアクションに **シャッター（音量キーを送る）** があります。これは実験的な項目で、Shizuku が必要です。たとえば、カメラの 1 回押しだけをシャッターにできます。この使い方では、Oppo 標準の Snap Key は「なし」のままにします。

端末の **画面の向きを切り替える（縦 / 横）** アクションもあります。押したアプリの中だけ向きを固定し、そのアプリを離れると、固定する前の状態（自動回転のオン / オフと向き）に戻します。動画アプリなどで使えます。Shizuku が必要です。

**アプリを開く間、ユーザー補助を止める** では、PayPay のように、ユーザー補助がオンだと起動できないアプリのために、選んだアプリが前面にある間だけ、選んだユーザー補助サービスを止めます。初期値は PayPay と SnapKey Map 自身で、MacroDroid など、ほかのサービスも選べます。アプリを離れると元に戻します。前面のアプリは、ユーザー補助ではなく Shizuku 経由のログで調べるため、Shizuku が必要です。止めている間は、アプリ別の設定やスクリーンショットなど、ユーザー補助を使う機能が働きません。

操作の横の ▶ をタップすると、キーを押さずにそのアクションを試せます。割り当てのオン / オフは、クイック設定の **Snap Key** タイルから切り替えられます。学習済みのキーを含む設定をファイルにバックアップし、再インストール後に復元できます。ステータスカードの**詳細**から、不具合レポートのコピーや、入力済みの不具合報告フォームを開くことができます。

アプリは Material 3 に準拠し、ダイナミックカラーと、システム / ライト / ダークのテーマに対応しています。インターネット権限は宣言していません。

# 対応機種

SnapKey Map は **Snap Key を搭載した OPPO** と **Plus Key を搭載した OnePlus** に対応しています。Find X9 だけに限りません。アプリでは、どちらのボタンもセットアップ時に **Snap Key** と呼びます。

**アプリの動作確認:** メンテナーは **OPPO Find X9** で動作を確認しています。ユーザーからは、**Find X9 Pro、Find X9 Ultra、Find X9s、Find X9s Pro、OnePlus 15R、OnePlus 13s** での動作報告もあります。検出、画面オフ時の動作、バックグラウンドでの安定性は、機種や ColorOS / OxygenOS のバージョンによって異なる場合があります。セットアップ中にキーを教え、お使いの端末ですべての操作を試してください。

**このボタンを搭載した機種:** 製品ページやレビューで確認できた例です。

- **OPPO:** Find X9、Find X9 Pro、Find X9 Ultra、Find X9s、Find X9s Pro、Find X10、Find X10 Pro Max。以前の Find X8s、Find X8s+、Find X8 Ultra にも、カスタマイズできるショートカットボタンがあります。
- **OnePlus:** OnePlus 15、OnePlus 15R、OnePlus 13s、OnePlus 13T、OnePlus Nord 5。

これは網羅的な一覧ではなく、掲載した全機種で SnapKey Map の動作を確認したという意味でもありません。ボタンがあるだけでは、すべてのファームウェアで検出できる保証にはなりません。旧型の **アラートスライダー** だけの機種や、Snap Key / Plus Key のない機種は、この対応の対象外です。カメラ用の **クイックボタン** は Snap Key ではありません。

<details>
<summary>搭載機種一覧の出典（2026 年 11 月 11 日に確認）</summary>

- OPPO の製品ページ: [Find X9](https://www.oppo.com/en/smartphones/series-find-x/find-x9/)、[Find X9 Pro](https://www.oppo.com/en/smartphones/series-find-x/find-x9-pro/)、[Find X9 Ultra](https://www.oppo.com/en/smartphones/series-find-x/find-x9-ultra/)、[Find X9s](https://www.oppo.com/en/smartphones/series-find-x/find-x9s/) に Snap Key の説明があります。[ZOL の Find X9s Pro のレビュー](https://mobile.zol.com.cn/1169/11693710.html)には、カスタマイズできる物理ショートカットキーの説明があります。
- Find X10 のレビュー: [Digital Trends — Find X10](https://www.digitaltrends.com/phones/the-oppo-find-x10-is-ridiculously-stacked-and-i-havent-even-got-to-the-cameras-yet/) と [The Hindu — Find X10 Pro Max](https://www.thehindu.com/sci-tech/technology/gadgets/oppo-find-x10-pro-max-review-one-of-this-seasons-best-android-flagships/article71656275.ece) に、左側面の Snap Key の説明があります。
- OPPO の中国語の製品ページ: [Find X8s](https://www.oppo.com/cn/smartphones/series-find-x/find-x8s/)、[Find X8s+](https://www.oppo.com/cn/smartphones/series-find-x/find-x8s-plus/)、[Find X8 Ultra](https://www.oppo.com/cn/smartphones/series-find-x/find-x8-ultra/) に、カスタマイズできる物理ショートカットキーの説明があります。
- OnePlus の製品ページ: [OnePlus 15](https://www.oneplus.com/us/15)、[OnePlus 15R](https://www.oneplus.com/global/15r)、[OnePlus 13s](https://www.oneplus.in/13s)、[OnePlus Nord 5](https://www.oneplus.com/global/nord-5) に Plus Key の説明があります。[The Verge の 13s と 13T の記事](https://www.theverge.com/news/674506/oneplus-13s-ai-plus-mind-key-button-india-availability)では、両機種にこのボタンがあることが確認できます。

これらの出典が示すのはボタンの有無であり、アプリの対応状況ではありません。提供状況や名称は市場によって異なります。

</details>

# 必要なもの

- Snap Key を搭載した OPPO、または Plus Key を搭載した OnePlus。動作確認済み・ユーザー報告のある機種は[対応機種](#対応機種)を参照してください。
- Android 10 以降。
- 一度きりのログ権限のために、次のいずれか:
  - [Shizuku](https://shizuku.rikka.app/guide/setup/)（ワイヤレスデバッグで起動）。コンピューターは不要です。
  - USB ケーブルと、Google の [SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) を入れたコンピューター。

# はじめに

1. 端末で[最新リリース](https://github.com/heykay-47/SnapKeyMap/releases/latest)から `SnapKeyMap-*.apk` をダウンロードしてインストールします。
2. 端末の設定で、標準の Snap Key / Plus Key のアクションを **なし**（**No action**）にします。SnapKey Map を開き、セットアップウィザードに従います。ウィザードでは、Shizuku または ADB でのログアクセスの許可、ユーザー補助サービスのオン、キーの学習を行います。
3. 各操作にアクションを割り当てて、それぞれ試します。準備完了カードの **前回:** に、アプリが検出した内容が表示されます。

更新するときは、既存のアプリに新しい APK を上書きインストールしてください。先にアンインストールすると、割り当てとログ権限が失われます。

[セットアップガイド](docs/setup.md)で、ADB コマンドを含む各手順を説明しています。

# ドキュメント

- [セットアップガイド](docs/setup.md)。インストールと更新、セットアップウィザード、Shizuku や ADB によるログアクセス、ユーザー補助の権限。
- [トラブルシューティング](docs/troubleshooting.md)。許可の拒否、再起動後にキーが効かなくなる問題、2 回押しの取りこぼし。
- [プライバシーと制限事項](docs/privacy.md)。アプリが読み取るもの、保持するもの、できないこと。
- [ロードマップ](ROADMAP.md)。今後の予定と、各リリースの内容。
- ウェブサイトの[ヘルプと FAQ](https://heykay-47.github.io/SnapKeyMap/help.html)。

# ロードマップ

次は F-Droid でのリリースです。[ロードマップ](ROADMAP.md)に、すべてのステップと各リリースの内容を載せています。

アイデアはありますか？ [機能をリクエスト](https://github.com/heykay-47/SnapKeyMap/issues/new?template=feature_request.yml)してください。

# コントリビュート

<a href="https://github.com/heykay-47/SnapKeyMap/graphs/contributors">
  <img alt="コントリビューター" src="https://contrib.rocks/image?repo=heykay-47/SnapKeyMap" />
</a>

不具合報告、修正、さまざまな ColorOS / OxygenOS バージョンの OPPO・OnePlus 端末でのデバイスノートを歓迎します。コードの構成、Find X9 のデバイスノート、アプリのビルド・署名・リリースの方法は [CONTRIBUTING.md](CONTRIBUTING.md) を読んでください。

# ライセンス

SnapKey Map は、[GNU General Public License v3.0 or later](LICENSE) のフリーソフトウェアです。

[`docs/vendor/gsap`](docs/vendor/gsap/README.md) にあるサードパーティの GSAP ファイルは、それぞれのライセンスに従います。ウェブサイトでのみ使用しており、Android アプリには含まれません。

# サポート

SnapKey Map は無料で、広告もありません。何回かのタップを節約できたなら、開発を支援していただけます。

<p align="center">
  <a href="https://github.com/sponsors/heykay-47"><img alt="GitHub で支援" src="https://img.shields.io/badge/Sponsor-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=%23fff&labelColor=%23EA4AAA&color=%23EA4AAA"></a>
  <a href="https://buymeatea.in/heykay47"><img alt="Buy Me a Tea" src="https://img.shields.io/badge/Buy%20Me%20a%20Tea-C8811E?style=for-the-badge&logo=buymeacoffee&logoColor=%23fff&labelColor=%23C8811E&color=%23C8811E"></a>
</p>

# 謝辞

- [SelenStudio/plus-key-remapper](https://github.com/SelenStudio/plus-key-remapper)。OnePlus 15 の Plus Key に対するアプローチが、システムログでの検出の参考になりました。
- [Shizuku](https://github.com/RikkaApps/Shizuku)。コンピューターなしでのログアクセス。
- [GSAP](https://gsap.com/)。ウェブサイトのアニメーション。

SnapKey Map は Krithik（[@heykay-47](https://github.com/heykay-47)）が作っています。ホーム画面の情報ボタンから「このアプリについて」を開けます。

# Stars <3

<a href="https://star-history.com/#heykay-47/SnapKeyMap&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=heykay-47/SnapKeyMap&type=Date&theme=dark" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=heykay-47/SnapKeyMap&type=Date" />
    <img alt="スター数の推移グラフ" src="https://api.star-history.com/svg?repos=heykay-47/SnapKeyMap&type=Date" />
  </picture>
</a>
