package com.heykay.snapkeymap.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.heykay.snapkeymap.GrantMethod
import com.heykay.snapkeymap.LogAccess
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.canUseShizuku
import com.heykay.snapkeymap.grantLogAccessWithShizuku
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

private const val PLATFORM_TOOLS_URL = "https://developer.android.com/tools/releases/platform-tools"
private const val SHIZUKU_REQUEST = 1
private const val GRANT_HINT = "ColorOS では、開発者向けオプションで「権限の監視を無効にする」をオンにし、" +
    "警告を読んで端末を再起動し、Shizuku をもう一度起動してやり直してください。または、コンピューターの方法を選んでください。"

@Composable
fun LogAccessScreen(onDone: () -> Unit) {
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnDone by rememberUpdatedState(onDone)
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val grantMethod by rememberUpdatedState(config.grantMethod)
    fun isGranted() = SnapEngine.hasLogPermission() &&
        (grantMethod != GrantMethod.SHIZUKU || canUseShizuku())
    val grantedOnEntry = remember { isGranted() }
    LaunchedEffect(resumes, lifecycle) {
        if (grantedOnEntry) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                if (isGranted()) {
                    if (SnapEngine.logAccess.value == LogAccess.OFF) SnapEngine.connect()
                    currentOnDone()
                    break
                }
                delay(1000)
            }
        }
    }
    SnapScaffold(title = "一度きりのログアクセス", onBack = onDone) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (grantedOnEntry) {
                Text("ログへのアクセスを許可しました。再起動やアプリの更新後も維持されます。")
                Button(onClick = onDone) { Text("続ける") }
            }
            LogAccessInstructions()
        }
    }
}

@Composable
internal fun LogAccessInstructions(method: GrantMethod? = null) {
    val context = LocalContext.current
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var shizukuRunning by remember { mutableStateOf(runCatching { Shizuku.pingBinder() }.getOrDefault(false)) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resumes, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                shizukuRunning = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
                if (!shizukuRunning && busy) {
                    busy = false
                    message = "Shizuku の接続が切れました。$GRANT_HINT"
                }
                delay(1000)
            }
        }
    }

    val grant = rememberUpdatedState<() -> Unit> {
        scope.launch {
            try {
                grantLogAccessWithShizuku(context)
                message = "ログへのアクセスを許可しました。Shizuku が動作していて SnapKey Map が許可されている間は、デバイスログの確認は不要です。"
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message = "ログへのアクセスを許可できませんでした。$GRANT_HINT"
            } finally {
                busy = false
            }
        }
    }

    DisposableEffect(Unit) {
        val listener = Shizuku.OnRequestPermissionResultListener { requestCode, result ->
            if (requestCode == SHIZUKU_REQUEST && busy) {
                if (result == PackageManager.PERMISSION_GRANTED) {
                    grant.value()
                } else {
                    busy = false
                    message = "Shizuku の権限が拒否されました。$GRANT_HINT"
                }
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        onDispose { Shizuku.removeRequestPermissionResultListener(listener) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text(
            "システムログへのアクセスを一度だけ許可します。この許可は再起動やアプリの更新後も維持されます。",
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            "Oppo はキーを非公開にしているため、アプリはシステムログを確認して検出します。ログへのアクセスでは、" +
                "キーイベント以外も見えてしまいます。行は端末の外に出ず、メモリ上で確認するだけで、ログとして保存されません。" +
                "キーを教える間は観測内容を一時的に保持し、学習済みのシグネチャを 1 件保存します。",
        )
        Text(
            if (method == GrantMethod.ADB) {
                "Android は、アプリや端末を再起動するたびに一度だけデバイスログへのアクセスを確認し、" +
                    "リーダーの再接続時にも確認することがあります。確認されたら「許可」を選んでください。"
            } else {
                "Shizuku が動作していて SnapKey Map が許可されている間、アプリは shell ユーザーとして " +
                    "デバイスログの確認なしでログを読み取ります。そうでない場合、Android は" +
                    "アプリや端末を再起動するたびに一度だけデバイスログへのアクセスを確認し、再接続時にも確認することがあります。"
            },
        )
        if (method != GrantMethod.ADB) {
            Text(
                if (shizukuRunning) "Shizuku が動作しています。Shizuku に確認されたら SnapKey Map を許可してください。"
                else "ワイヤレスデバッグで Shizuku を起動してから、ここに戻ってください。",
            )
            TextButton(onClick = {
                context.openSafely(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/guide/setup/")))
            }) { Text("Shizuku のセットアップガイド") }
            Button(
                enabled = shizukuRunning && !busy,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    busy = true
                    message = null
                    try {
                        if (Shizuku.isPreV11()) {
                            busy = false
                            message = "Shizuku をバージョン 11 以降に更新してください。$GRANT_HINT"
                        } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                            grant.value()
                        } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                            busy = false
                            message = "Shizuku の許可済みアプリで SnapKey Map を許可してください。$GRANT_HINT"
                        } else {
                            Shizuku.requestPermission(SHIZUKU_REQUEST)
                        }
                    } catch (_: Exception) {
                        busy = false
                        message = "Shizuku を利用できません。$GRANT_HINT"
                    }
                },
            ) { Text(if (busy) "Shizuku を待っています…" else "Shizuku で許可") }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        if (method != GrantMethod.SHIZUKU) AdbLogAccessInstructions()
    }
}

@Composable
private fun AdbLogAccessInstructions() {
    val context = LocalContext.current
    val command = "adb shell pm grant ${context.packageName} android.permission.READ_LOGS"
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Text("コンピューターを使う", style = MaterialTheme.typography.titleMedium)
        GuideStep(
            1,
            "USB デバッグをオンにする",
            "設定 › デバイス情報 › バージョン: ビルド番号を 7 回タップします。次に、設定 › " +
                "追加設定 › 開発者向けオプション を開いて USB デバッグをオンにします。ColorOS が許可をブロックする場合は、" +
                "「権限の監視を無効にする」をオンにし、警告を読んで端末を再起動してからやり直してください。",
        ) {
            OutlinedButton(onClick = {
                context.openSafely(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            }) { Text("開発者向けオプションを開く") }
        }
        GuideStep(
            2,
            "コンピューターに ADB を用意する",
            "Google の無料の SDK Platform-Tools（Windows・Mac・Linux 用）をダウンロードして展開します。" +
                "展開した platform-tools フォルダーでターミナル（Windows ではコマンド プロンプト）を開きます。",
        ) {
            OutlinedButton(onClick = { context.shareText(PLATFORM_TOOLS_URL) }) {
                Icon(Icons.Rounded.Share, contentDescription = null)
                Text("  リンクを自分のコンピューターに送る")
            }
        }
        GuideStep(
            3,
            "接続してコマンドを 1 つ実行する",
            "端末を USB ケーブルで接続し、端末のポップアップで「許可」をタップします。次に、これを入力して " +
                "Enter キーを押します。PowerShell では adb の代わりに .\\adb と入力します。",
        ) {
            SelectionContainer {
                Text(
                    command,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { context.copyText(command) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                    Text("  コピー")
                }
                TextButton(onClick = { context.shareText(command) }) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Text("  共有")
                }
            }
        }
        GuideStep(4, "ここに戻る", "この画面は変化を自動で検知します。")
    }
}

@Composable
private fun GuideStep(number: Int, title: String, body: String, content: @Composable () -> Unit = {}) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$number. $title", style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium)
        content()
    }
}
