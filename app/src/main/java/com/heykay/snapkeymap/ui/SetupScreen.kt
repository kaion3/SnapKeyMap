package com.heykay.snapkeymap.ui

import android.Manifest
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.heykay.snapkeymap.GrantMethod
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.LogAccess
import com.heykay.snapkeymap.SetupPage
import com.heykay.snapkeymap.SnapAccessibilityService
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.canUseShizuku
import kotlinx.coroutines.delay
import rikka.shizuku.Shizuku

private data class SetupChecks(
    val logs: Boolean,
    val shizuku: Boolean,
    val shizukuRunning: Boolean,
    val battery: Boolean,
    val notifications: Boolean,
)

@Composable
fun SetupScreen(
    pageName: String?,
    onPageChange: (String) -> Unit,
    onLearn: () -> Unit,
    onPick: (Gesture) -> Unit,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val serviceOn by SnapAccessibilityService.running.collectAsStateWithLifecycle()
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val animate = ValueAnimator.areAnimatorsEnabled()
    var showUnlockHint by rememberSaveable { mutableStateOf(false) }
    fun readChecks() = SetupChecks(
        logs = SnapEngine.hasLogPermission(),
        shizuku = canUseShizuku(),
        shizukuRunning = runCatching { Shizuku.pingBinder() }.getOrDefault(false),
        battery = context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName),
        notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
    )
    val checksState by produceState<SetupChecks?>(null, resumes, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = readChecks()
                delay(1000)
            }
        }
    }
    val checks = checksState ?: return
    var selectedMethod by remember(config.grantMethod) {
        mutableStateOf(config.grantMethod ?: if (checks.shizukuRunning) GrantMethod.SHIZUKU else GrantMethod.ADB)
    }
    fun isDone(page: SetupPage): Boolean = when (page) {
        SetupPage.METHOD -> config.grantMethod != null
        SetupPage.LOG_ACCESS -> checks.logs && (config.grantMethod != GrantMethod.SHIZUKU || checks.shizuku)
        SetupPage.ACCESSIBILITY -> serviceOn
        SetupPage.BATTERY -> checks.battery
        SetupPage.NOTIFICATIONS -> checks.notifications
        SetupPage.TEACH -> config.isTaught
        SetupPage.ACTIONS -> Gesture.entries.any { config.action(it) != SnapAction.NoAction }
    }
    val page = pageName?.let { SetupPage.valueOf(it) } ?: SetupPage.entries.firstOrNull {
        !isDone(it) && it !in config.setupSkipped
    } ?: SetupPage.ACTIONS
    val scrollState = rememberScrollState()
    LaunchedEffect(page) { scrollState.scrollTo(0) }
    LaunchedEffect(Unit) {
        if (pageName == null) onPageChange(page.name)
    }
    LaunchedEffect(checks.logs, checks.shizuku, config.grantMethod) {
        if (checks.logs && SnapEngine.logAccess.value == LogAccess.OFF) {
            SnapEngine.connect(preferShizuku = config.grantMethod == GrantMethod.SHIZUKU && checks.shizuku)
        }
    }
    val back = { onPageChange(SetupPage.entries[(page.ordinal - 1).coerceAtLeast(0)].name) }
    BackHandler(enabled = page != SetupPage.METHOD, onBack = back)
    val optional = page == SetupPage.BATTERY || page == SetupPage.NOTIFICATIONS
    fun title(step: SetupPage) = when (step) {
        SetupPage.METHOD -> "ログへのアクセスをどの方法で許可しますか？"
        SetupPage.LOG_ACCESS -> "ログへのアクセスを許可"
        SetupPage.ACCESSIBILITY -> "ユーザー補助をオンにする"
        SetupPage.BATTERY -> "検出をバックグラウンドで動作させる"
        SetupPage.NOTIFICATIONS -> "検出の一時停止を知る"
        SetupPage.TEACH -> "Snap Key を教える"
        SetupPage.ACTIONS -> "アクションを選ぶ"
    }
    fun next() {
        if (page == SetupPage.METHOD) {
            SnapEngine.store.update { it.copy(grantMethod = selectedMethod) }
        }
        onPageChange(SetupPage.entries[page.ordinal + 1].name)
    }

    SnapScaffold(title = "SnapKey Map のセットアップ", onBack = if (page != SetupPage.METHOD) back else null) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scrollState).padding(padding),
        ) {
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    if (!animate) (EnterTransition.None togetherWith ExitTransition.None).using(null)
                    else {
                        val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        (slideInHorizontally(tween(180)) { direction * it / 12 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(140)) { -direction * it / 12 } + fadeOut(tween(140)))
                    }
                },
                label = "セットアップのステップ",
            ) { step ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("ステップ ${step.ordinal + 1} / ${SetupPage.entries.size}" +
                    if (step == SetupPage.BATTERY || step == SetupPage.NOTIFICATIONS) " · 任意" else "")
                LinearProgressIndicator(
                    progress = { (step.ordinal + 1) / SetupPage.entries.size.toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(title(step), style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() })
                when (step) {
                    SetupPage.METHOD -> {
                        Text("1回押す・2回押す・長押し・タップして長押しに、好きなアクションを割り当てます。Oppo はキーを非公開にしているため、" +
                            "SnapKey Map は検出にシステムログを使います。ログは端末の外に出ません。")
                        MethodOption(
                            title = "Shizuku",
                            body = "コンピューターは不要です。Shizuku が動作していて " +
                                "SnapKey Map が許可されていれば、再起動後もデバイスログの確認は出ません。Shizuku をインストールし、ワイヤレスデバッグで起動します" +
                                "（Android 11 以降）。端末の再起動後は、Shizuku をもう一度起動する必要がある場合があります。",
                            selected = selectedMethod == GrantMethod.SHIZUKU,
                            onSelect = { selectedMethod = GrantMethod.SHIZUKU },
                        )
                        TextButton(onClick = {
                            context.openSafely(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/guide/setup/")))
                        }) { Text("Shizuku のセットアップガイド") }
                        MethodOption(
                            title = "コンピューター（ADB）",
                            body = "USB 経由でコマンドを 1 つ実行します。許可は再起動後も維持されますが、Android はアプリや端末の再起動のたびに" +
                                "一度きりのデバイスログへのアクセスを確認し、再接続時にも確認することがあります。",
                            selected = selectedMethod == GrantMethod.ADB,
                            onSelect = { selectedMethod = GrantMethod.ADB },
                        )
                        Text("進行状況は保存されます。アプリを閉じて、あとで続けられます。",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    SetupPage.LOG_ACCESS -> LogAccessInstructions(method = config.grantMethod)
                    SetupPage.ACCESSIBILITY -> {
                        Text("ADB や Shizuku を使う場合でも、スクリーンショット、ロック、ホーム、戻る、" +
                            "最近使ったアプリ、通知シェードなどのアクションはユーザー補助で実行します。これにより、SnapKey Map はバックグラウンドからアプリやデバイスログの" +
                            "確認画面を開いたり、キーを直接通知する端末でキーを受け取ったりでき、" +
                            "アプリの動作維持にも役立ちます。画面の内容は読み取れません。")
                        Button(onClick = { context.openAccessibilitySettings() }) { Text("ユーザー補助の設定を開く") }
                        Text("SnapKey Map を見つけてオンにします。Android がスイッチをブロックする場合は、アプリ情報を開き、" +
                            "3 点メニューをタップして「制限付き設定を許可」を選び、もう一度試してください。")
                        OutlinedButton(onClick = { context.openAppInfo() }) { Text("アプリ情報") }
                    }
                    SetupPage.BATTERY -> {
                        Text("ColorOS はバックグラウンドのアプリを停止し、キーの検出を止めることがあります。バッテリー最適化を" +
                            "無視すると中断を減らせますが、バックグラウンドでの検出を保証するものではありません。" +
                            "スキップして、あとからアプリ情報 › バッテリー で変更することもできます。")
                        @SuppressLint("BatteryLife")
                        val request = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}"))
                        Button(onClick = { context.openSafely(request) }) { Text("バックグラウンド動作を許可") }
                        OutlinedButton(onClick = { context.openAppInfo() }) { Text("アプリ情報") }
                    }
                    SetupPage.NOTIFICATIONS -> {
                        Text("通知は、検出が一時停止したときにお知らせするためだけに使います。任意の設定で、" +
                            "通知がなくてもキーのアクションは動作します。")
                        val prefs = remember { context.getSharedPreferences("setup_ui", Context.MODE_PRIVATE) }
                        var asked by remember { mutableStateOf(prefs.getBoolean("notifications_asked", false)) }
                        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
                            asked = true
                            prefs.edit().putBoolean("notifications_asked", true).apply()
                        }
                        val useSettings = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                            (asked && activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == false)
                        Button(onClick = {
                            if (useSettings) context.openNotificationSettings()
                            else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }) { Text(if (useSettings) "通知の設定を開く" else "通知を許可") }
                        if (!useSettings) {
                            TextButton(onClick = { context.openNotificationSettings() }) { Text("通知の設定") }
                        }
                    }
                    SetupPage.TEACH -> {
                        Text("まず、設定 › Snap Key › Oppo 標準のアクションを「なし」にして、両方のアクションが実行されないようにします。" +
                            "次に SnapKey Map に教えます: 3 回押し、1 回長押しし、保存する前に別のキーを確認します。所要時間は約 30 秒です。")
                        OutlinedButton(onClick = { context.openPhoneSettings() }) { Text("端末の設定を開く") }
                        Button(onClick = onLearn) { Text(if (config.isTaught) "もう一度教える" else "Snap Key を教える") }
                    }
                    SetupPage.ACTIONS -> {
                        Text("操作をタップして、実行する内容を選びます。少なくとも 1 つのアクションが必要です。" +
                            "完了したら、キーを押して試し、ホーム画面の「前回:」を確認してください。")
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Gesture.entries.forEach { gesture ->
                                GestureRow(
                                    gesture = gesture,
                                    action = config.action(gesture),
                                    available = true,
                                    unlockedOnly = gesture in config.unlockedOnly,
                                    onUnlockedOnlyChange = { on ->
                                        SnapEngine.store.update {
                                            it.copy(unlockedOnly = if (on) it.unlockedOnly + gesture else it.unlockedOnly - gesture)
                                        }
                                        if (on && !config.unlockHintShown) showUnlockHint = true
                                    },
                                    onClick = { onPick(gesture) },
                                )
                            }
                        }
                        if (!config.canDetectHold) {
                            Text("この端末はキーの長押しを通知しないため、「長押し」と「タップして長押し」は検出できません。")
                        }
                    }
                }
                if (step != SetupPage.METHOD && isDone(step)) {
                    Text("完了", color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMedium)
                }
            }
            }
            if (page != SetupPage.METHOD && !isDone(page)) {
                Text(
                    when (page) {
                        SetupPage.LOG_ACCESS -> if (checks.logs && config.grantMethod == GrantMethod.SHIZUKU) {
                            "続けるには、Shizuku を起動して SnapKey Map を許可してください。"
                        } else "続けるには、ログへのアクセスを許可してください。"
                        SetupPage.ACCESSIBILITY -> "続けるには、ユーザー補助をオンにしてください。"
                        SetupPage.BATTERY -> "続けるには、バックグラウンド動作を許可するか、このステップをスキップしてください。"
                        SetupPage.NOTIFICATIONS -> "続けるには、通知を許可するか、このステップをスキップしてください。"
                        SetupPage.TEACH -> "続けるには、Snap Key を教えてください。"
                        SetupPage.ACTIONS -> "完了するには、少なくとも 1 つのアクションを選んでください。"
                        SetupPage.METHOD -> "続けるには、アクセス方法を選んでください。"
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (page != SetupPage.METHOD) OutlinedButton(onClick = back) { Text("戻る") }
                if (optional) TextButton(onClick = {
                    SnapEngine.store.update { it.copy(setupSkipped = it.setupSkipped + page) }
                    next()
                }) { Text("スキップ") }
                Button(
                    enabled = page == SetupPage.METHOD || isDone(page),
                    onClick = {
                        if (page == SetupPage.ACTIONS) {
                            SnapEngine.store.update { it.copy(setupComplete = true) }
                            onFinish()
                        } else next()
                    },
                ) { Text(if (page == SetupPage.ACTIONS) "完了" else "次へ") }
            }
        }
    }
    if (showUnlockHint) UnlockHintDialog(onDismiss = {
        SnapEngine.store.update { it.copy(unlockHintShown = true) }
        showUnlockHint = false
    })
}

@Composable
private fun MethodOption(title: String, body: String, selected: Boolean, onSelect: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RadioButton(selected = selected, onClick = null)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

internal fun Context.openNotificationSettings() = openSafely(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
)
