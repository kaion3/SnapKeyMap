# アプリ別アクション（上書き）実装計画

> **実装者向け:** 必須サブスキル: superpowers:subagent-driven-development（推奨）または superpowers:executing-plans で、タスクごとに実装する。手順はチェックボックス（`- [ ]`）で追う。

**目的:** 今のボタン設定を「デフォルト」とし、アプリごとにジェスチャー単位でアクションを上書きできるようにする。選べるアクションに「シャッター（音量キーを送る）」を足す。

**構成:** `Config` に `appActions: Map<String, Map<Gesture, SnapAction>>` を足す。実行時は「一時停止 → アプリ別の上書き → デフォルト」の順に解決する。シャッターは、既存の Shizuku ユーザーサービス（`ShizukuLogService`）に `input keyevent` を実行するトランザクションを足して送る。

**技術:** Kotlin、Jetpack Compose、Material 3、Shizuku API、`org.json`、JUnit4。

**設計書:** `docs/superpowers/specs/2026-12-02-per-app-actions-design.md`

## 全体の制約

- `INTERNET` 権限を足さない。新しい権限も足さない（`app/expected-permissions.txt` は変えない）。
- 設定の変更は `SnapEngine.store.update { it.copy(...) }` を通す。
- JSON は `org.json` だけを使う。JSON ライブラリを足さない。
- `BACKUP_FORMAT` は 1 のまま。`appActions` は任意の項目で、なければ空として読む。
- 既存の「アプリ内で一時停止」（`pausedApps`）と、デフォルト設定の動作を変えない。
- 画面の文言は日本語。コード内のコメントも日本語。インデントはスペース 4 文字。
- ビルドは Java 17 とローカルの SDK を使う（`E:\dev\android-toolchain`、`local.properties` は設定済み）。
- 実機の検証結果は、実際に確認したものだけを報告する。

## レビューで見る点

テストで押さえる、仕様に書かれていない入力や状態です。

1. **デフォルトが「なし」のジェスチャーを、アプリ別に有効にした場合**: 例: デフォルトの 2 回押しが「なし」で、カメラだけ 2 回押しを設定した。ジェスチャー検出（`wantsDouble` など）がデフォルトだけで決まると、2 回押しを待たず、1 回押しとして扱われる。→ タスク 2
2. **アプリ別が「何もしない」のとき**: デフォルトにフォールバックせず、何もしない。→ タスク 1
3. **削除されたアプリや空のマップ**: 空のアプリ項目は保存せず、読み込み時にも捨てる。→ タスク 1
4. **壊れた / 未知のアクションが入ったバックアップ**: 復元はエラーにして、設定を壊さない。`appActions` がない古いバックアップは、空として復元する。→ タスク 1
5. **Shizuku が使えないときのシャッター**: 例外で落とさず、エラーを表示する。許可されていないキーコードは実行しない。→ タスク 3
6. **「ロック解除中のみ」はジェスチャー単位のまま**: アプリ別でも、同じジェスチャーのロック条件が効く。→ タスク 2

---

### タスク 1: データモデル、保存、バックアップ

**Files:**
- Modify: `app/src/main/java/com/heykay/snapkeymap/ConfigStore.kt`（`Config`、`load`、`edit`）
- Modify: `app/src/main/java/com/heykay/snapkeymap/SettingsBackup.kt`
- Create: `app/src/test/java/com/heykay/snapkeymap/AppActionsTest.kt`
- Modify: `app/src/test/java/com/heykay/snapkeymap/SettingsBackupTest.kt`

**Interfaces:**
- Produces（後のタスクが使う）:
  - `Config.appActions: Map<String, Map<Gesture, SnapAction>> = emptyMap()`
  - `fun Config.actionFor(gesture: Gesture, packageName: String?): SnapAction`
    - `packageName` に上書きがあり、その中に `gesture` があれば、その値（`NoAction` も含む）を返す。なければ `action(gesture)` を返す。
  - `fun Config.wantsGesture(gesture: Gesture): Boolean`
    - デフォルト、またはいずれかのアプリ別で、`gesture` のアクションが `NoAction` でなければ `true`。
  - `fun Config.withAppAction(packageName: String, gesture: Gesture, action: SnapAction?): Config`
    - `action == null` で、そのアプリのそのジェスチャーの上書きを外す。外した結果が空になったアプリ項目は消す。
  - `SettingsBackup.appActions: Map<String, Map<Gesture, SnapAction>>`

- [ ] **手順 1: 失敗するテストを書く（`AppActionsTest`）**
  - `actionFor` が、上書きなしならデフォルトを返す。
  - `actionFor` が、上書きありならその値を返す。
  - `actionFor` が、上書きが `NoAction` のとき `NoAction` を返す（デフォルトにフォールバックしない）。
  - `actionFor(gesture, null)` が、デフォルトを返す。
  - `wantsGesture(Gesture.DOUBLE)` が、デフォルト `NoAction` でも、アプリ別に 2 回押しがあれば `true`。上書きが `NoAction` だけなら `false`。
  - `withAppAction` が、`null` で上書きを外し、空になったアプリ項目を消す。
  - `SettingsBackupTest`: `appActions` を入れた `Config` が、`backupToJson` → `parseBackup` → `applyTo` で同じ値に戻る。
  - `SettingsBackupTest`: `appActions` がないバックアップ JSON を `parseBackup` すると、空として復元される。
  - `SettingsBackupTest`: `appActions` に不正なアクション（`{"type":"Bogus"}`）があると `BackupResult.Error` になる。

- [ ] **手順 2: テストが失敗するのを確認する**
  - 実行: `./gradlew testDebugUnitTest --tests "com.heykay.snapkeymap.AppActionsTest" --tests "com.heykay.snapkeymap.SettingsBackupTest"`
  - 期待: コンパイルエラー（未定義のシンボル）で失敗する。

- [ ] **手順 3: `Config` と拡張関数を実装する**
  - `Config` に `appActions` を足す。上の Interfaces のシグネチャで、拡張関数を `ConfigStore.kt` に足す。

- [ ] **手順 4: 保存と読み込みを実装する**
  - SharedPreferences のキー `"app_actions"` に JSON 文字列で保存する: `{"<package>": {"SINGLE": <SnapAction.toJson() のオブジェクト>, ...}, ...}`。
  - 読み込み時は `SnapAction.fromJson` で復元し、不正な項目と空のアプリ項目は捨てる（例外で落とさない）。
  - `SnapAction.Ringer` のプリセットは、既存の `loadRingerPresets(..., actions.values)` に、アプリ別のアクションも含めて渡す（プリセットが消えないように）。

- [ ] **手順 5: バックアップを実装する**
  - `backupToJson` が、`"appActions"` を同じ形で書く。
  - `parseBackup` は、`appActions` がなければ空として読む。ジェスチャー名と `SnapAction` は既存の検証（`backupEnum`、`SnapAction.fromJson`）を使い、不正なら既存のエラー形式でエラーにする。
  - `SettingsBackup.applyTo` に `appActions = appActions` を足す。

- [ ] **手順 6: テストが通るのを確認する**
  - 実行: 手順 2 と同じコマンド。
  - 期待: 全件 PASS。

- [ ] **手順 7: コミット**
  - 対象: 上記の変更ファイル。メッセージ: `feat(config): アプリ別アクションの保存とバックアップを追加`（Conventional Commits、`Co-Authored-By` 付き）。

---

### タスク 2: 実行時の解決とジェスチャー検出

**Files:**
- Modify: `app/src/main/java/com/heykay/snapkeymap/SnapEngine.kt`（`382-384`、`454-456`、`486-488`、`515` 付近）
- Test: `app/src/test/java/com/heykay/snapkeymap/AppActionsTest.kt`（タスク 1 のファイルに追記）

**Interfaces:**
- Consumes: タスク 1 の `Config.actionFor`、`Config.wantsGesture`。
- Produces: なし（動作の変更のみ）。

- [ ] **手順 1: 失敗するテストを書く**
  - SnapEngine は Android 依存が重いので、判定を純粋関数に切り出してテストする: `internal fun Config.resolveAction(gesture: Gesture, foregroundApp: String?, paused: Boolean = foregroundApp in pausedApps): SnapAction?`
    - 一時停止中のアプリなら `null`（何もしない）。そうでなければ `actionFor(gesture, foregroundApp)`。
  - `AppActionsTest` に追記: 一時停止のアプリでは、上書きがあっても `null`。上書きありのアプリでは上書き。上書きなしのアプリでは、デフォルト。

- [ ] **手順 2: テストが失敗するのを確認する**
  - 実行: `./gradlew testDebugUnitTest --tests "com.heykay.snapkeymap.AppActionsTest"`
  - 期待: 未定義のシンボルで失敗する。

- [ ] **手順 3: `resolveAction` を実装し、`SnapEngine` から使う**
  - `onGesture` の `config.action(gesture)` を `config.resolveAction(gesture, foregroundApp)` に置き換える。`null` なら return。`NoAction` なら return（今と同じ）。
  - 「ロック解除中のみ」の判定（`gesture in config.unlockedOnly`）は、今のままジェスチャー単位で残す。
  - `wantsDouble`、`wantsLong`、`wantsTapHold` の 3 か所（`382-384`、`454-456`、`486-488`）は、`config.action(g) != NoAction` を `config.wantsGesture(g)` に置き換える。`454-456` の `explicitEdges || holdRepeats` の条件は、そのまま残す。

- [ ] **手順 4: テストと既存テストが通るのを確認する**
  - 実行: `./gradlew testDebugUnitTest`
  - 期待: 全件 PASS（既存の 148 件を含む）。

- [ ] **手順 5: コミット**
  - メッセージ: `feat(engine): 前面アプリのアクション上書きを解決する`

---

### タスク 3: シャッター（音量キーを送る）アクション

**Files:**
- Modify: `app/src/main/java/com/heykay/snapkeymap/SnapAction.kt`（`DeviceAction`）
- Modify: `app/src/main/java/com/heykay/snapkeymap/ShizukuLogService.kt`
- Modify: `app/src/main/java/com/heykay/snapkeymap/ActionRunner.kt`（`runDevice`）
- Test: `app/src/test/java/com/heykay/snapkeymap/SnapActionTest.kt`

**Interfaces:**
- Produces:
  - `DeviceAction.SHUTTER("シャッター（音量キーを送る）", Section.PHONE)`
  - `ShizukuLogService.SEND_KEY_TRANSACTION = IBinder.FIRST_CALL_TRANSACTION + 4`
  - `internal suspend fun sendKeyWithShizuku(context: Context, keyCode: Int): ShizukuGrantResult`
  - `internal val SHUTTER_KEY_CODE = KeyEvent.KEYCODE_VOLUME_DOWN`
  - `internal fun isAllowedInjectedKey(keyCode: Int): Boolean`（許可リスト: `KEYCODE_VOLUME_DOWN`、`KEYCODE_CAMERA`）

- [ ] **手順 1: 失敗するテストを書く（`SnapActionTest`）**
  - `SnapAction.Device(DeviceAction.SHUTTER)` が `toJson` → `fromJson` で同じ値に戻る。
  - `SnapAction.Device(DeviceAction.SHUTTER).label == "シャッター（音量キーを送る）"`。
  - `isAllowedInjectedKey(KeyEvent.KEYCODE_VOLUME_DOWN)` と `isAllowedInjectedKey(KeyEvent.KEYCODE_CAMERA)` が `true`。`isAllowedInjectedKey(KeyEvent.KEYCODE_POWER)` が `false`。

- [ ] **手順 2: テストが失敗するのを確認する**
  - 実行: `./gradlew testDebugUnitTest --tests "com.heykay.snapkeymap.SnapActionTest"`
  - 期待: 未定義のシンボルで失敗する。

- [ ] **手順 3: `DeviceAction.SHUTTER` を足す**
  - 「端末」セクションの末尾（`DO_NOT_DISTURB` の後）に足す。`needsService` は false。
  - 選択画面に、実験的であることと Shizuku が必要なことが分かる説明を出す（手順 5 で扱う）。

- [ ] **手順 4: Shizuku 側を実装する**
  - `ShizukuLogService.onTransact` に `SEND_KEY_TRANSACTION` を足す。`data.readInt()` でキーコードを読み、`isAllowedInjectedKey` でなければ `IllegalArgumentException`。許可されたら `listOf("input", "keyevent", keyCode.toString())` を、既存と同じ `ProcessBuilder` と 10 秒のタイムアウトで実行し、`exitValue` と出力を返す。
  - `sendKeyWithShizuku(context, keyCode)` は `ShizukuCommands.run(context, SEND_KEY_TRANSACTION, keyCode)` を呼ぶ（`mode` 引数でキーコードを渡す）。
  - `ShizukuCommands.Connection` の `UserServiceArgs` に `.version(4)` を足し、アプリ更新後に古いユーザーサービスが残らないようにする（効果は実機で確認する）。

- [ ] **手順 4b: `ActionRunner` を実装する**
  - `runDevice` の `DeviceAction.SHUTTER` で、`canUseShizuku()` が false なら `toast` で「Shizuku が必要です」を出して終了する。true なら、既存の `scope.launch` の形式で `sendKeyWithShizuku(context, SHUTTER_KEY_CODE)` を呼ぶ。`exitCode != 0` や例外は、`toast` で「${action.label}を実行できませんでした」を出す。`CancellationException` は再スローする。

- [ ] **手順 5: テストが通るのを確認する**
  - 実行: `./gradlew testDebugUnitTest`
  - 期待: 全件 PASS。

- [ ] **手順 6: コミット**
  - メッセージ: `feat(action): シャッター（音量キーを送る）アクションを追加`

---

### タスク 4: アプリ別設定の画面

**Files:**
- Modify: `app/src/main/java/com/heykay/snapkeymap/ui/ActionPickerScreen.kt`（`ActionPickerScreen`、`choose`）
- Create: `app/src/main/java/com/heykay/snapkeymap/ui/AppActionsSheet.kt`
- Modify: `app/src/main/java/com/heykay/snapkeymap/ui/HomeScreen.kt`（`387-403` 付近、`483` 付近）
- Modify: `app/src/main/java/com/heykay/snapkeymap/ui/MainActivity.kt`（ルート）

**Interfaces:**
- Consumes: タスク 1 の `Config.appActions`、`Config.withAppAction`、`Config.actionFor`。
- Produces:
  - `ActionPickerScreen(gesture: Gesture, onDone: () -> Unit, packageName: String? = null)`
    - `packageName` が非 null のとき、選んだアクションを `store.update { it.withAppAction(packageName, gesture, action) }` で保存する。`null` のときは、今までどおりデフォルトに保存する。
    - `packageName` が非 null のときは、「デフォルトのまま」の行（`withAppAction(..., null)`）を一番上に足す。「何もしない」は `SnapAction.NoAction` を保存する。
  - ルート `"pick:<GESTURE>"` は変えず、アプリ別は `"pick:<GESTURE>:<packageName>"` を足す。
  - `internal fun AppActionsSheet(onDismiss: () -> Unit, onPick: (packageName: String, gesture: Gesture) -> Unit)`

- [ ] **手順 1: ピッカーを拡張する**
  - `ActionPickerScreen` に `packageName` を足す。`current` は `config.actionFor(gesture, packageName)` で、アプリ別のときのタイトルにアプリ名を出す。`choose` の保存先を、上の Interfaces のとおりに切り替える。
  - `SnapAction.Device(DeviceAction.SHUTTER)` の行に、「実験的・Shizuku が必要」と補足を出す。Shizuku が使えないときも、選択はできるようにして、補足で伝える。
  - 「アプリ別」のときは、「サイレントモードのアクセス」のダイアログ（`showDndDialog`）が、今までどおり必要な選択で動くことを保つ。

- [ ] **手順 2: `AppActionsSheet` を作る**
  - `PausedAppsSheet` と同じ作りで、アプリ一覧（`loadLauncherApps`）を出す。上書きがあるアプリを先頭に並べる。
  - アプリをタップすると、4 つのジェスチャーの一覧を出す。各行は、上書きがあればそのアクション名、なければ「デフォルトのまま（<デフォルトのアクション名>）」を出す。行をタップすると `onPick(packageName, gesture)`。
  - 上書きがあるアプリには「すべてのジェスチャーをデフォルトに戻す」を出す。

- [ ] **手順 3: ホームとルートをつなぐ**
  - ホームの「アプリ内で一時停止」の下に、「アプリ別の設定」の行を足す（要約: 上書き中のアプリ名、なければ「なし」）。タップで `AppActionsSheet` を開く。
  - `MainActivity` のルート解析で、`"pick:<GESTURE>:<packageName>"` を `ActionPickerScreen(gesture, onDone = goHome, packageName)` に渡す。シートの `onPick` が、このルートを設定する。

- [ ] **手順 4: ビルドして確認する**
  - 実行: `./gradlew assembleDebug testDebugUnitTest`
  - 期待: ビルド成功、全テスト PASS。

- [ ] **手順 5: コミット**
  - メッセージ: `feat(ui): アプリ別アクションの設定画面を追加`

---

### タスク 5: 文言、ドキュメント、実機での検証

**Files:**
- Modify: `README.md`、`docs/help.html`、`app/src/main/java/com/heykay/snapkeymap/ui/HelpScreen.kt`（機能の説明を 1 段落ずつ）
- Modify: `app/src/main/res/values-ja/strings.xml`（必要なら）

- [ ] **手順 1: ドキュメントを更新する**
  - 「アプリ別の設定」と、シャッターの項目（実験的、Shizuku が必要）を、日本語で簡潔に足す。標準の Snap Key を「なし」のまま使うことも書く。

- [ ] **手順 2: リリースビルドを作って実機にインストールする**
  - 実行: `./gradlew assembleRelease`、続けて `adb -s 3B169V00TYF00000 install -r app/build/outputs/apk/release/app-release.apk`。
  - 期待: `Success`。

- [ ] **手順 3: 実機で確認する（実際に動いた結果だけを報告する）**
  - ユーザーに、標準の Snap Key を「なし」に戻してもらう。ユーザー補助サービスが接続中（`dumpsys accessibility`）であることを確認する。
  - 「アプリ別の設定」でカメラの 1 回押しを「シャッター（音量キーを送る）」にし、カメラを前面にして短押しする。`DCIM/Camera` に新しい写真が増えるか、ログに SnapKey Map の実行が出るかを確認する。
  - 写真が増えなければ、キーコードを `KEYCODE_CAMERA` に変えて同じ手順で試す（`SHUTTER_KEY_CODE` を変更）。
  - カメラ以外（ホーム画面）で短押しして、音量が変わらず、デフォルトのアクションだけが動くことを確認する。
  - 一時停止にしたアプリでは、上書きがあっても何も実行されないことを確認する。

- [ ] **手順 4: コミット**
  - メッセージ: `docs: アプリ別アクションとシャッターの説明を追加`

---

## 自己レビュー

- **仕様の網羅**: デフォルト＋アプリ別の上書き（タスク 1、2）、ジェスチャー単位（タスク 1、4）、選べるアクションは既存＋シャッター（タスク 3、4）、バックアップ（タスク 1）、一時停止は不変（タスク 2）、権限は不変（全体の制約）、実機検証の方針（タスク 5）。
- **型の一貫性**: `appActions`、`actionFor`、`wantsGesture`、`withAppAction`、`resolveAction`、`SHUTTER_KEY_CODE`、`sendKeyWithShizuku` は、定義したタスクと使うタスクで同じ名前と型。
- **レビューで見る点**: 6 項目とも、担当のタスクにテストまたは確認手順がある。
