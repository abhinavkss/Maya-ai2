package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.automation.AndroidActionExecutor
import com.example.automation.MayaAccessibilityService
import com.example.core.MayaActionStep
import com.example.core.MayaActionType
import com.example.core.MayaAiEngine
import com.example.core.MayaCoreState
import com.example.core.MayaNavTab
import com.example.core.MayaPlanResult
import com.example.core.MayaSettings
import com.example.core.PendingConfirmation
import com.example.core.ScreenNodeSummary
import com.example.core.StepExecutionReport
import com.example.data.MayaRepository
import com.example.data.MayaSettingsStore
import com.example.data.local.ChatMessageEntity
import com.example.data.local.MayaDatabase
import com.example.data.local.MemoryNoteEntity
import com.example.data.local.TaskLogEntity
import com.example.voice.MayaVoiceEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MayaViewModel"

private val ACTION_INTENT_KEYWORDS = listOf(
    "open ", "kholo", "launch", "youtube", "chrome", "whatsapp", "instagram", "spotify",
    "camera", "settings", "wifi", "bluetooth", "scroll", "neeche", "upar", "click", "tap",
    "button", "type ", "likho", "back", "peeche", "home", "recent", "notification",
    "read screen", "screen padho", "flashlight", "torch", "volume", "awaz", "mute",
    "alarm", "timer", "battery", "call ", "dial", "remember", "yaad rakh", "task", "remind",
    "search ", "khojo", "pay ", "upi", "delete ", "uninstall"
)

class MayaViewModel(application: Application) : AndroidViewModel(application) {

    private val db = MayaDatabase.getInstance(application)
    private val repository = MayaRepository(db.mayaDao())
    private val settingsStore = MayaSettingsStore(application)
    private val aiEngine = MayaAiEngine(application)
    private val actionExecutor = AndroidActionExecutor(application)
    val voiceEngine = MayaVoiceEngine(application)

    private var activeJob: Job? = null

    val settings: StateFlow<MayaSettings> = settingsStore.settings

    val messages: StateFlow<List<ChatMessageEntity>> = repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryNoteEntity>> = repository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val taskLogs: StateFlow<List<TaskLogEntity>> = repository.taskLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accessibilityConnected: StateFlow<Boolean> = MayaAccessibilityService.isConnected
    val screenNodes: StateFlow<List<ScreenNodeSummary>> = MayaAccessibilityService.screenNodes
    val activePackage: StateFlow<String> = MayaAccessibilityService.activePackageName

    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val isListening: StateFlow<Boolean> = voiceEngine.isListening
    val isWakeListening: StateFlow<Boolean> = voiceEngine.isWakeListening
    val partialTranscript: StateFlow<String> = voiceEngine.partialText
    val voiceAmplitude: StateFlow<Float> = voiceEngine.amplitude
    val voiceError: StateFlow<String?> = voiceEngine.voiceError
    val selectedVoiceName: StateFlow<String> = voiceEngine.selectedVoiceName

    private val _selectedTab = MutableStateFlow(MayaNavTab.CORE)
    val selectedTab: StateFlow<MayaNavTab> = _selectedTab.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _lastReply = MutableStateFlow("Namaste! Main MAYA hoon. Voice ya text se koi bhi command dein.")
    val lastReply: StateFlow<String> = _lastReply.asStateFlow()

    private val _lastReports = MutableStateFlow<List<StepExecutionReport>>(emptyList())
    val lastReports: StateFlow<List<StepExecutionReport>> = _lastReports.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _isOnline = MutableStateFlow(aiEngine.isNetworkAvailable())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _batteryLevel = MutableStateFlow(actionExecutor.getBatteryPercentage())
    val batteryLevel: StateFlow<Int> = _batteryLevel.asStateFlow()

    private val _hasMicPermission = MutableStateFlow(false)
    val hasMicPermission: StateFlow<Boolean> = _hasMicPermission.asStateFlow()

    private val _settingsEnabledHint = MutableStateFlow(
        MayaAccessibilityService.isServiceEnabledInSettings(application)
    )
    val settingsEnabledHint: StateFlow<Boolean> = _settingsEnabledHint.asStateFlow()

    val coreState: StateFlow<MayaCoreState> = combine(
        isListening,
        isSpeaking,
        _isProcessing,
        isWakeListening,
        _isOnline
    ) { listening, speaking, processing, wake, online ->
        when {
            listening -> MayaCoreState.LISTENING
            processing -> MayaCoreState.THINKING
            speaking -> MayaCoreState.SPEAKING
            wake -> MayaCoreState.WAKE_STANDBY
            !online -> MayaCoreState.OFFLINE
            else -> MayaCoreState.IDLE
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MayaCoreState.IDLE)

    init {
        voiceEngine.onFinalTranscript = { transcript ->
            submitUserInput(transcript, forcePlanner = true)
        }
        voiceEngine.onWakeTriggered = { trailing ->
            if (trailing.isNotBlank()) {
                submitUserInput(trailing, forcePlanner = true)
            } else {
                _lastReply.value = "Ji ${settings.value.userName}, boliye?"
                if (settings.value.autoSpeakReplies) {
                    voiceEngine.speak("Ji ${settings.value.userName}, boliye?")
                }
                voiceEngine.startCommandListening()
            }
        }
        voiceEngine.onSpeechFinished = {
            if (settings.value.continuousMode && _hasMicPermission.value && _pendingConfirmation.value == null) {
                voiceEngine.startCommandListening()
            } else if (settings.value.wakeWordEnabled && _hasMicPermission.value) {
                voiceEngine.startWakeWordStandby()
            }
        }
        syncVoicePrefs(settings.value)
        refreshSystemStatus()
    }

    fun selectTab(tab: MayaNavTab) {
        _showSettings.value = false
        _selectedTab.value = tab
    }

    fun openSettings() {
        _showSettings.value = true
    }

    fun closeSettings() {
        _showSettings.value = false
    }

    fun setMicPermissionGranted(granted: Boolean) {
        _hasMicPermission.value = granted
        if (granted && settings.value.wakeWordEnabled) {
            voiceEngine.startWakeWordStandby()
        }
    }

    fun refreshSystemStatus() {
        _isOnline.value = aiEngine.isNetworkAvailable()
        _batteryLevel.value = actionExecutor.getBatteryPercentage()
        _settingsEnabledHint.value = MayaAccessibilityService.isServiceEnabledInSettings(getApplication())
        MayaAccessibilityService.instance?.refreshScreenSnapshot()
    }

    fun openAccessibilitySettings() {
        actionExecutor.openAccessibilitySettings()
    }

    fun updateSettings(transform: (MayaSettings) -> MayaSettings) {
        val before = settings.value
        settingsStore.update(transform)
        val after = settings.value
        syncVoicePrefs(after)

        if (after.wakeWordEnabled != before.wakeWordEnabled) {
            if (after.wakeWordEnabled && _hasMicPermission.value) {
                voiceEngine.startWakeWordStandby()
            } else {
                voiceEngine.stopWakeWordStandby()
            }
        }
    }

    private fun syncVoicePrefs(s: MayaSettings) {
        voiceEngine.updateVoicePreferences(
            languageMode = s.languageMode,
            pitch = s.voicePitch,
            rate = s.voiceRate,
            wakePhrase = s.wakeWordPhrase
        )
    }

    fun toggleMicListening() {
        voiceEngine.clearError()
        if (isListening.value) {
            voiceEngine.stopListening()
        } else {
            if (isSpeaking.value) voiceEngine.stopSpeaking()
            voiceEngine.startCommandListening()
        }
    }

    fun toggleContinuousMode() {
        val next = !settings.value.continuousMode
        updateSettings { it.copy(continuousMode = next) }
        if (next && _hasMicPermission.value && !isListening.value && !isSpeaking.value) {
            voiceEngine.startCommandListening()
        } else if (!next) {
            voiceEngine.stopListening()
        }
    }

    fun stopSpeaking() {
        voiceEngine.stopSpeaking()
    }

    fun testVoice() {
        val s = settings.value
        val sample = when (s.languageMode.name) {
            "HINDI" -> "नमस्ते ${s.userName}! मैं माया हूँ, आपकी पर्सनल एआई असिस्टेंट।"
            "ENGLISH" -> "Hello ${s.userName}! I am MAYA, your personal AI assistant. Systems are online."
            else -> "Namaste ${s.userName}! Main MAYA hoon, aapki futuristic AI assistant. Sab systems online hain."
        }
        voiceEngine.speak(sample)
    }

    fun submitUserInput(rawInput: String, forcePlanner: Boolean = false) {
        val input = rawInput.trim()
        if (input.isEmpty()) return

        refreshSystemStatus()
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _isProcessing.value = true
            _streamingText.value = ""
            _statusBanner.value = null
            _lastReports.value = emptyList()

            try {
                repository.addMessage(role = "user", content = input)

                val lower = input.lowercase()
                val looksLikeAction = forcePlanner || ACTION_INTENT_KEYWORDS.any { lower.contains(it) }
                val online = aiEngine.isNetworkAvailable()
                _isOnline.value = online

                val memoryContext = repository.buildMemoryContext()
                val screenSummary = MayaAccessibilityService.instance?.readScreenSummaryText(16)
                    ?: "Accessibility service not enabled."

                if (!online) {
                    val offlinePlan = aiEngine.processOfflineCommand(input, settings.value)
                    handlePlanResult(input, offlinePlan)
                } else if (looksLikeAction) {
                    val recent = repository.getRecentMessages(10)
                    val plan = aiEngine.planCommand(
                        userMessage = input,
                        settings = settings.value,
                        memoryContext = memoryContext,
                        screenSummary = screenSummary,
                        recentHistory = recent
                    )
                    handlePlanResult(input, plan)
                } else {
                    val recent = repository.getRecentMessages(14)
                    val fullReply = aiEngine.streamConversationReply(
                        userMessage = input,
                        historyEntities = recent,
                        settings = settings.value,
                        memoryContext = memoryContext,
                        onPartialText = { partial ->
                            _streamingText.value = partial
                        }
                    )
                    val finalReply = fullReply.ifBlank { "I received an empty response. Please try again." }
                    _lastReply.value = finalReply
                    _streamingText.value = ""
                    repository.addMessage(role = "model", content = finalReply, isOffline = false)
                    if (settings.value.autoSpeakReplies) {
                        voiceEngine.speak(finalReply)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out", e)
                val msg = "Request timed out. Please check your connection and try again."
                _statusBanner.value = msg
                _lastReply.value = msg
                repository.addMessage(role = "model", content = msg, isError = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI request failed", e)
                val msg = e.localizedMessage ?: "Failed to connect to Gemini AI."
                _statusBanner.value = msg
                _lastReply.value = msg
                repository.addMessage(role = "model", content = msg, isError = true)
            } finally {
                _isProcessing.value = false
                _streamingText.value = ""
            }
        }
    }

    private suspend fun handlePlanResult(command: String, plan: MayaPlanResult) {
        if (plan.requiresConfirmation && plan.steps.isNotEmpty()) {
            _pendingConfirmation.value = PendingConfirmation(command, plan)
            val promptMsg = "${plan.replyText}\n\nConfirmation required before executing."
            _lastReply.value = promptMsg
            repository.addMessage(
                role = "model",
                content = promptMsg,
                actionSummary = "Awaiting confirmation (${plan.steps.size} step${if (plan.steps.size == 1) "" else "s"})",
                isOffline = plan.isOffline
            )
            if (settings.value.autoSpeakReplies) {
                voiceEngine.speak(plan.replyText)
            }
            return
        }

        executePlanAndRecord(command, plan)
    }

    fun confirmPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            _isProcessing.value = true
            try {
                executePlanAndRecord(pending.originalCommand, pending.plan)
            } finally {
                _isProcessing.value = false
            }
        }
    }

    fun cancelPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            repository.logTask(
                command = pending.originalCommand,
                stepsSummary = "Cancelled by user confirmation guard",
                status = "CANCELLED"
            )
            _statusBanner.value = "Action cancelled safely."
            _lastReply.value = "Theek hai, maine woh action cancel kar diya."
            repository.addMessage(role = "model", content = "Action cancelled safely as requested.")
            if (settings.value.autoSpeakReplies) {
                voiceEngine.speak("Theek hai, maine woh action cancel kar diya.")
            }
        }
    }

    private suspend fun executePlanAndRecord(command: String, plan: MayaPlanResult) {
        val reports = if (plan.steps.isNotEmpty()) {
            actionExecutor.executeSteps(plan.steps) { title, content, isTask ->
                repository.addMemory(
                    category = if (isTask) "TASK" else "FACT",
                    title = title,
                    content = content
                )
            }
        } else {
            emptyList()
        }

        _lastReports.value = reports
        val summary = reports.joinToString(" • ") { it.detail }
        val needsPerm = reports.any { it.needsAccessibilityPermission }
        val allOk = reports.isEmpty() || reports.all { it.success }

        val finalReply = buildString {
            append(plan.replyText)
            val screenRead = reports.firstOrNull { it.step.actionType == MayaActionType.READ_SCREEN && it.success }
            if (screenRead != null) {
                append("\n\nScreen elements:\n")
                append(screenRead.detail)
            } else if (needsPerm) {
                append("\n\nEnable MAYA Accessibility Service in Control tab for screen tap, scroll, and typing.")
            }
        }

        if (needsPerm) {
            _statusBanner.value = "Enable Accessibility Service for screen actions."
        }

        if (reports.isNotEmpty()) {
            val status = when {
                needsPerm -> "PERMISSION_REQUIRED"
                allOk -> "DONE"
                else -> "PARTIAL"
            }
            repository.logTask(
                command = command,
                stepsSummary = summary.ifBlank { reports.size.toString() + " actions" },
                status = status
            )
        }

        _lastReply.value = finalReply
        repository.addMessage(
            role = "model",
            content = finalReply,
            actionSummary = if (reports.isNotEmpty()) "${reports.count { it.success }}/${reports.size} executed" else "",
            isOffline = plan.isOffline
        )

        if (settings.value.autoSpeakReplies) {
            voiceEngine.speak(plan.replyText)
        }
    }

    fun runQuickAction(actionType: MayaActionType, target: String = "", text: String = "") {
        viewModelScope.launch {
            val step = MayaActionStep(actionType = actionType, target = target, text = text)
            val report = actionExecutor.executeSingleStep(step) { title, content, isTask ->
                repository.addMemory(if (isTask) "TASK" else "FACT", title, content)
            }
            _lastReports.value = listOf(report)
            _statusBanner.value = report.detail
            repository.logTask(
                command = "Quick: ${actionType.name}",
                stepsSummary = report.detail,
                status = if (report.needsAccessibilityPermission) "PERMISSION_REQUIRED" else if (report.success) "DONE" else "PARTIAL"
            )
            if (actionType == MayaActionType.READ_SCREEN && report.success) {
                _lastReply.value = report.detail
            }
        }
    }

    fun speakMessage(text: String) {
        voiceEngine.speak(text)
    }

    fun dismissBanner() {
        _statusBanner.value = null
        voiceEngine.clearError()
    }

    fun addMemory(category: String, title: String, content: String) {
        if (title.isBlank() && content.isBlank()) return
        viewModelScope.launch {
            repository.addMemory(
                category = category,
                title = title.ifBlank { content.take(32) },
                content = content.ifBlank { title }
            )
        }
    }

    fun toggleTask(note: MemoryNoteEntity) {
        viewModelScope.launch { repository.toggleTaskCompleted(note) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { repository.deleteMemory(id) }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearAllChatHistory()
            _lastReply.value = "Chat history cleared, ${settings.value.userName}."
        }
    }

    fun clearAllMemory() {
        viewModelScope.launch {
            repository.clearEverything()
            _lastReply.value = "All local memories and chat history cleared."
        }
    }

    override fun onCleared() {
        voiceEngine.release()
        super.onCleared()
    }
}
