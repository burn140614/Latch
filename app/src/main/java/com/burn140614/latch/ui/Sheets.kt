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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.burn140614.latch.core.AppEntry
import com.burn140614.latch.core.Backend

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupSheet(
    state: UiState,
    vm: LatchViewModel,
    onRequestRuntimePermissions: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val status = state.status
    ModalBottomSheet(
        onDismissRequest = vm::closeSetup,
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
                Text("SETUP", style = MaterialTheme.typography.labelSmall, color = AmberLight)
                Spacer(Modifier.height(5.dp))
                Text("Make Latch ready", style = MaterialTheme.typography.headlineMedium, color = Cream)
                Spacer(Modifier.height(5.dp))
                Text(
                    "Latch borrows Shizuku or root to switch on its guard. One tap does the whole checklist below; manual switches stay available.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Card)
                    .padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                BackendTab(
                    modifier = Modifier.weight(1f),
                    title = "Shizuku",
                    caption = "No root · wireless debugging",
                    selected = status.selectedBackend == Backend.SHIZUKU,
                    onClick = { vm.setBackend(Backend.SHIZUKU) }
                )
                BackendTab(
                    modifier = Modifier.weight(1f),
                    title = "Root",
                    caption = "Magisk · KernelSU · APatch",
                    selected = status.selectedBackend == Backend.ROOT,
                    onClick = { vm.setBackend(Backend.ROOT) }
                )
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Card,
                border = BorderStroke(1.dp, if (status.privilegeReady) Mint.copy(alpha = 0.45f) else CardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(15.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (status.privilegeReady) Mint else Amber)
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = "${status.selectedBackend.title} helper",
                            style = MaterialTheme.typography.titleMedium,
                            color = Cream
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (status.privilegeReady) "CONNECTED" else "NEEDS ATTENTION",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = if (status.privilegeReady) Mint else AmberLight
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = status.privilegeDetail,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = Muted
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (status.selectedBackend == Backend.SHIZUKU) {
                            SmallAction(label = "Open Shizuku", primary = false, onClick = vm::openShizuku)
                            if (status.shizukuBinderAlive && !status.shizukuGranted) {
                                SmallAction(label = "Grant access", primary = true, onClick = vm::requestShizukuPermission)
                            }
                        } else {
                            SmallAction(label = "Check root", primary = true, onClick = { vm.checkPrivileges(true) })
                        }
                        SmallAction(label = "Recheck", primary = false, onClick = { vm.checkPrivileges(true) })
                    }
                    if (status.selectedBackend == Backend.SHIZUKU && !status.shizukuInstalled) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Shizuku is not installed yet. Install it, start it from Wireless debugging, then tap Recheck.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                            color = AmberLight
                        )
                    } else if (status.selectedBackend == Backend.SHIZUKU && !status.shizukuBinderAlive) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Shizuku is not running. Open Shizuku, start it from Wireless debugging, then tap Recheck.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                            color = AmberLight
                        )
                    }
                }
            }

            Button(
                onClick = vm::runAutoSetup,
                enabled = status.privilegeReady && !state.busy,
                shape = RoundedCornerShape(19.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Amber,
                    contentColor = Ink,
                    disabledContainerColor = CardHi,
                    disabledContentColor = Muted
                ),
                contentPadding = PaddingValues(horizontal = 18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                if (state.busy) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Ink, strokeWidth = 2.dp)
                    Spacer(Modifier.width(9.dp))
                }
                Text(
                    text = if (state.busy) "Setting things up…" else "Set it up for me",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold)
                )
            }
            Text(
                text = if (status.privilegeReady) {
                    "Turns on Latch Guard, the notification watch, and phone + alert permissions. It never removes another accessibility service."
                } else {
                    "Connect Shizuku or root above to unlock one-tap setup."
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                color = Muted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChecklistRow(
                    ready = status.privilegeReady,
                    title = "Privileged helper",
                    caption = if (status.privilegeReady) {
                        "${status.selectedBackend.title} is ready to pin apps and seal system bars"
                    } else {
                        "Shizuku or root is required for pinning and system-bar control"
                    },
                    actionLabel = null,
                    onAction = {}
                )
                ChecklistRow(
                    ready = status.accessibilityReady,
                    title = "Latch Guard",
                    caption = when {
                        status.accessibilityReady -> "Reads Vol ↑ + Vol ↓, filters hardware nav keys, draws the exit sheet"
                        status.accessibilitySettingOn -> "Switched on · waiting for Android to bind the guard"
                        else -> "Accessibility service for the combo, hardware keys and exit sheet"
                    },
                    actionLabel = if (status.accessibilityReady) null else "Open",
                    onAction = vm::openAccessibilitySettings
                )
                ChecklistRow(
                    ready = status.notificationAccess,
                    title = "Notification watch",
                    caption = "Ends the session for calls, alarms and alerts from your wake-up apps",
                    actionLabel = if (status.notificationAccess) null else "Open",
                    onAction = vm::openNotificationAccessSettings
                )
                ChecklistRow(
                    ready = status.permissionsReady,
                    title = "Phone state + alerts",
                    caption = "Detects incoming calls instantly and shows the live guard status",
                    actionLabel = if (status.permissionsReady) null else "Allow",
                    onAction = onRequestRuntimePermissions
                )
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF1D2E2A),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(15.dp)) {
                    Text("ONE UI NOTES", style = MaterialTheme.typography.labelSmall, color = Mint)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Start Shizuku through Wireless debugging or root. Keep “Pin windows” allowed in Settings › Security so Latch can lock the app. The guard re-pins automatically if One UI drops the lock.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = CreamDim
                    )
                }
            }

            Text(
                text = "Open setup guide",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                color = AmberLight,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = vm::openOnboarding)
                    .padding(vertical = 10.dp)
            )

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
                    .clickable(onClick = vm::closeSetup)
                    .padding(vertical = 15.dp)
            )
        }
    }
}

@Composable
private fun BackendTab(
    modifier: Modifier,
    title: String,
    caption: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(17.dp),
        color = if (selected) Amber else Color.Transparent,
        modifier = modifier.semantics { stateDescription = if (selected) "Selected" else "Not selected" }
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 11.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                color = if (selected) Ink else Cream
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, lineHeight = 14.sp),
                color = if (selected) Ink.copy(alpha = 0.72f) else Muted,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun SmallAction(label: String, primary: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = if (primary) Amber else AmberWash,
        border = if (primary) null else BorderStroke(1.dp, Amber.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            color = if (primary) Ink else AmberLight,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
        )
    }
}

@Composable
fun ChecklistRow(
    ready: Boolean,
    title: String,
    caption: String,
    actionLabel: String?,
    onAction: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(19.dp),
        color = Card,
        border = BorderStroke(1.dp, if (ready) Mint.copy(alpha = 0.28f) else CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (ready) MintDeep else CardHi)
                    .border(1.dp, if (ready) Mint.copy(alpha = 0.55f) else CardStroke, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (ready) {
                    Text("✓", style = MaterialTheme.typography.labelMedium, color = Mint)
                } else {
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Amber)
                    )
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp), color = Cream)
                Spacer(Modifier.height(2.dp))
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.5.sp),
                    color = Muted
                )
            }
            if (actionLabel != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = AmberLight,
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .background(AmberWash)
                        .clickable(onClick = onAction)
                        .padding(horizontal = 11.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerSheet(
    apps: List<AppEntry>,
    loading: Boolean,
    selectedPackage: String?,
    onPick: (AppEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, apps) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = InkLift,
        contentColor = Cream,
        scrimColor = Color(0xCC020606),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MutedDim) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("PICK AN APP", style = MaterialTheme.typography.labelSmall, color = AmberLight)
                    Spacer(Modifier.height(5.dp))
                    Text("What should stay on screen?", style = MaterialTheme.typography.headlineMedium, color = Cream)
                }
                Text(
                    text = "×",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 26.sp),
                    color = Muted,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                        .semantics { contentDescription = "Close app picker" }
                )
            }
            Spacer(Modifier.height(13.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = Cream, fontSize = 15.sp),
                cursorBrush = SolidColor(Amber),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Card)
                    .border(1.dp, CardStroke, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) {
                            Text("Search apps", style = MaterialTheme.typography.bodyLarge, color = MutedDim)
                        }
                        inner()
                    }
                }
            )
            Spacer(Modifier.height(12.dp))
            when {
                loading && apps.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Amber, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                    }
                }
                filtered.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.TopCenter) {
                        Text(
                            text = if (apps.isEmpty()) "No launchable apps found." else "No app matches “${query.trim()}”.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Muted,
                            modifier = Modifier.padding(top = 28.dp)
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            AppRow(
                                app = app,
                                selected = app.packageName == selectedPackage,
                                trailing = if (app.packageName == selectedPackage) "SELECTED" else null,
                                onClick = { onPick(app) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrioritySheet(
    apps: List<AppEntry>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = InkLift,
        contentColor = Cream,
        scrimColor = Color(0xCC020606),
        dragHandle = { BottomSheetDefaults.DragHandle(color = MutedDim) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("WAKE-UP APPS", style = MaterialTheme.typography.labelSmall, color = AmberLight)
                    Spacer(Modifier.height(5.dp))
                    Text("Who may interrupt?", style = MaterialTheme.typography.headlineMedium, color = Cream)
                }
                Text(
                    text = "×",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 26.sp),
                    color = Muted,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                        .semantics { contentDescription = "Close priority apps" }
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Calls and alarms always end a session. Pick any other apps whose alerts should unlock Latch so you can respond.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = AmberWash,
                border = BorderStroke(1.dp, Amber.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${selected.size} wake-up app${if (selected.size == 1) "" else "s"} selected · calls and alarms are always included",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = AmberLight,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(apps, key = { it.packageName }) { app ->
                    val isSelected = app.packageName in selected
                    Surface(
                        onClick = { onToggle(app.packageName) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) AmberWash.copy(alpha = 0.75f) else Card,
                        border = BorderStroke(1.dp, if (isSelected) Amber.copy(alpha = 0.55f) else CardStroke),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics {
                                role = Role.Checkbox
                                stateDescription = if (isSelected) "Selected" else "Not selected"
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppAvatar(app.packageName, app.label, 40.dp, 13.dp)
                            Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Cream,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                                    color = MutedDim,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(25.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isSelected) Mint else Color.Transparent)
                                    .border(1.5.dp, if (isSelected) Mint else CardStroke, RoundedCornerShape(9.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Text("✓", style = MaterialTheme.typography.labelMedium, color = Ink)
                                }
                            }
                        }
                    }
                }
            }
            Surface(
                onClick = onDismiss,
                shape = RoundedCornerShape(18.dp),
                color = Amber,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Done",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = Ink
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AppRow(
    app: AppEntry,
    selected: Boolean,
    trailing: String?,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) AmberWash.copy(alpha = 0.75f) else Card,
        border = BorderStroke(1.dp, if (selected) Amber.copy(alpha = 0.55f) else CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppAvatar(app.packageName, app.label, 42.dp, 13.dp)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                    color = Cream,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                    color = MutedDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    trailing,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = AmberLight
                )
            }
        }
    }
}
