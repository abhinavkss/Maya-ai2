package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.MayaNavTab
import com.example.core.PendingConfirmation
import com.example.core.configureAppCheck
import com.example.ui.MayaViewModel
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ControlScreen
import com.example.ui.screens.CoreHudScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.HoloSurface
import com.example.ui.theme.MayaAiTheme
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            MayaAiTheme {
                MayaAppRoot()
            }
        }
    }
}

@Composable
private fun MayaAppRoot(viewModel: MayaViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
    val coreState by viewModel.coreState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val batteryLevel by viewModel.batteryLevel.collectAsStateWithLifecycle()
    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val settingsEnabledHint by viewModel.settingsEnabledHint.collectAsStateWithLifecycle()
    val activePackage by viewModel.activePackage.collectAsStateWithLifecycle()
    val screenNodes by viewModel.screenNodes.collectAsStateWithLifecycle()
    val hasMicPermission by viewModel.hasMicPermission.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
    val voiceAmplitude by viewModel.voiceAmplitude.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val selectedVoiceName by viewModel.selectedVoiceName.collectAsStateWithLifecycle()
    val lastReply by viewModel.lastReply.collectAsStateWithLifecycle()
    val lastReports by viewModel.lastReports.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val streamingText by viewModel.streamingText.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val taskLogs by viewModel.taskLogs.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setMicPermissionGranted(granted)
        if (granted) {
            viewModel.toggleMicListening()
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* handled gracefully */ }

    LaunchedEffect(Unit) {
        val micGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.setMicPermissionGranted(micGranted)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifGranted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!notifGranted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val triggerMic = {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.setMicPermissionGranted(true)
            viewModel.toggleMicListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(VoidBlack)) {
        // Futuristic dark nebula HUD backdrop image
        Image(
            painter = painterResource(id = R.drawable.maya_hud_backdrop_1797841594581),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.72f,
            modifier = Modifier.fillMaxSize()
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            val contentSlot: @Composable (Modifier) -> Unit = { contentMod ->
                AnimatedContent(
                    targetState = if (showSettings) "SETTINGS" else selectedTab.name,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "maya_screen_transition",
                    modifier = contentMod
                ) { route ->
                    when (route) {
                        "SETTINGS" -> SettingsScreen(
                            settings = settings,
                            selectedVoiceName = selectedVoiceName,
                            hasMicPermission = hasMicPermission,
                            onUpdateSettings = { viewModel.updateSettings(it) },
                            onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            onTestVoice = { viewModel.testVoice() },
                            onBack = { viewModel.closeSettings() }
                        )
                        MayaNavTab.CORE.name -> CoreHudScreen(
                            coreState = coreState,
                            settings = settings,
                            isOnline = isOnline,
                            accessibilityConnected = accessibilityConnected,
                            batteryLevel = batteryLevel,
                            voiceAmplitude = voiceAmplitude,
                            partialTranscript = partialTranscript,
                            lastReply = lastReply,
                            lastReports = lastReports,
                            statusBanner = statusBanner,
                            voiceError = voiceError,
                            isListening = isListening,
                            isSpeaking = isSpeaking,
                            onMicClick = triggerMic,
                            onToggleContinuous = {
                                if (!hasMicPermission) {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                                viewModel.toggleContinuousMode()
                            },
                            onStopSpeaking = { viewModel.stopSpeaking() },
                            onSubmitText = { viewModel.submitUserInput(it, forcePlanner = true) },
                            onQuickAction = { action, target, text ->
                                viewModel.runQuickAction(action, target, text)
                            },
                            onOpenSettings = { viewModel.openSettings() },
                            onOpenAccessibility = { viewModel.openAccessibilitySettings() },
                            onDismissBanner = { viewModel.dismissBanner() }
                        )
                        MayaNavTab.CHAT.name -> ChatScreen(
                            messages = messages,
                            streamingText = streamingText,
                            isProcessing = isProcessing,
                            isListening = isListening,
                            onSendMessage = { viewModel.submitUserInput(it, forcePlanner = false) },
                            onMicClick = triggerMic,
                            onSpeakMessage = { viewModel.speakMessage(it) },
                            onClearChat = { viewModel.clearChatHistory() }
                        )
                        MayaNavTab.CONTROL.name -> ControlScreen(
                            accessibilityConnected = accessibilityConnected,
                            settingsEnabledHint = settingsEnabledHint,
                            hasMicPermission = hasMicPermission,
                            activePackage = activePackage,
                            screenNodes = screenNodes,
                            taskLogs = taskLogs,
                            onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                            onRequestMicPermission = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            onRefreshStatus = { viewModel.refreshSystemStatus() },
                            onRunQuickAction = { action, target, text ->
                                viewModel.runQuickAction(action, target, text)
                            }
                        )
                        MayaNavTab.MEMORY.name -> MemoryScreen(
                            memories = memories,
                            messageCount = messages.size,
                            onAddMemory = { cat, title, content -> viewModel.addMemory(cat, title, content) },
                            onToggleTask = { viewModel.toggleTask(it) },
                            onDeleteMemory = { viewModel.deleteMemory(it) },
                            onClearAll = { viewModel.clearAllMemory() }
                        )
                    }
                }
            }

            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    if (!showSettings) {
                        NavigationRail(
                            containerColor = DeepNavy.copy(alpha = 0.88f),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.height(16.dp))
                            MayaNavTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = { NavTabIcon(tab, selected) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = NeonCyan,
                                        selectedTextColor = NeonCyan,
                                        indicatorColor = NeonCyan.copy(alpha = 0.16f),
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                    contentSlot(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (!showSettings) {
                            NavigationBar(
                                containerColor = DeepNavy.copy(alpha = 0.92f),
                                tonalElevation = 0.dp
                            ) {
                                MayaNavTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = { NavTabIcon(tab, selected) },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = NeonCyan,
                                            selectedTextColor = NeonCyan,
                                            indicatorColor = NeonCyan.copy(alpha = 0.16f),
                                            unselectedIconColor = TextMuted,
                                            unselectedTextColor = TextMuted
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    contentSlot(Modifier.fillMaxSize().padding(innerPadding))
                }
            }
        }
    }

    pendingConfirmation?.let { pending ->
        SensitiveConfirmationDialog(
            pending = pending,
            onConfirm = { viewModel.confirmPendingAction() },
            onCancel = { viewModel.cancelPendingAction() }
        )
    }
}

@Composable
private fun NavTabIcon(tab: MayaNavTab, selected: Boolean) {
    val icon = when (tab) {
        MayaNavTab.CORE -> Icons.Default.GraphicEq
        MayaNavTab.CHAT -> if (selected) Icons.Default.ChatBubble else Icons.Outlined.ChatBubbleOutline
        MayaNavTab.CONTROL -> if (selected) Icons.Default.TouchApp else Icons.Outlined.TouchApp
        MayaNavTab.MEMORY -> if (selected) Icons.Default.Memory else Icons.Outlined.Memory
    }
    Icon(imageVector = icon, contentDescription = tab.label)
}

@Composable
private fun SensitiveConfirmationDialog(
    pending: PendingConfirmation,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = HoloSurface,
        icon = {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = "Security confirmation",
                tint = NeonAmber,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "Confirmation Required",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = pending.plan.confirmationReason.ifBlank {
                        "This command performs a sensitive action. Please confirm before MAYA continues."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Text(
                    text = "Planned steps:",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonCyan
                )
                pending.plan.steps.forEachIndexed { idx, step ->
                    Text(
                        text = "${idx + 1}. ${step.actionType.name} ${step.target} ${step.text}".trim(),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = NeonAmber, contentColor = VoidBlack),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("confirm_sensitive_action_button")
            ) {
                Text("Proceed")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("cancel_sensitive_action_button")
            ) {
                Text("Cancel", color = NeonPurple)
            }
        }
    )
}
