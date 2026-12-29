package com.burn140614.latch.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.burn140614.latch.core.AppEntry
import com.burn140614.latch.core.Backend

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SetupSheet(
    state: UiState,
    vm: LatchViewModel,
    onRequestRuntimePermissions: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    val status = state.status
    ModalBottomSheet(
        onDismissRequest = vm::closeSetup,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.surface,
        contentColor = colors.onSurface,
        scrimColor = colors.scrim.copy(alpha = 0.42f),
        dragHandle = {
            Column(Modifier.statusBarsPadding()) { OneUiDragHandle() }
        }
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
                text = "Setup",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface
            )
            Text(
                text = "Latch uses Shizuku or root to lock apps and hide the system bars.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BackendTab(
                        modifier = Modifier.weight(1f),
                        title = "Shizuku",
                        caption = "No root needed",
                        selected = status.selectedBackend == Backend.SHIZUKU,
                        onClick = { vm.setBackend(Backend.SHIZUKU) }
                    )
                    BackendTab(
                        modifier = Modifier.weight(1f),
                        title = "Root",
                        caption = "Superuser access",
                        selected = status.selectedBackend == Backend.ROOT,
                        onClick = { vm.setBackend(Backend.ROOT) }
                    )
                }
            }

            OneUiCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (status.privilegeReady) colors.latchSuccess else colors.primary)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${status.selectedBackend.title} helper",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface
                            )
                            Text(
                                text = if (status.privilegeReady) "Connected" else "Needs attention",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (status.privilegeReady) colors.latchSuccess else colors.primary
                            )
                        }
                    }
                    if (status.privilegeDetail.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = status.privilegeDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (status.selectedBackend == Backend.SHIZUKU) {
                            OneUiSmallButton(label = "Open Shizuku", onClick = vm::openShizuku)
                            if (status.shizukuBinderAlive && !status.shizukuGranted) {
                                OneUiSmallButton(
                                    label = "Grant access",
                                    onClick = vm::requestShizukuPermission,
                                    primary = true
                                )
                            }
                        } else {
                            OneUiSmallButton(
                                label = "Check root",
                                onClick = { vm.checkPrivileges(true) },
                                primary = true
                            )
                        }
                        OneUiSmallButton(label = "Recheck", onClick = { vm.checkPrivileges(true) })
                    }
                    if (status.selectedBackend == Backend.SHIZUKU && !status.shizukuInstalled) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Install Shizuku, start it from Wireless debugging, then tap Recheck.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    } else if (status.selectedBackend == Backend.SHIZUKU && !status.shizukuBinderAlive) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Shizuku is not running. Open it, start it from Wireless debugging, then tap Recheck.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            OneUiPrimaryButton(
                text = if (state.busy) "Setting things up…" else "Set it up for me",
                onClick = vm::runAutoSetup,
                enabled = status.privilegeReady && !state.busy,
                loading = state.busy,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = if (status.privilegeReady) {
                    "Turns on Latch Guard, notification watch and phone permissions. It never turns off other accessibility services."
                } else {
                    "Connect Shizuku or root to use one-tap setup."
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            OneUiCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    ChecklistRow(
                        ready = status.privilegeReady,
                        title = "Privileged helper",
                        caption = if (status.privilegeReady) "" else "${status.selectedBackend.title} is required",
                        actionLabel = null,
                        onAction = {}
                    )
                    OneUiDivider()
                    ChecklistRow(
                        ready = status.accessibilityReady,
                        title = "Latch Guard",
                        caption = when {
                            status.accessibilityReady -> ""
                            status.accessibilitySettingOn -> "Waiting for Android to connect"
                            else -> "For the exit combo and exit sheet"
                        },
                        actionLabel = if (status.accessibilityReady) null else "Open",
                        onAction = vm::openAccessibilitySettings
                    )
                    OneUiDivider()
                    ChecklistRow(
                        ready = status.notificationAccess,
                        title = "Notification watch",
                        caption = if (status.notificationAccess) "" else "Ends sessions for calls and alerts",
                        actionLabel = if (status.notificationAccess) null else "Open",
                        onAction = vm::openNotificationAccessSettings
                    )
                    OneUiDivider()
                    ChecklistRow(
                        ready = status.permissionsReady,
                        title = "Phone state + notifications",
                        caption = if (status.permissionsReady) "" else "Needed to detect calls",
                        actionLabel = if (status.permissionsReady) null else "Allow",
                        onAction = onRequestRuntimePermissions
                    )
                }
            }

            OneUiCard(
                modifier = Modifier.fillMaxWidth(),
                color = colors.surfaceContainerLow
            ) {
                Text(
                    text = "Keep Pin windows allowed in Settings › Security so Latch can lock apps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }

            OneUiTextButton(
                text = "Open setup guide",
                onClick = vm::openOnboarding,
                modifier = Modifier.fillMaxWidth()
            )
            OneUiPrimaryButton(
                text = "Done",
                onClick = vm::closeSetup,
                modifier = Modifier.fillMaxWidth()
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
    val colors = MaterialTheme.colorScheme
    val selectedColor = if (colors.isNight) colors.surfaceContainerHighest else colors.surface
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) selectedColor else Color.Transparent,
        modifier = modifier.semantics { stateDescription = if (selected) "Selected" else "Not selected" }
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) colors.onSurface else colors.onSurfaceVariant
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(if (ready) colors.latchSuccessContainer else colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            if (ready) {
                CheckIcon(tint = colors.latchSuccess, size = 17.dp)
            } else {
                Box(
                    Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(colors.primary)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                color = colors.onSurface
            )
            if (caption.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null) {
            Spacer(Modifier.width(8.dp))
            OneUiSmallButton(label = actionLabel, onClick = onAction, primary = true)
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
    val colors = MaterialTheme.colorScheme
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
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.surface,
        contentColor = colors.onSurface,
        scrimColor = colors.scrim.copy(alpha = 0.42f),
        dragHandle = { OneUiDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Choose an app",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                OneUiCloseButton(
                    onClick = onDismiss,
                    modifier = Modifier.semantics { contentDescription = "Close app picker" }
                )
            }
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = CircleShape,
                color = colors.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Canvas(Modifier.size(18.dp)) {
                        val stroke = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                        drawCircle(
                            color = colors.onSurfaceVariant,
                            radius = size.minDimension * 0.33f,
                            center = Offset(size.width * 0.42f, size.height * 0.42f),
                            style = stroke
                        )
                        drawLine(
                            color = colors.onSurfaceVariant,
                            start = Offset(size.width * 0.66f, size.height * 0.66f),
                            end = Offset(size.width * 0.92f, size.height * 0.92f),
                            strokeWidth = stroke.width,
                            cap = StrokeCap.Round
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search apps",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                            cursorBrush = SolidColor(colors.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            when {
                loading && apps.isEmpty() -> {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = colors.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                filtered.isEmpty() -> {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Text(
                            text = if (apps.isEmpty()) "No apps found" else "No matches for “${query.trim()}”",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 28.dp)
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 18.dp)
                    ) {
                        itemsIndexed(filtered, key = { _, app -> app.packageName }) { index, app ->
                            Column {
                                val shape = RoundedCornerShape(
                                    topStart = if (index == 0) 24.dp else 0.dp,
                                    topEnd = if (index == 0) 24.dp else 0.dp,
                                    bottomStart = if (index == filtered.lastIndex) 24.dp else 0.dp,
                                    bottomEnd = if (index == filtered.lastIndex) 24.dp else 0.dp
                                )
                                AppRow(
                                    app = app,
                                    selected = app.packageName == selectedPackage,
                                    shape = shape,
                                    onClick = { onPick(app) }
                                )
                                if (index < filtered.lastIndex) OneUiDivider(startIndent = 64.dp)
                            }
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
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
                .fillMaxHeight(0.9f)
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Wake-up apps",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                OneUiCloseButton(
                    onClick = onDismiss,
                    modifier = Modifier.semantics { contentDescription = "Close wake-up apps" }
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Calls and alarms always end a session. Pick apps whose alerts should end it too.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                itemsIndexed(apps, key = { _, app -> app.packageName }) { index, app ->
                    val isSelected = app.packageName in selected
                    Column {
                        val shape = RoundedCornerShape(
                            topStart = if (index == 0) 24.dp else 0.dp,
                            topEnd = if (index == 0) 24.dp else 0.dp,
                            bottomStart = if (index == apps.lastIndex) 24.dp else 0.dp,
                            bottomEnd = if (index == apps.lastIndex) 24.dp else 0.dp
                        )
                        Surface(
                            onClick = { onToggle(app.packageName) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    role = Role.Switch
                                    stateDescription = if (isSelected) "On" else "Off"
                                },
                            shape = shape,
                            color = colors.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppAvatar(app.packageName, app.label, 42.dp, 14.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                OneUiSwitch(checked = isSelected, onCheckedChange = null)
                            }
                        }
                        if (index < apps.lastIndex) OneUiDivider(startIndent = 62.dp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OneUiPrimaryButton(
                text = "Done",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                height = 54.dp
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AppRow(
    app: AppEntry,
    selected: Boolean,
    shape: RoundedCornerShape,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { stateDescription = if (selected) "Selected" else "Not selected" },
        shape = shape,
        color = colors.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppAvatar(app.packageName, app.label, 44.dp, 14.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Spacer(Modifier.width(8.dp))
                CheckIcon(tint = colors.primary, size = 18.dp)
            }
        }
    }
}
