package com.heykay.snapkeymap

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.MediaStore
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Runs a [SnapAction]. Called on the main thread. */
object ActionRunner {
    private var torchCameraId: String? = null
    private var torchOn: Boolean? = null
    private var torchWatched = false
    private var torchUnavailable = false
    // Null means no pending toggle; otherwise this carries that run's confirmation override.
    private var pendingTorchToggle: Boolean? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val ringerMutex = Mutex()

    fun init(context: Context) {
        runCatching { watchTorch(context.applicationContext) }
    }

    fun run(context: Context, action: SnapAction, alwaysConfirm: Boolean = false) {
        try {
            when (action) {
                SnapAction.NoAction -> Unit
                is SnapAction.OpenApp -> {
                    val intent = context.packageManager.getLaunchIntentForPackage(action.packageName)
                    if (intent == null) toast(context, "${action.appName} はインストールされていません")
                    else start(context, intent.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
                }
                is SnapAction.OpenShortcut -> {
                    val intent = Intent.parseUri(action.intentUri, Intent.URI_INTENT_SCHEME).apply {
                        selector = null
                        removeFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
                        )
                    }
                    if (intent.action == Intent.ACTION_CALL) {
                        toast(context, "ダイレクト発信のショートカットには対応していません。代わりに電話アプリを使ってください。")
                    } else start(context, intent)
                }
                is SnapAction.OpenLink -> start(
                    context,
                    Intent(Intent.ACTION_VIEW, Uri.parse(action.url)).addCategory(Intent.CATEGORY_BROWSABLE),
                )
                is SnapAction.CallContact -> start(
                    context,
                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(action.number))),
                )
                is SnapAction.Device -> runDevice(context, action.action, alwaysConfirm)
                is SnapAction.Ringer -> cycleRinger(context, action, alwaysConfirm)
            }
        } catch (e: ActivityNotFoundException) {
            toast(context, "この操作を実行できるアプリがありません: ${action.label}")
        } catch (e: Exception) {
            toast(context, "${action.label}を実行できませんでした: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun runDevice(context: Context, action: DeviceAction, alwaysConfirm: Boolean) {
        when (action) {
            DeviceAction.FLASHLIGHT -> toggleTorch(context, alwaysConfirm)
            DeviceAction.DO_NOT_DISTURB -> toggleDoNotDisturb(context, alwaysConfirm)
            DeviceAction.SHUTTER -> sendShutter(context)
            DeviceAction.ROTATE_SCREEN -> ScreenRotation.toggle(context, SnapEngine.foregroundPackage()) { toast(context, it) }
            DeviceAction.SCREENSHOT -> global(context, AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            DeviceAction.CIRCLE_TO_SEARCH -> if (!CircleToSearch.start()) {
                toast(context, "かこって検索を利用できません。Google をデジタルアシスタントアプリに設定してください。")
            }
            DeviceAction.LOCK_SCREEN -> global(context, AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            DeviceAction.NOTIFICATIONS -> global(context, AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            DeviceAction.QUICK_SETTINGS -> global(context, AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            DeviceAction.RECENT_APPS -> global(context, AccessibilityService.GLOBAL_ACTION_RECENTS)
            DeviceAction.HOME -> global(context, AccessibilityService.GLOBAL_ACTION_HOME)
            DeviceAction.BACK -> global(context, AccessibilityService.GLOBAL_ACTION_BACK)
            DeviceAction.POWER_MENU -> global(context, AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
            DeviceAction.PLAY_PAUSE -> mediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            DeviceAction.NEXT_TRACK -> mediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
            DeviceAction.PREVIOUS_TRACK -> mediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            DeviceAction.MEDIA_VOLUME_UP -> context.getSystemService(AudioManager::class.java)
                .adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            DeviceAction.MEDIA_VOLUME_DOWN -> context.getSystemService(AudioManager::class.java)
                .adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            DeviceAction.MEDIA_MUTE -> context.getSystemService(AudioManager::class.java)
                .adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI)
            DeviceAction.VOLUME_PANEL -> context.getSystemService(AudioManager::class.java)
                .adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
            DeviceAction.CAMERA -> {
                val locked = context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
                start(
                    context,
                    Intent(
                        if (locked) MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE
                        else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA,
                    ),
                )
            }
            DeviceAction.VIDEO_CAMERA -> start(context, Intent(MediaStore.INTENT_ACTION_VIDEO_CAMERA))
            DeviceAction.ASSISTANT -> try {
                start(context, Intent(Intent.ACTION_VOICE_COMMAND))
            } catch (e: ActivityNotFoundException) {
                start(context, Intent(Intent.ACTION_ASSIST))
            }
            DeviceAction.WIFI_PANEL -> start(context, Intent(Settings.Panel.ACTION_WIFI))
            DeviceAction.BLUETOOTH_SETTINGS -> start(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            DeviceAction.NFC_PANEL -> start(context, Intent(Settings.Panel.ACTION_NFC))
            DeviceAction.INTERNET_PANEL -> start(context, Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
        }
    }

    private fun sendShutter(context: Context) {
        if (!canUseShizuku()) {
            toast(context, "シャッターには Shizuku が必要です。Shizuku を起動して、SnapKey Map を許可してください。")
            return
        }
        val app = context.applicationContext
        scope.launch {
            try {
                val result = sendKeyWithShizuku(app, SHUTTER_KEY_CODE)
                if (result.exitCode != 0) toast(app, "シャッターを実行できませんでした（終了コード ${result.exitCode}）")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(app, "シャッターを実行できませんでした: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    private fun start(context: Context, intent: Intent) {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun global(context: Context, id: Int) {
        val service = SnapAccessibilityService.instance
        if (service == null) toast(context, "先に SnapKey Map のサービスをオンにしてください")
        else service.performGlobalAction(id)
    }

    private fun mediaKey(context: Context, keyCode: Int) {
        val audio = context.getSystemService(AudioManager::class.java)
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun watchTorch(context: Context): String? {
        val cameras = context.getSystemService(CameraManager::class.java)
        val id = torchCameraId ?: cameras.cameraIdList.firstOrNull {
            cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return null
        torchCameraId = id
        if (!torchWatched) {
            val app = context.applicationContext
            cameras.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId != torchCameraId) return
                    torchUnavailable = false
                    torchOn = enabled
                    pendingTorchToggle?.let { alwaysConfirm ->
                        pendingTorchToggle = null
                        run(app, SnapAction.Device(DeviceAction.FLASHLIGHT), alwaysConfirm)
                    }
                }

                override fun onTorchModeUnavailable(cameraId: String) {
                    if (cameraId != torchCameraId) return
                    torchUnavailable = true
                    torchOn = null
                    if (pendingTorchToggle != null) toast(app, "カメラの使用中はライトを使えません")
                    pendingTorchToggle = null
                }
            }, Handler(Looper.getMainLooper()))
            torchWatched = true
        }
        return id
    }

    private fun toggleTorch(context: Context, alwaysConfirm: Boolean) {
        val id = watchTorch(context)
        if (id == null) {
            toast(context, "この端末にはライトがありません")
            return
        }
        if (torchUnavailable) {
            toast(context, "カメラの使用中はライトを使えません")
            return
        }
        val current = torchOn
        if (current == null) {
            // Registration delivers the real initial state asynchronously, including Quick Settings changes.
            pendingTorchToggle = if (pendingTorchToggle == null) alwaysConfirm else null
            return
        }
        context.getSystemService(CameraManager::class.java).setTorchMode(id, !current)
        torchOn = !current
        if (alwaysConfirm) confirm(context, if (current) "ライトをオフにしました" else "ライトをオンにしました", alwaysConfirm)
    }

    private fun cycleRinger(context: Context, action: SnapAction.Ringer, alwaysConfirm: Boolean) {
        val app = context.applicationContext
        scope.launch {
            ringerMutex.withLock {
                try {
                    changeRinger(app, action, alwaysConfirm)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toast(app, "着信モードを変更できませんでした: ${e.message ?: e.javaClass.simpleName}")
                }
            }
        }
    }

    private suspend fun changeRinger(context: Context, action: SnapAction.Ringer, alwaysConfirm: Boolean) {
        val audio = context.getSystemService(AudioManager::class.java)
        val externalMode = audio.ringerMode
        // Before Android 15, `cmd audio` has no set-ringer-mode yet still exits 0, so success can't be trusted.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM && canUseShizuku()) {
            // DND can mask the internal mode as Silent through AudioManager's public getter.
            val internalMode = runCatching {
                Settings.Global.getInt(context.contentResolver, Settings.Global.MODE_RINGER, externalMode)
            }.getOrDefault(externalMode)
            val next = action.nextMode(ringerMode(internalMode))
            val result = try {
                setRingerWithShizuku(context, next.audioMode)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (result?.exitCode == 0) {
                vibrateRinger(context, next)
                confirm(context, next.label, alwaysConfirm)
                return
            }
        }
        val current = ringerMode(externalMode)
        val canSilence = context.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        val skippedSilent = action.nextMode(current) == RingerMode.SILENT && !canSilence
        val next = action.nextMode(current, allowSilent = canSilence)
        audio.ringerMode = next.audioMode
        vibrateRinger(context, next)
        if (skippedSilent) toast(context, "サイレントを使うには、サイレントモード（Do Not Disturb）へのアクセスを許可してください")
        else confirm(context, next.label, alwaysConfirm)
    }

    private fun ringerMode(mode: Int): RingerMode? = when (mode) {
        AudioManager.RINGER_MODE_NORMAL -> RingerMode.RING
        AudioManager.RINGER_MODE_VIBRATE -> RingerMode.VIBRATE
        AudioManager.RINGER_MODE_SILENT -> RingerMode.SILENT
        else -> null
    }

    private fun vibrateRinger(context: Context, mode: RingerMode) {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        vibrator.vibrate(mode.vibrationEffect)
    }

    private val RingerMode.vibrationEffect: VibrationEffect
        get() = when (this) {
            RingerMode.RING -> VibrationEffect.createOneShot(400L, VibrationEffect.DEFAULT_AMPLITUDE)
            // ColorOS replaces steps of about 40 ms with a light click, which felt like the Ring buzz.
            RingerMode.VIBRATE -> VibrationEffect.createWaveform(longArrayOf(0, 150, 200, 150), -1)
            RingerMode.SILENT -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        }

    private val RingerMode.audioMode: Int
        get() = when (this) {
            RingerMode.RING -> AudioManager.RINGER_MODE_NORMAL
            RingerMode.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
            RingerMode.SILENT -> AudioManager.RINGER_MODE_SILENT
        }

    private fun toggleDoNotDisturb(context: Context, alwaysConfirm: Boolean) {
        val notifications = context.getSystemService(NotificationManager::class.java)
        if (!notifications.isNotificationPolicyAccessGranted) {
            toast(context, "SnapKey Map によるサイレントモード（Do Not Disturb）の変更を許可してください")
            start(context, Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            return
        }
        val turnOn = notifications.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL
        notifications.setInterruptionFilter(
            if (turnOn) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL,
        )
        confirm(context, if (turnOn) "サイレントモード（Do Not Disturb）をオンにしました" else "サイレントモード（Do Not Disturb）をオフにしました", alwaysConfirm)
    }

    private fun confirm(context: Context, text: String, alwaysConfirm: Boolean) {
        if (alwaysConfirm || SnapEngine.store.config.value.showConfirmations) toast(context, text)
    }

    private fun toast(context: Context, text: String) {
        val service = SnapAccessibilityService.instance
        if (service != null) service.showMessage(text)
        else Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }
}
