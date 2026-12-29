package com.burn140614.latch.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.burn140614.latch.BuildConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(state: UiState, vm: LatchViewModel) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = vm::closeSettings,
        sheetState = sheetState,
        containerColor = InkLift,
        contentColor = Cream,
        scrimColor = Color(0xCC020606),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MutedDim) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text("SETTINGS", style = MaterialTheme.typography.labelSmall, color = AmberLight)
                Spacer(Modifier.height(5.dp))
                Text("Settings", style = MaterialTheme.typography.headlineMedium, color = Cream)
                Spacer(Modifier.height(5.dp))
                Text(
                    "Updates and app behaviour.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted
                )
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Card,
                border = BorderStroke(1.dp, if (state.update != null) Amber.copy(alpha = 0.42f) else CardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("UPDATES", style = MaterialTheme.typography.labelSmall, color = AmberLight)
                            Spacer(Modifier.height(5.dp))
                            Text(
                                text = "Latch ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                                color = Cream
                            )
                            Text(
                                text = "Version code ${BuildConfig.VERSION_CODE}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                color = Muted
                            )
                        }
                        val chipText = when {
                            state.update != null -> "UPDATE READY"
                            state.updateCheck == UpdateCheckState.CHECKING -> "CHECKING"
                            state.updateCheck == UpdateCheckState.UP_TO_DATE -> "LATEST"
                            state.updateCheck == UpdateCheckState.ERROR -> "CHECK FAILED"
                            else -> null
                        }
                        if (chipText != null) {
                            val chipColor = when {
                                state.update != null -> AmberLight
                                state.updateCheck == UpdateCheckState.UP_TO_DATE -> Mint
                                state.updateCheck == UpdateCheckState.ERROR -> Coral
                                else -> Muted
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    state.update != null -> AmberWash
                                    state.updateCheck == UpdateCheckState.UP_TO_DATE -> MintDeep.copy(alpha = 0.55f)
                                    state.updateCheck == UpdateCheckState.ERROR -> CoralDeep.copy(alpha = 0.35f)
                                    else -> CardHi
                                }
                            ) {
                                Text(
                                    text = chipText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 1.sp),
                                    color = chipColor,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    val update = state.update
                    if (update != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = AmberWash,
                            border = BorderStroke(1.dp, Amber.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(13.dp)) {
                                Text(
                                    "UPDATE AVAILABLE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = AmberLight
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Latch ${update.versionName} is ready",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Cream
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "You have ${BuildConfig.VERSION_NAME}. Download the new version and install it. Your settings stay.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                    color = CreamDim
                                )
                            }
                        }
                        if (state.updateDownloading) {
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { state.updateProgress / 100f },
                                color = Amber,
                                trackColor = CardStroke,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Downloading update… ${state.updateProgress}%",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = Muted
                            )
                        }
                        state.updateError?.let { error ->
                            Spacer(Modifier.height(9.dp))
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                color = Coral
                            )
                        }
                        state.updateInstallMessage?.let { message ->
                            Spacer(Modifier.height(9.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                                color = Mint
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = vm::downloadAndInstallUpdate,
                            enabled = !state.updateDownloading,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Amber,
                                contentColor = Ink,
                                disabledContainerColor = CardHi,
                                disabledContentColor = Muted
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            if (state.updateDownloading) {
                                CircularProgressIndicator(Modifier.size(16.dp), color = Ink, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = when {
                                    state.updateDownloading -> "Downloading…"
                                    state.updateInstallMessage != null -> "Open installer again"
                                    else -> "Download and install"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    } else {
                        when (state.updateCheck) {
                            UpdateCheckState.CHECKING -> Text(
                                "Asking GitHub for the latest release…",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                color = Muted
                            )
                            UpdateCheckState.UP_TO_DATE -> Text(
                                "You are on the latest version.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                color = Mint
                            )
                            UpdateCheckState.ERROR -> Text(
                                state.updateError ?: "Could not check for updates. Try again.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                                color = Coral
                            )
                            else -> Text(
                                "Latch asks GitHub for the latest release.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                color = Muted
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { vm.checkForUpdates() },
                            enabled = state.updateCheck != UpdateCheckState.CHECKING,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Amber,
                                contentColor = Ink,
                                disabledContainerColor = CardHi,
                                disabledContentColor = Muted
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            if (state.updateCheck == UpdateCheckState.CHECKING) {
                                CircularProgressIndicator(Modifier.size(16.dp), color = Ink, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = if (state.updateCheck == UpdateCheckState.CHECKING) "Checking…" else "Check for updates",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Card,
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Check for updates on start",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                            color = Cream
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Asks GitHub for a new release each time the app opens.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                            color = Muted
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = state.autoCheckUpdates,
                        onCheckedChange = vm::setAutoCheckUpdates,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Ink,
                            checkedTrackColor = Amber,
                            checkedBorderColor = Amber,
                            uncheckedThumbColor = Muted,
                            uncheckedTrackColor = CardStroke,
                            uncheckedBorderColor = CardStroke
                        ),
                        modifier = Modifier.semantics {
                            contentDescription = "Check for updates on start"
                        }
                    )
                }
            }

            Text(
                text = "Done",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                color = Cream,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Card)
                    .border(1.dp, CardStroke, RoundedCornerShape(18.dp))
                    .clickable(onClick = vm::closeSettings)
                    .padding(vertical = 15.dp)
            )
        }
    }
}

@Composable
fun UpdateDialog(state: UiState, vm: LatchViewModel) {
    val update = state.update ?: return
    AlertDialog(
        onDismissRequest = vm::dismissUpdatePrompt,
        containerColor = InkLift,
        titleContentColor = Cream,
        textContentColor = Muted,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column {
                Text(
                    "UPDATE AVAILABLE",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberLight
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Latch ${update.versionName} is ready",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Cream
                )
            }
        },
        text = {
            Column {
                Text(
                    text = "You have version ${BuildConfig.VERSION_NAME}. Download and install the new version to get the latest changes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted
                )
                if (state.updateDownloading) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { state.updateProgress / 100f },
                        color = Amber,
                        trackColor = CardStroke,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Downloading… ${state.updateProgress}%",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = Muted
                    )
                }
                state.updateError?.let { error ->
                    Spacer(Modifier.height(9.dp))
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = Coral
                    )
                }
                state.updateInstallMessage?.let { message ->
                    Spacer(Modifier.height(9.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = Mint
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = vm::downloadAndInstallUpdate,
                enabled = !state.updateDownloading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Amber,
                    contentColor = Ink,
                    disabledContainerColor = CardHi,
                    disabledContentColor = Muted
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                if (state.updateDownloading) {
                    CircularProgressIndicator(Modifier.size(15.dp), color = Ink, strokeWidth = 2.dp)
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    text = if (state.updateDownloading) "Downloading…" else "Update",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = vm::dismissUpdatePrompt,
                colors = ButtonDefaults.textButtonColors(contentColor = CreamDim)
            ) {
                Text("Later", style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}
