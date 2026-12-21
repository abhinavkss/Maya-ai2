package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.MayaLanguageMode
import com.example.core.MayaSettings
import com.example.ui.components.HoloGlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.HoloBorder
import com.example.ui.theme.HoloSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun SettingsScreen(
    settings: MayaSettings,
    selectedVoiceName: String,
    hasMicPermission: Boolean,
    onUpdateSettings: ((MayaSettings) -> MayaSettings) -> Unit,
    onRequestMicPermission: () -> Unit,
    onTestVoice: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = NeonCyan
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "MAYA SETTINGS",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Voice • Wake Word • AI Engine • Safety",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }
            }
        }

        // AI Engine Status (Firebase AI Logic — no API key needed)
        item {
            HoloGlassCard(borderAccent = NeonEmerald.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NeonCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Gemini AI Engine", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    StatusPill(label = "CONNECTED", dotColor = NeonEmerald)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Powered securely by Firebase AI Logic with App Check attestation. No manual API key is needed—just start talking to MAYA online, or use local device commands offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // Identity & Language
        item {
            HoloGlassCard(borderAccent = NeonCyan.copy(alpha = 0.4f)) {
                Text("PERSONALITY & LANGUAGE", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = settings.userName,
                    onValueChange = { value -> onUpdateSettings { it.copy(userName = value.ifBlank { "Boss" }) } },
                    label = { Text("What should MAYA call you?") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_username_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = HoloBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text("Language Mode", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MayaLanguageMode.entries.take(2).forEach { mode ->
                        FilterChip(
                            selected = settings.languageMode == mode,
                            onClick = { onUpdateSettings { it.copy(languageMode = mode) } },
                            label = { Text(mode.label) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                                selectedLabelColor = NeonCyan,
                                containerColor = HoloSurface,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MayaLanguageMode.entries.drop(2).forEach { mode ->
                        FilterChip(
                            selected = settings.languageMode == mode,
                            onClick = { onUpdateSettings { it.copy(languageMode = mode) } },
                            label = { Text(mode.label) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                                selectedLabelColor = NeonCyan,
                                containerColor = HoloSurface,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
            }
        }

        // Female Voice Tuning
        item {
            HoloGlassCard(borderAccent = NeonPurple.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = NeonPurple)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Female Voice & Speech", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Active voice: $selectedVoiceName",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                ToggleRow(
                    title = "Auto-Speak Replies",
                    subtitle = "MAYA reads answers aloud automatically",
                    checked = settings.autoSpeakReplies,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(autoSpeakReplies = enabled) } }
                )
                Spacer(modifier = Modifier.height(8.dp))
                ToggleRow(
                    title = "Continuous Conversation",
                    subtitle = "Automatically listen again after MAYA speaks",
                    checked = settings.continuousMode,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(continuousMode = enabled) } }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Voice Pitch: ${String.format("%.2f", settings.voicePitch)}x",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
                Slider(
                    value = settings.voicePitch,
                    onValueChange = { v -> onUpdateSettings { it.copy(voicePitch = v) } },
                    valueRange = 0.8f..1.4f,
                    colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan)
                )
                Text(
                    text = "Speech Speed: ${String.format("%.2f", settings.voiceRate)}x",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary
                )
                Slider(
                    value = settings.voiceRate,
                    onValueChange = { v -> onUpdateSettings { it.copy(voiceRate = v) } },
                    valueRange = 0.75f..1.35f,
                    colors = SliderDefaults.colors(thumbColor = NeonPurple, activeTrackColor = NeonPurple)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onTestVoice,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = VoidBlack),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_voice_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Test MAYA Voice")
                }
            }
        }

        // Custom Wake Word Detection
        item {
            HoloGlassCard(borderAccent = NeonEmerald.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Hearing, contentDescription = null, tint = NeonEmerald)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Wake Word Detection", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(6.dp))
                ToggleRow(
                    title = "Enable Hands-Free Wake Word",
                    subtitle = if (hasMicPermission) "Listens in foreground while app is open" else "Microphone permission required",
                    checked = settings.wakeWordEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !hasMicPermission) {
                            onRequestMicPermission()
                        } else {
                            onUpdateSettings { it.copy(wakeWordEnabled = enabled) }
                        }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.wakeWordPhrase,
                    onValueChange = { value -> onUpdateSettings { it.copy(wakeWordPhrase = value.lowercase().ifBlank { "maya" }) } },
                    label = { Text("Custom wake word phrase") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_wake_word_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonEmerald,
                        unfocusedBorderColor = HoloBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            }
        }

        // Safety Controls
        item {
            HoloGlassCard(borderAccent = NeonCyan.copy(alpha = 0.4f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = NeonCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Security & Confirmation", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(8.dp))
                ToggleRow(
                    title = "Confirm Sensitive Actions",
                    subtitle = "Always ask before payments, UPI, deletes, OTPs, or security edits",
                    checked = settings.confirmSensitiveActions,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(confirmSensitiveActions = enabled) } }
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = NeonCyan,
                uncheckedTrackColor = HoloBorder
            )
        )
    }
}
