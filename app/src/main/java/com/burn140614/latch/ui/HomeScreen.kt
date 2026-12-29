package com.burn140614.latch.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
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

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(InkDeep, Ink, Ink)))
    ) {
        DottedBackdrop(
            Modifier
                .fillMaxWidth()
                .height(520.dp)
                .align(Alignment.TopCenter)
        )

        Column(Modifier.fillMaxSize()) {
            TopBar(
                status = state.status,
                onOpenSettings = vm::openSettings,
                onOpenSetup = vm::openSetup
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 168.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                item { HeroDeck(config = config) }
                if (!state.sessionActive) {
                    state.lastEnd?.let { lastEnd ->
                        item { LastEndCard(lastEnd, onDismiss = vm::dismissLastEnd) }
                    }
                }
                item {
                    TargetSection(target = config.target, onPick = vm::openAppPicker)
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
                item { HoldingNote(config.hasPin) }
            }
        }

        state.notice?.let { notice ->
            NoticeBanner(
                text = notice,
                onDismiss = vm::dismissNotice,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 126.dp)
            )
        }

        BottomActionBar(
            modifier = Modifier.align(Alignment.BottomCenter),
            ready = state.status.allReady,
            remaining = state.status.remainingSteps,
            hasTarget = config.target != null,
            sessionActive = state.sessionActive,
            busy = state.busy,
            targetLabel = config.target?.label,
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
fun DottedBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val spacing = 25.dp.toPx()
        val radius = 1.15.dp.toPx()
        var y = 16.dp.toPx()
        val maxY = 430.dp.toPx()
        while (y < maxY) {
            var x = 10.dp.toPx()
            while (x < size.width) {
                drawCircle(Color.White.copy(alpha = 0.045f), radius = radius, center = Offset(x, y))
                x += spacing
            }
            y += spacing
        }
        drawCircle(
            color = Color(0x16FF7A3D),
            radius = size.width * 0.55f,
            center = Offset(size.width * 1.02f, -size.width * 0.2f)
        )
        drawCircle(
            color = Color(0x10FFFFFF),
            radius = size.width * 0.36f,
            center = Offset(size.width * 1.02f, -size.width * 0.2f),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

@Composable
private fun TopBar(status: SetupStatus, onOpenSettings: () -> Unit, onOpenSetup: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(Amber),
            contentAlignment = Alignment.Center
        ) {
            MiniLatchGlyph(Modifier.size(24.dp), tint = Ink)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Latch",
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 26.sp, lineHeight = 28.sp),
                color = Cream
            )
            Text(
                text = "GUIDED ACCESS",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.8.sp),
                color = AmberLight
            )
        }
        Surface(
            onClick = onOpenSettings,
            shape = CircleShape,
            color = Card,
            border = BorderStroke(1.dp, CardStroke),
            modifier = Modifier
                .size(38.dp)
                .semantics { contentDescription = "Open settings" }
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(18.dp)) {
                    val strokeWidth = 1.7.dp.toPx()
                    val rows = listOf(0.2f to 0.35f, 0.5f to 0.7f, 0.8f to 0.45f)
                    rows.forEach { (yFraction, knobFraction) ->
                        val y = size.height * yFraction
                        drawLine(
                            color = Cream,
                            start = Offset(size.width * 0.04f, y),
                            end = Offset(size.width * 0.96f, y),
                            strokeWidth = strokeWidth,
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = Card,
                            radius = 3.3.dp.toPx(),
                            center = Offset(size.width * knobFraction, y)
                        )
                        drawCircle(
                            color = AmberLight,
                            radius = 2.1.dp.toPx(),
                            center = Offset(size.width * knobFraction, y)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            onClick = onOpenSetup,
            shape = RoundedCornerShape(40.dp),
            color = Card,
            border = BorderStroke(1.dp, CardStroke)
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (status.allReady) Mint else Amber)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = if (status.allReady) status.selectedBackend.title else "Set up · ${status.remainingSteps}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Cream
                )
                Spacer(Modifier.width(3.dp))
                Text("›", style = MaterialTheme.typography.labelLarge, color = Muted)
            }
        }
    }
}

@Composable
private fun HeroDeck(config: SessionConfig) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1D3832), Color(0xFF112621), Color(0xFF0D1C19))
                )
            )
            .border(1.dp, CardStroke.copy(alpha = 0.85f), RoundedCornerShape(28.dp))
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = Color(0x16FF7A3D),
                radius = size.width * 0.5f,
                center = Offset(size.width * 0.96f, size.height * 0.02f)
            )
            drawCircle(
                color = Color(0x0EFFFFFF),
                radius = size.width * 0.34f,
                center = Offset(size.width * 0.02f, size.height * 1.03f),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Column(Modifier.padding(22.dp)) {
            Text(
                "SESSION DECK",
                style = MaterialTheme.typography.labelSmall,
                color = AmberLight
            )
            Spacer(Modifier.height(7.dp))
            Text(
                "One app.\nTwo keys.\nNo detours.",
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 30.sp, lineHeight = 33.sp),
                color = Cream
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Latch pins the app you choose, seals both system bars, and opens only for your exit combo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = CreamDim.copy(alpha = 0.86f),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                SessionDial(config.target, dialSize = 108.dp)
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                FeaturePill("BARS SEALED", Modifier.weight(1f))
                FeaturePill("CALLS EXIT", Modifier.weight(1f))
                FeaturePill(if (config.hasPin) "PIN ARMED" else "PIN OPTIONAL", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FeaturePill(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(Color(0x14FFFFFF))
            .border(1.dp, Color(0x16FFFFFF), RoundedCornerShape(11.dp))
            .padding(horizontal = 6.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 0.9.sp),
            color = CreamDim,
            maxLines = 1
        )
    }
}

@Composable
private fun SessionDial(target: TargetApp?, dialSize: Dp = 112.dp) {
    Box(Modifier.size(dialSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val side = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val outer = side * 0.47f
            for (i in 0 until 36) {
                val angle = Math.toRadians((i * 10 - 90).toDouble())
                val major = i % 3 == 0
                val r1 = outer
                val r2 = outer - (if (major) 7.dp.toPx() else 4.dp.toPx())
                drawLine(
                    color = if (major) Color(0x66FFB18A) else Color(0x33FFFFFF),
                    start = Offset(
                        center.x + kotlin.math.cos(angle).toFloat() * r1,
                        center.y + kotlin.math.sin(angle).toFloat() * r1
                    ),
                    end = Offset(
                        center.x + kotlin.math.cos(angle).toFloat() * r2,
                        center.y + kotlin.math.sin(angle).toFloat() * r2
                    ),
                    strokeWidth = (if (major) 1.6.dp else 1.dp).toPx(),
                    cap = StrokeCap.Round
                )
            }
            val ringInset = side * 0.13f
            drawArc(
                color = Amber,
                startAngle = -100f,
                sweepAngle = 255f,
                useCenter = false,
                topLeft = Offset(ringInset, ringInset),
                size = Size(side - ringInset * 2, side - ringInset * 2),
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(
                color = Color(0xFF0A1714),
                radius = side * 0.335f,
                center = center
            )
        }
        if (target != null) {
            AppAvatar(
                packageName = target.packageName,
                label = target.label,
                size = dialSize * 0.5f,
                corner = dialSize * 0.5f
            )
        } else {
            Box(
                modifier = Modifier
                    .size(dialSize * 0.5f)
                    .clip(CircleShape)
                    .background(Amber),
                contentAlignment = Alignment.Center
            ) {
                MiniLatchGlyph(Modifier.size(dialSize * 0.26f), tint = Ink)
            }
        }
    }
}

@Composable
fun MiniLatchGlyph(modifier: Modifier = Modifier, tint: Color) {
    Canvas(modifier) {
        val w = size.width
        val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Round)
        drawArc(
            color = tint,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.27f, w * 0.12f),
            size = Size(w * 0.46f, w * 0.46f),
            style = stroke
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.16f, w * 0.42f),
            size = Size(w * 0.68f, w * 0.46f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
        )
        drawCircle(color = Color(0xFFFF7A3D), radius = w * 0.075f, center = Offset(w * 0.5f, w * 0.62f))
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
            .background(CardHi),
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
                style = MaterialTheme.typography.headlineMedium,
                color = AmberLight
            )
        }
    }
}

@Composable
private fun SectionHeader(index: String, title: String, hint: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(9.dp))
                .background(AmberWash)
                .border(1.dp, Amber.copy(alpha = 0.35f), RoundedCornerShape(9.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Text(index, style = MaterialTheme.typography.labelSmall, color = AmberLight)
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Cream)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

@Composable
private fun TargetSection(target: TargetApp?, onPick: () -> Unit) {
    Column {
        SectionHeader("01", "Locked app", "What stays on screen")
        Spacer(Modifier.height(11.dp))
        Surface(
            onClick = onPick,
            shape = RoundedCornerShape(22.dp),
            color = Card,
            border = BorderStroke(1.dp, if (target != null) CardStroke else Amber.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (target != null) {
                    AppAvatar(target.packageName, target.label, 48.dp, 15.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(AmberWash)
                            .border(1.dp, Amber.copy(alpha = 0.35f), RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+", style = MaterialTheme.typography.headlineMedium, color = AmberLight)
                    }
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = target?.label ?: "Choose an app",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                        color = Cream,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = target?.packageName ?: "Any installed app you can launch",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (target == null) "Pick" else "Change",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                    color = AmberLight,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(AmberWash)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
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
        SectionHeader("02", "Guardrails", "Shape how the session behaves")
        Spacer(Modifier.height(11.dp))

        TimeLimitControl(minutes = config.minutes, onSetMinutes = onSetMinutes)
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OptionTile(
                modifier = Modifier.weight(1f),
                kind = OptionKind.TOUCH,
                title = "Touch lock",
                description = "Ignore touches and show a rest shield.",
                checked = config.touchLock,
                onToggle = onToggleTouch
            )
            OptionTile(
                modifier = Modifier.weight(1f),
                kind = OptionKind.ROTATE,
                title = "Rotation lock",
                description = "Hold the screen at its current angle.",
                checked = config.rotationLock,
                onToggle = onToggleRotation
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OptionTile(
                modifier = Modifier.weight(1f),
                kind = OptionKind.VOLUME,
                title = "Volume keys",
                description = "Mute single volume presses in session.",
                checked = config.blockVolumeKeys,
                onToggle = onToggleVolume
            )
            OptionTile(
                modifier = Modifier.weight(1f),
                kind = OptionKind.ALERT,
                title = "Priority exits",
                description = "End for calls and chosen apps.",
                checked = config.autoDeactivate,
                onToggle = onToggleAutoExit
            )
        }
        Spacer(Modifier.height(10.dp))

        PriorityAppsCard(
            config = config,
            apps = apps,
            onOpenPriority = onOpenPriority
        )
        Spacer(Modifier.height(10.dp))

        PasscodeCard(hasPin = config.hasPin, onOpenPin = onOpenPin)
    }
}

@Composable
private fun TimeLimitControl(minutes: Int, onSetMinutes: (Int) -> Unit) {
    val options = remember {
        listOf(0 to "Off", 1 to "1m", 5 to "5m", 15 to "15m", 30 to "30m", 60 to "60m")
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Card)
            .border(1.dp, CardStroke, RoundedCornerShape(20.dp))
            .padding(horizontal = 13.dp, vertical = 13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("TIME LIMIT", style = MaterialTheme.typography.labelSmall, color = Muted)
            Spacer(Modifier.weight(1f))
            Text(
                text = when {
                    minutes <= 0 -> "No limit"
                    minutes >= 60 -> "1 hour"
                    else -> "$minutes min"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (minutes > 0) AmberLight else CreamDim
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, label) ->
                val selected = minutes == value
                Surface(
                    onClick = { onSetMinutes(value) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) Amber else CardHi,
                    border = BorderStroke(1.dp, if (selected) Amber else CardStroke),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                            color = if (selected) Ink else CreamDim,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private enum class OptionKind { TOUCH, ROTATE, VOLUME, ALERT }

@Composable
private fun OptionTile(
    modifier: Modifier,
    kind: OptionKind,
    title: String,
    description: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(22.dp),
        color = if (checked) AmberWash else Card,
        border = BorderStroke(1.dp, if (checked) Amber.copy(alpha = 0.72f) else CardStroke),
        modifier = modifier
            .height(134.dp)
            .semantics {
                role = Role.Switch
                stateDescription = if (checked) "On" else "Off"
            }
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (checked) Amber.copy(alpha = 0.2f) else CardHi),
                    contentAlignment = Alignment.Center
                ) {
                    OptionIcon(kind, if (checked) AmberLight else Mint, Modifier.size(20.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (checked) "ON" else "OFF",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp),
                    color = if (checked) AmberLight else MutedDim
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                color = Cream,
                maxLines = 1
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                color = Muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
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
                drawLine(tint, p, Offset(p.x - w * 0.2f, p.y - w * 0.03f), strokeWidth = stroke.width)
                drawLine(tint, p, Offset(p.x - w * 0.03f, p.y - w * 0.19f), strokeWidth = stroke.width)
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
                drawLine(tint, Offset(w * 0.22f, w * 0.4f), Offset(w * 0.14f, w * 0.72f), strokeWidth = stroke.width)
                drawLine(tint, Offset(w * 0.78f, w * 0.4f), Offset(w * 0.86f, w * 0.72f), strokeWidth = stroke.width)
                drawLine(tint, Offset(w * 0.14f, w * 0.72f), Offset(w * 0.86f, w * 0.72f), strokeWidth = stroke.width)
                drawLine(tint, Offset(w * 0.5f, w * 0.05f), Offset(w * 0.5f, w * 0.12f), strokeWidth = stroke.width)
                drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.5f, w * 0.85f))
            }
        }
    }
}

@Composable
private fun PriorityAppsCard(config: SessionConfig, apps: List<AppEntry>, onOpenPriority: () -> Unit) {
    val context = LocalContext.current
    val names = remember(config.priorityApps, apps) {
        config.priorityApps.map { pkg ->
            apps.firstOrNull { it.packageName == pkg }?.label ?: InstalledApps.label(context, pkg)
        }.sortedBy { it.lowercase() }
    }
    val detail = when {
        !config.autoDeactivate -> "Auto-exit is off. Turn Priority exits on first."
        names.isEmpty() -> "No wake-up apps picked · calls and alarms still exit"
        else -> names.take(2).joinToString(", ") + if (names.size > 2) "  +${names.size - 2}" else ""
    }
    Surface(
        onClick = onOpenPriority,
        shape = RoundedCornerShape(20.dp),
        color = Card,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(CardHi),
                contentAlignment = Alignment.Center
            ) {
                OptionIcon(OptionKind.ALERT, Mint, Modifier.size(19.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text("Wake-up apps", style = MaterialTheme.typography.titleSmall, color = Cream)
                Spacer(Modifier.height(2.dp))
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text("Edit ›", style = MaterialTheme.typography.labelMedium, color = AmberLight)
        }
    }
}

@Composable
private fun PasscodeCard(hasPin: Boolean, onOpenPin: () -> Unit) {
    Surface(
        onClick = onOpenPin,
        shape = RoundedCornerShape(20.dp),
        color = Card,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(AmberWash),
                contentAlignment = Alignment.Center
            ) {
                MiniLatchGlyph(Modifier.size(19.dp), tint = AmberLight)
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text("Exit passcode", style = MaterialTheme.typography.titleSmall, color = Cream)
                Spacer(Modifier.height(2.dp))
                Text(
                    if (hasPin) "4 digits required after the exit combo" else "Optional · the combo ends the session",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (hasPin) "CHANGE" else "SET",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = AmberLight
            )
        }
    }
}

@Composable
private fun HoldingNote(hasPin: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Card.copy(alpha = 0.55f))
            .border(1.dp, CardStroke.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Text("HOW THE LATCH HOLDS", style = MaterialTheme.typography.labelSmall, color = AmberLight)
        Spacer(Modifier.height(10.dp))
        HoldLine("Top bar, quick settings and notification shade are switched off.")
        HoldLine("Home, Recents and the navigation bar are sealed by screen pinning.")
        HoldLine("If Android drops the pin, the watchdog brings the app straight back.")
        HoldLine(
            if (hasPin) "Only the exit combo plus your 4-digit passcode ends the session."
            else "Only holding Vol ↑ + Vol ↓ together opens the exit sheet."
        )
        Spacer(Modifier.height(11.dp))
        Text(
            "Calls and priority alerts unlock the session at once so you can respond. Latch exits cleanly whenever the guard stops.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
            color = MutedDim
        )
    }
}

@Composable
private fun HoldLine(text: String) {
    Row(
        modifier = Modifier.padding(bottom = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(Amber)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
            color = CreamDim
        )
    }
}

@Composable
private fun LastEndCard(info: SessionEndInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val ago = remember(info.at) { relativeTime(context, info.at) }
    val duration = remember(info.durationMs) { durationText(info.durationMs) }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = AmberWash.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, Amber.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 13.dp, bottom = 13.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "LAST SESSION  ·  ${ago.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = AmberLight
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = info.reason.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = Cream
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = listOf(
                        info.detail.takeIf { it.isNotBlank() },
                        info.targetLabel.takeIf { it.isNotBlank() }?.let { "Locked app: $it" },
                        duration
                    ).filterNotNull().joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = CreamDim
                )
            }
            Text(
                text = "×",
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                color = Muted,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .semantics { contentDescription = "Dismiss last session" }
            )
        }
    }
}

@Composable
private fun NoticeBanner(text: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF2A1C15))
            .border(1.dp, Amber.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(Amber)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
            color = Cream,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "×",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp),
            color = CreamDim,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .padding(horizontal = 9.dp, vertical = 3.dp)
                .semantics { contentDescription = "Dismiss message" }
        )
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
    targetLabel: String?,
    helperName: String,
    onStart: () -> Unit,
    onOpenSetup: () -> Unit,
    onPickApp: () -> Unit
) {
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
                    listOf(Color.Transparent, Ink.copy(alpha = 0.96f), Ink, Ink)
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp, bottom = 11.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Button(
                onClick = onClick,
                enabled = !sessionActive && !busy,
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (ready) Amber else AmberLight,
                    contentColor = Ink,
                    disabledContainerColor = Card,
                    disabledContentColor = CreamDim
                ),
                contentPadding = PaddingValues(horizontal = 20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(19.dp),
                        color = Ink,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold)
                )
                if (!sessionActive && !busy && hasTarget) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "▸",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        color = Ink.copy(alpha = 0.72f)
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
            if (ready && hasTarget) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text("or hold", style = MaterialTheme.typography.bodySmall, color = Muted)
                    Spacer(Modifier.width(6.dp))
                    KeyCap("VOL ↑")
                    Text("  +  ", style = MaterialTheme.typography.labelMedium, color = AmberLight)
                    KeyCap("VOL ↓")
                    Spacer(Modifier.width(6.dp))
                    Text("together", style = MaterialTheme.typography.bodySmall, color = Muted)
                }
            } else if (ready) {
                Text(
                    "Pick an app above · then hold Vol ↑ + Vol ↓ to start",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    "$helperName helper · finish setup to switch on the guard, alerts and calls",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = Muted,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun KeyCap(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(CardHi)
            .border(1.dp, CardStroke, RoundedCornerShape(7.dp))
            .padding(horizontal = 7.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.6.sp),
            color = Cream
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
