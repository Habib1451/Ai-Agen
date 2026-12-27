package com.example.actions

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.util.Log
import com.example.data.ActionExecutionResult
import com.example.data.ActionStatus
import com.example.data.ActionType
import com.example.data.AssistantAction
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "DeviceActionExecutor"

class DeviceActionExecutor(private val context: Context) {

    fun hasFlashlight(): Boolean {
        return findTorchCameraId() != null
    }

    private fun findTorchCameraId(): String? {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return null
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facingBack = chars.get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
                hasFlash && facingBack
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query flashlight hardware", e)
            null
        }
    }

    fun setFlashlight(enabled: Boolean): Boolean {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                ?: return false
            val cameraId = findTorchCameraId() ?: return false
            cameraManager.setTorchMode(cameraId, enabled)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to toggle flashlight", e)
            false
        }
    }

    fun readBatteryStatus(): Pair<Int, Boolean> {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }

    fun executeAction(action: AssistantAction): ActionExecutionResult {
        val payload = actionToJson(action)
        return when (action.type) {
            ActionType.NONE -> ActionExecutionResult(ActionStatus.NONE, "", "")

            ActionType.SET_ALARM -> {
                val hour = (action.numberValue ?: 7).coerceIn(0, 23)
                val minute = (action.secondNumberValue ?: 0).coerceIn(0, 59)
                val label = action.secondaryValue.ifBlank { "সাথী অ্যালার্ম" }
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, hour)
                    putExtra(AlarmClock.EXTRA_MINUTES, minute)
                    putExtra(AlarmClock.EXTRA_MESSAGE, label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchSafe(
                    intent = intent,
                    successBadge = "অ্যালার্ম খোলা হয়েছে",
                    detail = String.format(Locale.getDefault(), "%02d:%02d • %s", hour, minute, label),
                    payload = payload
                )
            }

            ActionType.SET_TIMER -> {
                val seconds = (action.numberValue ?: 60).coerceAtLeast(1)
                val label = action.secondaryValue.ifBlank { "সাথী টাইমার" }
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                    putExtra(AlarmClock.EXTRA_MESSAGE, label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchSafe(
                    intent = intent,
                    successBadge = "টাইমার খোলা হয়েছে",
                    detail = "${formatDuration(seconds)} • $label",
                    payload = payload
                )
            }

            ActionType.CALL_NUMBER -> {
                val number = action.primaryValue.replace(Regex("[^0-9+*#]"), "")
                if (number.isBlank()) {
                    ActionExecutionResult(
                        status = ActionStatus.FAILED,
                        badgeText = "নম্বর পাওয়া যায়নি",
                        detailText = "সঠিক ফোন নম্বর দিয়ে আবার বলুন।",
                        payloadJson = payload
                    )
                } else {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    launchSafe(intent, "ডায়ালার খোলা হয়েছে", number, payload)
                }
            }

            ActionType.SEND_SMS -> {
                val number = action.primaryValue.replace(Regex("[^0-9+*#]"), "")
                val uri = Uri.parse("smsto:$number")
                val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                    putExtra("sms_body", action.body)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchSafe(
                    intent = intent,
                    successBadge = "মেসেজ প্রস্তুত",
                    detail = action.body.ifBlank { number }.take(90),
                    payload = payload
                )
            }

            ActionType.SEND_EMAIL -> {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
                    if (action.primaryValue.isNotBlank()) {
                        putExtra(Intent.EXTRA_EMAIL, arrayOf(action.primaryValue.trim()))
                    }
                    if (action.secondaryValue.isNotBlank()) {
                        putExtra(Intent.EXTRA_SUBJECT, action.secondaryValue)
                    }
                    if (action.body.isNotBlank()) {
                        putExtra(Intent.EXTRA_TEXT, action.body)
                    }
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchSafe(
                    intent = intent,
                    successBadge = "ইমেইল প্রস্তুত",
                    detail = action.secondaryValue.ifBlank { action.primaryValue }.ifBlank { "নতুন খসড়া" },
                    payload = payload
                )
            }

            ActionType.OPEN_URL -> {
                val url = normalizeUrl(action.primaryValue)
                if (url == null) {
                    ActionExecutionResult(
                        status = ActionStatus.FAILED,
                        badgeText = "অবৈধ লিংক",
                        detailText = "সঠিক ওয়েব ঠিকানা পাওয়া যায়নি।",
                        payloadJson = payload
                    )
                } else {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    launchSafe(intent, "লিংক খোলা হয়েছে", url, payload)
                }
            }

            ActionType.SEARCH_WEB -> {
                val query = action.primaryValue.trim()
                val encoded = URLEncoder.encode(query, "UTF-8")
                val intent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=$encoded")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                launchSafe(intent, "ওয়েব সার্চ খোলা হয়েছে", query, payload)
            }

            ActionType.SEARCH_YOUTUBE -> {
                val query = action.primaryValue.trim()
                val encoded = URLEncoder.encode(query, "UTF-8")
                val intent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=$encoded")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                launchSafe(intent, "YouTube খোলা হয়েছে", query, payload)
            }

            ActionType.OPEN_MAPS -> {
                val query = action.primaryValue.trim()
                val encoded = URLEncoder.encode(query, "UTF-8")
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val result = launchSafe(intent, "ম্যাপ খোলা হয়েছে", query, payload)
                if (result.status == ActionStatus.FAILED) {
                    val fallback = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://www.google.com/maps/search/?api=1&query=$encoded")
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    launchSafe(fallback, "ম্যাপ ওয়েবে খোলা হয়েছে", query, payload)
                } else {
                    result
                }
            }

            ActionType.ADD_CALENDAR_EVENT -> {
                val startMillis = System.currentTimeMillis() +
                    ((action.numberValue ?: 60).coerceAtLeast(1) * 60_000L)
                val endMillis = startMillis + 60 * 60_000L
                val intent = Intent(Intent.ACTION_INSERT).apply {
                    data = CalendarContract.Events.CONTENT_URI
                    putExtra(CalendarContract.Events.TITLE, action.primaryValue.ifBlank { "নতুন ইভেন্ট" })
                    putExtra(CalendarContract.Events.EVENT_LOCATION, action.secondaryValue)
                    putExtra(CalendarContract.Events.DESCRIPTION, action.body)
                    putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                    putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMillis)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchSafe(
                    intent = intent,
                    successBadge = "ক্যালেন্ডার খোলা হয়েছে",
                    detail = action.primaryValue.ifBlank { "নতুন ইভেন্ট" },
                    payload = payload
                )
            }

            ActionType.OPEN_SETTINGS -> {
                val settingsAction = when (action.primaryValue.lowercase(Locale.ROOT)) {
                    "wifi", "wi-fi" -> Settings.ACTION_WIFI_SETTINGS
                    "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
                    "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS
                    "sound", "volume" -> Settings.ACTION_SOUND_SETTINGS
                    "battery" -> Intent.ACTION_POWER_USAGE_SUMMARY
                    "apps", "app" -> Settings.ACTION_APPLICATION_SETTINGS
                    else -> Settings.ACTION_SETTINGS
                }
                val intent = Intent(settingsAction).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchSafe(
                    intent = intent,
                    successBadge = "সেটিংস খোলা হয়েছে",
                    detail = action.title.ifBlank { action.primaryValue.ifBlank { "সিস্টেম সেটিংস" } },
                    payload = payload
                )
            }

            ActionType.OPEN_APP -> openKnownApp(action.primaryValue, payload)

            ActionType.TOGGLE_FLASHLIGHT -> {
                val enable = action.flagValue ?: true
                val ok = setFlashlight(enable)
                if (ok) {
                    ActionExecutionResult(
                        status = ActionStatus.EXECUTED,
                        badgeText = if (enable) "টর্চলাইট চালু" else "টর্চলাইট বন্ধ",
                        detailText = if (enable) "ফোনের ফ্ল্যাশলাইট জ্বালানো হয়েছে।" else "ফোনের ফ্ল্যাশলাইট বন্ধ করা হয়েছে।",
                        payloadJson = payload
                    )
                } else {
                    ActionExecutionResult(
                        status = ActionStatus.FAILED,
                        badgeText = "ফ্ল্যাশলাইট পাওয়া যায়নি",
                        detailText = "এই ডিভাইসে টর্চলাইট নিয়ন্ত্রণ করা যাচ্ছে না।",
                        payloadJson = payload
                    )
                }
            }

            ActionType.DEVICE_STATUS -> {
                val (pct, charging) = readBatteryStatus()
                val timeStr = SimpleDateFormat("hh:mm a, dd MMM yyyy", Locale.getDefault()).format(Date())
                val batteryLine = if (pct >= 0) {
                    "ব্যাটারি: $pct% (${if (charging) "চার্জিং চলছে" else "ডিসচার্জিং"})"
                } else {
                    "ব্যাটারি তথ্য পাওয়া যায়নি"
                }
                ActionExecutionResult(
                    status = ActionStatus.EXECUTED,
                    badgeText = "ডিভাইস তথ্য",
                    detailText = "$batteryLine\nসময়: $timeStr",
                    payloadJson = payload,
                    extraReplyAppend = "\n\n• $batteryLine\n• সময়: $timeStr"
                )
            }

            ActionType.CREATE_TASK, ActionType.CREATE_NOTE -> {
                val title = action.primaryValue.ifBlank { action.title.ifBlank { "নতুন আইটেম" } }
                val isNote = action.type == ActionType.CREATE_NOTE
                ActionExecutionResult(
                    status = ActionStatus.SAVED,
                    badgeText = if (isNote) "নোট সংরক্ষিত" else "কাজ যুক্ত হয়েছে",
                    detailText = title,
                    payloadJson = payload,
                    createdTaskTitle = title
                )
            }

            ActionType.COPY_TEXT -> {
                val text = action.primaryValue.ifBlank { action.body }
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("SathiAI", text))
                ActionExecutionResult(
                    status = ActionStatus.EXECUTED,
                    badgeText = "কপি সম্পন্ন",
                    detailText = text.take(100),
                    payloadJson = payload
                )
            }

            ActionType.SHARE_TEXT -> {
                val text = action.primaryValue.ifBlank { action.body }
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                val chooser = Intent.createChooser(sendIntent, "শেয়ার করুন").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchSafe(chooser, "শেয়ার মেনু খোলা হয়েছে", text.take(90), payload)
            }
        }
    }

    fun rerunFromPayload(actionTypeName: String, payloadJson: String): ActionExecutionResult {
        val action = jsonToAction(actionTypeName, payloadJson)
        return executeAction(action)
    }

    fun copyPlainText(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("SathiAI", text))
    }

    private fun openKnownApp(rawName: String, payload: String): ActionExecutionResult {
        val key = rawName.trim().lowercase(Locale.ROOT)
        val packageCandidates = when {
            key.contains("youtube") -> listOf("com.google.android.youtube")
            key.contains("whatsapp") -> listOf("com.whatsapp", "com.whatsapp.w4b")
            key.contains("gmail") -> listOf("com.google.android.gm")
            key.contains("map") -> listOf("com.google.android.apps.maps")
            key.contains("chrome") -> listOf("com.android.chrome")
            key.contains("spotify") -> listOf("com.spotify.music")
            key.contains("calc") -> listOf("com.google.android.calculator", "com.android.calculator2")
            key.contains("camera") -> listOf("com.android.camera", "com.google.android.GoogleCamera")
            key.contains("clock") || key.contains("alarm") -> listOf("com.google.android.deskclock", "com.android.deskclock")
            key.contains("calendar") -> listOf("com.google.android.calendar", "com.android.calendar")
            key.contains("gallery") || key.contains("photo") -> listOf("com.google.android.apps.photos", "com.android.gallery3d")
            key.contains("phone") || key.contains("dial") -> listOf("com.google.android.dialer", "com.android.dialer")
            key.contains("message") || key.contains("sms") -> listOf("com.google.android.apps.messaging", "com.android.mms")
            key.contains("setting") -> listOf("com.android.settings")
            else -> emptyList()
        }

        val pm = context.packageManager
        for (pkg in packageCandidates) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return launchSafe(launchIntent, "অ্যাপ খোলা হয়েছে", rawName, payload)
            }
        }

        // Fallbacks for camera / settings / dialer / messages / web apps
        when {
            key.contains("setting") -> {
                return launchSafe(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    "সেটিংস খোলা হয়েছে",
                    "Settings",
                    payload
                )
            }
            key.contains("phone") || key.contains("dial") -> {
                return launchSafe(
                    Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    "ডায়ালার খোলা হয়েছে",
                    "Phone",
                    payload
                )
            }
            key.contains("youtube") -> {
                return launchSafe(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    "YouTube ওয়েবে খোলা হয়েছে",
                    "YouTube",
                    payload
                )
            }
            key.contains("map") -> {
                return launchSafe(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    "ম্যাপ ওয়েবে খোলা হয়েছে",
                    "Maps",
                    payload
                )
            }
        }

        return ActionExecutionResult(
            status = ActionStatus.FAILED,
            badgeText = "অ্যাপ ইনস্টল নেই",
            detailText = "$rawName এই ডিভাইসে পাওয়া যায়নি।",
            payloadJson = payload
        )
    }

    private fun launchSafe(
        intent: Intent,
        successBadge: String,
        detail: String,
        payload: String
    ): ActionExecutionResult {
        return try {
            context.startActivity(intent)
            ActionExecutionResult(
                status = ActionStatus.EXECUTED,
                badgeText = successBadge,
                detailText = detail,
                payloadJson = payload
            )
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No activity found to handle intent: $intent", e)
            ActionExecutionResult(
                status = ActionStatus.FAILED,
                badgeText = "অ্যাপ পাওয়া যায়নি",
                detailText = "এই কাজের জন্য উপযুক্ত অ্যাপ ফোনে নেই।",
                payloadJson = payload
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start intent: $intent", e)
            ActionExecutionResult(
                status = ActionStatus.FAILED,
                badgeText = "চালু করা যায়নি",
                detailText = e.localizedMessage ?: "অজানা ত্রুটি ঘটেছে।",
                payloadJson = payload
            )
        }
    }

    private fun normalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val candidate = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val uri = Uri.parse(candidate)
        return if (uri.scheme == "http" || uri.scheme == "https") candidate else null
    }

    private fun formatDuration(totalSeconds: Int): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return buildString {
            if (hours > 0) append("${hours}ঘ ")
            if (minutes > 0) append("${minutes}মি ")
            if (seconds > 0 || isEmpty()) append("${seconds}সে")
        }.trim()
    }

    fun actionToJson(action: AssistantAction): String {
        return JSONObject().apply {
            put("type", action.type.wireName)
            put("title", action.title)
            put("detail", action.detail)
            put("primaryValue", action.primaryValue)
            put("secondaryValue", action.secondaryValue)
            put("body", action.body)
            if (action.numberValue != null) put("numberValue", action.numberValue)
            if (action.secondNumberValue != null) put("secondNumberValue", action.secondNumberValue)
            if (action.flagValue != null) put("flagValue", action.flagValue)
        }.toString()
    }

    private fun jsonToAction(typeName: String, jsonStr: String): AssistantAction {
        return try {
            val obj = JSONObject(jsonStr)
            AssistantAction(
                type = ActionType.fromWire(obj.optString("type", typeName)),
                title = obj.optString("title", ""),
                detail = obj.optString("detail", ""),
                primaryValue = obj.optString("primaryValue", ""),
                secondaryValue = obj.optString("secondaryValue", ""),
                body = obj.optString("body", ""),
                numberValue = if (obj.has("numberValue") && !obj.isNull("numberValue")) obj.optInt("numberValue") else null,
                secondNumberValue = if (obj.has("secondNumberValue") && !obj.isNull("secondNumberValue")) obj.optInt("secondNumberValue") else null,
                flagValue = if (obj.has("flagValue") && !obj.isNull("flagValue")) obj.optBoolean("flagValue") else null
            )
        } catch (_: Exception) {
            AssistantAction(type = ActionType.fromWire(typeName))
        }
    }
}
