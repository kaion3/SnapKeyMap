package com.heykay.snapkeymap.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heykay.snapkeymap.SnapEngine
import com.heykay.snapkeymap.normalizeService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class ServiceEntry(val component: String, val label: String)

private fun loadAccessibilityServices(context: android.content.Context): List<ServiceEntry> {
    val manager = context.getSystemService(AccessibilityManager::class.java)
    val pm = context.packageManager
    return manager.getInstalledAccessibilityServiceList().map { info: AccessibilityServiceInfo ->
        val service = info.resolveInfo.serviceInfo
        ServiceEntry(
            component = normalizeService("${service.packageName}/${service.name}"),
            label = info.resolveInfo.loadLabel(pm).toString(),
        )
    }.sortedBy { it.label.lowercase() }
}

/**
 * 指定したアプリが前面にあるあいだ、指定したユーザー補助サービスを止める。
 * PayPay など、ユーザー補助がオンだと起動できないアプリのため。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun A11yGuardSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val apps by produceState<List<AppEntry>?>(null) {
        value = withContext(Dispatchers.IO) { loadLauncherApps(context.packageManager, context.packageName) }
    }
    val services = remember { loadAccessibilityServices(context) }
    val config by SnapEngine.store.config.collectAsStateWithLifecycle()
    val initiallyGuarded = remember { config.a11yGuardApps }
    var query by rememberSaveable { mutableStateOf("") }
    val sortedApps = remember(apps, initiallyGuarded) {
        apps?.sortedWith(compareBy<AppEntry> { it.packageName !in initiallyGuarded }.thenBy { it.label.lowercase() })
    }
    val stopped = config.a11yGuardServices.map(::normalizeService).toSet()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SheetTitle(
                    "アプリを開く間、ユーザー補助を止める",
                    "PayPay など、ユーザー補助がオンだと起動できないアプリのための設定です。下で選んだアプリを開いている間だけ、選んだユーザー補助サービスを止め、アプリを離れると元に戻します。Shizuku が必要です。止めている間は、アプリ別の設定やスクリーンショットなど、ユーザー補助を使う機能が働きません。",
                )
            }
            item { SectionLabel("止めるサービス") }
            items(services, key = { it.component }) { service ->
                val selected = service.component in stopped
                SelectableCard(
                    selected = selected,
                    onClick = {
                        SnapEngine.store.update { current ->
                            val keep = current.a11yGuardServices.filterNot { normalizeService(it) == service.component }.toSet()
                            current.copy(a11yGuardServices = if (selected) keep else keep + service.component)
                        }
                    },
                    modifier = Modifier.semantics {
                        role = Role.Checkbox
                        stateDescription = if (selected) "止める" else "止めない"
                        toggleableState = ToggleableState(selected)
                    },
                    contentPadding = PaddingValues(16.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(service.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            service.component.substringBefore('/'),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            item { SectionLabel("止めるアプリ") }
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
                items(appList, key = { "app:" + it.packageName }) { entry ->
                    val selected = entry.packageName in config.a11yGuardApps
                    SelectableCard(
                        selected = selected,
                        onClick = {
                            SnapEngine.store.update {
                                it.copy(a11yGuardApps = if (entry.packageName in it.a11yGuardApps) {
                                    it.a11yGuardApps - entry.packageName
                                } else it.a11yGuardApps + entry.packageName)
                            }
                        },
                        modifier = Modifier.semantics {
                            role = Role.Checkbox
                            stateDescription = if (selected) "開く間は止める" else "止めない"
                            toggleableState = ToggleableState(selected)
                        },
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        AppIcon(entry.component)
                        Spacer(Modifier.width(16.dp))
                        Text(
                            entry.label,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}
