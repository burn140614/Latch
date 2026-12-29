package com.burn140614.latch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.burn140614.latch.BuildConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(state: UiState, vm: LatchViewModel) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = vm::closeSettings,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.surface,
        contentColor = colors.onSurface,
        scrimColor = colors.scrim.copy(alpha = 0.42f),
        dragHandle = { OneUiDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp, bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface
            )

            OneUiCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LatchMark(size = 46.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Latch",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            val update = state.update
            if (update != null) {
                OneUiCard(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.primaryContainer
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = "Latch ${update.versionName} is available",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onPrimaryContainer
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Install the new version. Your settings stay.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                        if (state.updateDownloading) {
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { state.updateProgress / 100f },
                                color = colors.primary,
                                trackColor = colors.onPrimaryContainer.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Downloading… ${state.updateProgress}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onPrimaryContainer
                            )
                        }
                        state.updateError?.let { error ->
                            Spacer(Modifier.height(9.dp))
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.error
                            )
                        }
                        state.updateInstallMessage?.let { message ->
                            Spacer(Modifier.height(9.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.latchSuccess
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        OneUiPrimaryButton(
                            text = when {
                                state.updateDownloading -> "Downloading…"
                                state.updateInstallMessage?.startsWith("Installer opened") == true -> "Open installer again"
                                else -> "Download and install"
                            },
                            onClick = vm::downloadAndInstallUpdate,
                            enabled = !state.updateDownloading,
                            loading = state.updateDownloading,
                            height = 50.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                OneUiCard(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        onClick = { vm.checkForUpdates() },
                        enabled = state.updateCheck != UpdateCheckState.CHECKING,
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val statusText = when (state.updateCheck) {
                                UpdateCheckState.CHECKING -> "Checking…"
                                UpdateCheckState.UP_TO_DATE -> "You're up to date."
                                UpdateCheckState.ERROR -> state.updateError ?: "Could not check for updates."
                                else -> null
                            }
                            val statusColor = when (state.updateCheck) {
                                UpdateCheckState.UP_TO_DATE -> colors.latchSuccess
                                UpdateCheckState.ERROR -> colors.error
                                else -> colors.onSurfaceVariant
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Check for updates",
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                                    color = colors.onSurface
                                )
                                if (statusText != null) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = statusColor
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            if (state.updateCheck == UpdateCheckState.CHECKING) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = colors.primary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Check",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.primary
                                )
                            }
                        }
                    }
                }
            }

            AutoCheckCard(state = state, vm = vm)

            OneUiPrimaryButton(
                text = "Done",
                onClick = vm::closeSettings,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AutoCheckCard(state: UiState, vm: LatchViewModel) {
    val colors = MaterialTheme.colorScheme
    OneUiCard(modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = { vm.setAutoCheckUpdates(!state.autoCheckUpdates) },
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    role = Role.Switch
                    stateDescription = if (state.autoCheckUpdates) "On" else "Off"
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Check for updates on start",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                OneUiSwitch(checked = state.autoCheckUpdates, onCheckedChange = null)
            }
        }
    }
}

@Composable
fun UpdateDialog(state: UiState, vm: LatchViewModel) {
    val update = state.update ?: return
    val colors = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = vm::dismissUpdatePrompt,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = colors.surface,
            contentColor = colors.onSurface,
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LatchMark(size = 56.dp)
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Update available",
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                    color = colors.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Latch ${update.versionName} is ready. Your settings stay when you install it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (state.updateDownloading) {
                    Spacer(Modifier.height(16.dp))
                    LinearProgressIndicator(
                        progress = { state.updateProgress / 100f },
                        color = colors.primary,
                        trackColor = colors.surfaceContainerHighest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Downloading… ${state.updateProgress}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                state.updateError?.let { error ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                        textAlign = TextAlign.Center
                    )
                }
                state.updateInstallMessage?.let { message ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.latchSuccess,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OneUiTonalButton(
                        text = "Later",
                        onClick = vm::dismissUpdatePrompt,
                        modifier = Modifier.weight(1f),
                        height = 50.dp
                    )
                    OneUiPrimaryButton(
                        text = if (state.updateDownloading) "Downloading…" else "Update",
                        onClick = vm::downloadAndInstallUpdate,
                        enabled = !state.updateDownloading,
                        loading = state.updateDownloading,
                        modifier = Modifier.weight(1f),
                        height = 50.dp
                    )
                }
            }
        }
    }
}
