package com.heykay.snapkeymap.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.Gesture
import com.heykay.snapkeymap.SnapAction
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.withAppAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** アプリごとに、ジェスチャー単位でアクションを上書きする。上書きしていないジェスチャーはデフォルトに従う。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppActionsSheet(onDismiss: () -> Unit, onPick: (packageName: String, gesture: Gesture) -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<AppEntry>?>(null) {
        value = withContext(Dispatchers.IO) { loadLauncherApps(context.packageManager, context.packageName) }
    }
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val initiallyOverridden = remember { config.appActions.keys }
    val sortedApps = remember(apps, initiallyOverridden) {
        apps?.sortedWith(compareBy<AppEntry> { it.packageName !in initiallyOverridden }.thenBy { it.label.lowercase() })
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val packageName = selected
            if (packageName == null) {
                item {
                    SheetTitle(
                        "アプリ別の設定",
                        "選んだアプリを開いている間だけ、ジェスチャーのアクションを変えます。設定していないジェスチャーは、デフォルトのままです。",
                    )
                }
                item { AppSearchField(query, { query = it }) }
                val appList = sortedApps?.filter { matchesAppQuery(it.label, it.packageName, query) }
                if (appList == null) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (appList.isEmpty()) {
                    item { Text(if (query.isBlank()) "ランチャーに表示されるアプリが見つかりません。" else "一致するアプリがありません。") }
                } else {
                    items(appList, key = { it.packageName }) { entry ->
                        val overrides = config.appActions[entry.packageName].orEmpty()
                        SelectableCard(
                            selected = overrides.isNotEmpty(),
                            onClick = { selected = entry.packageName },
                            contentPadding = PaddingValues(16.dp),
                        ) {
                            AppIcon(entry.component)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (overrides.isNotEmpty()) {
                                    Text(
                                        "${overrides.size} 個のジェスチャーを変更中",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val label = apps?.firstOrNull { it.packageName == packageName }?.label ?: packageName
                val overrides = config.appActions[packageName].orEmpty()
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SheetTitle(label, "ジェスチャーを選んで、このアプリだけのアクションを設定します。")
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { selected = null }) { Text("アプリの一覧に戻る") }
                            Box(Modifier.weight(1f))
                            TextButton(
                                onClick = { Gesture.entries.forEach { g -> SnapEngine.store.update { it.withAppAction(packageName, g, null) } } },
                                enabled = overrides.isNotEmpty(),
                            ) {
                                Icon(Icons.Rounded.ClearAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("すべてデフォルトに戻す")
                            }
                        }
                    }
                }
                items(Gesture.entries.toList(), key = { it.name }) { gesture ->
                    val override = overrides[gesture]
                    val summary = when {
                        override == null -> "デフォルトのまま（" + config.action(gesture).let { if (it == SnapAction.NoAction) "何もしない" else it.label } + "）"
                        override == SnapAction.NoAction -> "何もしない"
                        else -> override.label
                    }
                    ListItem(
                        modifier = Modifier.clickable { onPick(packageName, gesture) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        headlineContent = { Text(gesture.title) },
                        supportingContent = { Text(summary, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
                    )
                }
            }
        }
    }
}
