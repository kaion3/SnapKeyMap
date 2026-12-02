package com.heykay.snapkeymap

import android.content.Context
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.view.Display
import android.view.inputmethod.InputMethodManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Shizuku に渡す値で、自動回転に戻すことを表す。0〜3 は、その向きに固定する。 */
internal const val ROTATION_FREE = -1

/** 向きを固定する前の状態。アプリを離れたら、この状態に戻す。 */
internal data class RotationState(val autoRotate: Boolean, val userRotation: Int)

/** 縦なら横（1）、横なら縦（0）にする。 */
internal fun rotationAfterToggle(displayRotation: Int): Int = if (displayRotation % 2 == 0) 1 else 0

/** 元が自動回転なら自動回転に、そうでなければ元の固定の向きに戻す。 */
internal fun rotationToRestore(original: RotationState): Int =
    if (original.autoRotate) ROTATION_FREE else original.userRotation

/** 固定したアプリを離れたときだけ戻す。通知シェードやキーボードなど、一時的な表示では戻さない。 */
internal fun shouldRestoreRotation(lockedPackage: String?, foreground: String, ignored: Set<String>): Boolean =
    lockedPackage != null && foreground != lockedPackage && foreground !in ignored

internal fun isAllowedRotation(value: Int): Boolean = value == ROTATION_FREE || value in 0..3

/**
 * 「画面の向きを切り替える」の本体。押したアプリの中だけ向きを固定し、
 * そのアプリを離れたら、固定する前の状態に戻す。
 */
object ScreenRotation {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var original: RotationState? = null
    private var lockedPackage: String? = null

    fun toggle(context: Context, foregroundApp: String?, onError: (String) -> Unit) {
        if (!canUseShizuku()) {
            onError("向きの切り替えには Shizuku が必要です。Shizuku を起動して、SnapKey Map を許可してください。")
            return
        }
        val app = context.applicationContext
        val before = original ?: readState(app)
        val target = rotationAfterToggle(displayRotation(app))
        scope.launch {
            try {
                val result = setRotationWithShizuku(app, target)
                if (result.exitCode == 0) {
                    if (original == null) original = before
                    lockedPackage = foregroundApp
                } else onError("向きを切り替えられませんでした（終了コード ${result.exitCode}）")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError("向きを切り替えられませんでした: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    /** 前面のアプリが変わったとき、固定したアプリを離れていたら、元の状態に戻す。 */
    fun onForegroundApp(context: Context, packageName: String) {
        val saved = original ?: return
        val app = context.applicationContext
        if (!shouldRestoreRotation(lockedPackage, packageName, temporaryPackages(app))) return
        original = null
        lockedPackage = null
        scope.launch {
            runCatching { setRotationWithShizuku(app, rotationToRestore(saved)) }
        }
    }

    private fun readState(context: Context): RotationState {
        val resolver = context.contentResolver
        return RotationState(
            autoRotate = Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1,
            userRotation = Settings.System.getInt(resolver, Settings.System.USER_ROTATION, 0),
        )
    }

    private fun displayRotation(context: Context): Int =
        context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: 0

    private fun temporaryPackages(context: Context): Set<String> {
        val keyboards = runCatching {
            context.getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }
        }.getOrDefault(emptyList())
        return (keyboards + "com.android.systemui" + "android").toSet()
    }
}
