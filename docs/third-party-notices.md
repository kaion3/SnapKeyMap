# サードパーティの表示のソース

`app/src/main/assets/licenses/notices.json` は、本番の依存グループの登録簿です。
`LicensesScreen.kt` は、この登録簿、`attributions.txt`、2 つのライセンス全文をオフラインで読み込みます。
登録簿には、固定したバージョン、確認したソース URL、テキストのハッシュが記録されています。インターネット権限やライセンスへの依存は追加されません。

## 2026-10-24 に確認した証拠

- Shizuku API と provider 13.1.5 の POM は MIT を宣言しています。API は aidl と shared 13.1.5 を要求し、それらの POM も MIT を宣言しています。それ以外の依存は AndroidX annotation 1.3.0 です。MIT のテキストは、2023-09-21 の公開前の最後のコミットである Shizuku-API のコミット `aaba9928f50f9df62c5e429318de14a0ed473480` のものです。その `manifest.gradle` でバージョン 13.1.5 を確認できます。13.1.5 のリポジトリタグはありません。公開されている API のソース JAR には、独立したライセンスファイルがありません。
- HiddenApiBypass 6.1 の POM は Apache-2.0 を宣言しており、POM 上のランタイム依存はありません。Apache のテキスト全文は、その `v6.1/LICENSE` からコピーしています。公開されているソース JAR に、LSPosed の著作権表示と許諾表示があります。
- Compose BOM 2025.10.01 は、UI 1.9.4、Material3 1.4.0、extended icons 1.7.8 を固定します。Core KTX 1.17.0、Activity Compose 1.11.0、Lifecycle Runtime Compose 2.9.4 は直接固定しています。これらのコンパイル / ランタイムの POM 依存の走査と、BOM で制約された Compose の要求を確認しました。AndroidX の POM は Apache-2.0 を宣言しています。Core 1.17.0 と UI Android 1.9.4 のソース JAR には、`META-INF/androidx/.../LICENSE.txt` に Apache の条文全体が含まれています。
- 走査の対象は、AndroidX の activity、annotation、arch.core、autofill、collection、compose.animation、compose.foundation、compose.material、compose.material3、compose.runtime、compose.ui、concurrent、core、customview、emoji2、graphics、interpolator、lifecycle、profileinstaller、savedstate、startup、tracing、versionedparcelable です。
- AndroidX 以外の推移的な POM のグループは、`org.jetbrains.kotlin`、`org.jetbrains.kotlinx`、`org.jetbrains`、`org.jspecify`、`com.google.guava` です。これらの登録簿のエントリには、バージョンの要求が記録されています。Kotlin 2.2.21 は、アプリのツールチェーンの標準ライブラリのバージョンです。Coroutines、atomicfu、serialization、annotations、JSpecify は Apache-2.0 を宣言しています。ListenableFuture 1.0 の POM にはライセンスの記載がないため、公開されているソース JAR の Apache の著作権表示と許諾のヘッダー全文を証拠にしています。
- 同梱している Apache のテキストは、HiddenApiBypass のライセンス（付録を含む）と一致します。同梱している MIT のテキストは、Shizuku のソースのライセンスと一致します。帰属表示のブロックは、確認した上流の文言をそのまま残しています。coroutines の著作権表示と許諾表示のブロックは、1.8.1 のライセンスの付録からのものです。そのほかの帰属表示のブロックは、`attributions.txt` に元のソースファイルを記載しています。

## 検証と残っている課題

`python3 scripts/check-license-notices.py` を実行すると、実際の本番の登録簿、ソースの参照、帰属表示ファイル、ライセンス全文のハッシュを確認できます。直接の implementation のグループすべてと、特定したランタイムの推移的なグループを確認します。任意の POM インベントリ JSON を引数に渡すと、インベントリの各エントリのグループも確認します。`artifacts` のエントリには、`coordinate` の文字列が必要です。

これは保守的な POM の走査であり、Gradle の依存解決ではありません。古い要求が上書きされたものも含み、APK が使わないバリアントを含むことがあります。POM は、より詳細な Gradle のモジュールメタデータに従います。最終的な Android のバリアントの選択、バージョンの競合解決、R8 による削除、APK に埋め込まれた NOTICE の完全なインベントリは、この作業では Gradle の実行や APK のビルドをしてはならないため、検証していません。

古い Kotlin の POM の依存の一部は、継承されるバージョンを省略しています。走査中に、古い AndroidX の POM のうち 4 件（collection 1.5.0、lifecycle-runtime 2.3.1、annotation-experimental 1.1.0、core-ktx 1.9.0）の取得に失敗しました。これらのグループは対象に含まれていますが、欠けている推移的な依存の辺が完全であるとは断言しません。帰属表示のブロックは、検証済みのソースの表示であり、すべての AndroidX の成果物のファイルごとの著作権の完全な一覧ではありません。

v1.1.0 のリリースビルドで解決されたランタイム依存のレポートでは、すべてのグループがこの登録簿に対応し、パッケージされたライセンスのアセットはソースと一致していました。リリースごとに、この確認を繰り返してください。確認していない推移的な依存や、埋め込まれたサードパーティのコードについて、法的な遵守が完全であるとは主張しません。
