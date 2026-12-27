package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.actions.DeviceActionExecutor
import com.example.ai.SathiAiEngine
import com.example.data.ActionStatus
import com.example.data.ActionType
import com.example.data.ChatMessageEntity
import com.example.data.SathiDatabase
import com.example.data.TaskCategory
import com.example.data.TaskItemEntity
import com.example.data.UserPreferences
import com.example.data.UserPreferencesRepository
import com.example.ui.theme.ThemeMode
import com.example.voice.SpeechManager
import com.example.voice.TtsManager
import com.example.voice.VoiceUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val TAG = "SathiViewModel"

sealed interface AiRequestState {
    data object Idle : AiRequestState
    data object Thinking : AiRequestState
    data class Error(val message: String, val lastPrompt: String) : AiRequestState
}

enum class AppTab {
    CHAT, TASKS, COMMANDS
}

class SathiViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = SathiDatabase.getInstance(application).sathiDao()
    private val prefsRepo = UserPreferencesRepository(application)
    private val aiEngine = SathiAiEngine()
    private val actionExecutor = DeviceActionExecutor(application)
    private val ttsManager = TtsManager(application)
    private val speechManager = SpeechManager(application) { spokenText ->
        sendMessage(spokenText, attachedUri = null)
    }

    val messages: StateFlow<List<ChatMessageEntity>> = dao.observeMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tasks: StateFlow<List<TaskItemEntity>> = dao.observeTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    val voiceState: StateFlow<VoiceUiState> = speechManager.state
    val speakingMessageId: StateFlow<Long?> = ttsManager.speakingMessageId
    val isTtsAvailable: StateFlow<Boolean> = ttsManager.isAvailable

    private val _aiState = MutableStateFlow<AiRequestState>(AiRequestState.Idle)
    val aiState: StateFlow<AiRequestState> = _aiState.asStateFlow()

    private val _selectedTab = MutableStateFlow(AppTab.CHAT)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _flashlightOn = MutableStateFlow(false)
    val flashlightOn: StateFlow<Boolean> = _flashlightOn.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _draftInput = MutableStateFlow("")
    val draftInput: StateFlow<String> = _draftInput.asStateFlow()

    val hasFlashlightHardware: Boolean = actionExecutor.hasFlashlight()
    val isSpeechAvailable: Boolean = speechManager.isAvailable()

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun updateDraftInput(text: String) {
        _draftInput.value = text
    }

    fun prefillAndOpenChat(commandText: String) {
        _draftInput.value = commandText
        _selectedTab.value = AppTab.CHAT
    }

    fun sendQuickCommand(commandText: String) {
        _selectedTab.value = AppTab.CHAT
        sendMessage(commandText, attachedUri = null)
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun dismissError() {
        _aiState.value = AiRequestState.Idle
    }

    fun sendMessage(rawText: String, attachedUri: Uri?) {
        val text = rawText.trim()
        if (text.isBlank() && attachedUri == null) return
        if (_aiState.value is AiRequestState.Thinking) return

        val displayPrompt = text.ifBlank { "এই ছবিটি বিশ্লেষণ করে সংক্ষেপে বোঝাও।" }
        _draftInput.value = ""
        _aiState.value = AiRequestState.Thinking

        viewModelScope.launch {
            var savedImagePath: String? = null
            var bitmap: Bitmap? = null

            if (attachedUri != null) {
                val (localPath, decoded) = withContext(Dispatchers.IO) {
                    persistAndDecodeImage(attachedUri)
                }
                savedImagePath = localPath
                bitmap = decoded
            }

            val recentHistory = withContext(Dispatchers.IO) {
                dao.getRecentMessages(limit = 10).reversed()
            }

            withContext(Dispatchers.IO) {
                dao.insertMessage(
                    ChatMessageEntity(
                        role = "user",
                        text = displayPrompt,
                        imageUriString = savedImagePath
                    )
                )
            }

            try {
                val aiResult = aiEngine.askAssistant(
                    userText = displayPrompt,
                    attachedBitmap = bitmap,
                    recentHistory = recentHistory,
                    preferredLanguageTag = preferences.value.voiceLanguage
                )

                val execResult = if (aiResult.action.type != ActionType.NONE) {
                    if (aiResult.action.type == ActionType.CREATE_TASK ||
                        aiResult.action.type == ActionType.CREATE_NOTE
                    ) {
                        val isNote = aiResult.action.type == ActionType.CREATE_NOTE
                        val title = aiResult.action.primaryValue
                            .ifBlank { aiResult.action.title }
                            .ifBlank { displayPrompt.take(60) }
                        withContext(Dispatchers.IO) {
                            dao.insertTask(
                                TaskItemEntity(
                                    title = title,
                                    notes = aiResult.action.body,
                                    category = if (isNote) TaskCategory.NOTE.wireName else TaskCategory.TASK.wireName,
                                    dueHint = aiResult.action.secondaryValue
                                )
                            )
                        }
                    }

                    val ran = actionExecutor.executeAction(aiResult.action)
                    if (aiResult.action.type == ActionType.TOGGLE_FLASHLIGHT &&
                        ran.status == ActionStatus.EXECUTED
                    ) {
                        _flashlightOn.value = aiResult.action.flagValue ?: true
                    }
                    ran
                } else {
                    null
                }

                val finalReply = buildString {
                    append(aiResult.reply.trim())
                    val extra = execResult?.extraReplyAppend
                    if (!extra.isNullOrBlank()) {
                        append(extra)
                    }
                }

                val insertedId = withContext(Dispatchers.IO) {
                    dao.insertMessage(
                        ChatMessageEntity(
                            role = "assistant",
                            text = finalReply,
                            actionType = aiResult.action.type.wireName,
                            actionTitle = execResult?.badgeText
                                ?.ifBlank { aiResult.action.title }.orEmpty(),
                            actionDetail = execResult?.detailText
                                ?.ifBlank { aiResult.action.detail }.orEmpty(),
                            actionStatus = execResult?.status?.wireName ?: ActionStatus.NONE.wireName,
                            actionPayloadJson = execResult?.payloadJson.orEmpty()
                        )
                    )
                }

                _aiState.value = AiRequestState.Idle

                if (preferences.value.autoSpeak) {
                    ttsManager.speak(
                        messageId = insertedId,
                        rawText = finalReply,
                        languageTag = preferences.value.voiceLanguage
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out", e)
                _aiState.value = AiRequestState.Error(
                    message = "উত্তর আসতে বেশি সময় লাগছে। ইন্টারনেট সংযোগ দেখে আবার চেষ্টা করুন।",
                    lastPrompt = displayPrompt
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI request failed", e)
                _aiState.value = AiRequestState.Error(
                    message = e.localizedMessage
                        ?: "এআই সংযোগে সমস্যা হয়েছে। অনুগ্রহ করে আবার চেষ্টা করুন।",
                    lastPrompt = displayPrompt
                )
            }
        }
    }

    fun rerunAction(message: ChatMessageEntity) {
        if (message.actionType == ActionType.CREATE_TASK.wireName ||
            message.actionType == ActionType.CREATE_NOTE.wireName
        ) {
            _selectedTab.value = AppTab.TASKS
            return
        }
        val result = actionExecutor.rerunFromPayload(
            actionTypeName = message.actionType,
            payloadJson = message.actionPayloadJson
        )
        _snackbarMessage.value = if (result.badgeText.isNotBlank()) {
            "${result.badgeText}: ${result.detailText}".trimEnd(':', ' ')
        } else {
            "কাজটি চালানো হয়েছে"
        }
    }

    fun toggleFlashlightQuick() {
        val next = !_flashlightOn.value
        val ok = actionExecutor.setFlashlight(next)
        if (ok) {
            _flashlightOn.value = next
            _snackbarMessage.value = if (next) "টর্চলাইট চালু করা হয়েছে" else "টর্চলাইট বন্ধ করা হয়েছে"
        } else {
            _snackbarMessage.value = "এই ডিভাইসে টর্চলাইট পাওয়া যায়নি।"
        }
    }

    fun readBatteryQuick() {
        val (pct, charging) = actionExecutor.readBatteryStatus()
        _snackbarMessage.value = if (pct >= 0) {
            "ব্যাটারি: $pct% (${if (charging) "চার্জ হচ্ছে" else "ডিসচার্জিং"})"
        } else {
            "ব্যাটারি তথ্য পড়া যায়নি।"
        }
    }

    fun copyText(text: String) {
        actionExecutor.copyPlainText(text)
        _snackbarMessage.value = "ক্লিপবোর্ডে কপি হয়েছে"
    }

    fun toggleSpeakMessage(message: ChatMessageEntity) {
        ttsManager.speak(
            messageId = message.id,
            rawText = message.text,
            languageTag = preferences.value.voiceLanguage
        )
    }

    fun startVoiceInput() {
        ttsManager.stop()
        speechManager.startListening(preferences.value.voiceLanguage)
    }

    fun stopVoiceInput() {
        speechManager.stopListening()
    }

    fun clearVoiceError() {
        speechManager.clearError()
    }

    fun addManualTask(title: String, notes: String, category: TaskCategory, dueHint: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertTask(
                TaskItemEntity(
                    title = cleanTitle,
                    notes = notes.trim(),
                    category = category.wireName,
                    dueHint = dueHint.trim()
                )
            )
        }
        _snackbarMessage.value = if (category == TaskCategory.NOTE) "নোট সংরক্ষিত হয়েছে" else "কাজ যুক্ত হয়েছে"
    }

    fun toggleTaskCompleted(task: TaskItemEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.setTaskCompleted(task.id, !task.isCompleted)
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteTask(taskId)
        }
    }

    fun clearChatHistory() {
        ttsManager.stop()
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearAllMessages()
        }
        _snackbarMessage.value = "চ্যাট ইতিহাস মুছে ফেলা হয়েছে"
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoSpeak(enabled) }
    }

    fun setVoiceLanguage(langTag: String) {
        viewModelScope.launch { prefsRepo.setVoiceLanguage(langTag) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    private fun persistAndDecodeImage(uri: Uri): Pair<String?, Bitmap?> {
        return try {
            val app = getApplication<Application>()
            val bytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null to null

            // Decode bounds first for memory safety
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val maxDim = 1280
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return null to null

            val imageDir = File(app.filesDir, "chat_images").apply { mkdirs() }
            val outFile = File(imageDir, "img_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            outFile.absolutePath to bitmap
        } catch (e: Exception) {
            Log.e(TAG, "Failed to process attached image", e)
            null to null
        }
    }

    override fun onCleared() {
        super.onCleared()
        speechManager.release()
        ttsManager.release()
    }
}
