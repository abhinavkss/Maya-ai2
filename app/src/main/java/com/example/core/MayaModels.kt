package com.example.core

enum class MayaCoreState {
    IDLE,
    LISTENING,
    WAKE_STANDBY,
    THINKING,
    SPEAKING,
    EXECUTING,
    OFFLINE,
    ERROR
}

enum class MayaLanguageMode(val label: String, val localeTag: String) {
    AUTO("Auto (Hi / En)", "en-IN"),
    HINGLISH("Hinglish", "en-IN"),
    HINDI("हिंदी (Hindi)", "hi-IN"),
    ENGLISH("English", "en-US")
}

enum class MayaNavTab(val label: String) {
    CORE("Core"),
    CHAT("Chat"),
    CONTROL("Control"),
    MEMORY("Memory")
}

enum class MayaActionType {
    NONE,
    OPEN_APP,
    OPEN_YOUTUBE,
    SEARCH_YOUTUBE,
    SEARCH_WEB,
    OPEN_URL,
    OPEN_SETTINGS,
    SCROLL_DOWN,
    SCROLL_UP,
    CLICK_TEXT,
    TYPE_TEXT,
    NAV_BACK,
    NAV_HOME,
    NAV_RECENTS,
    OPEN_NOTIFICATIONS,
    READ_SCREEN,
    TOGGLE_FLASHLIGHT,
    ADJUST_VOLUME,
    SET_ALARM,
    SET_TIMER,
    OPEN_DIALER,
    OPEN_CAMERA,
    BATTERY_STATUS,
    SAVE_MEMORY,
    SAVE_TASK,
    SPEAK_ONLY
}

data class MayaActionStep(
    val actionType: MayaActionType,
    val target: String = "",
    val text: String = "",
    val delayMs: Long = 350L
)

data class MayaPlanResult(
    val replyText: String,
    val language: String = "hinglish",
    val requiresConfirmation: Boolean = false,
    val confirmationReason: String = "",
    val steps: List<MayaActionStep> = emptyList(),
    val isOffline: Boolean = false
)

data class ScreenNodeSummary(
    val text: String,
    val contentDescription: String,
    val className: String,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val centerX: Int,
    val centerY: Int
) {
    val displayLabel: String
        get() = text.ifBlank { contentDescription }.ifBlank { className.substringAfterLast('.') }
}

data class StepExecutionReport(
    val step: MayaActionStep,
    val success: Boolean,
    val detail: String,
    val needsAccessibilityPermission: Boolean = false
)

data class MayaSettings(
    val userName: String = "Boss",
    val languageMode: MayaLanguageMode = MayaLanguageMode.AUTO,
    val wakeWordEnabled: Boolean = false,
    val wakeWordPhrase: String = "maya",
    val continuousMode: Boolean = false,
    val autoSpeakReplies: Boolean = true,
    val confirmSensitiveActions: Boolean = true,
    val voicePitch: Float = 1.12f,
    val voiceRate: Float = 1.0f
)

data class PendingConfirmation(
    val originalCommand: String,
    val plan: MayaPlanResult
)

val SENSITIVE_KEYWORDS = listOf(
    "pay", "payment", "upi", "gpay", "phonepe", "paytm", "bank", "transfer",
    "send money", "buy", "purchase", "order", "checkout", "card", "otp",
    "password", "pin", "delete", "uninstall", "remove", "erase", "factory reset",
    "format", "wipe", "disable security", "permission", "account delete",
    "paisa", "paise", "bhugtan", "bhejo", "khareed", "hatao", "mita"
)

fun containsSensitiveKeyword(text: String): Boolean {
    val lower = text.lowercase()
    return SENSITIVE_KEYWORDS.any { keyword -> lower.contains(keyword) }
}
