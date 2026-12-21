package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.MayaActionType
import com.example.core.ScreenNodeSummary
import com.example.data.local.TaskLogEntity
import com.example.ui.components.HoloGlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.HoloSurface
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun ControlScreen(
    accessibilityConnected: Boolean,
    settingsEnabledHint: Boolean,
    hasMicPermission: Boolean,
    activePackage: String,
    screenNodes: List<ScreenNodeSummary>,
    taskLogs: List<TaskLogEntity>,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRefreshStatus: () -> Unit,
    onRunQuickAction: (MayaActionType, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PHONE CONTROL",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Accessibility & Android Automation",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }
                IconButton(
                    onClick = onRefreshStatus,
                    modifier = Modifier.testTag("refresh_control_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh status",
                        tint = NeonCyan
                    )
                }
            }
        }

        // Accessibility Service Permission Card
        item {
            HoloGlassCard(
                borderAccent = if (accessibilityConnected) NeonEmerald.copy(alpha = 0.6f) else NeonAmber.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AccessibilityNew,
                            contentDescription = null,
                            tint = if (accessibilityConnected) NeonEmerald else NeonAmber
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Accessibility Service",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    StatusPill(
                        label = if (accessibilityConnected) "ACTIVE" else if (settingsEnabledHint) "STARTING" else "OFF",
                        dotColor = if (accessibilityConnected) NeonEmerald else NeonAmber
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (accessibilityConnected) {
                        "MAYA can tap buttons, scroll, type text, read visible UI, and navigate Back/Home when you command her."
                    } else {
                        "Enable 'MAYA AI Screen Control' in Android Accessibility Settings to unlock screen tapping, scrolling, and typing automation."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onOpenAccessibilitySettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (accessibilityConnected) HoloSurface else NeonCyan,
                        contentColor = if (accessibilityConnected) NeonCyan else VoidBlack
                    ),
                    border = if (accessibilityConnected) BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)) else null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_accessibility_settings_button")
                ) {
                    Text(
                        text = if (accessibilityConnected) "Manage Accessibility Settings" else "Enable Accessibility Service",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Microphone permission card
        item {
            HoloGlassCard(borderAccent = if (hasMicPermission) NeonCyan.copy(alpha = 0.5f) else NeonPurple.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = if (hasMicPermission) NeonCyan else NeonPurple
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Microphone Access",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    StatusPill(
                        label = if (hasMicPermission) "GRANTED" else "NEEDED",
                        dotColor = if (hasMicPermission) NeonEmerald else NeonRed
                    )
                }
                if (!hasMicPermission) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onRequestMicPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = VoidBlack),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grant_mic_permission_button")
                    ) {
                        Text("Grant Microphone Permission")
                    }
                }
            }
        }

        // Direct Screen Action Pad
        item {
            HoloGlassCard(borderAccent = NeonCyan.copy(alpha = 0.4f)) {
                Text(
                    text = "DIRECT ACTION CONTROLS",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionTile("Back", Icons.AutoMirrored.Filled.ArrowBack, Modifier.weight(1f)) {
                        onRunQuickAction(MayaActionType.NAV_BACK, "", "")
                    }
                    ActionTile("Home", Icons.Default.Home, Modifier.weight(1f)) {
                        onRunQuickAction(MayaActionType.NAV_HOME, "", "")
                    }
                    ActionTile("Recents", Icons.Default.Apps, Modifier.weight(1f)) {
                        onRunQuickAction(MayaActionType.NAV_RECENTS, "", "")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionTile("Scroll Up", Icons.Default.KeyboardArrowUp, Modifier.weight(1f)) {
                        onRunQuickAction(MayaActionType.SCROLL_UP, "", "")
                    }
                    ActionTile("Scroll Dn", Icons.Default.KeyboardArrowDown, Modifier.weight(1f)) {
                        onRunQuickAction(MayaActionType.SCROLL_DOWN, "", "")
                    }
                    ActionTile("Notifs", Icons.Default.Notifications, Modifier.weight(1f)) {
                        onRunQuickAction(MayaActionType.OPEN_NOTIFICATIONS, "", "")
                    }
                }
            }
        }

        // Security Guard disclosure card
        item {
            HoloGlassCard(borderAccent = NeonPurple.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = null,
                        tint = NeonPurple
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Safety & Privacy Guard",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Payments, UPI transfers, deletions, uninstalls, OTPs, and security settings ALWAYS pause for your explicit confirmation. MAYA never silently records or monitors you.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // Live Screen Reader Snapshot
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Visibility,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "VISIBLE SCREEN ELEMENTS",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan
                    )
                }
                if (activePackage.isNotBlank()) {
                    Text(
                        text = activePackage.substringAfterLast('.'),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }

        if (screenNodes.isEmpty()) {
            item {
                Text(
                    text = if (accessibilityConnected) {
                        "No captured elements yet. Switch to another app or tap Refresh."
                    } else {
                        "Enable Accessibility Service above to inspect visible UI elements."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
        } else {
            items(screenNodes.take(10)) { node ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HoloSurface.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.TouchApp,
                            contentDescription = null,
                            tint = if (node.isClickable) NeonCyan else TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = node.displayLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (node.isEditable) {
                            Text("INPUT", style = MaterialTheme.typography.labelSmall, color = NeonPurple)
                        } else if (node.isClickable) {
                            Text("TAP", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                        }
                    }
                }
            }
        }

        // Automation Task Log
        if (taskLogs.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "RECENT AUTOMATION LOG",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonPurple
                )
            }
            items(taskLogs.take(10), key = { it.id }) { log ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HoloSurface.copy(alpha = 0.76f),
                    border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (log.status == "DONE") Icons.Default.CheckCircle else Icons.Default.Warning,
                            contentDescription = log.status,
                            tint = when (log.status) {
                                "DONE" -> NeonEmerald
                                "CANCELLED" -> TextMuted
                                else -> NeonAmber
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.command,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = log.stepsSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionTile(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("control_tile_${label.lowercase().replace(' ', '_')}"),
        shape = RoundedCornerShape(14.dp),
        color = HoloSurface,
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = NeonCyan,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}
