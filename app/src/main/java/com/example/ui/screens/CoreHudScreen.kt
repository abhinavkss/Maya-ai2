package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwipeDown
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.MayaActionType
import com.example.core.MayaCoreState
import com.example.core.MayaSettings
import com.example.core.StepExecutionReport
import com.example.ui.components.HoloGlassCard
import com.example.ui.components.HoloWaveformVisualizer
import com.example.ui.components.MayaHolographicCore
import com.example.ui.components.StatusPill
import com.example.ui.theme.HoloBorder
import com.example.ui.theme.HoloSurface
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

private data class QuickActionChip(
    val label: String,
    val icon: ImageVector,
    val action: MayaActionType,
    val target: String = "",
    val text: String = ""
)

@Composable
fun CoreHudScreen(
    coreState: MayaCoreState,
    settings: MayaSettings,
    isOnline: Boolean,
    accessibilityConnected: Boolean,
    batteryLevel: Int,
    voiceAmplitude: Float,
    partialTranscript: String,
    lastReply: String,
    lastReports: List<StepExecutionReport>,
    statusBanner: String?,
    voiceError: String?,
    isListening: Boolean,
    isSpeaking: Boolean,
    onMicClick: () -> Unit,
    onToggleContinuous: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSubmitText: (String) -> Unit,
    onQuickAction: (MayaActionType, String, String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var quickInput by remember { mutableStateOf("") }

    val quickActions = remember {
        listOf(
            QuickActionChip("YouTube", Icons.Default.PlayArrow, MayaActionType.OPEN_YOUTUBE),
            QuickActionChip("Chrome", Icons.Default.Public, MayaActionType.OPEN_APP, "Chrome"),
            QuickActionChip("WhatsApp", Icons.Outlined.ChatBubbleOutline, MayaActionType.OPEN_APP, "WhatsApp"),
            QuickActionChip("Scroll", Icons.Default.SwipeDown, MayaActionType.SCROLL_DOWN),
            QuickActionChip("Read Screen", Icons.Default.Visibility, MayaActionType.READ_SCREEN),
            QuickActionChip("Torch", Icons.Default.FlashlightOn, MayaActionType.TOGGLE_FLASHLIGHT, "toggle"),
            QuickActionChip("Wi-Fi", Icons.Default.Settings, MayaActionType.OPEN_SETTINGS, "wifi")
        )
    }

    val stateLabel = when (coreState) {
        MayaCoreState.LISTENING -> "LISTENING • SPEAK NOW"
        MayaCoreState.THINKING -> "NEURAL CORE THINKING…"
        MayaCoreState.SPEAKING -> "MAYA SPEAKING"
        MayaCoreState.WAKE_STANDBY -> "WAKE WORD READY: \"${settings.wakeWordPhrase.uppercase()}\""
        MayaCoreState.OFFLINE -> "OFFLINE • LOCAL COMMANDS ACTIVE"
        MayaCoreState.ERROR -> "SYSTEM NOTICE"
        else -> "READY • STANDING BY"
    }

    val stateColor = when (coreState) {
        MayaCoreState.LISTENING -> NeonCyan
        MayaCoreState.THINKING -> NeonPurple
        MayaCoreState.SPEAKING -> NeonMagenta
        MayaCoreState.WAKE_STANDBY -> NeonEmerald
        MayaCoreState.OFFLINE -> NeonAmber
        MayaCoreState.ERROR -> NeonRed
        else -> NeonCyan
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Top HUD Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "MAYA AI",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary
                )
                Text(
                    text = "PERSONAL NEURAL ASSISTANT",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
            }
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("settings_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Open Settings",
                    tint = TextPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Telemetry status pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                label = if (isOnline) "ONLINE" else "OFFLINE",
                dotColor = if (isOnline) NeonEmerald else NeonAmber
            )
            StatusPill(
                label = if (accessibilityConnected) "CTRL ON" else "CTRL OFF",
                dotColor = if (accessibilityConnected) NeonCyan else NeonRed,
                onClick = onOpenAccessibility,
                modifier = Modifier.testTag("accessibility_status_pill")
            )
            if (batteryLevel in 0..100) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = HoloSurface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, HoloBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryChargingFull,
                            contentDescription = "Battery level",
                            tint = NeonCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "$batteryLevel%",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // Error or status banner
        val bannerText = voiceError ?: statusBanner
        AnimatedVisibility(visible = !bannerText.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
            bannerText?.let { msg ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(top = 12.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = HoloSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, NeonAmber.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = NeonAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = onDismissBanner) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss notice",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Centerpiece 3D Anime Holographic Core
        MayaHolographicCore(
            coreState = coreState,
            voiceAmplitude = voiceAmplitude,
            coreSize = 252.dp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stateLabel,
            style = MaterialTheme.typography.labelMedium,
            color = stateColor,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Voice waveform visualizer
        HoloWaveformVisualizer(
            isActive = isListening || isSpeaking || coreState == MayaCoreState.THINKING,
            amplitude = voiceAmplitude,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 16.dp)
        )

        AnimatedVisibility(visible = partialTranscript.isNotBlank()) {
            Text(
                text = "“$partialTranscript”",
                style = MaterialTheme.typography.bodyLarge,
                color = NeonCyan,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Latest response glass HUD card
        HoloGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            borderAccent = stateColor.copy(alpha = 0.5f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MAYA RESPONSE",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
                if (isSpeaking) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onStopSpeaking)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop speaking",
                            tint = NeonMagenta,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "STOP",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonMagenta
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = lastReply,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )
            if (lastReports.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                lastReports.take(3).forEach { report ->
                    Text(
                        text = "${if (report.success) "✓" else "!"} ${report.detail}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (report.success) NeonEmerald else NeonAmber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Primary voice activation controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Continuous mode pill button
            Surface(
                shape = CircleShape,
                color = if (settings.continuousMode) NeonPurple.copy(alpha = 0.25f) else HoloSurface,
                border = BorderStroke(1.dp, if (settings.continuousMode) NeonPurple else HoloBorder),
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleContinuous)
                    .testTag("continuous_mode_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = if (settings.continuousMode) "Disable continuous mode" else "Enable continuous mode",
                        tint = if (settings.continuousMode) NeonPurple else TextSecondary
                    )
                }
            }

            // Central glowing mic button
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = if (isListening) listOf(NeonMagenta, NeonRed) else listOf(NeonCyan, NeonPurple)
                        )
                    )
                    .clickable(onClick = onMicClick)
                    .testTag("voice_mic_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = if (isListening) "Stop listening" else "Speak to MAYA",
                    tint = VoidBlack,
                    modifier = Modifier.size(34.dp)
                )
            }

            // Read current screen shortcut
            Surface(
                shape = CircleShape,
                color = HoloSurface,
                border = BorderStroke(1.dp, if (accessibilityConnected) NeonCyan.copy(alpha = 0.6f) else HoloBorder),
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .clickable { onQuickAction(MayaActionType.READ_SCREEN, "", "") }
                    .testTag("read_screen_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "Read visible screen elements",
                        tint = if (accessibilityConnected) NeonCyan else TextSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Quick command launcher row
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(quickActions) { chip ->
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onQuickAction(chip.action, chip.target, chip.text) }
                        .testTag("quick_action_${chip.label.lowercase()}"),
                    shape = RoundedCornerShape(16.dp),
                    color = HoloSurface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = chip.icon,
                            contentDescription = chip.label,
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = chip.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Quick command text box
        OutlinedTextField(
            value = quickInput,
            onValueChange = { quickInput = it },
            placeholder = {
                Text(
                    "Type command: \"YouTube open karo\"…",
                    color = TextMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .testTag("hud_command_input"),
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = HoloSurface.copy(alpha = 0.88f),
                unfocusedContainerColor = HoloSurface.copy(alpha = 0.72f),
                focusedBorderColor = NeonCyan,
                unfocusedBorderColor = HoloBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = NeonCyan
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = {
                if (quickInput.isNotBlank()) {
                    onSubmitText(quickInput)
                    quickInput = ""
                }
            }),
            trailingIcon = {
                IconButton(
                    onClick = {
                        if (quickInput.isNotBlank()) {
                            onSubmitText(quickInput)
                            quickInput = ""
                        }
                    },
                    modifier = Modifier.testTag("hud_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send command",
                        tint = if (quickInput.isNotBlank()) NeonCyan else TextMuted
                    )
                }
            }
        )

        Spacer(modifier = Modifier.height(20.dp))
    }
}
