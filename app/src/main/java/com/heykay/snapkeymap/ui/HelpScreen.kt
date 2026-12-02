package com.heykay.snapkeymap.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun HelpScreen(onDone: () -> Unit, onRunSetup: () -> Unit) {
    val context = LocalContext.current
    SnapScaffold(title = "ヘルプ", onBack = onDone) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NoteCard(
                icon = Icons.Rounded.RestartAlt,
                title = "セットアップをやり直す",
                body = "Shizuku を入れ直したときや新しいキーを教えるときなどに、セットアップウィザードをもう一度行います。設定したアクションはそのまま残ります。",
                container = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Button(onClick = onRunSetup) { Text("セットアップを実行") }
            }
            HelpSection(
                icon = Icons.Rounded.Settings,
                title = "はじめに",
                summary = "アクセスを許可し、キーを教えて、アクションを選びます。",
                initiallyExpanded = true,
                body = "セットアップウィザードは進行状況を保存し、未完了の最初のステップから再開します。\n\n" +
                    "1. Shizuku かコンピューター（ADB）を選びます。\n\n" +
                    "2. ログへのアクセスを許可します。確認なしで読み取るには、Shizuku が動作していて許可されている必要があります。" +
                    "そうでない場合は、Android から求められたときにデバイスログを許可します。\n\n" +
                    "3. ユーザー補助をオンにすると、バックグラウンドでアクションの実行やアプリの起動ができます。画面の内容は読み取れません。\n\n" +
                    "4. 必要に応じて、バックグラウンド動作を許可すると ColorOS による中断を減らせます。\n\n" +
                    "5. 必要に応じて、通知を許可すると検出が一時停止したときに知らせます。\n\n" +
                    "6. Oppo の Snap Key のアクションを「なし」にします。キーを教えます: 3 回押し、1 回長押しし、別のキーを確認してから保存します。\n\n" +
                    "7. 「1回押す」「2回押す」「長押し」「タップして長押し」のアクションを選び、「完了」をタップします。試してみて、「前回:」を確認します。\n\n" +
                    "操作の横にある鍵をタップすると、端末のロック解除中だけ実行されるようになります。",
            )
            HelpSection(
                icon = Icons.AutoMirrored.Rounded.HelpOutline,
                title = "トラブルシューティング",
                summary = "検出の一時停止、押し逃し、バックグラウンド制限への対処です。",
                body = "再起動後に一時停止した場合: アプリを開き直し、必要なら「接続」をタップしてデバイスログを許可します。" +
                    "一度きりの許可を繰り返す必要はありません。Shizuku が動作していて SnapKey Map が許可されていれば、" +
                    "デバイスログの確認は不要です。そうでない場合、Android はアプリや端末の再起動のたびに一度だけアクセスを確認し、" +
                    "再接続時にも確認することがあります。\n\n" +
                    "キーが検出されない場合: Snap Key をもう一度教え、Oppo 側のアクションを「なし」にしてください。\n\n" +
                    "2回押しが 1 回押し 2 回と判定される場合: アプリを更新し、キーを教え直して「前回:」を確認してください。" +
                    "「2回押す」と表示されるなら、割り当てたアクションを確認してください。\n\n" +
                    "ColorOS がアプリを終了させる場合: アプリ情報 > バッテリー でバックグラウンド動作を許可し、" +
                    "バッテリーの最適化をオフにしてください。動作の安定性は ColorOS に左右されます。\n\n" +
                    "GRANT_RUNTIME_PERMISSIONS で許可が拒否される場合: 開発者向けオプションで「権限の監視を無効にする」をオンにし、" +
                    "警告を読んだうえで端末を再起動してください。その後、もう一度許可を試します。",
            )
            HelpSection(
                icon = Icons.Rounded.Info,
                title = "安全ですか？",
                summary = "ログは端末の外に出ません。各権限の役割も説明します。",
                body = "このアプリには INTERNET 権限がありません。ログや設定が端末の外に送られることはありません。" +
                    "開いたアプリやウェブサイトは、それぞれ自身のデータを扱います。\n\n" +
                    "ログへのアクセスでは、システムログのリアルタイムの内容をすべて見ることができます。各行はメモリ上で確認するだけで、ログとして保存しません。" +
                    "キーを教えている間は、観測した内容は数字を # に置き換えてメモリ上に保持されます。" +
                    "保存されるのは、タグ、短縮したメッセージ、送信元 UID の学習済みシグネチャ 1 件と、長押しのタイミングだけです。" +
                    "キーの行はその送信元 UID と一致する必要があるため、ほかのアプリが行をまねて押下を偽装することはできません。\n\n" +
                    "ユーザー補助は画面の内容を読み取れません。設定はアプリ専用で、Android のバックアップはオフです。\n\n" +
                    "Shizuku で SnapKey Map を許可すると、アプリは Shizuku を使って shell ユーザーとして logcat も実行します。" +
                    "そのためには Shizuku が動作している必要があります。行はこの場合もメモリ上で確認して破棄し、" +
                    "上記の教える間の例外を除いてログとして保存しません。" +
                    "Shizuku 経由では、Snap Key を正確に検出するためにキー入力イベントも読み取り、" +
                    "サイレントでサイレントモード（Do Not Disturb）がオンにならないよう着信モードも切り替えます。" +
                    "そのほかのアクションでは Shizuku を使いません。\n\n" +
                    "権限: デバイスログの読み取り、バイブレーション、通知の表示、サイレントモードの制御へのアクセス、" +
                    "バッテリー最適化の除外の要求、Shizuku への一度きりのログ許可とシェルでのログ読み取りの要求。\n\n" +
                    "コードはオープンソースです。現状のまま提供され、いかなる保証もありません。adb で許可した READ_LOGS は強力です。" +
                    "信頼できるアプリにだけ与えてください。",
                onSource = {
                    context.openSafely(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/heykay-47/SnapKeyMap")))
                },
            )
            Button(
                onClick = {
                    context.openSafely(Intent(Intent.ACTION_VIEW, Uri.parse("https://heykay-47.github.io/SnapKeyMap/help.html")))
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("ウェブサイトの詳しいヘルプ") }
        }
    }
}

@Composable
private fun HelpSection(
    icon: ImageVector,
    title: String,
    body: String,
    summary: String,
    initiallyExpanded: Boolean = false,
    onSource: (() -> Unit)? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    NoteCard(
        icon = icon,
        title = title,
        body = if (expanded) body else summary,
    ) {
        CardTextButton(
            if (expanded) "閉じる" else "読む",
            modifier = Modifier.semantics { stateDescription = if (expanded) "展開済み" else "折りたたみ" },
        ) { expanded = !expanded }
        if (expanded && onSource != null) {
            CardTextButton("ソースコード", onClick = onSource)
        }
    }
}
