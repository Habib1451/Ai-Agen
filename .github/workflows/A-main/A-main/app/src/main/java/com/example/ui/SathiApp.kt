package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.components.VoiceListeningOverlay
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.CommandsScreen
import com.example.ui.screens.SettingsBottomSheet
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.SathiAiTheme
import kotlinx.coroutines.launch

@Composable
fun SathiApp(vm: SathiViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val messages by vm.messages.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val speakingMessageId by vm.speakingMessageId.collectAsStateWithLifecycle()
    val isTtsAvailable by vm.isTtsAvailable.collectAsStateWithLifecycle()
    val aiState by vm.aiState.collectAsStateWithLifecycle()
    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val flashlightOn by vm.flashlightOn.collectAsStateWithLifecycle()
    val snackbarMessage by vm.snackbarMessage.collectAsStateWithLifecycle()
    val draftInput by vm.draftInput.collectAsStateWithLifecycle()

    var showSettings by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val micPermissionDeniedMsg = stringResource(R.string.mic_permission_denied)

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.startVoiceInput()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(micPermissionDeniedMsg)
            }
        }
    }

    val startVoiceWithPermissionCheck: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            vm.startVoiceInput()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearSnackbar()
        }
    }

    SathiAiTheme(themeMode = prefs.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.statusBars,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NavigationBarItem(
                                selected = selectedTab == AppTab.CHAT,
                                onClick = { vm.selectTab(AppTab.CHAT) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == AppTab.CHAT) {
                                            Icons.Rounded.AutoAwesome
                                        } else {
                                            Icons.Outlined.AutoAwesome
                                        },
                                        contentDescription = stringResource(R.string.tab_chat)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_chat)) },
                                modifier = Modifier.testTag("nav_tab_chat")
                            )
                            NavigationBarItem(
                                selected = selectedTab == AppTab.TASKS,
                                onClick = { vm.selectTab(AppTab.TASKS) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == AppTab.TASKS) {
                                            Icons.Rounded.Checklist
                                        } else {
                                            Icons.Outlined.Checklist
                                        },
                                        contentDescription = stringResource(R.string.tab_tasks)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_tasks)) },
                                modifier = Modifier.testTag("nav_tab_tasks")
                            )
                            NavigationBarItem(
                                selected = selectedTab == AppTab.COMMANDS,
                                onClick = { vm.selectTab(AppTab.COMMANDS) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == AppTab.COMMANDS) {
                                            Icons.Rounded.Bolt
                                        } else {
                                            Icons.Outlined.Bolt
                                        },
                                        contentDescription = stringResource(R.string.tab_commands)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_commands)) },
                                modifier = Modifier.testTag("nav_tab_commands")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            Spacer(modifier = Modifier.height(16.dp))
                            NavigationRailItem(
                                selected = selectedTab == AppTab.CHAT,
                                onClick = { vm.selectTab(AppTab.CHAT) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == AppTab.CHAT) {
                                            Icons.Rounded.AutoAwesome
                                        } else {
                                            Icons.Outlined.AutoAwesome
                                        },
                                        contentDescription = stringResource(R.string.tab_chat)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_chat)) },
                                modifier = Modifier.testTag("rail_tab_chat")
                            )
                            NavigationRailItem(
                                selected = selectedTab == AppTab.TASKS,
                                onClick = { vm.selectTab(AppTab.TASKS) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == AppTab.TASKS) {
                                            Icons.Rounded.Checklist
                                        } else {
                                            Icons.Outlined.Checklist
                                        },
                                        contentDescription = stringResource(R.string.tab_tasks)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_tasks)) },
                                modifier = Modifier.testTag("rail_tab_tasks")
                            )
                            NavigationRailItem(
                                selected = selectedTab == AppTab.COMMANDS,
                                onClick = { vm.selectTab(AppTab.COMMANDS) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == AppTab.COMMANDS) {
                                            Icons.Rounded.Bolt
                                        } else {
                                            Icons.Outlined.Bolt
                                        },
                                        contentDescription = stringResource(R.string.tab_commands)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_commands)) },
                                modifier = Modifier.testTag("rail_tab_commands")
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (selectedTab) {
                            AppTab.CHAT -> ChatScreen(
                                messages = messages,
                                draftInput = draftInput,
                                aiState = aiState,
                                preferences = prefs,
                                speakingMessageId = speakingMessageId,
                                onDraftChange = vm::updateDraftInput,
                                onSendMessage = vm::sendMessage,
                                onVoiceClick = startVoiceWithPermissionCheck,
                                onRerunAction = vm::rerunAction,
                                onCopyText = vm::copyText,
                                onToggleSpeak = vm::toggleSpeakMessage,
                                onToggleAutoSpeak = { vm.setAutoSpeak(!prefs.autoSpeak) },
                                onToggleLanguage = {
                                    val next = if (prefs.voiceLanguage.startsWith("bn")) "en-US" else "bn-BD"
                                    vm.setVoiceLanguage(next)
                                },
                                onOpenSettings = { showSettings = true },
                                onRequestClearChat = { showClearConfirm = true },
                                onDismissError = vm::dismissError
                            )

                            AppTab.TASKS -> TasksScreen(
                                tasks = tasks,
                                onToggleComplete = vm::toggleTaskCompleted,
                                onDeleteTask = vm::deleteTask,
                                onAddTask = vm::addManualTask,
                                onBackToChat = { vm.selectTab(AppTab.CHAT) }
                            )

                            AppTab.COMMANDS -> CommandsScreen(
                                flashlightOn = flashlightOn,
                                onToggleFlashlight = vm::toggleFlashlightQuick,
                                onReadBattery = vm::readBatteryQuick,
                                onSendCommand = vm::sendQuickCommand,
                                onPrefillCommand = vm::prefillAndOpenChat,
                                onBackToChat = { vm.selectTab(AppTab.CHAT) }
                            )
                        }
                    }
                }
            }

            VoiceListeningOverlay(
                voiceState = voiceState,
                onStopClick = vm::stopVoiceInput,
                onDismissError = vm::clearVoiceError
            )
        }

        if (showSettings) {
            SettingsBottomSheet(
                preferences = prefs,
                isTtsAvailable = isTtsAvailable,
                isSpeechAvailable = vm.isSpeechAvailable,
                hasFlashlight = vm.hasFlashlightHardware,
                onAutoSpeakChange = vm::setAutoSpeak,
                onVoiceLanguageChange = vm::setVoiceLanguage,
                onThemeModeChange = vm::setThemeMode,
                onClearChatClick = { showClearConfirm = true },
                onDismiss = { showSettings = false }
            )
        }

        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                title = { Text(stringResource(R.string.clear_chat_confirm_title)) },
                text = { Text(stringResource(R.string.clear_chat_confirm_body)) },
                confirmButton = {
                    Button(
                        onClick = {
                            vm.clearChatHistory()
                            showClearConfirm = false
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.testTag("confirm_clear_chat_button")
                    ) {
                        Text(stringResource(R.string.action_delete))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showClearConfirm = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }
    }
}
