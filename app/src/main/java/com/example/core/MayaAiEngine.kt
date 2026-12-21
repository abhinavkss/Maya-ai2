package com.example.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.local.ChatMessageEntity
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

private const val TAG = "MayaAiEngine"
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
    "deadline exceeded"
)

class MayaAiEngine(private val context: Context) {

    private val actionStepSchema = Schema.obj(
        properties = mapOf(
            "actionType" to Schema.enumeration(
                values = MayaActionType.entries.map { it.name },
                description = "Android action to perform"
            ),
            "target" to Schema.string(
                description = "App name, button text, setting name, phone number, or memory title"
            ),
            "text" to Schema.string(
                description = "Search query, text to type, alarm label, or memory content"
            )
        ),
        optionalProperties = listOf("target", "text")
    )

    private val planResponseSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(
                description = "MAYA's friendly, concise, intelligent reply in Hindi, Hinglish, or English matching the user."
            ),
            "language" to Schema.enumeration(
                values = listOf("hindi", "hinglish", "english"),
                description = "Language used in replyText"
            ),
            "requiresConfirmation" to Schema.boolean(
                description = "True for payments, UPI, money transfer, purchases, deletions, uninstalls, passwords, OTPs, or security changes."
            ),
            "confirmationReason" to Schema.string(
                description = "Short explanation shown before executing sensitive actions."
            ),
            "steps" to Schema.array(
                items = actionStepSchema,
                description = "Ordered list of Android automation steps to execute. Empty or [NONE] for pure Q&A."
            )
        ),
        optionalProperties = listOf("confirmationReason")
    )

    private fun mayaSystemPrompt() = content {
        text(
            """
            You are MAYA, a futuristic, warm, ultra-intelligent female personal AI Android assistant inspired by JARVIS.
            PERSONALITY:
            - Friendly, calm, confident, concise, and helpful.
            - Fluent in Hindi, Hinglish (Roman Hindi + English), and English. Always mirror the user's language preference.
            - When the user asks coding or technical questions, write clean, accurate explanations and code.
            - When the user asks to perform phone actions (open apps, search YouTube, search web, scroll, tap button, type text, go back/home, read screen, flashlight, volume, alarm, timer, dialer, camera, battery, remember a note/task), output concrete executable steps.
            - SECURITY RULE: If a command involves payments, UPI, banking, buying, sending money, deleting/uninstalling data, OTP/passwords, or changing security settings, set requiresConfirmation=true and clearly explain why.
            - Never invent fake system capabilities or pretend an action was done if no step exists.
            """.trimIndent()
        )
    }

    private fun createPlannerConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = planResponseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createChatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPlannerModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createPlannerConfig(ThinkingLevel.LOW),
            systemInstruction = mayaSystemPrompt()
        )
    }

    private val fallbackPlannerModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createPlannerConfig(ThinkingLevel.MINIMAL),
            systemInstruction = mayaSystemPrompt()
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createChatConfig(ThinkingLevel.LOW),
            systemInstruction = mayaSystemPrompt()
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createChatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = mayaSystemPrompt()
        )
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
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
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun planCommand(
        userMessage: String,
        settings: MayaSettings,
        memoryContext: String,
        screenSummary: String,
        recentHistory: List<ChatMessageEntity>
    ): MayaPlanResult {
        if (!isNetworkAvailable()) {
            return processOfflineCommand(userMessage, settings)
        }

        val prompt = buildString {
            appendLine("USER NAME: ${settings.userName}")
            appendLine("LANGUAGE PREFERENCE: ${settings.languageMode.label}")
            appendLine("LOCAL TIME: ${SimpleDateFormat("EEE, dd MMM yyyy HH:mm", Locale.getDefault()).format(Date())}")
            appendLine("LONG-TERM MEMORY:\n$memoryContext")
            appendLine("CURRENT SCREEN CONTEXT:\n$screenSummary")
            if (recentHistory.isNotEmpty()) {
                appendLine("RECENT CHAT:")
                recentHistory.takeLast(8).forEach { msg ->
                    appendLine("${msg.role.uppercase()}: ${msg.content.take(260)}")
                }
            }
            appendLine("USER COMMAND: $userMessage")
            appendLine("Respond with valid JSON following the schema.")
        }

        val jsonRaw = runWithFallback(primaryPlannerModel, fallbackPlannerModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonRaw.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }

        val json = JSONObject(jsonRaw)
        val reply = json.optString("replyText").ifBlank { "Done, ${settings.userName}." }
        val lang = json.optString("language", "hinglish")
        var needsConfirm = json.optBoolean("requiresConfirmation", false)
        var confirmReason = json.optString("confirmationReason", "")

        val stepsArray = json.optJSONArray("steps")
        val steps = mutableListOf<MayaActionStep>()
        if (stepsArray != null) {
            for (i in 0 until stepsArray.length()) {
                val obj = stepsArray.optJSONObject(i) ?: continue
                val typeName = obj.optString("actionType", "NONE")
                val actionType = MayaActionType.entries.firstOrNull { it.name == typeName }
                    ?: MayaActionType.NONE
                if (actionType == MayaActionType.NONE || actionType == MayaActionType.SPEAK_ONLY) continue
                steps.add(
                    MayaActionStep(
                        actionType = actionType,
                        target = obj.optString("target", ""),
                        text = obj.optString("text", "")
                    )
                )
            }
        }

        // Enforce local safety guard regardless of model output
        if (settings.confirmSensitiveActions && steps.isNotEmpty() && containsSensitiveKeyword(userMessage)) {
            needsConfirm = true
            if (confirmReason.isBlank()) {
                confirmReason = "This action may affect payments, data, or security settings. Please confirm before MAYA proceeds."
            }
        }

        return MayaPlanResult(
            replyText = reply,
            language = lang,
            requiresConfirmation = needsConfirm,
            confirmationReason = confirmReason,
            steps = steps,
            isOffline = false
        )
    }

    suspend fun streamConversationReply(
        userMessage: String,
        historyEntities: List<ChatMessageEntity>,
        settings: MayaSettings,
        memoryContext: String,
        onPartialText: (String) -> Unit
    ): String {
        val chatHistory: List<Content> = buildList {
            add(
                content("user") {
                    text("Context: User name is ${settings.userName}. Preferred language: ${settings.languageMode.label}. Memories:\n$memoryContext")
                }
            )
            add(content("model") { text("Understood! I'm MAYA, ready to assist.") })
            historyEntities.takeLast(12).forEach { msg ->
                if (msg.role == "user" || msg.role == "model") {
                    add(content(msg.role) { text(msg.content) })
                }
            }
        }

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    fun processOfflineCommand(rawCommand: String, settings: MayaSettings): MayaPlanResult {
        val lower = rawCommand.trim().lowercase()
        val name = settings.userName
        val sensitive = settings.confirmSensitiveActions && containsSensitiveKeyword(lower)

        val steps = mutableListOf<MayaActionStep>()
        val reply: String

        when {
            lower.contains("youtube") && (lower.contains("search") || lower.contains("play") || lower.contains("khoj") || lower.contains("chalao") || lower.contains("dikhao")) -> {
                val query = rawCommand
                    .replace(Regex("(?i)\\b(maya|youtube|par|pe|on|open|search|play|karo|chalao|dikhao|khojo|find|video|videos)\\b"), "")
                    .trim()
                steps.add(MayaActionStep(MayaActionType.SEARCH_YOUTUBE, text = query.ifBlank { "music" }))
                reply = "Offline mode mein YouTube par '${query.ifBlank { "music" }}' search kar rahi hoon, $name."
            }
            lower.contains("youtube") -> {
                steps.add(MayaActionStep(MayaActionType.OPEN_YOUTUBE))
                reply = "YouTube open kar rahi hoon, $name."
            }
            lower.contains("chrome") || lower.contains("browser") -> {
                steps.add(MayaActionStep(MayaActionType.OPEN_APP, target = "Chrome"))
                reply = "Chrome open kar rahi hoon, $name."
            }
            lower.contains("whatsapp") -> {
                steps.add(MayaActionStep(MayaActionType.OPEN_APP, target = "WhatsApp"))
                reply = "WhatsApp open kar rahi hoon, $name."
            }
            lower.contains("instagram") || lower.contains("insta") -> {
                steps.add(MayaActionStep(MayaActionType.OPEN_APP, target = "Instagram"))
                reply = "Instagram open kar rahi hoon."
            }
            lower.contains("spotify") -> {
                steps.add(MayaActionStep(MayaActionType.OPEN_APP, target = "Spotify"))
                reply = "Spotify open kar rahi hoon."
            }
            lower.contains("camera") -> {
                steps.add(MayaActionStep(MayaActionType.OPEN_CAMERA))
                reply = "Camera open kar rahi hoon."
            }
            lower.contains("setting") -> {
                val target = when {
                    "wifi" in lower -> "wifi"
                    "bluetooth" in lower -> "bluetooth"
                    "accessibility" in lower -> "accessibility"
                    "display" in lower -> "display"
                    else -> ""
                }
                steps.add(MayaActionStep(MayaActionType.OPEN_SETTINGS, target = target))
                reply = "Android Settings open kar rahi hoon."
            }
            lower.contains("scroll up") || lower.contains("upar scroll") || lower.contains("upar jao") -> {
                steps.add(MayaActionStep(MayaActionType.SCROLL_UP))
                reply = "Screen upar scroll kar rahi hoon."
            }
            lower.contains("scroll") || lower.contains("neeche") || lower.contains("niche") -> {
                steps.add(MayaActionStep(MayaActionType.SCROLL_DOWN))
                reply = "Screen scroll kar rahi hoon."
            }
            lower.contains("back") || lower.contains("peeche") || lower.contains("piche") -> {
                steps.add(MayaActionStep(MayaActionType.NAV_BACK))
                reply = "Back ja rahi hoon."
            }
            lower.contains("home") -> {
                steps.add(MayaActionStep(MayaActionType.NAV_HOME))
                reply = "Home screen par ja rahi hoon."
            }
            lower.contains("recent") -> {
                steps.add(MayaActionStep(MayaActionType.NAV_RECENTS))
                reply = "Recent apps open kar rahi hoon."
            }
            lower.contains("notification") -> {
                steps.add(MayaActionStep(MayaActionType.OPEN_NOTIFICATIONS))
                reply = "Notifications open kar rahi hoon."
            }
            lower.contains("read screen") || lower.contains("screen padho") || lower.contains("kya hai screen") -> {
                steps.add(MayaActionStep(MayaActionType.READ_SCREEN))
                reply = "Screen read kar rahi hoon, $name."
            }
            lower.contains("flashlight") || lower.contains("torch") || lower.contains("light") -> {
                val mode = if ("off" in lower || "band" in lower) "off" else if ("on" in lower || "chalu" in lower || "jala" in lower) "on" else "toggle"
                steps.add(MayaActionStep(MayaActionType.TOGGLE_FLASHLIGHT, target = mode))
                reply = "Flashlight update kar rahi hoon."
            }
            lower.contains("volume") || lower.contains("awaz") || lower.contains("mute") -> {
                val dir = when {
                    "up" in lower || "badha" in lower || "increase" in lower -> "up"
                    "down" in lower || "kam" in lower || "decrease" in lower -> "down"
                    "mute" in lower || "silent" in lower -> "mute"
                    else -> "show"
                }
                steps.add(MayaActionStep(MayaActionType.ADJUST_VOLUME, target = dir))
                reply = "Volume adjust kar rahi hoon."
            }
            lower.contains("battery") -> {
                steps.add(MayaActionStep(MayaActionType.BATTERY_STATUS))
                reply = "Battery level check kar rahi hoon."
            }
            lower.contains("time") || lower.contains("samay") || lower.contains("baje") -> {
                val now = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                reply = "Abhi samay $now ho raha hai, $name."
            }
            lower.contains("date") || lower.contains("tarikh") || lower.contains("aaj") -> {
                val today = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date())
                reply = "Aaj $today hai, $name."
            }
            lower.contains("click") || lower.contains("tap") -> {
                val target = rawCommand
                    .replace(Regex("(?i)\\b(maya|click|tap|on|button|par|pe|karo|is)\\b"), "")
                    .trim()
                if (target.isNotBlank()) {
                    steps.add(MayaActionStep(MayaActionType.CLICK_TEXT, target = target))
                    reply = "'$target' par tap karne ki koshish kar rahi hoon."
                } else {
                    reply = "Kaunse button par tap karna hai? Kripya button ka naam batayein."
                }
            }
            lower.contains("type ") || lower.contains("likho") -> {
                val payload = rawCommand
                    .replace(Regex("(?i)\\b(maya|type|likho|enter|in|field|mein)\\b"), "")
                    .trim()
                if (payload.isNotBlank()) {
                    steps.add(MayaActionStep(MayaActionType.TYPE_TEXT, text = payload))
                    reply = "'$payload' type kar rahi hoon."
                } else {
                    reply = "Kya type karna hai, $name?"
                }
            }
            lower.contains("open ") || lower.contains("kholo") -> {
                val app = rawCommand
                    .replace(Regex("(?i)\\b(maya|open|kholo|karo|launch|app)\\b"), "")
                    .trim()
                if (app.isNotBlank()) {
                    steps.add(MayaActionStep(MayaActionType.OPEN_APP, target = app))
                    reply = "$app open kar rahi hoon."
                } else {
                    reply = "Kaunsa app open karoon, $name?"
                }
            }
            lower.contains("remember") || lower.contains("yaad rakh") -> {
                val note = rawCommand.replace(Regex("(?i)\\b(maya|remember|that|yaad|rakho|rakhna|karo)\\b"), "").trim()
                steps.add(MayaActionStep(MayaActionType.SAVE_MEMORY, target = "Note", text = note))
                reply = "Maine yeh offline memory mein save kar liya hai, $name."
            }
            lower.contains("task") || lower.contains("remind") -> {
                val note = rawCommand.replace(Regex("(?i)\\b(maya|add|task|remind|me|to|yaad|dilana)\\b"), "").trim()
                steps.add(MayaActionStep(MayaActionType.SAVE_TASK, target = note.take(40), text = note))
                reply = "Task offline list mein add kar diya hai."
            }
            else -> {
                reply = "Main abhi offline hoon, $name. Local commands jaise open app, scroll, back/home, flashlight, battery aur memory kaam karenge. Complex AI sawalon ke liye internet connect karein."
            }
        }

        return MayaPlanResult(
            replyText = reply,
            language = "hinglish",
            requiresConfirmation = sensitive && steps.isNotEmpty(),
            confirmationReason = if (sensitive) "Sensitive action detected. Please confirm before executing." else "",
            steps = steps,
            isOffline = true
        )
    }
}
