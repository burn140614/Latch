package com.burn140614.latch.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    val colors = MaterialTheme.colorScheme

    BackHandler(enabled = step > 0) { step -= 1 }
    LaunchedEffect(step) { scroll.scrollTo(0) }

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(Modifier.fillMaxSize()) {
            OnboardingTopBar(step = step, onSkip = vm::finishOnboarding)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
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
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LatchMark(size = 32.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Latch",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (step > 0) {
                OneUiTextButton(
                    text = "Skip",
                    onClick = onSkip,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.semantics { contentDescription = "Skip setup guide" }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(ONBOARDING_STEPS) { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (index <= step) colors.primary else colors.surfaceContainerHigh)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Step ${step + 1} of $ONBOARDING_STEPS",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun OnboardingFooter(
    step: Int,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onLater: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (step == 0) {
            OneUiPrimaryButton(
                text = "Set up Shizuku",
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(2.dp))
            OneUiTextButton(
                text = "I'll do it later",
                onClick = onLater,
                color = colors.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OneUiTonalButton(
                    text = "Back",
                    onClick = onBack,
                    modifier = Modifier.weight(1f),
                    height = 54.dp
                )
                OneUiPrimaryButton(
                    text = if (step == ONBOARDING_STEPS - 1) "Start using Latch" else "Continue",
                    onClick = onContinue,
                    modifier = Modifier.weight(1.6f),
                    height = 54.dp
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "Welcome to Latch",
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 32.sp, lineHeight = 38.sp),
            color = colors.onBackground
        )
        Text(
            text = "Keep one app on screen until you decide to unlock it.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant
        )
        OneUiCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "What you need",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                Spacer(Modifier.height(12.dp))
                InfoLine(
                    title = "Shizuku or root",
                    text = "Lets Latch use Android's screen pinning and hide the system bars."
                )
                Spacer(Modifier.height(11.dp))
                InfoLine(
                    title = "Latch Guard",
                    text = "An accessibility service for the exit combo and exit sheet."
                )
                Spacer(Modifier.height(11.dp))
                InfoLine(
                    title = "Notification watch",
                    text = "Ends a session for calls, alarms and chosen apps."
                )
            }
        }
        OneUiCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "How a session works",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                Spacer(Modifier.height(10.dp))
                ShortLine("Pick an app and options.")
                ShortLine("Tap Start session or hold Vol ↑ + Vol ↓.")
                ShortLine("Hold Vol ↑ + Vol ↓ in the app to open the exit sheet.")
            }
        }
    }
}

@Composable
private fun ShizukuStep(status: SetupStatus, vm: LatchViewModel) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Set up Shizuku",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.onBackground
        )
        Text(
            text = "Shizuku lets Latch lock apps without root. Start it again after each restart.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
        ShizukuStatusCard(status = status, vm = vm)
        NumberedCard(
            number = "1",
            title = "Turn on Wireless debugging",
            text = "In Settings, open About phone › Software information and tap Build number 7 times. Then turn on Wireless debugging in Developer options and connect to Wi-Fi.",
            actionLabel = "Open developer options",
            onAction = vm::openDeveloperOptions
        )
        NumberedCard(
            number = "2",
            title = "Start Shizuku",
            text = "Open Shizuku and follow its pairing steps for Wireless debugging. Allow notifications so it can show the pairing code.",
            actionLabel = "Open Shizuku",
            onAction = vm::openShizuku,
            done = status.shizukuBinderAlive
        )
        NumberedCard(
            number = "3",
            title = "Allow Latch",
            text = "Come back and tap Grant access above, then choose Allow.",
            done = status.shizukuGranted
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShizukuStatusCard(status: SetupStatus, vm: LatchViewModel) {
    val colors = MaterialTheme.colorScheme
    val ready = status.shizukuGranted
    val installed = status.shizukuInstalled
    val alive = status.shizukuBinderAlive
    val title: String
    val detail: String
    when {
        ready -> {
            title = "Shizuku is connected"
            detail = "Latch is allowed to use Shizuku."
        }
        !installed -> {
            title = "Install Shizuku"
            detail = "Install Shizuku from the official website, then open it."
        }
        !alive -> {
            title = "Start Shizuku"
            detail = "Shizuku is installed but not running. Open it and start the service."
        }
        else -> {
            title = "Allow Latch"
            detail = "Shizuku is running. Latch needs your permission to use it."
        }
    }
    OneUiCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (ready) colors.latchSuccess else colors.primary)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = if (ready) "Connected" else "Next step",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (ready) colors.latchSuccess else colors.primary
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    ready -> {}
                    !installed -> OneUiSmallButton(
                        label = "Get Shizuku",
                        onClick = vm::openShizuku,
                        primary = true
                    )
                    !alive -> OneUiSmallButton(
                        label = "Open Shizuku",
                        onClick = vm::openShizuku,
                        primary = true
                    )
                    else -> OneUiSmallButton(
                        label = "Grant access",
                        onClick = vm::requestShizukuPermission,
                        primary = true
                    )
                }
                OneUiSmallButton(
                    label = "Recheck",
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
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Turn on Latch",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.onBackground
        )
        Text(
            text = "One tap turns on the guard, notification watch and phone permissions.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
        if (status.selectedBackend == Backend.ROOT) {
            OneUiCard(
                modifier = Modifier.fillMaxWidth(),
                color = colors.primaryContainer
            ) {
                Text(
                    text = "Root is selected. To follow this guide, switch to Shizuku in Setup on the home screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }
        OneUiPrimaryButton(
            text = if (busy) "Setting things up…" else "Set it up for me",
            onClick = vm::runAutoSetup,
            enabled = status.privilegeReady && !busy,
            loading = busy,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = if (status.privilegeReady) {
                "It never turns off other accessibility services."
            } else {
                "Go back and connect Shizuku first, or finish this later from Setup."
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
                    caption = when {
                        status.privilegeReady -> ""
                        status.selectedBackend == Backend.SHIZUKU -> "Connect Shizuku on the previous step"
                        else -> "Root is required"
                    },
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
        if (status.allReady) {
            OneUiCard(
                modifier = Modifier.fillMaxWidth(),
                color = colors.latchSuccessContainer
            ) {
                Text(
                    text = "All set. Pick an app and start a session.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.latchOnSuccessContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun HowToStep() {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "How to use Latch",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.onBackground
        )
        Text(
            text = "A session keeps one app on screen until you unlock it.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
        OneUiCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                NumberedRow(
                    number = "1",
                    title = "Pick an app",
                    text = "Tap Choose an app on the home screen."
                )
                OneUiDivider(startIndent = 60.dp)
                NumberedRow(
                    number = "2",
                    title = "Add options",
                    text = "Set a time limit, touch lock or an exit passcode if you want."
                )
                OneUiDivider(startIndent = 60.dp)
                NumberedRow(
                    number = "3",
                    title = "Start",
                    text = "Tap Start session or hold Vol ↑ + Vol ↓ together."
                )
                OneUiDivider(startIndent = 60.dp)
                NumberedRow(
                    number = "4",
                    title = "Exit",
                    text = "Hold Vol ↑ + Vol ↓ in the app, enter your passcode, then tap End session."
                )
            }
        }
        OneUiCard(
            modifier = Modifier.fillMaxWidth(),
            color = colors.surfaceContainerLow
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = "Good to know",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Calls and alarms always end a session so you can answer. You can reopen this guide from Setup on the home screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun InfoLine(title: String, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(colors.primary)
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                color = colors.onSurface
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ShortLine(text: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.padding(bottom = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .padding(top = 7.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(colors.primary)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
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
    val colors = MaterialTheme.colorScheme
    OneUiCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (done) colors.latchSuccessContainer else colors.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    if (done) {
                        CheckIcon(tint = colors.latchSuccess, size = 15.dp)
                    } else {
                        Text(
                            text = number,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary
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
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(12.dp))
                OneUiSmallButton(
                    label = actionLabel,
                    onClick = onAction,
                    modifier = Modifier.padding(start = 40.dp)
                )
            }
        }
    }
}

@Composable
private fun NumberedRow(number: String, title: String, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                color = colors.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}
