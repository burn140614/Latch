package com.burn140614.latch.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.burn140614.latch.core.AppEntry
import com.burn140614.latch.core.InstalledApps
import com.burn140614.latch.core.SessionConfig
import com.burn140614.latch.core.SessionEndInfo
import com.burn140614.latch.core.TargetApp

@Composable
fun HomeRoute(
    vm: LatchViewModel,
    onRequestRuntimePermissions: () -> Unit
) {
    val state by vm.state.collectAsState()
    val config = state.config ?: return

    if (state.showOnboarding) {
        OnboardingScreen(
            vm = vm,
            onRequestRuntimePermissions = onRequestRuntimePermissions
        )
        return
    }

    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                status = state.status,
                onOpenSettings = vm::openSettings,
                onOpenSetup = vm::openSetup
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 168.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (!state.sessionActive) {
                    state.lastEnd?.let { lastEnd ->
                        item { LastEndCard(lastEnd, onDismiss = vm::dismissLastEnd) }
                    }
                }
                item {
                    LockedAppCard(target = config.target, onPick = vm::openAppPicker)
                }
                item {
                    GuardrailsSection(
                        config = config,
                        apps = state.apps,
                        onSetMinutes = vm::setMinutes,
                        onToggleTouch = vm::toggleTouchLock,
                        onToggleRotation = vm::toggleRotationLock,
                        onToggleVolume = vm::toggleBlockVolumeKeys,
                        onToggleAutoExit = vm::toggleAutoDeactivate,
                        onOpenPriority = vm::openPriority,
                        onOpenPin = vm::openPin
                    )
                }
                item { HowItWorksCard(config) }
            }
        }

        state.notice?.let { notice ->
            NoticeBanner(
                text = notice,
                onDismiss = vm::dismissNotice,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 124.dp)
            )
        }

        BottomActionBar(
            modifier = Modifier.align(Alignment.BottomCenter),
            ready = state.status.allReady,
            remaining = state.status.remainingSteps,
            hasTarget = config.target != null,
            sessionActive = state.sessionActive,
            busy = state.busy,
            helperName = state.status.selectedBackend.title,
            onStart = vm::startSession,
            onOpenSetup = vm::openSetup,
            onPickApp = vm::openAppPicker
        )
    }

    if (state.showSetup) {
        SetupSheet(
            state = state,
            vm = vm,
            onRequestRuntimePermissions = onRequestRuntimePermissions
        )
    }
    if (state.showAppPicker) {
        AppPickerSheet(
            apps = state.apps,
            loading = state.loadingApps,
            selectedPackage = config.target?.packageName,
            onPick = vm::chooseTarget,
            onDismiss = vm::closeAppPicker
        )
    }
    if (state.showPriority) {
        PrioritySheet(
            apps = state.apps,
            selected = config.priorityApps,
            onToggle = vm::togglePriorityApp,
            onDismiss = vm::closePriority
        )
    }
    if (state.showPin) {
        PinDialog(
            hasPin = config.hasPin,
            onSave = vm::savePin,
            onRemove = vm::clearPin,
            onDismiss = vm::closePin
        )
    }
    if (state.showSettings) {
        SettingsSheet(state = state, vm = vm)
    }
    if (state.showUpdatePrompt && state.update != null && !state.showSettings) {
        UpdateDialog(state = state, vm = vm)
    }
}

@Composable
private fun TopBar(status: SetupStatus, onOpenSettings: () -> Unit, onOpenSetup: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Latch",
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, lineHeight = 38.sp),
            color = colors.onBackground,
            modifier = Modifier.weight(1f)
        )
        Surface(
            onClick = onOpenSetup,
            shape = CircleShape,
            color = colors.surfaceContainerHigh,
            contentColor = colors.onSurface
        ) {
            Row(
                modifier = Modifier
                    .height(38.dp)
                    .padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (status.allReady) colors.latchSuccess else colors.primary)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = if (status.allReady) status.selectedBackend.title else "Set up · ${status.remainingSteps}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurface,
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        OneUiIconButton(
            onClick = onOpenSettings,
            modifier = Modifier.semantics { contentDescription = "Open settings" }
        ) {
            Canvas(Modifier.size(19.dp)) {
                val strokeWidth = 1.8.dp.toPx()
                val rows = listOf(0.2f to 0.35f, 0.5f to 0.68f, 0.8f to 0.45f)
                rows.forEach { (yFraction, knobFraction) ->
                    val y = size.height * yFraction
                    drawLine(
                        color = colors.onSurface,
                        start = Offset(size.width * 0.04f, y),
                        end = Offset(size.width * 0.96f, y),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = colors.onSurface,
                        radius = 3.3.dp.toPx(),
                        center = Offset(size.width * knobFraction, y)
                    )
                }
            }
        }
    }
}

@Composable
private fun LockedAppCard(target: TargetApp?, onPick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column {
        OneUiSectionTitle("Locked app")
        Spacer(Modifier.height(8.dp))
        OneUiCard(
            onClick = onPick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (target != null) {
                    AppAvatar(target.packageName, target.label, 52.dp, 16.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(Modifier.size(20.dp)) {
                            val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                            drawLine(
                                colors.primary,
                                Offset(size.width * 0.5f, size.height * 0.08f),
                                Offset(size.width * 0.5f, size.height * 0.92f),
                                strokeWidth = stroke.width,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                colors.primary,
                                Offset(size.width * 0.08f, size.height * 0.5f),
                                Offset(size.width * 0.92f, size.height * 0.5f),
                                strokeWidth = stroke.width,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = target?.label ?: "Choose an app",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (target == null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Pick the app to keep on screen",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                ChevronRight(colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun GuardrailsSection(
    config: SessionConfig,
    apps: List<AppEntry>,
    onSetMinutes: (Int) -> Unit,
    onToggleTouch: () -> Unit,
    onToggleRotation: () -> Unit,
    onToggleVolume: () -> Unit,
    onToggleAutoExit: () -> Unit,
    onOpenPriority: () -> Unit,
    onOpenPin: () -> Unit
) {
    Column {
        OneUiSectionTitle("Guardrails")
        Spacer(Modifier.height(8.dp))
        TimeLimitControl(minutes = config.minutes, onSetMinutes = onSetMinutes)
        Spacer(Modifier.height(10.dp))
        OneUiCard(modifier = Modifier.fillMaxWidth()) {
            ToggleRow(OptionKind.TOUCH, "Touch lock", config.touchLock, onToggleTouch)
            OneUiDivider()
            ToggleRow(OptionKind.ROTATE, "Rotation lock", config.rotationLock, onToggleRotation)
            OneUiDivider()
            ToggleRow(OptionKind.VOLUME, "Block volume keys", config.blockVolumeKeys, onToggleVolume)
            OneUiDivider()
            ToggleRow(OptionKind.ALERT, "End for calls & alerts", config.autoDeactivate, onToggleAutoExit)
        }
        Spacer(Modifier.height(10.dp))
        OneUiCard(modifier = Modifier.fillMaxWidth()) {
            PriorityAppsRow(config = config, apps = apps, onOpenPriority = onOpenPriority)
            OneUiDivider()
            PasscodeRow(hasPin = config.hasPin, onOpenPin = onOpenPin)
        }
    }
}

@Composable
private fun TimeLimitControl(minutes: Int, onSetMinutes: (Int) -> Unit) {
    val rows = remember {
        listOf(
            listOf(0 to "Off", 1 to "1 min", 5 to "5 min"),
            listOf(15 to "15 min", 30 to "30 min", 60 to "1 hour")
        )
    }
    OneUiCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "Time limit",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { (value, label) ->
                            OneUiChip(
                                text = label,
                                selected = minutes == value,
                                onClick = { onSetMinutes(value) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private enum class OptionKind { TOUCH, ROTATE, VOLUME, ALERT }

@Composable
private fun ToggleRow(
    kind: OptionKind,
    title: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onToggle,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Switch
                stateDescription = if (checked) "On" else "Off"
            },
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 60.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                OptionIcon(kind, colors.primary, Modifier.size(21.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            OneUiSwitch(checked = checked, onCheckedChange = null)
        }
    }
}

@Composable
private fun OptionIcon(kind: OptionKind, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.minDimension
        val stroke = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            OptionKind.TOUCH -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.24f, w * 0.08f),
                    size = Size(w * 0.52f, w * 0.84f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                    style = stroke
                )
                drawCircle(tint, radius = w * 0.055f, center = Offset(w * 0.5f, w * 0.76f))
            }
            OptionKind.ROTATE -> {
                drawArc(
                    color = tint,
                    startAngle = -55f,
                    sweepAngle = 265f,
                    useCenter = false,
                    topLeft = Offset(w * 0.15f, w * 0.15f),
                    size = Size(w * 0.7f, w * 0.7f),
                    style = stroke
                )
                val p = Offset(w * 0.8f, w * 0.38f)
                drawLine(tint, p, Offset(p.x - w * 0.2f, p.y - w * 0.03f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, p, Offset(p.x - w * 0.03f, p.y - w * 0.19f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            OptionKind.VOLUME -> {
                val path = Path().apply {
                    moveTo(w * 0.08f, w * 0.38f)
                    lineTo(w * 0.3f, w * 0.38f)
                    lineTo(w * 0.54f, w * 0.16f)
                    lineTo(w * 0.54f, w * 0.84f)
                    lineTo(w * 0.3f, w * 0.62f)
                    lineTo(w * 0.08f, w * 0.62f)
                    close()
                }
                drawPath(path, tint)
                drawArc(
                    color = tint, startAngle = -48f, sweepAngle = 96f, useCenter = false,
                    topLeft = Offset(w * 0.52f, w * 0.33f), size = Size(w * 0.25f, w * 0.34f), style = stroke
                )
                drawArc(
                    color = tint, startAngle = -48f, sweepAngle = 96f, useCenter = false,
                    topLeft = Offset(w * 0.64f, w * 0.21f), size = Size(w * 0.35f, w * 0.58f), style = stroke
                )
            }
            OptionKind.ALERT -> {
                drawArc(
                    color = tint, startAngle = 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = Offset(w * 0.22f, w * 0.12f), size = Size(w * 0.56f, w * 0.56f), style = stroke
                )
                drawLine(tint, Offset(w * 0.22f, w * 0.4f), Offset(w * 0.14f, w * 0.72f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.78f, w * 0.4f), Offset(w * 0.86f, w * 0.72f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.14f, w * 0.72f), Offset(w * 0.86f, w * 0.72f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.5f, w * 0.05f), Offset(w * 0.5f, w * 0.12f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.5f, w * 0.85f))
            }
        }
    }
}

@Composable
private fun PriorityAppsRow(config: SessionConfig, apps: List<AppEntry>, onOpenPriority: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val names = remember(config.priorityApps, apps) {
        config.priorityApps.map { pkg ->
            apps.firstOrNull { it.packageName == pkg }?.label ?: InstalledApps.label(context, pkg)
        }.sortedBy { it.lowercase() }
    }
    val subtitle = when {
        !config.autoDeactivate -> "Turn on End for calls & alerts first"
        names.isEmpty() -> null
        else -> names.take(2).joinToString(", ") + if (names.size > 2) " +${names.size - 2}" else ""
    }
    Surface(
        onClick = onOpenPriority,
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 58.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                OptionIcon(OptionKind.ALERT, colors.primary, Modifier.size(21.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Wake-up apps",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                    color = colors.onSurface
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            ChevronRight(colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun PasscodeRow(hasPin: Boolean, onOpenPin: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onOpenPin,
        modifier = Modifier.fillMaxWidth(),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 58.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(20.dp)) {
                    val w = size.minDimension
                    val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
                    drawArc(
                        color = colors.primary,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(w * 0.27f, w * 0.12f),
                        size = Size(w * 0.46f, w * 0.46f),
                        style = stroke
                    )
                    drawRoundRect(
                        color = colors.primary,
                        topLeft = Offset(w * 0.18f, w * 0.42f),
                        size = Size(w * 0.64f, w * 0.46f),
                        cornerRadius = CornerRadius(w * 0.13f, w * 0.13f)
                    )
                    drawCircle(
                        color = colors.primaryContainer,
                        radius = w * 0.065f,
                        center = Offset(w * 0.5f, w * 0.62f)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Exit passcode",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (hasPin) "On" else "Off",
                style = MaterialTheme.typography.labelMedium,
                color = if (hasPin) colors.primary else colors.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
            ChevronRight(colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun HowItWorksCard(config: SessionConfig) {
    val colors = MaterialTheme.colorScheme
    OneUiCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "How it works",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "Hold Vol ↑ + Vol ↓ together to start a session and to open the exit sheet.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
            if (config.hasPin) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Your passcode is needed after the exit combo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
            if (!config.autoDeactivate) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Calls and alarms will not end the session while End for calls & alerts is off.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun rememberAppIcon(packageName: String?): ImageBitmap? {
    val context = LocalContext.current
    return remember(packageName) {
        if (packageName == null) null else runCatching {
            InstalledApps.icon(context, packageName)?.toBitmap(112, 112)?.asImageBitmap()
        }.getOrNull()
    }
}

@Composable
fun AppAvatar(
    packageName: String?,
    label: String,
    size: Dp,
    corner: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val bitmap = rememberAppIcon(packageName)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                text = label.take(1).uppercase().ifBlank { "A" },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun LastEndCard(info: SessionEndInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val ago = remember(info.at) { relativeTime(context, info.at) }
    val duration = remember(info.durationMs) { durationText(info.durationMs) }
    val meta = remember(info, duration) {
        listOf(
            info.detail.takeIf { it.isNotBlank() },
            info.targetLabel.takeIf { it.isNotBlank() }?.let { "App: $it" },
            duration
        ).filterNotNull().joinToString(" · ")
    }
    OneUiCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Last session · $ago",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = info.reason.label,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                    color = colors.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            OneUiIconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(36.dp)
                    .semantics { contentDescription = "Dismiss last session" }
            ) {
                CloseIcon(colors.onSurfaceVariant, size = 14.dp)
            }
        }
    }
}

@Composable
private fun NoticeBanner(text: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = colors.inverseSurface,
        contentColor = colors.inverseOnSurface,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inverseOnSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Surface(
                onClick = onDismiss,
                shape = CircleShape,
                color = Color.Transparent,
                contentColor = colors.inverseOnSurface,
                modifier = Modifier
                    .size(36.dp)
                    .semantics { contentDescription = "Dismiss message" }
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CloseIcon(colors.inverseOnSurface, size = 14.dp)
                }
            }
        }
    }
}

@Composable
private fun BottomActionBar(
    modifier: Modifier,
    ready: Boolean,
    remaining: Int,
    hasTarget: Boolean,
    sessionActive: Boolean,
    busy: Boolean,
    helperName: String,
    onStart: () -> Unit,
    onOpenSetup: () -> Unit,
    onPickApp: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val label = when {
        sessionActive -> "Session running"
        busy -> "Setting things up…"
        !ready -> "Finish setup · $remaining left"
        !hasTarget -> "Choose an app"
        else -> "Start session"
    }
    val onClick: () -> Unit = when {
        sessionActive || busy -> ({})
        !ready -> onOpenSetup
        !hasTarget -> onPickApp
        else -> onStart
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, colors.background.copy(alpha = 0.96f), colors.background, colors.background)
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 22.dp, bottom = 10.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            OneUiPrimaryButton(
                text = label,
                onClick = onClick,
                enabled = !sessionActive && !busy,
                loading = busy,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            when {
                ready && hasTarget && !sessionActive -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text("or hold", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        Spacer(Modifier.width(6.dp))
                        KeyCap("Vol ↑")
                        Text(
                            "+",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        KeyCap("Vol ↓")
                        Spacer(Modifier.width(6.dp))
                        Text("together", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                ready && !sessionActive -> {
                    Text(
                        "Choose an app above to start",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                !ready -> {
                    Text(
                        "$helperName helper · finish setup to start",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyCap(text: String) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurface
        )
    }
}

private fun durationText(ms: Long): String {
    val seconds = (ms / 1000L).coerceAtLeast(0L)
    if (seconds < 60L) return "under a minute"
    val minutes = seconds / 60L
    if (minutes < 60L) return "$minutes min"
    val hours = minutes / 60L
    val rem = minutes % 60L
    return if (rem == 0L) "${hours} hr" else "${hours} hr ${rem} min"
}

private fun relativeTime(context: android.content.Context, at: Long): String {
    val diff = (System.currentTimeMillis() - at).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 24 * 60 -> "${minutes / 60} hr ago"
        else -> android.text.format.DateUtils.getRelativeTimeSpanString(
            at, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS
        ).toString()
    }
}
