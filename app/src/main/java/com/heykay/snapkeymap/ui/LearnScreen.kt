package com.heykay.snapkeymap.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.LearnResult
import com.heykay.snapkeymap.LogAccess
import com.heykay.snapkeymap.SnapAccessibilityService
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.TeachingFailure
import com.heykay.snapkeymap.TeachingHandle
import com.heykay.snapkeymap.TeachingSession
import com.heykay.snapkeymap.TeachingState
import kotlinx.coroutines.delay

private data class LearnPrompt(val prompt: String, val detail: String, val progress: Float)

@Composable
fun LearnScreen(onDone: () -> Unit) {
    var handle by remember { mutableStateOf<TeachingHandle?>(null) }
    var prompt by remember { mutableStateOf(LearnPrompt("手を離してください", "しばらく端末に触れないでください…", 0f)) }
    val teaching by SnapEngine.teaching.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val cancel = {
        handle?.let(SnapEngine::cancelTeaching)
        handle = null
    }
    val leave = {
        cancel()
        SnapEngine.releaseTeachingLogs()
        onDone()
    }
    val retry = {
        prompt = LearnPrompt("手を離してください", "しばらく端末に触れないでください…", 0f)
        handle = SnapEngine.beginTeaching()
    }

    LaunchedEffect(handle) {
        val owner = handle ?: return@LaunchedEffect

        suspend fun phase(title: String, detail: String, millis: Long): LongRange {
            val start = SnapEngine.now()
            while (true) {
                val elapsed = SnapEngine.now() - start
                if (elapsed >= millis) break
                prompt = LearnPrompt(title, detail, elapsed / millis.toFloat())
                delay(50)
            }
            return start..SnapEngine.now()
        }

        val baseline = phase("手を離してください", "しばらく端末に触れないでください…", 5000)
        SnapEngine.markKeyReleased(owner)
        val taps = (1..3).map { round ->
            val window = phase("Snap Key を 1 回押してください", "$round / 3 回目", 3000)
            phase("手を離してください", "次の準備をしてください…", 1000)
            window
        }
        val hold = phase("次は長押ししてください", "バーがいっぱいになるまで押し続けてください", 3500)
        SnapEngine.captureTeaching(owner, baseline, taps, hold)
    }
    val checking = teaching as? TeachingState.Checking
    LaunchedEffect(handle, checking?.startedAtMs) {
        val owner = handle ?: return@LaunchedEffect
        val start = checking?.startedAtMs ?: return@LaunchedEffect
        val duration = TeachingSession.CHECK_MS + TeachingSession.SETTLE_MS
        while (SnapEngine.now() - start < duration) {
            val elapsed = SnapEngine.now() - start
            prompt = LearnPrompt(
                if (elapsed < TeachingSession.CHECK_MS) "別のキーを 1 回押して離してください" else "手を離してください",
                if (elapsed < TeachingSession.CHECK_MS) "音量キーがおすすめです。Snap Key には触れないでください。"
                else "直前のイベントを確認しています…",
                (elapsed / duration.toFloat()).coerceIn(0f, 1f),
            )
            delay(50)
        }
        SnapEngine.finishDifferentKeyCheck(owner)
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                cancel()
                SnapEngine.releaseTeachingLogs()
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            cancel()
            SnapEngine.releaseTeachingLogs()
            lifecycle.removeObserver(observer)
        }
    }
    BackHandler(onBack = leave)

    SnapScaffold(title = "Snap Key を教える", onBack = leave) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (val current = teaching.takeIf { handle != null }) {
                null, TeachingState.Closed -> Intro(onStart = retry)
                TeachingState.Capturing, is TeachingState.Checking -> Running(prompt, onCancel = leave)
                else -> TeachingResult(
                    state = current,
                    onCheck = {
                        prompt = LearnPrompt(
                            "別のキーを 1 回押して離してください",
                            "音量キーがおすすめです。Snap Key には触れないでください。", 0f,
                        )
                        handle?.let(SnapEngine::checkDifferentKey)
                    },
                    onSave = { handle?.let { if (SnapEngine.saveTeaching(it)) onDone() } },
                    onRetry = retry,
                    onBack = leave,
                )
            }
        }
    }
}

@Composable
private fun Intro(onStart: () -> Unit) {
    val context = LocalContext.current
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val access by SnapEngine.logAccess.collectAsStateWithLifecycle()
    val serviceOn by SnapAccessibilityService.running.collectAsStateWithLifecycle()
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val hasLogPermission = remember(resumes) { SnapEngine.hasLogPermission() }
    val logReady = !hasLogPermission || access == LogAccess.FULL

    Text(
        "キーを 3 回押し、1 回長押しし、保存する前に別のキーを確認します。所要時間は約 30 秒です。",
        style = MaterialTheme.typography.bodyLarge,
    )
    NoteCard(
        icon = Icons.Rounded.Settings,
        title = "まず、Oppo の Snap Key のアクションを「なし」にします",
        body = "設定 › Snap Key を開いて「なし」を選び、ここに戻ってください。",
    ) {
        CardTextButton("端末の設定を開く") { context.openPhoneSettings() }
    }
    if (!serviceOn) {
        NoteCard(
            icon = Icons.Rounded.Warning,
            title = "先に SnapKey Map のサービスをオンにしてください",
            body = "ユーザー補助の設定を開いて SnapKey Map をオンにし、ここに戻ってください。",
            container = MaterialTheme.colorScheme.errorContainer,
        ) {
            CardTextButton("設定を開く") { context.openAccessibilitySettings() }
        }
    }
    if (config.needsLogAccess && !hasLogPermission) {
        NoteCard(
            icon = Icons.Rounded.Info,
            title = "ログへのアクセスがまだありません",
            body = "アプリは、Android がキーを直接通知する場合にしかキーを見つけられません。Oppo の端末では通常そうならないため、" +
                "ログアクセスの手順が必要になる可能性が高いです。",
        )
    }
    if (hasLogPermission && access != LogAccess.FULL) {
        NoteCard(
            icon = Icons.Rounded.Info,
            title = "システムログに接続",
            body = when (access) {
                LogAccess.WAITING -> "ポップアップで「許可」をタップしてください。"
                LogAccess.LIMITED -> "アクセスが拒否されました。1 分ほど待ってから「接続」をタップし、「許可」を選んでください。"
                else -> "「接続」をタップし、ポップアップで「許可」を選んでください。"
            },
        ) {
            if (access != LogAccess.WAITING) {
                CardTextButton("接続") { SnapEngine.prepareTeachingLogs() }
            }
        }
    }
    Button(
        onClick = onStart,
        enabled = serviceOn && logReady,
        modifier = Modifier.fillMaxWidth(),
    ) { Text("開始") }
}

@Composable
private fun Running(state: LearnPrompt, onCancel: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(Icons.Rounded.TouchApp, contentDescription = null, modifier = Modifier.size(64.dp))
        Text(
            state.prompt,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Text(state.detail, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
        OutlinedButton(onClick = onCancel) { Text("キャンセル") }
    }
}

@Composable
private fun TeachingResult(
    state: TeachingState,
    onCheck: () -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    if (state is TeachingState.SaveFailed) {
        NoteCard(
            icon = Icons.Rounded.Warning,
            title = "キーを保存できませんでした",
            body = "保存を確認できませんでした。以前のキーは変更されていません。もう一度保存するか、キャンセルしてください。",
            container = MaterialTheme.colorScheme.errorContainer,
        )
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("保存をやり直す") }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("キャンセル") }
        return
    }
    if (state is TeachingState.Failed) {
        val title = when (state.reason) {
            TeachingFailure.NOT_FOUND -> "Snap Key を見つけられませんでした"
            TeachingFailure.COLLISION -> "別のキーと一致しました"
            TeachingFailure.NO_DIFFERENT_KEY -> "別のキーを観測できませんでした"
            TeachingFailure.ACCESS_LOST -> "確認が中断されました"
        }
        val guidance = when (state.reason) {
            TeachingFailure.NOT_FOUND -> "アクセスが接続されていることを確認してください。Snap Key は指示されたときだけ押し、最後に長押ししてください。"
            TeachingFailure.COLLISION -> "この候補は、別のキーの確認中にも一致しました。もう一度教えてください。"
            TeachingFailure.NO_DIFFERENT_KEY -> "もう一度やり直し、確認中に音量キーを押して離してください。押す操作と離す操作の両方が観測できる必要があります。"
            TeachingFailure.ACCESS_LOST -> "サービス、システムログ全体、必要な Shizuku の入力を復旧してからやり直してください。再接続だけではこの確認を完了できません。"
        }
        NoteCard(
            icon = Icons.Rounded.Warning,
            title = title,
            body = "何も保存されていません。以前のキーは変更されていません。\n\n$guidance",
            container = MaterialTheme.colorScheme.errorContainer,
        )
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("もう一度試す") }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("戻る") }
        return
    }

    val result = when (state) {
        is TeachingState.Candidate -> state.result
        is TeachingState.Ready -> state.result
        else -> return
    }
    val body = when (result) {
        is LearnResult.KeyEventFound -> "お使いの Snap Key はアプリに直接キーを通知するため、ログへのアクセスは不要です。"
        is LearnResult.LogLineFound -> if (result.inputKey != null) {
            "Shizuku が動作している間は正確なキー入力を使い、代替としてシステムログを使います。"
        } else if (result.canDetectHold) {
            "アプリはシステムログから Snap Key を検出します。"
        } else {
            "アプリはシステムログから Snap Key を検出します。この端末はキーの長押しを通知しないため、" +
                "「1回押す」と「2回押す」は使えますが、「長押し」と「タップして長押し」は使えません。"
        }
        LearnResult.NothingFound -> ""
    }
    NoteCard(
        icon = Icons.Rounded.CheckCircle,
        title = if (state is TeachingState.Ready) "別のキーの確認に成功しました" else "キーを見つけました。まだ保存していません。",
        body = body + if (state is TeachingState.Ready) {
            "\n\nこの確認は、押したキーについてのものです。すべてのキーを確認したわけではありません。このキーを保存しますか？"
        } else {
            "\n\n保存する前に、別のキーを確認してください。以前のキーはまだ変更されていません。"
        },
        container = MaterialTheme.colorScheme.primaryContainer,
    )
    if (result is LearnResult.LogLineFound) {
        result.inputKey?.let { key ->
            Text("一致した入力キー: ${key.code}", style = MaterialTheme.typography.bodySmall)
        }
        Text(
            "一致したログ行: ${result.signature.tag}: ${result.signature.message}",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (state is TeachingState.Ready) {
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("キーを保存") }
    } else {
        Button(onClick = onCheck, modifier = Modifier.fillMaxWidth()) { Text("別のキーを確認") }
    }
    TextButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("もう一度教える") }
    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("キャンセル") }
}
