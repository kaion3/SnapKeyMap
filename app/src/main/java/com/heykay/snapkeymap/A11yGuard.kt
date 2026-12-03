package com.heykay.snapkeymap

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import rikka.shizuku.Shizuku

/**
 * 指定したアプリが前面にあるあいだだけ、指定したユーザー補助サービスを止める。
 * PayPay など、ユーザー補助がオンだと起動できないアプリのため。
 *
 * 前面のアプリは、ユーザー補助ではなく Shizuku 経由のログ（events バッファ）で知る。
 * 止めたサービスは保存しておき、アプリを離れたとき、または次にアプリが起動したときに戻す。
 */
object A11yGuard {
    private const val PREFS = "a11y_guard_state"
    private const val KEY_REMOVED = "removed"
    private const val RETRY_MS = 5_000L

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val mutex = Mutex()
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "snapkey-a11y-guard").apply { isDaemon = true } }

    private lateinit var app: Context
    private var config = Config()
    private var started = false
    private var configSeen = false
    @Volatile private var stream: ShizukuLogStream? = null
    private var generation = 0

    private val binderReceived = Shizuku.OnBinderReceivedListener {
        main.post {
            openReader()
            restoreIfSuspended()
        }
    }
    private val binderDead = Shizuku.OnBinderDeadListener { main.post { closeReader() } }

    private val prefs get() = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 止めている最中のサービス。空なら、止めていない。 */
    private fun removed(): Set<String> = prefs.getStringSet(KEY_REMOVED, emptySet()).orEmpty().toSet()

    private fun saveRemoved(services: Set<String>) {
        prefs.edit().putStringSet(KEY_REMOVED, services).apply()
    }

    fun start(context: Context, configs: Flow<Config>) {
        if (started) return
        started = true
        app = context.applicationContext
        Shizuku.addBinderReceivedListenerSticky(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        scope.launch {
            configs.collect { next ->
                val changed = next.a11yGuardApps != config.a11yGuardApps || next.a11yGuardServices != config.a11yGuardServices
                val first = !configSeen
                configSeen = true
                config = next
                if (!changed && !first) return@collect
                if (next.a11yGuardApps.isEmpty() || next.a11yGuardServices.isEmpty()) closeReader() else openReader()
                restoreIfSuspended()
            }
        }
    }

    private fun openReader() {
        if (stream != null || !canUseShizuku()) return
        if (config.a11yGuardApps.isEmpty() || config.a11yGuardServices.isEmpty()) return
        val mine = ShizukuLogStream(app, ShizukuLogService.EVENTS)
        val id = ++generation
        stream = mine
        worker.execute {
            try {
                mine.open().bufferedReader().use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        val pkg = parseResumedPackage(line) ?: continue
                        main.post { if (id == generation) onForeground(pkg) }
                    }
                }
            } catch (_: Exception) {
            } finally {
                mine.close()
                main.post {
                    if (stream === mine) {
                        stream = null
                        // 途中で切れたら、Shizuku が使えるあいだは読み直す。
                        main.postDelayed({ openReader() }, RETRY_MS)
                    }
                }
            }
        }
    }

    private fun closeReader() {
        generation++
        stream?.close()
        stream = null
    }

    private fun onForeground(packageName: String) {
        val step = guardStep(packageName, config.a11yGuardApps, removed().isNotEmpty(), temporaryPackages())
        when (step) {
            GuardStep.SUSPEND -> suspend()
            GuardStep.RESTORE -> restoreIfSuspended()
            GuardStep.NONE -> Unit
        }
    }

    private fun currentServices(): String? =
        Settings.Secure.getString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)

    private fun suspend() {
        scope.launch {
            mutex.withLock {
                val result = servicesAfterSuspend(currentServices(), config.a11yGuardServices)
                if (result.removed.isEmpty()) return@withLock
                // 先に保存する。書き込みの途中で落ちても、次の起動で戻せるように。
                saveRemoved(result.removed)
                val ok = write(result.newValue)
                if (!ok) saveRemoved(emptySet())
            }
        }
    }

    /** 止めているサービスがあれば戻す。 */
    fun restoreIfSuspended() {
        if (!started) return
        scope.launch {
            mutex.withLock {
                val removed = removed()
                if (removed.isEmpty()) return@withLock
                if (write(servicesAfterRestore(currentServices(), removed))) saveRemoved(emptySet())
            }
        }
    }

    private suspend fun write(value: String): Boolean = try {
        setAccessibilityServicesWithShizuku(app, value).exitCode == 0
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    private fun temporaryPackages(): Set<String> {
        val keyboards = runCatching {
            app.getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }
        }.getOrDefault(emptyList())
        return (keyboards + "com.android.systemui" + "android").toSet()
    }
}
