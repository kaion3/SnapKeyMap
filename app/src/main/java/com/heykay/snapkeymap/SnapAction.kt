package com.heykay.snapkeymap

import org.json.JSONArray
import org.json.JSONObject

enum class Gesture(val title: String) {
    SINGLE("1回押す"),
    DOUBLE("2回押す"),
    LONG("長押し"),
    TAP_HOLD("タップして長押し"),
}

enum class Section(val title: String) {
    PHONE("端末"),
    SCREEN("画面とナビゲーション"),
    MEDIA("音楽と動画"),
    OPEN("開く"),
}

/** Built-in things the key can do. [needsService] actions go through the accessibility service. */
enum class DeviceAction(val label: String, val section: Section, val needsService: Boolean = false) {
    FLASHLIGHT("ライトのオン / オフ", Section.PHONE),
    DO_NOT_DISTURB("サイレントモード（Do Not Disturb）のオン / オフ", Section.PHONE),
    /** 実験的。Shizuku で音量キーを送り、カメラのシャッターとして使う。 */
    SHUTTER("シャッター（音量キーを送る）", Section.PHONE),
    SCREENSHOT("スクリーンショットを撮る", Section.SCREEN, needsService = true),
    /** 押したアプリの中だけ向きを固定し、アプリを離れたら元に戻す。Shizuku が必要。 */
    ROTATE_SCREEN("画面の向きを切り替える（縦 / 横）", Section.SCREEN, needsService = true),
    CIRCLE_TO_SEARCH("かこって検索", Section.SCREEN),
    LOCK_SCREEN("画面をロックする", Section.SCREEN, needsService = true),
    NOTIFICATIONS("通知を表示する", Section.SCREEN, needsService = true),
    QUICK_SETTINGS("クイック設定を表示する", Section.SCREEN, needsService = true),
    RECENT_APPS("最近使ったアプリ", Section.SCREEN, needsService = true),
    HOME("ホーム画面に戻る", Section.SCREEN, needsService = true),
    BACK("戻る", Section.SCREEN, needsService = true),
    POWER_MENU("電源メニュー", Section.SCREEN, needsService = true),
    PLAY_PAUSE("再生 / 一時停止", Section.MEDIA),
    NEXT_TRACK("次の曲", Section.MEDIA),
    PREVIOUS_TRACK("前の曲", Section.MEDIA),
    MEDIA_VOLUME_UP("メディア音量を上げる", Section.MEDIA),
    MEDIA_VOLUME_DOWN("メディア音量を下げる", Section.MEDIA),
    MEDIA_MUTE("メディアのミュート / 解除", Section.MEDIA),
    VOLUME_PANEL("音量スライダーを表示する", Section.MEDIA),
    CAMERA("カメラ", Section.OPEN),
    VIDEO_CAMERA("ビデオカメラ", Section.OPEN),
    ASSISTANT("音声アシスタント", Section.OPEN),
    WIFI_PANEL("Wi-Fi パネル", Section.OPEN),
    BLUETOOTH_SETTINGS("Bluetooth 設定", Section.OPEN),
    NFC_PANEL("NFC パネル", Section.OPEN),
    INTERNET_PANEL("インターネット / モバイルデータ パネル", Section.OPEN),
}

enum class RingerMode(val label: String) { RING("着信音"), VIBRATE("バイブ"), SILENT("サイレント") }

sealed interface SnapAction {
    data object NoAction : SnapAction
    data class OpenApp(val packageName: String, val appName: String) : SnapAction
    /** An app shortcut (direct dial, a Tasker task, a Maps route...) stored as an intent URI. */
    data class OpenShortcut(val intentUri: String, val name: String) : SnapAction
    data class OpenLink(val url: String) : SnapAction
    data class CallContact(val number: String, val name: String) : SnapAction
    data class Device(val action: DeviceAction) : SnapAction
    data class Ringer(val modes: List<RingerMode>) : SnapAction {
        init {
            require(modes.size in 2..3 && modes.distinct().size == modes.size)
        }

        fun nextMode(current: RingerMode?, allowSilent: Boolean = true): RingerMode {
            val index = (modes.indexOf(current) + 1) % modes.size
            val next = modes[index]
            return if (next == RingerMode.SILENT && !allowSilent) modes[(index + 1) % modes.size] else next
        }
    }

    val label: String
        get() = when (this) {
            NoAction -> "何もしない"
            is OpenApp -> "$appName を開く"
            is OpenShortcut -> name
            is OpenLink -> "$url を開く"
            is CallContact -> "$name に発信"
            is Device -> action.label
            is Ringer -> modes.joinToString(" → ") { it.label }
        }

    fun toJson(): String {
        val json = JSONObject()
        when (this) {
            NoAction -> json.put("type", "none")
            is OpenApp -> json.put("type", "app").put("package", packageName).put("name", appName)
            is OpenShortcut -> json.put("type", "shortcut").put("uri", intentUri).put("name", name)
            is OpenLink -> json.put("type", "link").put("url", url)
            is CallContact -> json.put("type", "contact").put("number", number).put("name", name)
            is Device -> json.put("type", "device").put("action", action.name)
            is Ringer -> json.put("type", "ringer").put("modes", JSONArray(modes.map { it.name }))
        }
        return json.toString()
    }

    companion object {
        fun fromJson(text: String?): SnapAction? {
            if (text == null) return null
            return runCatching {
                val json = JSONObject(text)
                when (json.getString("type")) {
                    "none" -> NoAction
                    "app" -> OpenApp(json.getString("package"), json.getString("name"))
                    "shortcut" -> OpenShortcut(json.getString("uri"), json.getString("name"))
                    "link" -> OpenLink(json.getString("url"))
                    "contact" -> CallContact(json.getString("number"), json.getString("name"))
                    "device" -> when (val name = json.getString("action")) {
                        "RINGER_CYCLE" -> Ringer(RingerMode.entries.toList())
                        // Android 13+ ignores the split screen global action, so the action was removed.
                        "SPLIT_SCREEN" -> NoAction
                        else -> Device(DeviceAction.valueOf(name))
                    }
                    "ringer" -> {
                        val modes = json.getJSONArray("modes")
                        Ringer(List(modes.length()) { RingerMode.valueOf(modes.getString(it)) })
                    }
                    else -> null
                }
            }.getOrNull()
        }
    }
}
