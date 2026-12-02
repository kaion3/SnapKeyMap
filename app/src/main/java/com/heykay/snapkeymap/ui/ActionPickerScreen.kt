package com.heykay.snapkeymap.ui

import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.util.LruCache
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.DeviceAction
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.RingerMode
import com.heykay.snapkeymap.Section
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.shouldOfferUnpause
import com.heykay.snapkeymap.withAppAction
import com.heykay.snapkeymap.withoutPausedApp
import com.heykay.snapkeymap.canUseShizuku
import com.heykay.snapkeymap.editRingerPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class AppEntry(val label: String, val component: ComponentName) {
    val packageName: String get() = component.packageName
}

internal fun loadActivities(pm: PackageManager, intent: Intent, exclude: String): List<AppEntry> =
    pm.queryIntentActivities(intent, 0)
        .map { AppEntry(it.loadLabel(pm).toString(), ComponentName(it.activityInfo.packageName, it.activityInfo.name)) }
        .filter { it.packageName != exclude }
        .sortedBy { it.label.lowercase() }

internal fun loadLauncherApps(pm: PackageManager, exclude: String): List<AppEntry> =
    loadActivities(pm, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), exclude)
        .distinctBy { it.packageName }

@Composable
/** [packageName] が null ならデフォルトの設定、あれば、そのアプリだけの上書きを選ぶ。 */
fun ActionPickerScreen(gesture: Gesture, onDone: () -> Unit, packageName: String? = null) {
    val context = LocalContext.current
    val pm = context.packageManager
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val override = packageName?.let { config.appActions[it]?.get(gesture) }
    val isDefault = packageName != null && override == null
    val current = override ?: if (packageName == null) config.action(gesture) else SnapAction.NoAction
    val appLabel = packageName?.let { runCatching { pm.getApplicationInfo(it, 0).loadLabel(pm).toString() }.getOrDefault(it) }
    var query by rememberSaveable { mutableStateOf("") }
    var showLinkDialog by rememberSaveable { mutableStateOf(false) }
    var showShortcuts by rememberSaveable { mutableStateOf(false) }
    var showRingerDialog by rememberSaveable { mutableStateOf(false) }
    var showDndDialog by rememberSaveable { mutableStateOf(false) }
    var showUnpauseDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDnd by rememberSaveable { mutableStateOf(false) }

    val apps by produceState<List<AppEntry>?>(null) {
        value = withContext(Dispatchers.IO) {
            loadLauncherApps(pm, context.packageName)
        }
    }
    val shortcutApps by produceState<List<AppEntry>?>(null) {
        value = withContext(Dispatchers.IO) {
            loadActivities(pm, Intent(Intent.ACTION_CREATE_SHORTCUT), context.packageName)
        }
    }

    fun choose(action: SnapAction) {
        SnapEngine.store.update {
            if (packageName == null) it.copy(actions = it.actions + (gesture to action))
            else it.withAppAction(packageName, gesture, action)
        }
        val needsDnd = action is SnapAction.Ringer && RingerMode.SILENT in action.modes && !canUseShizuku() ||
            action == SnapAction.Device(DeviceAction.DO_NOT_DISTURB)
        pendingDnd = needsDnd && !context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        if (action != SnapAction.NoAction && SnapEngine.store.config.value.shouldOfferUnpause(packageName)) showUnpauseDialog = true
        else if (pendingDnd) showDndDialog = true
        else onDone()
    }

    fun afterUnpauseChoice() {
        showUnpauseDialog = false
        if (pendingDnd) showDndDialog = true else onDone()
    }

    val shortcutResult = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode != Activity.RESULT_OK || data == null) return@rememberLauncherForActivityResult
        @Suppress("DEPRECATION")
        val shortcut = IntentCompat.getParcelableExtra(data, Intent.EXTRA_SHORTCUT_INTENT, Intent::class.java)
        if (shortcut == null) {
            Toast.makeText(context, "そのアプリのショートカットはここでは使えません", Toast.LENGTH_LONG).show()
        } else {
            @Suppress("DEPRECATION")
            val name = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME) ?: "ショートカット"
            choose(SnapAction.OpenShortcut(shortcut.toUri(Intent.URI_INTENT_SCHEME), name))
        }
    }

    val contactResult = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.data
        val contact = runCatching {
            uri?.let {
                context.contentResolver.query(it, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val number = cursor.getString(cursor.getColumnIndexOrThrow(Phone.NUMBER))?.trim()
                    val name = cursor.getString(cursor.getColumnIndexOrThrow(Phone.DISPLAY_NAME))?.trim()
                    if (number.isNullOrBlank()) null else SnapAction.CallContact(number, name?.takeIf { it.isNotBlank() } ?: number)
                }
            }
        }.getOrNull()
        if (contact == null) {
            Toast.makeText(context, "その連絡先の電話番号を読み取れませんでした", Toast.LENGTH_LONG).show()
        } else {
            choose(contact)
        }
    }

    val search = query.trim()
    fun matches(text: String) = search.isEmpty() || text.contains(search, ignoreCase = true)
    val filteredApps = remember(apps, search) { apps?.filter { matches(it.label) } }
    val actionsBySection = remember(search) {
        Section.entries.associateWith { section ->
            DeviceAction.entries.filter { it.section == section && matches(it.label) }
        }
    }

    SnapScaffold(title = if (appLabel != null) "$appLabel · ${gesture.title}" else gesture.title, onBack = onDone) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().consumeWindowInsets(padding).imePadding(),
            contentPadding = padding,
        ) {
            if (packageName != null) {
                item(key = "default") {
                    PickRow(
                        icon = { Icon(Icons.Rounded.Check, contentDescription = null) },
                        title = "デフォルトのまま",
                        subtitle = config.action(gesture).let { if (it == SnapAction.NoAction) "何もしない" else it.label },
                        selected = isDefault,
                    ) {
                        SnapEngine.store.update { it.withAppAction(packageName, gesture, null) }
                        onDone()
                    }
                }
            }
            if (current != SnapAction.NoAction) {
                item(key = "current") {
                    PickRow(
                        icon = { VectorIcon(actionIcon(current)) },
                        title = "現在の設定",
                        subtitle = current.label,
                        selected = true,
                    ) { onDone() }
                }
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("アクションとアプリを検索") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            if (matches("Do nothing 何もしない")) {
                item {
                    PickRow(
                        icon = { Icon(Icons.Rounded.Block, contentDescription = null) },
                        title = "何もしない",
                        selected = current == SnapAction.NoAction && !isDefault,
                    ) { choose(SnapAction.NoAction) }
                }
            }
            Section.entries.forEach { section ->
                val actions = actionsBySection.getValue(section)
                val showRinger = section == Section.PHONE && matches("Ringer mode, Ring, Vibrate, Silent 着信モード 着信音 バイブ サイレント マナー")
                if (actions.isNotEmpty() || showRinger) {
                    item { SectionHeader(section.title, Modifier.padding(horizontal = 16.dp)) }
                    if (showRinger) item {
                        PickRow(
                            icon = { VectorIcon(actionIcon(SnapAction.Ringer(RingerMode.entries.toList()))) },
                            title = "着信モード",
                            subtitle = (current as? SnapAction.Ringer)?.label ?: "切り替えるモードを選びます",
                            selected = current is SnapAction.Ringer,
                        ) { showRingerDialog = true }
                    }
                    items(actions, key = { "device:" + it.name }) { device ->
                        val action = SnapAction.Device(device)
                        PickRow(
                            icon = { VectorIcon(actionIcon(action)) },
                            title = device.label,
                            subtitle = when (device) {
                                DeviceAction.SHUTTER -> "実験的です。Shizuku が必要です"
                                DeviceAction.ROTATE_SCREEN -> "押したアプリの中だけ向きを固定し、アプリを離れると元に戻ります。Shizuku が必要です"
                                else -> null
                            },
                            selected = current == action,
                        ) { choose(action) }
                    }
                }
            }

            val showCall = matches("Call a contact, dialer, phone number 連絡先に発信 電話 電話番号")
            val showLink = matches("Open a link, website, URL, deep link リンクを開く ウェブサイト")
            val showShortcut = matches("App shortcut, direct dial, Tasker アプリのショートカット ダイレクト発信")
            if (showCall || showLink || showShortcut) {
                item { SectionHeader("その他", Modifier.padding(horizontal = 16.dp)) }
                if (showCall) item {
                    PickRow(
                        icon = { VectorIcon(Icons.Rounded.Call) },
                        title = "連絡先に発信…",
                        subtitle = (current as? SnapAction.CallContact)?.label ?: "相手の番号を入力した状態で電話アプリを開きます",
                        selected = current is SnapAction.CallContact,
                    ) {
                        try {
                            contactResult.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI))
                        } catch (e: ActivityNotFoundException) {
                            Toast.makeText(context, "連絡先ピッカーを利用できません", Toast.LENGTH_SHORT).show()
                        } catch (e: SecurityException) {
                            Toast.makeText(context, "連絡先ピッカーを開けませんでした", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                if (showLink) item {
                    PickRow(
                        icon = { VectorIcon(Icons.Rounded.Link) },
                        title = "リンクを開く…",
                        subtitle = (current as? SnapAction.OpenLink)?.url
                            ?: "ウェブサイト、または WhatsApp のチャットや Spotify のプレイリストなどのディープリンク",
                        selected = current is SnapAction.OpenLink,
                    ) { showLinkDialog = true }
                }
                if (showShortcut) item {
                    PickRow(
                        icon = { VectorIcon(Icons.Rounded.Bolt) },
                        title = "アプリのショートカット…",
                        subtitle = (current as? SnapAction.OpenShortcut)?.name
                            ?: "ダイレクト発信、Tasker のタスク、自宅への経路案内など",
                        selected = current is SnapAction.OpenShortcut,
                    ) { showShortcuts = !showShortcuts }
                }
                if (showShortcut && showShortcuts) {
                    val list = shortcutApps
                    if (list == null) {
                        item { Loading() }
                    } else {
                        if (list.isEmpty()) {
                            item {
                                Text(
                                    "ショートカットを提供しているアプリがありません。",
                                    modifier = Modifier.padding(horizontal = 72.dp, vertical = 8.dp),
                                )
                            }
                        }
                        items(list, key = { "shortcut:" + it.component.flattenToString() }) { entry ->
                            PickRow(
                                icon = { AppIcon(entry.component) },
                                title = entry.label,
                                selected = false,
                                indent = true,
                            ) {
                                try {
                                    shortcutResult.launch(Intent(Intent.ACTION_CREATE_SHORTCUT).setComponent(entry.component))
                                } catch (e: ActivityNotFoundException) {
                                    Toast.makeText(context, "${entry.label} を開けませんでした", Toast.LENGTH_SHORT).show()
                                } catch (e: SecurityException) {
                                    Toast.makeText(context, "${entry.label} を開けませんでした", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            }

            item { SectionHeader("アプリを開く", Modifier.padding(horizontal = 16.dp)) }
            val appList = filteredApps
            if (appList == null) {
                item { Loading() }
            } else {
                items(appList, key = { "app:" + it.packageName }) { entry ->
                    PickRow(
                        icon = { AppIcon(entry.component) },
                        title = entry.label,
                        selected = current is SnapAction.OpenApp && current.packageName == entry.packageName,
                    ) { choose(SnapAction.OpenApp(entry.packageName, entry.label)) }
                }
            }
        }
    }

    if (showLinkDialog) {
        LinkDialog(
            initial = (current as? SnapAction.OpenLink)?.url ?: "https://",
            onDismiss = { showLinkDialog = false },
            onConfirm = { url ->
                showLinkDialog = false
                choose(SnapAction.OpenLink(url))
            },
        )
    }
    if (showRingerDialog) {
        RingerSheet(
            presets = config.ringerPresets,
            selected = (current as? SnapAction.Ringer)?.modes,
            assigned = config.actions.values.filterIsInstance<SnapAction.Ringer>().map { it.modes }.toSet(),
            onPick = { modes ->
                showRingerDialog = false
                choose(SnapAction.Ringer(modes))
            },
            onSave = { old, modes ->
                SnapEngine.store.update {
                    if (old == null) it.copy(ringerPresets = it.ringerPresets + listOf(modes)) else it.editRingerPreset(old, modes)
                }
            },
            onDelete = { modes ->
                SnapEngine.store.update { it.copy(ringerPresets = it.ringerPresets - listOf(modes).toSet()) }
            },
            onDismiss = { showRingerDialog = false },
        )
    }
    if (showDndDialog) DndAccessDialog(onDone, forSilent = current is SnapAction.Ringer)
    if (showUnpauseDialog && packageName != null) {
        AlertDialog(
            onDismissRequest = { afterUnpauseChoice() },
            title = { Text("一時停止を解除しますか？") },
            text = {
                Text("${appLabel ?: packageName} は「アプリ内で一時停止」に入っています。一時停止が優先されるため、解除しないと、このアプリで設定したアクションは実行されません。")
            },
            confirmButton = {
                TextButton(onClick = {
                    SnapEngine.store.update { it.withoutPausedApp(packageName) }
                    afterUnpauseChoice()
                }) { Text("解除する") }
            },
            dismissButton = { TextButton(onClick = { afterUnpauseChoice() }) { Text("解除しない") } },
        )
    }
}

@Composable
private fun PickRow(
    icon: @Composable () -> Unit,
    title: String,
    selected: Boolean,
    subtitle: String? = null,
    indent: Boolean = false,
    onClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(start = if (indent) 40.dp else 0.dp),
        leadingContent = icon,
        headlineContent = { Text(title) },
        supportingContent = if (subtitle != null) {
            { Text(subtitle, maxLines = 2) }
        } else {
            null
        },
        trailingContent = if (selected) {
            { Icon(Icons.Rounded.Check, contentDescription = "選択中", tint = MaterialTheme.colorScheme.primary) }
        } else {
            null
        },
    )
}

@Composable
private fun VectorIcon(icon: ImageVector) {
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null) }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

private val iconCache = LruCache<String, ImageBitmap>(300)

@Composable
internal fun AppIcon(component: ComponentName) {
    val pm = LocalContext.current.packageManager
    val sizePx = with(LocalDensity.current) { 40.dp.roundToPx() }
    val key = "${component.flattenToString()}:$sizePx"
    val icon by produceState<ImageBitmap?>(iconCache.get(key), key) {
        value = iconCache.get(key)
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching { pm.getActivityIcon(component).toBitmap(sizePx, sizePx).asImageBitmap() }
                    .getOrNull()
                    ?.also { iconCache.put(key, it) }
            }
        }
    }
    Box(Modifier.size(40.dp)) {
        icon?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize()) }
    }
}

@Composable
private fun LinkDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val valid = Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*:.+""").matches(text.trim())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("リンクを開く") },
        text = {
            Box(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("リンク") },
                    supportingText = { Text("例: spotify: または\nsms:+15551234567?body=今から向かいます") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.trim()) }, enabled = valid) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } },
    )
}
