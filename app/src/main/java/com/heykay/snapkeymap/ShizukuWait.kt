package com.heykay.snapkeymap

/** 再起動の直後に、Shizuku の自動起動を待つ時間（端末の起動からの経過）。 */
internal const val SHIZUKU_BOOT_GRACE_MS = 120_000L

/**
 * 設定で Shizuku を選んでいて、まだ使えない場合は、端末の起動直後と、Shizuku が止まった直後だけ待つ。
 * 先に自分でログを読もうとすると、システムの確認画面が出てしまうため。
 */
internal fun shouldWaitForShizuku(
    grantMethod: GrantMethod?,
    shizukuUsable: Boolean,
    sinceBootMs: Long,
    graceMs: Long = SHIZUKU_BOOT_GRACE_MS,
): Boolean = grantMethod == GrantMethod.SHIZUKU && !shizukuUsable && sinceBootMs < graceMs
