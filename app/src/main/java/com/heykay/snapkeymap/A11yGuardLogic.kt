package com.heykay.snapkeymap

/** PayPay など、ユーザー補助がオンだと起動できないアプリ。初期値で、ユーザー補助を止める対象にする。 */
internal const val PAYPAY_PACKAGE = "jp.ne.paypay.android.app"

/** 止める対象の初期値。SnapKey Map 自身のユーザー補助サービス。 */
internal const val OWN_SERVICE = "com.heykay.snapkeymap/com.heykay.snapkeymap.SnapAccessibilityService"

private val resumedActivity = Regex("""wm_set_resumed_activity.*?\[\d+,([^/,\s]+)/""")

/** events バッファの `wm_set_resumed_activity` の行から、前面になったアプリのパッケージ名を取り出す。 */
internal fun parseResumedPackage(line: String): String? =
    resumedActivity.find(line)?.groupValues?.get(1)

internal enum class GuardStep { NONE, SUSPEND, RESTORE }

/**
 * 前面のアプリが変わったときの動き。対象のアプリが前面になったら止め、止めている間に別のアプリへ移ったら戻す。
 * 通知シェードやキーボードなど、一時的な表示では戻さない。
 */
internal fun guardStep(foreground: String, guardedApps: Set<String>, suspended: Boolean, ignored: Set<String>): GuardStep = when {
    !suspended && foreground in guardedApps -> GuardStep.SUSPEND
    suspended && foreground !in guardedApps && foreground !in ignored -> GuardStep.RESTORE
    else -> GuardStep.NONE
}

internal data class SuspendResult(val newValue: String, val removed: Set<String>)

/** `pkg/.Cls` を `pkg/pkg.Cls` にそろえる。端末が短い形で保存していても、同じサービスとして比べるため。 */
internal fun normalizeService(component: String): String {
    val slash = component.indexOf('/')
    if (slash <= 0) return component
    val pkg = component.substring(0, slash)
    val cls = component.substring(slash + 1)
    return if (cls.startsWith(".")) "$pkg/$pkg$cls" else component
}

private fun splitServices(value: String?): List<String> =
    value.orEmpty().split(':').filter { it.isNotBlank() && it != "null" }

/** 有効なユーザー補助の一覧から、対象のサービスだけを外す。外せたサービスも返す（元に戻すときに使う）。 */
internal fun servicesAfterSuspend(current: String?, targets: Set<String>): SuspendResult {
    val wanted = targets.map(::normalizeService).toSet()
    val kept = mutableListOf<String>()
    val removed = linkedSetOf<String>()
    splitServices(current).forEach { service ->
        val normalized = normalizeService(service)
        if (normalized in wanted) removed += normalized else kept += service
    }
    return SuspendResult(kept.joinToString(":"), removed)
}

/** 外したサービスを戻す。止めている間に変わった、ほかのサービスの設定は残す。 */
internal fun servicesAfterRestore(current: String?, removed: Set<String>): String {
    val services = splitServices(current).toMutableList()
    val present = services.map(::normalizeService).toSet()
    removed.forEach { if (normalizeService(it) !in present) services += it }
    return services.joinToString(":")
}

private val servicesValue = Regex("""[A-Za-z0-9._$/:]*""")

/** シェルに渡してよい値。コンポーネント名と区切りの `:` だけにする。 */
internal fun isAllowedServicesValue(value: String): Boolean = value.length <= 4096 && servicesValue.matches(value)
