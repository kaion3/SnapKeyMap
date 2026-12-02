package com.heykay.snapkeymap.ui

import android.app.NotificationManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.heykay.snapkeymap.canUseShizuku
import com.heykay.snapkeymap.grantDndAccessWithShizuku
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun DndAccessDialog(onDone: () -> Unit, forSilent: Boolean = false) {
    val context = LocalContext.current
    val notifications = context.getSystemService(NotificationManager::class.java)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val granted by produceState(notifications.isNotificationPolicyAccessGranted, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = notifications.isNotificationPolicyAccessGranted
                delay(1000)
            }
        }
    }
    val shizukuAvailable by produceState(canUseShizuku(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = canUseShizuku()
                delay(1000)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("サイレントモード（Do Not Disturb）へのアクセスを許可") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(if (forSilent) {
                    "Android 15 以降では、Shizuku が動作していて " +
                        "SnapKey Map が Shizuku で許可され、着信モードのコマンドが成功すれば、サイレントはサイレントモードへのアクセスなしでも使えます。" +
                        "それ以外の場合、サイレントにはこのアクセスが必要で、サイレントモードがオンになることがあります。"
                } else {
                    "サイレントモード（Do Not Disturb）にはこのアクセスが必要です。Android 15 以降では、Shizuku が動作していて " +
                        "SnapKey Map が Shizuku で許可され、着信モードのコマンドが成功すれば、サイレントはサイレントモードへのアクセスなしでも使えます。" +
                        "それ以外の場合、サイレントにはこのアクセスが必要で、サイレントモードがオンになることがあります。" +
                        "設定でアクセスを許可してください。端末がスイッチをブロックする場合は Shizuku を使ってください。"
                })
                Text("設定では「モード」へのアクセスと表示されることがあります。")
                if (granted) {
                    Text("サイレントモード（Do Not Disturb）へのアクセスを許可しました。")
                }
                TextButton(
                    enabled = !busy,
                    onClick = { context.openSafely(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) },
                ) { Text("設定を開く") }
                if (!granted) {
                    if (shizukuAvailable) {
                        TextButton(
                            enabled = !busy,
                            onClick = {
                                busy = true
                                message = null
                                scope.launch {
                                    try {
                                        val result = grantDndAccessWithShizuku(context)
                                        message = if (notifications.isNotificationPolicyAccessGranted) {
                                            "サイレントモード（Do Not Disturb）へのアクセスを許可しました。"
                                        } else {
                                            result.output.trim().ifEmpty {
                                                "アクセスを許可できませんでした（終了コード ${result.exitCode}）。「設定を開く」を試してください。"
                                            }
                                        }
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        message = e.message ?: "アクセスを許可できませんでした。「設定を開く」を試してください。"
                                    } finally {
                                        busy = false
                                    }
                                }
                            },
                        ) { Text(if (busy) "Shizuku を待っています…" else "Shizuku で許可") }
                    }
                    message?.let { Text(it) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("完了") } },
    )
}
