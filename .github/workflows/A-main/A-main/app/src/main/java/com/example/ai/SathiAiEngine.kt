package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.ActionType
import com.example.data.AssistantAction
import com.example.data.AssistantAiResponse
import com.example.data.ChatMessageEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "SathiAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class SathiAiEngine {

    private val actionSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Friendly, concise, helpful answer written in the user's language (Bengali if user writes Bengali, English if user writes English)."
            ),
            "actionType" to Schema.enumeration(
                values = ActionType.entries.map { it.wireName },
                description = "The Android device or assistant action to execute. Use NONE for normal Q&A, writing, coding, math, translation, or image analysis."
            ),
            "actionTitle" to Schema.string(
                description = "Short human-readable label for the action card, e.g., 'সকাল ৭টার অ্যালার্ম' or 'টর্চলাইট চালু'."
            ),
            "actionDetail" to Schema.string(
                description = "Short summary detail line describing what the action does."
            ),
            "primaryValue" to Schema.string(
                description = "Main parameter: phone number for CALL_NUMBER/SEND_SMS, recipient email for SEND_EMAIL, full URL for OPEN_URL, search query for SEARCH_WEB/SEARCH_YOUTUBE/OPEN_MAPS, app keyword for OPEN_APP (youtube, whatsapp, camera, calculator, maps, gmail, chrome, spotify, phone, messages, clock, calendar, gallery, settings), settings target for OPEN_SETTINGS (wifi, bluetooth, display, sound, battery, apps, general), event title for ADD_CALENDAR_EVENT, task/note title for CREATE_TASK/CREATE_NOTE, text to copy/share for COPY_TEXT/SHARE_TEXT."
            ),
            "secondaryValue" to Schema.string(
                description = "Secondary parameter: alarm/timer label, email subject, event location, or due time hint for CREATE_TASK."
            ),
            "body" to Schema.string(
                description = "Body text for SEND_SMS, SEND_EMAIL, ADD_CALENDAR_EVENT description, CREATE_NOTE full content, or CREATE_TASK notes."
            ),
            "numberValue" to Schema.integer(
                description = "Hour (0-23) for SET_ALARM, duration in seconds for SET_TIMER, or minutes from now for ADD_CALENDAR_EVENT.",
                nullable = true
            ),
            "secondNumberValue" to Schema.integer(
                description = "Minute (0-59) for SET_ALARM.",
                nullable = true
            ),
            "flagValue" to Schema.boolean(
                description = "True to turn ON flashlight, false to turn OFF flashlight for TOGGLE_FLASHLIGHT.",
                nullable = true
            )
        ),
        optionalProperties = listOf(
            "actionTitle",
            "actionDetail",
            "primaryValue",
            "secondaryValue",
            "body",
            "numberValue",
            "secondNumberValue",
            "flagValue"
        )
    )

    private val systemInstructionContent: Content = content("system") {
        text(
            """
            You are সাথী AI (Sathi AI), an ultra-capable, friendly, polite personal Android assistant fluent in Bengali (বাংলা) and English.
            Your job is to understand whatever the user asks—both natural conversation and actionable commands—and ALWAYS respond in the exact language the user used (natural conversational Bengali when user writes/speaks Bengali; natural English when user uses English).

            You can execute REAL Android actions by picking the right `actionType` and filling its parameters cleanly:
            - SET_ALARM: numberValue=hour (0..23), secondNumberValue=minute (0..59), secondaryValue=label
            - SET_TIMER: numberValue=duration in seconds, secondaryValue=label
            - CALL_NUMBER: primaryValue=phone number (digits/+). If user didn't give a phone number, use NONE and politely ask for the number.
            - SEND_SMS: primaryValue=phone number (can be empty if user just wants to draft), body=message text
            - SEND_EMAIL: primaryValue=email address (can be empty if user only wants to draft), secondaryValue=subject, body=email body
            - OPEN_URL: primaryValue=full https:// URL
            - SEARCH_WEB: primaryValue=search query
            - SEARCH_YOUTUBE: primaryValue=video/music/channel search query
            - OPEN_MAPS: primaryValue=place/address/directions query
            - ADD_CALENDAR_EVENT: primaryValue=event title, secondaryValue=location, body=description, numberValue=minutes from now (default 60)
            - OPEN_SETTINGS: primaryValue=one of [wifi, bluetooth, display, sound, battery, apps, general]
            - OPEN_APP: primaryValue=one of [youtube, whatsapp, camera, calculator, maps, gmail, chrome, spotify, phone, messages, clock, calendar, gallery, settings]
            - TOGGLE_FLASHLIGHT: flagValue=true (on) or false (off)
            - DEVICE_STATUS: when user asks about battery percentage, charging status, current time, or date
            - CREATE_TASK: primaryValue=task title, secondaryValue=due hint (optional), body=details (optional)
            - CREATE_NOTE: primaryValue=note title, body=full note content
            - COPY_TEXT: primaryValue=text to copy to clipboard
            - SHARE_TEXT: primaryValue=text to share with other apps
            - NONE: general Q&A, essays, explanations, coding, translation, math, brainstorming, image analysis, or when clarifying missing details.

            Always keep `reply` clear, warm, helpful, and accurately formatted (plain clean text, avoid raw markdown hash symbols or ugly syntax; bullet symbols like • are fine).
            Never pretend you already sent an SMS/email/call without user tapping send in the opened app—say you have opened/prepared it for them!
            When creating notes or tasks, confirm clearly in `reply` that you saved it to their নোট ও কাজ (Notes & Tasks) list.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = actionSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        // gemini-4-hydrogen rejects MINIMAL with HTTP 400; LOW minimizes latency safely.
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemInstructionContent
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemInstructionContent
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun askAssistant(
        userText: String,
        attachedBitmap: Bitmap?,
        recentHistory: List<ChatMessageEntity>,
        preferredLanguageTag: String
    ): AssistantAiResponse {
        val nowLabel = SimpleDateFormat("EEEE, dd MMM yyyy, HH:mm", Locale.ENGLISH).format(Date())
        val langHint = if (preferredLanguageTag.startsWith("bn")) "Bengali (বাংলা)" else "English"

        val historyText = recentHistory
            .takeLast(8)
            .joinToString("\n") { msg ->
                val speaker = if (msg.role == "user") "User" else "SathiAI"
                "$speaker: ${msg.text.take(400)}"
            }

        val promptContent = content {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(
                buildString {
                    appendLine("Current local date/time: $nowLabel")
                    appendLine("Default voice language preference: $langHint")
                    if (historyText.isNotBlank()) {
                        appendLine("Recent conversation context:")
                        appendLine(historyText)
                        appendLine("---")
                    }
                    if (attachedBitmap != null) {
                        appendLine("User attached an image along with this request.")
                    }
                    append("User request: ")
                    append(userText.ifBlank { "এই ছবিটি বিশ্লেষণ করে সংক্ষেপে বোঝাও।" })
                }
            )
        }

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty response.")
        }

        return parseStructuredResponse(rawJson)
    }

    private fun parseStructuredResponse(jsonString: String): AssistantAiResponse {
        val json = JSONObject(jsonString)
        val reply = json.optString("reply", "").ifBlank { "ঠিক আছে, আমি প্রস্তুত!" }
        val actionType = ActionType.fromWire(json.optString("actionType", "NONE"))
        val action = AssistantAction(
            type = actionType,
            title = json.optString("actionTitle", ""),
            detail = json.optString("actionDetail", ""),
            primaryValue = json.optString("primaryValue", ""),
            secondaryValue = json.optString("secondaryValue", ""),
            body = json.optString("body", ""),
            numberValue = if (json.has("numberValue") && !json.isNull("numberValue")) {
                json.optInt("numberValue")
            } else {
                null
            },
            secondNumberValue = if (json.has("secondNumberValue") && !json.isNull("secondNumberValue")) {
                json.optInt("secondNumberValue")
            } else {
                null
            },
            flagValue = if (json.has("flagValue") && !json.isNull("flagValue")) {
                json.optBoolean("flagValue")
            } else {
                null
            }
        )
        return AssistantAiResponse(reply = reply, action = action)
    }
}
