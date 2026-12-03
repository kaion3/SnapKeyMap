package com.heykay.snapkeymap

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

const val BACKUP_FORMAT = 1

data class SettingsBackup(
    val actions: Map<Gesture, SnapAction>,
    val appActions: Map<String, Map<Gesture, SnapAction>>,
    val ringerPresets: List<List<RingerMode>>,
    val unlockedOnly: Set<Gesture>,
    val pausedApps: Set<String>,
    val a11yGuardApps: Set<String>,
    val a11yGuardServices: Set<String>,
    val doublePressWindowMs: Long,
    val holdMs: Long,
    val theme: ThemeMode,
    val showConfirmations: Boolean,
    val keyEvent: LearnedKey?,
    val inputKey: InputKey?,
    val logSignature: KeySignature?,
    val logKeyCode: String?,
    val holdRepeats: Boolean,
    val releaseGapMs: Long,
) {
    fun applyTo(current: Config): Config = current.copy(
        actions = actions,
        appActions = appActions,
        ringerPresets = ringerPresets,
        unlockedOnly = unlockedOnly,
        pausedApps = pausedApps,
        a11yGuardApps = a11yGuardApps,
        a11yGuardServices = a11yGuardServices,
        doublePressWindowMs = doublePressWindowMs,
        holdMs = holdMs,
        theme = theme,
        showConfirmations = showConfirmations,
        keyEvent = keyEvent,
        inputKey = inputKey,
        logSignature = logSignature,
        logKeyCode = logKeyCode,
        holdRepeats = holdRepeats,
        releaseGapMs = releaseGapMs,
    )
}

sealed interface BackupResult {
    data class Ok(val backup: SettingsBackup) : BackupResult
    data class Error(val message: String) : BackupResult
}

fun backupToJson(config: Config): String = JSONObject().apply {
    put("format", BACKUP_FORMAT)
    put("actions", JSONObject().apply {
        config.actions.forEach { (gesture, action) -> put(gesture.name, JSONObject(action.toJson())) }
    })
    put("appActions", JSONObject(appActionsToJson(config.appActions)))
    put("ringerPresets", JSONArray(ringerPresetsToJson(config.ringerPresets)))
    put("unlockedOnly", JSONArray(config.unlockedOnly.map { it.name }))
    put("pausedApps", JSONArray(config.pausedApps.toList()))
    put("a11yGuardApps", JSONArray(config.a11yGuardApps.toList()))
    put("a11yGuardServices", JSONArray(config.a11yGuardServices.toList()))
    put("doublePressWindowMs", config.doublePressWindowMs)
    put("holdMs", config.holdMs)
    put("theme", config.theme.name)
    put("showConfirmations", config.showConfirmations)
    put("key", JSONObject().apply {
        put("keyEvent", config.keyEvent?.let {
            JSONObject().put("keyCode", it.keyCode).put("scanCode", it.scanCode)
        } ?: JSONObject.NULL)
        put("inputKey", config.inputKey?.code ?: JSONObject.NULL)
        put("logSignature", config.logSignature?.let {
            JSONObject().put("tag", it.tag).put("message", it.message)
                .put("uid", it.uid?.let(::normalizeLogUid) ?: JSONObject.NULL)
        } ?: JSONObject.NULL)
        put("logKeyCode", config.logKeyCode ?: JSONObject.NULL)
        put("holdRepeats", config.holdRepeats)
        put("releaseGapMs", config.releaseGapMs)
    })
}.toString(2)

fun parseBackup(text: String): BackupResult = try {
    val tokener = JSONTokener(text)
    val json = JSONObject(tokener)
    require(tokener.nextClean() == '\u0000') { "バックアップの JSON の後ろに予期しないテキストがあります。" }
    val format = json.opt("format")
    require(format is Int || format is Long) { "バックアップには整数の形式バージョンが必要です。" }
    val version = (format as Number).toLong()
    require(version <= BACKUP_FORMAT) { "このバックアップは新しい SnapKey Map のものです。先にアプリを更新してください。" }
    require(version == BACKUP_FORMAT.toLong()) { "このバックアップ形式には対応していません。" }

    val actionJson = json.getJSONObject("actions")
    val actions = actionJson.keys().asSequence().associate { name ->
        val gesture = backupEnum<Gesture>(name, "操作")
        val action = actionJson.getJSONObject(name)
        gesture to requireNotNull(SnapAction.fromJson(action.toString())) { "$name のアクションが正しくありません。" }
    }
    val appActions = json.optJSONObject("appActions")?.let { appJson ->
        appJson.keys().asSequence().associateWith { packageName ->
            val perApp = appJson.getJSONObject(packageName)
            perApp.keys().asSequence().associate { name ->
                backupEnum<Gesture>(name, "操作") to requireNotNull(SnapAction.fromJson(perApp.getJSONObject(name).toString())) {
                    "$packageName の $name のアクションが正しくありません。"
                }
            }
        }.filterValues { it.isNotEmpty() }
    }.orEmpty()
    val presetsJson = json.getJSONArray("ringerPresets")
    val presets = List(presetsJson.length()) { backupRingerModes(presetsJson.getJSONArray(it)) }
    val key = json.getJSONObject("key")
    val keyEvent = key.backupNullableObject("keyEvent")?.let {
        LearnedKey(it.backupInt("keyCode"), it.backupInt("scanCode"))
    }
    val signature = key.backupNullableObject("logSignature")?.let {
        KeySignature(
            it.backupString("tag"),
            it.backupString("message"),
            it.backupNullableString("uid")?.let(::normalizeLogUid),
        )
    }
    BackupResult.Ok(SettingsBackup(
        actions = actions,
        appActions = appActions,
        ringerPresets = loadRingerPresets(
            ringerPresetsToJson(presets),
            actions.values + appActions.values.flatMap { it.values },
        ),
        unlockedOnly = json.getJSONArray("unlockedOnly").backupStrings().map { backupEnum<Gesture>(it, "操作") }.toSet(),
        pausedApps = json.getJSONArray("pausedApps").backupStrings().toSet(),
        // 古いバックアップにはない。そのときは初期値にする。
        a11yGuardApps = json.optJSONArray("a11yGuardApps")?.backupStrings()?.toSet() ?: Config().a11yGuardApps,
        a11yGuardServices = json.optJSONArray("a11yGuardServices")?.backupStrings()?.toSet() ?: Config().a11yGuardServices,
        doublePressWindowMs = json.backupLong("doublePressWindowMs"),
        holdMs = json.backupLong("holdMs"),
        theme = backupEnum<ThemeMode>(json.backupString("theme"), "テーマ"),
        showConfirmations = json.backupBoolean("showConfirmations"),
        keyEvent = keyEvent,
        inputKey = key.backupNullableString("inputKey")?.let(::InputKey),
        logSignature = signature,
        logKeyCode = key.backupNullableString("logKeyCode"),
        holdRepeats = key.backupBoolean("holdRepeats"),
        releaseGapMs = key.backupLong("releaseGapMs"),
    ))
} catch (_: JSONException) {
    BackupResult.Error("このファイルは有効な SnapKey Map のバックアップではありません。必須項目が欠けているか、形式が正しくありません。")
} catch (error: IllegalArgumentException) {
    BackupResult.Error(error.message ?: "このファイルは有効な SnapKey Map のバックアップではありません。")
}

private inline fun <reified T : Enum<T>> backupEnum(name: String, field: String): T =
    enumValues<T>().firstOrNull { it.name == name }
        ?: throw IllegalArgumentException("不明な$field: $name。")

private fun backupRingerModes(array: JSONArray): List<RingerMode> {
    val modes = array.backupStrings().map { backupEnum<RingerMode>(it, "着信モード") }
    return requireNotNull(runCatching { SnapAction.Ringer(modes) }.getOrNull()) {
        "着信モードのプリセットには、異なる着信モードを 2 つまたは 3 つ含める必要があります。"
    }.modes
}

private fun JSONArray.backupStrings(): List<String> = List(length()) {
    requireNotNull(get(it) as? String) { "バックアップに、テキストではないリスト項目が含まれています。" }
}

private fun JSONObject.backupString(name: String): String =
    requireNotNull(get(name) as? String) { "バックアップの項目 $name はテキストである必要があります。" }

private fun JSONObject.backupNullableString(name: String): String? =
    if (get(name) == JSONObject.NULL) null else backupString(name)

private fun JSONObject.backupNullableObject(name: String): JSONObject? =
    if (get(name) == JSONObject.NULL) null else getJSONObject(name)

private fun JSONObject.backupBoolean(name: String): Boolean =
    requireNotNull(get(name) as? Boolean) { "バックアップの項目 $name は true か false である必要があります。" }

private fun JSONObject.backupLong(name: String): Long {
    val value = get(name)
    require(value is Int || value is Long) { "バックアップの項目 $name は整数である必要があります。" }
    return (value as Number).toLong()
}

private fun JSONObject.backupInt(name: String): Int {
    val value = backupLong(name)
    require(value in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) { "バックアップの項目 $name が範囲外です。" }
    return value.toInt()
}
