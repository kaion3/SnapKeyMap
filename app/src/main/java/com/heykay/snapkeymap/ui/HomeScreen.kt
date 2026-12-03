package com.heykay.snapkeymap.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.app.NotificationManagerCompat
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.ActionRunner
import com.heykay.snapkeymap.Config
import com.heykay.snapkeymap.BackupResult
import com.heykay.snapkeymap.SettingsBackup
import com.heykay.snapkeymap.LogAccess
import com.heykay.snapkeymap.LogSource
import com.heykay.snapkeymap.R
import com.heykay.snapkeymap.SnapAccessibilityService
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.ThemeMode
import com.heykay.snapkeymap.buildReport
import com.heykay.snapkeymap.bugReportUrl
import com.heykay.snapkeymap.gatherReportInfo
import com.heykay.snapkeymap.backupToJson
import com.heykay.snapkeymap.parseBackup
import java.time.LocalDate
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private const val SHIZUKU_LOG_REQUEST = 2
private const val MAX_BACKUP_BYTES = 1024 * 1024

private data class HomeChecks(
    val hasLogPermission: Boolean = false,
    val notificationsAllowed: Boolean = true,
    val backgroundAllowed: Boolean = true,
    val canAskShizuku: Boolean = false,
    val now: Long = SnapEngine.now(),
)

@Composable
fun HomeScreen(
    onPick: (Gesture) -> Unit,
    onPickApp: (packageName: String, gesture: Gesture) -> Unit,
    onLearn: () -> Unit,
    onLogAccess: () -> Unit,
    onAbout: () -> Unit,
    onHelp: () -> Unit,
) {
    val context = LocalContext.current
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val access by SnapEngine.logAccess.collectAsStateWithLifecycle()
    val precise by SnapEngine.preciseDetection.collectAsStateWithLifecycle()
    val serviceOn by SnapAccessibilityService.running.collectAsStateWithLifecycle()
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val last by SnapEngine.lastGesture.collectAsStateWithLifecycle()
    val lastKeySeenAt by SnapEngine.lastKeySeenAt.collectAsStateWithLifecycle()
    val listeningSince by SnapEngine.listeningSince.collectAsStateWithLifecycle()
    val logSource by SnapEngine.logSource.collectAsStateWithLifecycle()
    val inputLive by SnapEngine.inputLive.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val layoutDirection = LocalLayoutDirection.current
    var showThemeMenu by rememberSaveable { mutableStateOf(false) }
    var showTiming by rememberSaveable { mutableStateOf(false) }
    var showPausedApps by rememberSaveable { mutableStateOf(false) }
    var showAppActions by rememberSaveable { mutableStateOf(false) }
    var showA11yGuard by rememberSaveable { mutableStateOf(false) }
    var showDndDialog by rememberSaveable { mutableStateOf(false) }
    var showUnlockHint by rememberSaveable { mutableStateOf(false) }
    var showBackupWarning by rememberSaveable { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<SettingsBackup?>(null) }
    val scope = rememberCoroutineScope()
    val backupFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val snapshot = SnapEngine.store.config.value
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = backupToJson(snapshot)
                    val output = checkNotNull(context.contentResolver.openOutputStream(uri, "wt"))
                    output.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
                }
            }
            Toast.makeText(context, if (result.isSuccess) "設定をバックアップしました" else "バックアップファイルを書き込めませんでした。", Toast.LENGTH_SHORT).show()
        }
    }
    val restoreFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val input = checkNotNull(context.contentResolver.openInputStream(uri))
                    val text = input.use { stream ->
                        val bytes = ByteArray(MAX_BACKUP_BYTES + 1)
                        var size = 0
                        while (size < bytes.size) {
                            val count = stream.read(bytes, size, bytes.size - size)
                            if (count < 0) break
                            size += count
                        }
                        require(size <= MAX_BACKUP_BYTES) { "バックアップファイルが大きすぎます。1 MB 未満のファイルを選んでください。" }
                        String(bytes, 0, size, Charsets.UTF_8)
                    }
                    parseBackup(text)
                }
            }
            result.fold(
                onSuccess = { parsed ->
                    when (parsed) {
                        is BackupResult.Ok -> pendingRestore = parsed.backup
                        is BackupResult.Error -> Toast.makeText(context, parsed.message, Toast.LENGTH_LONG).show()
                    }
                },
                onFailure = { error ->
                    val message = if (error is IllegalArgumentException) error.message else "バックアップファイルを読み込めませんでした。"
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                },
            )
        }
    }
    val pausedSummary by produceState("なし", config.pausedApps, resumes, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            value = withContext(Dispatchers.Default) {
                if (config.pausedApps.isEmpty()) "なし" else {
                    val pm = context.packageManager
                    config.pausedApps.mapNotNull { packageName ->
                        runCatching { pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString() }.getOrNull()
                    }.sortedBy { it.lowercase() }.joinToString(", ")
                        .takeIf { it.isNotEmpty() } ?: "${config.pausedApps.size} 個のアプリ"
                }
            }
        }
    }
    val checks by produceState(HomeChecks(), lifecycle, resumes) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = HomeChecks(
                    hasLogPermission = SnapEngine.hasLogPermission(),
                    notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled(),
                    backgroundAllowed = context.getSystemService(PowerManager::class.java)
                        .isIgnoringBatteryOptimizations(context.packageName),
                    canAskShizuku = runCatching {
                        Shizuku.pingBinder() && !Shizuku.isPreV11() &&
                            Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED
                    }.getOrDefault(false),
                )
                delay(1000)
            }
        }
    }
    val warning = when {
        !serviceOn -> "ユーザー補助がオフです。アクションを実行するにはオンにしてください。"
        config.needsLogAccess && !checks.hasLogPermission -> "ログへのアクセスがありません。キーを検出するには、もう一度許可してください。"
        !config.isTaught -> "検出できるように、Snap Key をもう一度教えてください。"
        else -> null
    }

    SnapScaffold(
        title = "SnapKey Map",
        titleLeadingContent = {
            Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))) {
                Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null,
                    modifier = Modifier.matchParentSize())
                Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null,
                    modifier = Modifier.matchParentSize().graphicsLayer(scaleX = 1.4f, scaleY = 1.4f))
            }
        },
        actions = {
            Box {
                IconButton(onClick = { showThemeMenu = true }) {
                    Icon(config.theme.icon, contentDescription = "テーマ")
                }
                DropdownMenu(expanded = showThemeMenu, onDismissRequest = { showThemeMenu = false }) {
                    ThemeMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(mode.label) },
                            leadingIcon = { Icon(mode.icon, contentDescription = null) },
                            trailingIcon = {
                                if (mode == config.theme) Icon(Icons.Rounded.Check, contentDescription = null)
                            },
                            onClick = {
                                SnapEngine.store.update { it.copy(theme = mode) }
                                showThemeMenu = false
                            },
                        )
                    }
                }
            }
            IconButton(onClick = onHelp) {
                Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = "ヘルプ")
            }
            IconButton(onClick = onAbout) {
                Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.about_title))
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(layoutDirection) + 16.dp,
                top = padding.calculateTopPadding() + 16.dp,
                end = padding.calculateEndPadding(layoutDirection) + 16.dp,
                bottom = padding.calculateBottomPadding() + 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                StatusCard(
                    warning = warning,
                    onFix = {
                        when {
                            !serviceOn -> context.openAccessibilitySettings()
                            config.needsLogAccess && !checks.hasLogPermission -> onLogAccess()
                            else -> onLearn()
                        }
                    },
                    enabled = config.enabled,
                    onEnabledChange = { on -> SnapEngine.store.update { it.copy(enabled = on) } },
                    listening = !config.needsLogAccess || precise || access == LogAccess.FULL,
                    access = access,
                    config = config,
                    last = last,
                    lastKeySeenAt = lastKeySeenAt,
                    listeningSince = listeningSince,
                    logSource = logSource,
                    precise = precise,
                    inputLive = inputLive,
                    now = checks.now,
                    canAskShizuku = checks.canAskShizuku,
                )
            }

            item {
                TextButton(onClick = onLearn, modifier = Modifier.fillMaxWidth()) {
                    Text("Snap Key をもう一度教える")
                }
            }
            item { SectionHeader("Snap Key の動作") }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Gesture.entries.forEachIndexed { index, gesture ->
                        if (index > 0) HorizontalDivider()
                        GestureRow(
                            gesture = gesture,
                            action = config.action(gesture),
                            available = (gesture != Gesture.LONG && gesture != Gesture.TAP_HOLD) || config.canDetectHold,
                            unlockedOnly = gesture in config.unlockedOnly,
                            onUnlockedOnlyChange = { on ->
                                SnapEngine.store.update {
                                    it.copy(unlockedOnly = if (on) it.unlockedOnly + gesture else it.unlockedOnly - gesture)
                                }
                                if (on && !config.unlockHintShown) showUnlockHint = true
                            },
                            onClick = { onPick(gesture) },
                            onTry = {
                                ActionRunner.run(
                                    SnapAccessibilityService.instance ?: context,
                                    config.action(gesture),
                                    alwaysConfirm = true,
                                )
                            },
                        )
                    }
                }
            }
            if (config.action(Gesture.DOUBLE) != SnapAction.NoAction || config.action(Gesture.TAP_HOLD) != SnapAction.NoAction) {
                item {
                    Text(
                        "「2回押す」または「タップして長押し」を設定している場合、1 回押しは 2 回目の押下が続くかを見るため、ほんの少し待ってから実行されます。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    ListItem(
                        modifier = Modifier.clickable { showTiming = true },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("タイミング") },
                        leadingContent = { Icon(Icons.Rounded.AvTimer, contentDescription = null) },
                        supportingContent = { Text("2回押し ${config.doublePressWindowMs} ms · 長押し ${config.holdMs} ms", maxLines = 1) },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                    HorizontalDivider()
                    ListItem(
                        modifier = Modifier.clickable {
                            SnapEngine.store.update { it.copy(showConfirmations = !it.showConfirmations) }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("確認を表示") },
                        supportingContent = { Text("バイブやサイレントモード オンなどのポップアップです。エラーは常に表示されます。") },
                        trailingContent = { Switch(checked = config.showConfirmations, onCheckedChange = null) },
                    )
                    HorizontalDivider()
                    ListItem(
                        modifier = Modifier.clickable { showAppActions = true },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("アプリ別の設定") },
                        leadingContent = { Icon(Icons.Rounded.Apps, contentDescription = null) },
                        supportingContent = {
                            Text(
                                if (config.appActions.isEmpty()) "なし" else "${config.appActions.size} 個のアプリで変更中",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                    HorizontalDivider()
                    ListItem(
                        modifier = Modifier.clickable { showPausedApps = true },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("アプリ内で一時停止") },
                        leadingContent = { Icon(Icons.Rounded.Apps, contentDescription = null) },
                        supportingContent = { Text(pausedSummary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                    HorizontalDivider()
                    ListItem(
                        modifier = Modifier.clickable { showA11yGuard = true },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("アプリを開く間、ユーザー補助を止める") },
                        leadingContent = { Icon(Icons.Rounded.Apps, contentDescription = null) },
                        supportingContent = {
                            Text(
                                if (config.a11yGuardApps.isEmpty() || config.a11yGuardServices.isEmpty()) "オフ"
                                else "${config.a11yGuardApps.size} 個のアプリ・${config.a11yGuardServices.size} 個のサービス",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                    HorizontalDivider()
                    ListItem(
                        modifier = Modifier.clickable { showDndDialog = true },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("サイレントモード（Do Not Disturb）へのアクセス") },
                        leadingContent = { Icon(Icons.Rounded.Notifications, contentDescription = null) },
                        supportingContent = { Text("サイレントモードとサイレントのアクション用") },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                }
            }
            item { SectionHeader("バックアップ") }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    ListItem(
                        modifier = Modifier.clickable { showBackupWarning = true },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("設定をバックアップ") },
                        leadingContent = { Icon(Icons.Rounded.Save, contentDescription = null) },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                    HorizontalDivider()
                    ListItem(
                        modifier = Modifier.clickable {
                            try {
                                restoreFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, "ファイルピッカーを利用できません", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text("設定を復元") },
                        leadingContent = { Icon(Icons.Rounded.Restore, contentDescription = null) },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                }
            }
            item { SectionHeader("ヒント") }
            item {
                NoteCard(
                    icon = Icons.Rounded.Settings,
                    title = "Oppo 標準の Snap Key のアクションを「なし」にする",
                    body = "設定 › Snap Key。そうしないと、Oppo 側のアクションも一緒に実行されます。",
                ) {
                    CardTextButton("端末の設定を開く") { context.openPhoneSettings() }
                }
            }
            if (!checks.notificationsAllowed) {
                item {
                    NoteCard(
                        icon = Icons.Rounded.Notifications,
                        title = "通知を許可",
                        body = "検出が一時停止したときにお知らせするためだけに使います。通知がなくてもアクションは動作します。",
                    ) {
                        CardTextButton("設定を開く") { context.openNotificationSettings() }
                    }
                }
            }
            if (!checks.backgroundAllowed) {
                item {
                    NoteCard(
                        icon = Icons.Rounded.BatteryChargingFull,
                        title = "バックグラウンドで動作させる",
                        body = "ColorOS にアプリを終了されにくくなります。それでも動作しなくなる場合は、" +
                            "アプリ情報 › バッテリー を開いてバックグラウンド動作を許可してください。",
                    ) {
                        @SuppressLint("BatteryLife")
                        val request = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${context.packageName}"))
                        CardTextButton("許可") { context.openSafely(request) }
                        CardTextButton("アプリ情報") { context.openAppInfo() }
                    }
                }
            }
        }
    }
    if (showTiming) TimingDialog(config = config, onDismiss = { showTiming = false })
    if (showPausedApps) PausedAppsSheet(onDismiss = { showPausedApps = false })
    if (showA11yGuard) A11yGuardSheet(onDismiss = { showA11yGuard = false })
    if (showAppActions) AppActionsSheet(
        onDismiss = { showAppActions = false },
        onPick = { packageName, gesture -> showAppActions = false; onPickApp(packageName, gesture) },
    )
    if (showDndDialog) DndAccessDialog(onDone = { showDndDialog = false })
    if (showBackupWarning) {
        AlertDialog(
            onDismissRequest = { showBackupWarning = false },
            title = { Text("設定をバックアップ") },
            text = { Text("このファイルには、連絡先の番号、リンク、アプリ名が含まれることがあります。保存先はあなたが選んだ場所だけです。") },
            confirmButton = {
                TextButton(onClick = {
                    showBackupWarning = false
                    try {
                        backupFile.launch("snapkeymap-backup-${LocalDate.now()}.json")
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, "ファイルピッカーを利用できません", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("続ける") }
            },
            dismissButton = { TextButton(onClick = { showBackupWarning = false }) { Text("キャンセル") } },
        )
    }
    pendingRestore?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("設定を復元しますか？") },
            text = { Text("操作ごとのアクション、着信モードのプリセット、一時停止するアプリ、タイミング、テーマ、確認の表示、学習済みのキーが置き換えられます。") },
            confirmButton = {
                TextButton(onClick = {
                    SnapEngine.store.update { backup.applyTo(it) }
                    pendingRestore = null
                    Toast.makeText(context, "設定を復元しました", Toast.LENGTH_SHORT).show()
                }) { Text("復元") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("キャンセル") } },
        )
    }
    if (showUnlockHint) UnlockHintDialog(onDismiss = {
        SnapEngine.store.update { it.copy(unlockHintShown = true) }
        showUnlockHint = false
    })
}

@Composable
internal fun UnlockHintDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ロック解除中のみ") },
        text = {
            Text("鍵をオンにすると、端末がロックされている間はこのアクションを実行しません。ポケットやバッグの中での誤押下では何も起きません。" +
                "オフにするには、もう一度鍵をタップします。")
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("了解") } },
    )
}

@Composable
private fun TimingDialog(config: Config, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("タイミング") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("2回押しの受付時間: ${config.doublePressWindowMs} ms")
                Slider(
                    value = config.doublePressWindowMs.toFloat(),
                    onValueChange = { value ->
                        SnapEngine.store.update { it.copy(doublePressWindowMs = (value / 25).roundToInt() * 25L) }
                    },
                    valueRange = 200f..600f,
                    steps = 15,
                    modifier = Modifier.semantics { contentDescription = "2回押しの受付時間（ミリ秒）" },
                )
                Text("1 回押したあと、次の押下を待つ時間です。", style = MaterialTheme.typography.bodySmall)
                Text("長押し: ${config.holdMs} ms")
                Slider(
                    value = config.holdMs.toFloat(),
                    onValueChange = { value ->
                        SnapEngine.store.update { it.copy(holdMs = (value / 25).roundToInt() * 25L) }
                    },
                    valueRange = 300f..1200f,
                    steps = 35,
                    modifier = Modifier.semantics { contentDescription = "長押し時間（ミリ秒）" },
                )
                Text("長押しと判定するまでキーを押し続ける時間です。", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = {
                    SnapEngine.store.update { it.copy(doublePressWindowMs = 350L, holdMs = 650L) }
                }) { Text("初期値に戻す") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("完了") } },
    )
}

@Composable
private fun StatusCard(
    warning: String?,
    onFix: () -> Unit,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    listening: Boolean,
    access: LogAccess,
    config: Config,
    last: SnapEngine.Detected?,
    lastKeySeenAt: Long?,
    listeningSince: Long?,
    logSource: LogSource?,
    precise: Boolean,
    inputLive: Boolean,
    now: Long,
    canAskShizuku: Boolean,
) {
    val context = LocalContext.current
    val timeFormat = DateFormat.getTimeFormat(context)
    var showDetails by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val ready = warning == null && enabled && listening
    val (title, body) = when {
        warning != null -> "要確認" to warning
        !enabled -> "オフ" to "Snap Key は Oppo で設定された動作をします。"
        !listening -> "一時停止中" to when (access) {
            LogAccess.WAITING -> "ポップアップで「許可」をタップしてください。"
            LogAccess.LIMITED -> "ログへのアクセスが拒否されました。1 分ほど待ってから「接続」をタップし、「許可」を選んでください。"
            else -> "「接続」をタップすると、Snap Key の待ち受けを再開します。"
        }
        else -> "準備完了" to (last?.let { detected ->
            val seconds = (now - detected.atMs).coerceAtLeast(0) / 1000
            "前回: ${detected.gesture.title} · " + if (seconds < 2) "たった今" else "${seconds} 秒前"
        } ?: "Snap Key を押して試してください。")
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (ready) colors.primaryContainer else colors.surfaceContainerHighest,
        ),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics {
                            liveRegion = LiveRegionMode.Polite
                            stateDescription = if (ready && last != null) {
                                "前回: ${last.gesture.title} " +
                                    java.text.DateFormat.getTimeInstance(java.text.DateFormat.MEDIUM).format(Date(last.atMs))
                            } else if (ready) "Snap Key を押して試してください。" else body
                        })
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.size(12.dp))
                Switch(checked = enabled, onCheckedChange = onEnabledChange)
            }
            CardTextButton(
                text = if (showDetails) "詳細を閉じる" else "詳細",
                modifier = Modifier.heightIn(min = 48.dp),
                onClick = { showDetails = !showDetails },
            )
            if (showDetails) {
                Text(
                    listOfNotNull(
                        listeningSince?.let {
                            "${timeFormat.format(Date(it))} から待ち受け中" +
                                when {
                                    precise -> " · Shizuku による高精度入力"
                                    logSource == LogSource.SHIZUKU && access == LogAccess.FULL -> " · Shizuku 経由のログ"
                                    config.needsLogAccess -> " · システムログ"
                                    else -> ""
                                }
                        },
                        lastKeySeenAt?.let { "最後のキー押下 ${timeFormat.format(Date(it))}" } ?: "キー押下はまだありません",
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                if (config.needsLogAccess && ((config.inputKey == null &&
                    (inputLive || (logSource == LogSource.SHIZUKU && access == LogAccess.FULL))) ||
                    (config.logSignature?.hasExplicitKeyEdges == true && config.logKeyCode == null))) {
                    Text(
                        "より正確に検出するには、Snap Key をもう一度教えてください。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Row(Modifier.offset(x = (-12).dp)) {
                    TextButton(onClick = {
                        val info = gatherReportInfo(context, config, precise)
                        val wallOffset = System.currentTimeMillis() - SnapEngine.now()
                        val secondsFormat = java.text.DateFormat.getTimeInstance(java.text.DateFormat.MEDIUM)
                        val report = buildReport(info, config, SnapEngine.detections.value) {
                            secondsFormat.format(Date(wallOffset + it))
                        }
                        context.getSystemService(ClipboardManager::class.java)
                            .setPrimaryClip(ClipData.newPlainText("SnapKey Map bug report", report))
                        if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "レポートをコピーしました", Toast.LENGTH_SHORT).show()
                    }) { Text("レポートをコピー") }
                    TextButton(onClick = {
                        val info = gatherReportInfo(context, config, precise)
                        val wallOffset = System.currentTimeMillis() - SnapEngine.now()
                        val url = bugReportUrl(info, config, SnapEngine.lastGesture.value) {
                            timeFormat.format(Date(wallOffset + it))
                        }
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "不具合報告フォームを開けるブラウザがありません", Toast.LENGTH_SHORT).show()
                        }
                    }) { Text("不具合を報告") }
                }
            }
            if (warning != null) {
                Button(onClick = onFix) { Text("修正") }
            } else if (enabled && !listening && access != LogAccess.WAITING) {
                Button(onClick = { SnapEngine.connect() }) { Text("接続") }
            }
            if (warning == null && enabled && canAskShizuku) {
                Text(
                    "Shizuku が動作しています。Shizuku で SnapKey Map を許可すると、再起動後にログアクセスを求められなくなります。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                OutlinedButton(onClick = { runCatching { Shizuku.requestPermission(SHIZUKU_LOG_REQUEST) } }) {
                    Text("Shizuku を使う")
                }
            }
        }
    }
}

@Composable
internal fun GestureRow(
    gesture: Gesture,
    action: SnapAction,
    available: Boolean,
    unlockedOnly: Boolean,
    onUnlockedOnlyChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onTry: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val resumes by SnapEngine.uiResumes.collectAsStateWithLifecycle()
    val packageName = (action as? SnapAction.OpenApp)?.packageName
    val missingApp = remember(packageName, resumes) {
        packageName != null && context.packageManager.getLaunchIntentForPackage(packageName) == null
    }
    ListItem(
        modifier = Modifier.clickable(enabled = available, onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Icon(gestureIcon(gesture), contentDescription = null) },
        headlineContent = { Text(gesture.title) },
        supportingContent = {
            if (available) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(actionIcon(action), contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(if (missingApp) "アプリがインストールされていません" else action.label, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("この端末はキーの長押しを通知しないため、検出できません。")
                }
            }
        },
        trailingContent = {
            if (available) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (action != SnapAction.NoAction) {
                        if (onTry != null) {
                            IconButton(onClick = onTry) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "${gesture.title} を試す")
                            }
                        }
                        IconToggleButton(checked = unlockedOnly, onCheckedChange = onUnlockedOnlyChange) {
                            Icon(
                                if (unlockedOnly) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = if (unlockedOnly) "ロック解除中のみ: オン" else "ロック解除中のみ: オフ",
                                tint = if (unlockedOnly) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                }
            }
        },
    )
}
