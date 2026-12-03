package com.heykay.snapkeymap

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.ParcelFileDescriptor
import android.view.KeyEvent
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.system.exitProcess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

class ShizukuLogService : Binder() {
    private val processes = java.util.concurrent.ConcurrentHashMap<Int, Process>()

    init {
        Runtime.getRuntime().addShutdownHook(Thread { processes.values.forEach { it.destroy() } })
    }

    @Synchronized
    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code == 16777115) {
            processes.values.forEach { it.destroy() }
            exitProcess(0)
        }
        if (code == GRANT_DND_TRANSACTION || code == SET_RINGER_TRANSACTION || code == SEND_KEY_TRANSACTION ||
            code == SET_ROTATION_TRANSACTION || code == SET_ACCESSIBILITY_TRANSACTION) {
            data.enforceInterface(DESCRIPTOR)
            val command = if (code == SET_ACCESSIBILITY_TRANSACTION) {
                val value = data.readString().orEmpty()
                require(isAllowedServicesValue(value)) { "Accessibility services not allowed" }
                if (value.isEmpty()) listOf("settings", "delete", "secure", ACCESSIBILITY_SETTING)
                else listOf("settings", "put", "secure", ACCESSIBILITY_SETTING, value)
            } else if (code == SET_ROTATION_TRANSACTION) {
                val rotation = data.readInt()
                require(isAllowedRotation(rotation)) { "Rotation not allowed" }
                if (rotation == ROTATION_FREE) listOf("cmd", "window", "user-rotation", "free")
                else listOf("cmd", "window", "user-rotation", "lock", rotation.toString())
            } else if (code == SEND_KEY_TRANSACTION) {
                val keyCode = data.readInt()
                require(isAllowedInjectedKey(keyCode)) { "Key not allowed" }
                listOf("input", "keyevent", keyCode.toString())
            } else if (code == SET_RINGER_TRANSACTION) {
                val mode = when (data.readInt()) {
                    AudioManager.RINGER_MODE_NORMAL -> "NORMAL"
                    AudioManager.RINGER_MODE_SILENT -> "SILENT"
                    AudioManager.RINGER_MODE_VIBRATE -> "VIBRATE"
                    else -> throw IllegalArgumentException("Invalid ringer mode")
                }
                listOf("cmd", "audio", "set-ringer-mode", mode)
            } else listOf("cmd", "notification", "allow_dnd", "com.heykay.snapkeymap")
            val result = runCatching {
                val proc = ProcessBuilder(command)
                    .redirectErrorStream(true).start()
                try {
                    if (!proc.waitFor(10, TimeUnit.SECONDS)) throw IOException("Shizuku command timed out")
                    val output = proc.inputStream.bufferedReader().use { it.readText().take(16_384) }
                    ShizukuGrantResult(proc.exitValue(), output)
                } finally {
                    proc.destroy()
                }
            }.getOrElse { ShizukuGrantResult(-1, it.message ?: "Shizuku command failed") }
            reply?.writeNoException()
            reply?.writeInt(result.exitCode)
            reply?.writeString(result.output)
            return true
        }
        if (code != LOGCAT && code != INPUT && code != EVENTS) return super.onTransact(code, data, reply, flags)
        data.enforceInterface(DESCRIPTOR)
        processes.remove(code)?.destroy()
        val pipe = ParcelFileDescriptor.createPipe()
        try {
            val command = when (code) {
                INPUT -> listOf("getevent", "-lt")
                // 前面のアプリが変わった行だけを読む。
                EVENTS -> listOf("logcat", "-b", "events", "-v", "brief", "-T", "1", "wm_set_resumed_activity:I", "*:S")
                else -> listOf("logcat", "-v", "threadtime,uid", "-T", "1")
            }
            val proc = ProcessBuilder(command)
                .redirectErrorStream(true).start()
            processes[code] = proc
            thread(isDaemon = true, name = "snapkey-shell-$code") {
                try {
                    ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { output ->
                        proc.inputStream.use { input ->
                            if (code == INPUT) copyInputKeyEvents(input, output)
                            else if (code == EVENTS) copyLinesFlushing(input, output)
                            else input.copyTo(output)
                        }
                    }
                } catch (_: IOException) {
                    // Closing the app's read end breaks the pipe and stops its shell reader too.
                } finally {
                    proc.destroy()
                    proc.waitFor()
                    processes.remove(code, proc)
                }
            }
            reply?.writeNoException()
            pipe[0].writeToParcel(reply ?: error("Missing reply"), 0)
        } catch (e: Exception) {
            processes.remove(code)?.destroy()
            pipe[1].close()
            throw e
        } finally {
            pipe[0].close()
        }
        return true
    }

    companion object {
        const val DESCRIPTOR = "com.heykay.snapkeymap.ShizukuLogService"
        const val LOGCAT = IBinder.FIRST_CALL_TRANSACTION
        const val INPUT = IBinder.FIRST_CALL_TRANSACTION + 1
        const val GRANT_DND_TRANSACTION = IBinder.FIRST_CALL_TRANSACTION + 2
        const val SET_RINGER_TRANSACTION = IBinder.FIRST_CALL_TRANSACTION + 3
        const val SEND_KEY_TRANSACTION = IBinder.FIRST_CALL_TRANSACTION + 4
        const val SET_ROTATION_TRANSACTION = IBinder.FIRST_CALL_TRANSACTION + 5
        const val EVENTS = IBinder.FIRST_CALL_TRANSACTION + 6
        const val SET_ACCESSIBILITY_TRANSACTION = IBinder.FIRST_CALL_TRANSACTION + 7
        const val ACCESSIBILITY_SETTING = "enabled_accessibility_services"
    }
}

internal fun canUseShizuku(): Boolean = runCatching {
    Shizuku.pingBinder() && !Shizuku.isPreV11() &&
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
}.getOrDefault(false)

internal data class ShizukuGrantResult(val exitCode: Int, val output: String)

internal suspend fun grantDndAccessWithShizuku(context: Context): ShizukuGrantResult =
    ShizukuCommands.run(context, ShizukuLogService.GRANT_DND_TRANSACTION)

/** シャッターとして送るキー。カメラが反応しなければ KEYCODE_CAMERA に変えて試す。 */
internal const val SHUTTER_KEY_CODE = KeyEvent.KEYCODE_VOLUME_DOWN

/** Shizuku のシェルで注入してよいキー。それ以外は実行しない。 */
internal fun isAllowedInjectedKey(keyCode: Int): Boolean =
    keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_CAMERA

/** 有効なユーザー補助サービスの一覧を、まるごと置き換える。空なら設定を消す。 */
internal suspend fun setAccessibilityServicesWithShizuku(context: Context, value: String): ShizukuGrantResult =
    ShizukuCommands.run(context, ShizukuLogService.SET_ACCESSIBILITY_TRANSACTION, text = value)

internal suspend fun setRotationWithShizuku(context: Context, rotation: Int): ShizukuGrantResult =
    ShizukuCommands.run(context, ShizukuLogService.SET_ROTATION_TRANSACTION, rotation)

internal suspend fun sendKeyWithShizuku(context: Context, keyCode: Int): ShizukuGrantResult =
    ShizukuCommands.run(context, ShizukuLogService.SEND_KEY_TRANSACTION, keyCode)

internal suspend fun setRingerWithShizuku(context: Context, mode: Int): ShizukuGrantResult =
    ShizukuCommands.run(context, ShizukuLogService.SET_RINGER_TRANSACTION, mode)

private object ShizukuCommands {
    private val main = Handler(Looper.getMainLooper())
    private val mutex = Mutex()
    private var connection: Connection? = null

    private class Connection(context: Context) : ServiceConnection {
        // A distinct tag keeps command reconnection from stopping either key reader.
        val args = Shizuku.UserServiceArgs(ComponentName(context, ShizukuLogService::class.java))
            .tag("commands")
            .processNameSuffix("commands")
            .version(6)
            .daemon(false)
        val connected = CompletableDeferred<IBinder>()
        var binder: IBinder? = null
        val death = IBinder.DeathRecipient { main.post { disconnect(this) } }

        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            if (connection !== this) return
            try {
                service.linkToDeath(death, 0)
            } catch (e: Exception) {
                connected.completeExceptionally(e)
                disconnect(this)
                return
            }
            binder = service
            connected.complete(service)
        }

        override fun onServiceDisconnected(name: ComponentName) = disconnect(this)
    }

    private fun disconnect(old: Connection) {
        if (connection !== old) return
        connection = null
        old.connected.completeExceptionally(IOException("Shizuku disconnected"))
        runCatching { old.binder?.unlinkToDeath(old.death, 0) }
        runCatching { Shizuku.unbindUserService(old.args, old, true) }
        runCatching { Shizuku.unbindUserService(old.args, old, false) }
    }

    suspend fun run(context: Context, transaction: Int, mode: Int? = null, text: String? = null): ShizukuGrantResult = mutex.withLock {
        withContext(Dispatchers.Main) {
            check(canUseShizuku()) { "Shizuku isn't running or SnapKey Map isn't allowed in it" }
            val active = connection ?: Connection(context.applicationContext).also {
                connection = it
                try {
                    Shizuku.bindUserService(it.args, it)
                } catch (e: Exception) {
                    disconnect(it)
                    throw e
                }
            }
            try {
                val service = withTimeoutOrNull(15_000) { active.connected.await() }
                    ?: throw IOException("Shizuku connection timed out")
                withContext(Dispatchers.IO) {
                    val data = Parcel.obtain()
                    val reply = Parcel.obtain()
                    try {
                        data.writeInterfaceToken(ShizukuLogService.DESCRIPTOR)
                        if (mode != null) data.writeInt(mode)
                        if (text != null) data.writeString(text)
                        if (!service.transact(transaction, data, reply, 0)) throw IOException("Shizuku command unavailable")
                        reply.readException()
                        ShizukuGrantResult(reply.readInt(), reply.readString().orEmpty())
                    } finally {
                        data.recycle()
                        reply.recycle()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                disconnect(active)
                throw e
            }
        }
    }
}

internal class ShizukuLogStream(
    context: Context,
    private val transaction: Int = ShizukuLogService.LOGCAT,
) : Closeable {
    private val main = Handler(Looper.getMainLooper())
    private val readerName = when (transaction) {
        ShizukuLogService.INPUT -> "input-reader"
        ShizukuLogService.EVENTS -> "event-reader"
        else -> "log-reader"
    }
    private val args = Shizuku.UserServiceArgs(ComponentName(context, ShizukuLogService::class.java))
        // Removing one user service must not kill the other reader.
        .tag(readerName)
        .processNameSuffix(readerName)
        .version(3)
        .daemon(false)
    private val connected = CountDownLatch(1)
    @Volatile private var closed = false
    private var binder: IBinder? = null
    private var input: InputStream? = null
    private val death = IBinder.DeathRecipient { close() }
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            synchronized(this@ShizukuLogStream) {
                if (!closed) binder = service
                connected.countDown()
            }
        }

        override fun onServiceDisconnected(name: ComponentName) = close()
    }

    fun open(): InputStream {
        main.post {
            synchronized(this) {
                if (!closed) {
                    try {
                        Shizuku.bindUserService(args, connection)
                    } catch (_: Exception) {
                        connected.countDown()
                    }
                }
            }
        }
        if (!connected.await(15, TimeUnit.SECONDS)) throw IOException("Shizuku log reader timed out")
        val service = synchronized(this) {
            if (closed) throw IOException("Shizuku disconnected")
            (binder ?: throw IOException("Shizuku log reader unavailable")).also { it.linkToDeath(death, 0) }
        }
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(ShizukuLogService.DESCRIPTOR)
            if (!service.transact(transaction, data, reply, 0)) {
                throw IOException("Shizuku couldn't start reader")
            }
            reply.readException()
            val stream = ParcelFileDescriptor.AutoCloseInputStream(
                ParcelFileDescriptor.CREATOR.createFromParcel(reply),
            )
            synchronized(this) {
                if (closed) {
                    stream.close()
                    throw IOException("Shizuku disconnected")
                }
                input = stream
            }
            return stream
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        connected.countDown()
        runCatching { binder?.unlinkToDeath(death, 0) }
        // Shizuku's connection collection is main-thread-owned, including failed/pending binds.
        main.post {
            runCatching { Shizuku.unbindUserService(args, connection, true) }
            runCatching { Shizuku.unbindUserService(args, connection, false) }
        }
        runCatching { input?.close() }
        input = null
        binder = null
    }
}

/** 1 行ごとに書き出す。前面アプリの変化を、次の行を待たずにアプリへ届けるため。 */
internal fun copyLinesFlushing(input: InputStream, output: java.io.OutputStream) {
    val writer = output.bufferedWriter()
    input.bufferedReader().use { reader ->
        while (true) {
            val line = reader.readLine() ?: break
            writer.write(line)
            writer.newLine()
            writer.flush()
        }
    }
}
