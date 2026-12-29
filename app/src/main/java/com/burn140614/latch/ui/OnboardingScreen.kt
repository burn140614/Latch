package com.burn140614.latch.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.burn140614.latch.core.Backend

private const val ONBOARDING_STEPS = 4

@Composable
fun OnboardingScreen(
    vm: LatchViewModel,
    onRequestRuntimePermissions: () -> Unit
) {
    val state by vm.state.collectAsState()
    val status = state.status
    var step by rememberSaveable { mutableStateOf(0) }
    val scroll = rememberScrollState()

    BackHandler(enabled = step > 0) { step -= 1 }
    LaunchedEffect(step) { scroll.scrollTo(0) }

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
            OnboardingTopBar(step = step, onSkip = vm::finishOnboarding)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp)
                    .padding(top = 10.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                when (step) {
                    0 -> WelcomeStep()
                    1 -> ShizukuStep(status = status, vm = vm)
                    2 -> PermissionStep(
                        status = status,
                        busy = state.busy,
                        vm = vm,
                        onRequestRuntimePermissions = onRequestRuntimePermissions
                    )
                    else -> HowToStep()
                }
            }
            OnboardingFooter(
                step = step,
                onBack = { step = (step - 1).coerceAtLeast(0) },
                onContinue = {
                    if (step < ONBOARDING_STEPS - 1) step += 1 else vm.finishOnboarding()
                },
                onLater = vm::finishOnboarding
            )
        }
    }
}

@Composable
private fun OnboardingTopBar(step: Int, onSkip: () -> Unit) {
    Column(
        Modifier
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Amber),
                contentAlignment = Alignment.Center
            ) {
                MiniLatchGlyph(Modifier.size(23.dp), tint = Ink)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Latch",
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp, lineHeight = 26.sp),
                    color = Cream
                )
                Text(
                    text = if (step == 0) "FIRST-RUN GUIDE" else "STEP ${step + 1} OF $ONBOARDING_STEPS",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.6.sp),
                    color = AmberLight
                )
            }
            if (step > 0) {
                Text(
                    text = "Skip",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                    color = Muted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onSkip)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .semantics { contentDescription = "Skip setup guide" }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(ONBOARDING_STEPS) { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (index <= step) Amber else CardStroke)
                )
            }
        }
    }
}

@Composable
private fun OnboardingFooter(
    step: Int,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onLater: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (step == 0) {
            PrimaryAction(
                label = "Set up Shizuku",
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "I'll do it later",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                color = Muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onLater)
                    .padding(horizontal = 16.dp, vertical = 11.dp)
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onBack,
                    shape = RoundedCornerShape(19.dp),
                    color = Card,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Back",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                            color = Cream
                        )
                    }
                }
                PrimaryAction(
                    label = if (step == ONBOARDING_STEPS - 1) "Start using Latch" else "Continue",
                    onClick = onContinue,
                    modifier = Modifier.weight(1.7f)
                )
            }
        }
    }
}

@Composable
private fun PrimaryAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(19.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Amber,
            contentColor = Ink,
            disabledContainerColor = CardHi,
            disabledContentColor = Muted
        ),
        contentPadding = PaddingValues(horizontal = 18.dp),
        modifier = modifier.height(54.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
private fun WelcomeStep() {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column {
            SectionLabel("WELCOME")
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Lock one app.\nKeep it there.",
                style = MaterialTheme.typography.displayLarge,
                color = Cream
            )
            Spacer(Modifier.height(9.dp))
            Text(
                text = "Latch turns your phone into a single-app device for a while. Hand the phone over, and leave the session only through the button combo and your passcode.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = Muted
            )
        }
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF1D3832),
            border = BorderStroke(1.dp, CardStroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(17.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("WHAT LATCH SETS UP", style = MaterialTheme.typography.labelSmall, color = AmberLight)
                InfoLine(
                    title = "Shizuku (no root)",
                    text = "Lets Latch use Android's own screen pinning and system-bar controls. The next step shows how to install and start it."
                )
                InfoLine(
                    title = "Latch Guard",
                    text = "An accessibility service that reads Vol ↑ + Vol ↓, shows the exit sheet and blocks edge swipes during a session."
                )
                InfoLine(
                    title = "Notification watch",
                    text = "Ends the session when a call, alarm or alert from a wake-up app arrives."
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Card,
            border = BorderStroke(1.dp, CardStroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("HOW A SESSION WORKS", style = MaterialTheme.typography.labelSmall, color = Mint)
                Spacer(Modifier.height(9.dp))
                ShortLine("Pick an app and optional guardrails on the home screen.")
                ShortLine("Start with Start session, or hold Vol ↑ + Vol ↓ together.")
                ShortLine("Hold Vol ↑ + Vol ↓ again in the locked app to open the exit sheet.")
            }
        }
    }
}

@Composable
private fun ShizukuStep(status: SetupStatus, vm: LatchViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            SectionLabel("STEP 1 · SHIZUKU")
            Spacer(Modifier.height(6.dp))
            Text("Set up Shizuku", style = MaterialTheme.typography.headlineLarge, color = Cream)
            Spacer(Modifier.height(7.dp))
            Text(
                text = "Shizuku lets Latch run shell commands without root. It works through Android's Wireless debugging. Start it once, and again after each reboot.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                color = Muted
            )
        }
        ShizukuStatusCard(status = status, vm = vm)
        NumberedCard(
            number = "1",
            title = "Turn on Wireless debugging",
            text = "In Settings, open About phone › Software information and tap Build number 7 times. Then open Developer options, turn on Wireless debugging and keep Wi-Fi connected.",
            actionLabel = "Open developer options",
            onAction = vm::openDeveloperOptions
        )
        NumberedCard(
            number = "2",
            title = "Pair and start Shizuku",
            text = "Open the Shizuku app and follow its pairing steps for Wireless debugging. Then tap Start. Allow notifications so Shizuku can show the pairing code.",
            actionLabel = "Open Shizuku",
            onAction = vm::openShizuku,
            done = status.shizukuBinderAlive
        )
        NumberedCard(
            number = "3",
            title = "Allow Latch",
            text = "Come back here, tap Grant access in the card above and choose Allow. If Shizuku stops after a reboot, open it and start it again.",
            done = status.shizukuGranted
        )
    }
}

@Composable
private fun ShizukuStatusCard(status: SetupStatus, vm: LatchViewModel) {
    val ready = status.shizukuGranted
    val installed = status.shizukuInstalled
    val alive = status.shizukuBinderAlive
    val title: String
    val detail: String
    val badge: String
    when {
        ready -> {
            title = "Shizuku is connected"
            detail = "Latch is allowed to use Shizuku."
            badge = "CONNECTED"
        }
        !installed -> {
            title = "Install Shizuku"
            detail = "Shizuku is not installed yet. Get it from the official Shizuku website, then open it."
            badge = "NEXT"
        }
        !alive -> {
            title = "Start Shizuku"
            detail = "Shizuku is installed but not running. Open Shizuku and start the service."
            badge = "NEXT"
        }
        else -> {
            title = "Allow Latch"
            detail = "Shizuku is running. Latch needs your permission to use it."
            badge = "NEXT"
        }
    }
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Card,
        border = BorderStroke(1.dp, if (ready) Mint.copy(alpha = 0.45f) else CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (ready) Mint else Amber)
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Cream
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (ready) Mint else AmberLight
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                color = Muted
            )
            Spacer(Modifier.height(11.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    ready -> {}
                    !installed -> OnboardingSmallAction(
                        label = "Get Shizuku",
                        primary = true,
                        onClick = vm::openShizuku
                    )
                    !alive -> OnboardingSmallAction(
                        label = "Open Shizuku",
                        primary = true,
                        onClick = vm::openShizuku
                    )
                    else -> OnboardingSmallAction(
                        label = "Grant access",
                        primary = true,
                        onClick = vm::requestShizukuPermission
                    )
                }
                OnboardingSmallAction(
                    label = "Recheck",
                    primary = false,
                    onClick = vm::recheckShizuku
                )
            }
        }
    }
}

@Composable
private fun PermissionStep(
    status: SetupStatus,
    busy: Boolean,
    vm: LatchViewModel,
    onRequestRuntimePermissions: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            SectionLabel("STEP 2 · PERMISSIONS")
            Spacer(Modifier.height(6.dp))
            Text("Switch on Latch", style = MaterialTheme.typography.headlineLarge, color = Cream)
            Spacer(Modifier.height(7.dp))
            Text(
                text = "One tap turns on Latch Guard, the notification watch and the phone permissions. You can also switch each one on by hand below.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                color = Muted
            )
        }
        if (status.selectedBackend == Backend.ROOT) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = AmberWash,
                border = BorderStroke(1.dp, Amber.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Root is selected as the helper. To follow this guide, change it to Shizuku in Set up on the home screen.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = AmberLight,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)
                )
            }
        }
        Button(
            onClick = vm::runAutoSetup,
            enabled = status.privilegeReady && !busy,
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
            if (busy) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Ink, strokeWidth = 2.dp)
                Spacer(Modifier.width(9.dp))
            }
            Text(
                text = if (busy) "Setting things up…" else "Set it up for me",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold)
            )
        }
        Text(
            text = if (status.privilegeReady) {
                "Turns on Latch Guard, the notification watch, and phone + alert permissions. It never removes another accessibility service."
            } else {
                "Go back to step 1 and connect Shizuku first, or continue and finish setup later from Set up on the home screen."
            },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
            color = Muted,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChecklistRow(
                ready = status.privilegeReady,
                title = "Privileged helper",
                caption = when {
                    status.privilegeReady ->
                        "${status.selectedBackend.title} is ready to pin apps and seal system bars"
                    status.selectedBackend == Backend.SHIZUKU ->
                        "Connect Shizuku on the previous step"
                    else ->
                        "Root is required for pinning and system-bar control"
                },
                actionLabel = null,
                onAction = {}
            )
            ChecklistRow(
                ready = status.accessibilityReady,
                title = "Latch Guard",
                caption = when {
                    status.accessibilityReady ->
                        "Reads Vol ↑ + Vol ↓, filters hardware nav keys, draws the exit sheet"
                    status.accessibilitySettingOn ->
                        "Switched on · waiting for Android to bind the guard"
                    else ->
                        "Accessibility service for the combo, hardware keys and exit sheet"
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
        if (status.allReady) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF1D2E2A),
                border = BorderStroke(1.dp, Mint.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "All set. Latch is ready to lock an app.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = Mint,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                )
            }
        } else {
            Text(
                text = "Not finished? You can complete these steps later from Set up on the home screen.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                color = MutedDim,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun HowToStep() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            SectionLabel("STEP 3 · HOW TO USE")
            Spacer(Modifier.height(6.dp))
            Text("How to use Latch", style = MaterialTheme.typography.headlineLarge, color = Cream)
            Spacer(Modifier.height(7.dp))
            Text(
                text = "A session keeps one app on screen. You control the exit.",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                color = Muted
            )
        }
        NumberedCard(
            number = "1",
            title = "Pick an app",
            text = "On the home screen, tap Choose an app and pick the app to lock."
        )
        NumberedCard(
            number = "2",
            title = "Set guardrails (optional)",
            text = "Add a time limit, touch lock, rotation lock, wake-up apps, or a 4-digit exit passcode."
        )
        NumberedCard(
            number = "3",
            title = "Start the session",
            text = "Tap Start session, or hold Vol ↑ + Vol ↓ together for about a second on the Latch screen."
        )
        NumberedCard(
            number = "4",
            title = "Exit the same way",
            text = "In the locked app, hold Vol ↑ + Vol ↓ together. Enter your passcode if you set one, then tap End session."
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF1D2E2A),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(15.dp)) {
                Text("GOOD TO KNOW", style = MaterialTheme.typography.labelSmall, color = Mint)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Calls and alarms always end a session so you can answer. Latch Guard must stay switched on. You can open this guide again from Set up on the home screen.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = CreamDim
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = AmberLight)
}

@Composable
private fun InfoLine(title: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(Amber)
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp),
                color = Cream
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                color = Muted
            )
        }
    }
}

@Composable
private fun ShortLine(text: String) {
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
private fun NumberedCard(
    number: String,
    title: String,
    text: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    done: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Card,
        border = BorderStroke(1.dp, if (done) Mint.copy(alpha = 0.35f) else CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (done) MintDeep else CardHi)
                        .border(
                            1.dp,
                            if (done) Mint.copy(alpha = 0.55f) else CardStroke,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (done) "✓" else number,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (done) Mint else AmberLight
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.5.sp),
                        color = Cream
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                        color = Muted
                    )
                }
            }
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(10.dp))
                OnboardingSmallAction(
                    label = actionLabel,
                    primary = false,
                    onClick = onAction,
                    modifier = Modifier.padding(start = 37.dp)
                )
            }
        }
    }
}

@Composable
private fun OnboardingSmallAction(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = if (primary) Amber else AmberWash,
        border = if (primary) null else BorderStroke(1.dp, Amber.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            color = if (primary) Ink else AmberLight,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)
        )
    }
}
