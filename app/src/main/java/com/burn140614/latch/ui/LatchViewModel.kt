package com.burn140614.latch.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.burn140614.latch.access.LatchAccessibilityService
import com.burn140614.latch.core.AppSetup
import com.burn140614.latch.core.AppEntry
import com.burn140614.latch.core.Backend
import com.burn140614.latch.core.InstalledApps
import com.burn140614.latch.core.LatchStore
import com.burn140614.latch.core.Privilege
import com.burn140614.latch.core.SessionConfig
import com.burn140614.latch.core.SessionController
import com.burn140614.latch.core.SessionEndInfo
import com.burn140614.latch.core.TargetApp
import com.burn140614.latch.core.UpdateCheckResult
import com.burn140614.latch.core.UpdateInfo
import com.burn140614.latch.core.UpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.util.concurrent.atomic.AtomicBoolean

data class SetupStatus(
    val privilegeReady: Boolean = false,
    val privilegeDetail: String = "",
    val selectedBackend: Backend = Backend.SHIZUKU,
    val shizukuInstalled: Boolean = false,
    val shizukuBinderAlive: Boolean = false,
    val shizukuGranted: Boolean = false,
    val rootAvailable: Boolean = false,
    val accessibilityReady: Boolean = false,
    val accessibilitySettingOn: Boolean = false,
    val notificationAccess: Boolean = false,
    val phonePermission: Boolean = false,
    val notificationPermission: Boolean = false
) {
    val permissionsReady: Boolean get() = phonePermission && notificationPermission
    val allReady: Boolean get() =
        privilegeReady && accessibilityReady && notificationAccess && permissionsReady
    val readySteps: Int get() = listOf(
        privilegeReady,
        accessibilityReady,
        notificationAccess,
        permissionsReady
    ).count { it }
    val remainingSteps: Int get() = 4 - readySteps
}

enum class UpdateCheckState { IDLE, CHECKING, UP_TO_DATE, AVAILABLE, ERROR }

data class UiState(
    val config: SessionConfig? = null,
    val status: SetupStatus = SetupStatus(),
    val apps: List<AppEntry> = emptyList(),
    val loadingApps: Boolean = true,
    val sessionActive: Boolean = false,
    val lastEnd: SessionEndInfo? = null,
    val notice: String? = null,
    val busy: Boolean = false,
    val showSetup: Boolean = false,
    val showOnboarding: Boolean = false,
    val showAppPicker: Boolean = false,
    val showPriority: Boolean = false,
    val showPin: Boolean = false,
    val autoCheckUpdates: Boolean = true,
    val showSettings: Boolean = false,
    val showUpdatePrompt: Boolean = false,
    val updateCheck: UpdateCheckState = UpdateCheckState.IDLE,
    val update: UpdateInfo? = null,
    val updateError: String? = null,
    val updateDownloading: Boolean = false,
    val updateProgress: Int = 0,
    val updateInstallMessage: String? = null
)

class LatchViewModel(app: Application) : AndroidViewModel(app) {
    private val ctx = app.applicationContext
    private val store = LatchStore(ctx)
    private val _state = MutableStateFlow(
        UiState(
            config = store.config(),
            showOnboarding = store.shouldShowOnboarding(),
            autoCheckUpdates = store.autoCheckUpdates()
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var pollJob: Job? = null
    private val refreshing = AtomicBoolean(false)
    private var rootProbedOnce = false

    init {
        refresh(reloadApps = true, forceRoot = store.config().backend == Backend.ROOT)
        if (store.autoCheckUpdates()) checkForUpdates(manual = false)
    }

    fun onResume() {
        refresh(reloadApps = _state.value.apps.isEmpty())
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(850L)
                refresh()
            }
        }
    }

    fun onPause() {
        pollJob?.cancel()
        pollJob = null
    }

    private fun buildStatus(cfg: SessionConfig, refreshPrivilege: Boolean = true): SetupStatus {
        if (refreshPrivilege) Privilege.refreshShizuku()
        return SetupStatus(
            privilegeReady = Privilege.backend(ctx) != null,
            privilegeDetail = Privilege.detail(ctx),
            selectedBackend = cfg.backend,
            shizukuInstalled = AppSetup.isShizukuInstalled(ctx),
            shizukuBinderAlive = Privilege.shizukuBinderAlive,
            shizukuGranted = Privilege.shizukuGranted,
            rootAvailable = Privilege.rootAvailable,
            accessibilityReady = LatchAccessibilityService.isRunning,
            accessibilitySettingOn = AppSetup.isAccessibilitySettingOn(ctx),
            notificationAccess = AppSetup.isNotificationAccessGranted(ctx),
            phonePermission = AppSetup.hasPhonePermission(ctx),
            notificationPermission = AppSetup.hasNotificationPermission(ctx)
        )
    }

    /** Non-suspending snapshot refresh for actions that just changed local settings. */
    fun refreshNow() {
        val cfg = store.config()
        val status = buildStatus(cfg)
        val pending = SessionController.popNotice()
        _state.update { old ->
            old.copy(
                config = cfg,
                autoCheckUpdates = store.autoCheckUpdates(),
                status = status,
                sessionActive = SessionController.isActive || SessionController.isStarting,
                lastEnd = store.lastEnd(),
                notice = pending ?: old.notice
            )
        }
    }

    fun refresh(forceRoot: Boolean = false, reloadApps: Boolean = false) {
        if (!refreshing.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val needRootProbe = _state.value.config?.backend == Backend.ROOT &&
                    (forceRoot || !rootProbedOnce)
                val apps = if (reloadApps || _state.value.apps.isEmpty()) {
                    withContext(Dispatchers.IO) { InstalledApps.loadLaunchable(ctx) }
                } else _state.value.apps
                withContext(Dispatchers.IO) {
                    Privilege.refreshShizuku()
                    if (needRootProbe) {
                        rootProbedOnce = true
                        Privilege.probeRoot(forceRoot)
                    }
                }
                val cfg = store.config()
                val status = buildStatus(cfg, refreshPrivilege = false)
                val pending = SessionController.popNotice()
                val active = SessionController.isActive || SessionController.isStarting
                _state.update { old ->
                    old.copy(
                        config = cfg,
                        autoCheckUpdates = store.autoCheckUpdates(),
                        status = status,
                        apps = apps,
                        loadingApps = false,
                        sessionActive = active,
                        lastEnd = store.lastEnd(),
                        notice = pending ?: old.notice,
                        busy = if (active) false else old.busy
                    )
                }
            } finally {
                refreshing.set(false)
            }
        }
    }

    fun dismissNotice() {
        _state.update { it.copy(notice = null) }
    }

    fun openSetup() {
        _state.update { it.copy(showSetup = true) }
        refreshNow()
        checkPrivileges(forceRoot = false)
    }

    fun closeSetup() {
        _state.update { it.copy(showSetup = false) }
    }

    fun openSettings() {
        _state.update { it.copy(showSettings = true, showUpdatePrompt = false) }
        refreshNow()
    }

    fun closeSettings() {
        _state.update { it.copy(showSettings = false) }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        store.setAutoCheckUpdates(enabled)
        _state.update { it.copy(autoCheckUpdates = enabled) }
    }

    fun checkForUpdates(manual: Boolean = true) {
        if (_state.value.updateCheck == UpdateCheckState.CHECKING) return
        _state.update {
            it.copy(
                updateCheck = UpdateCheckState.CHECKING,
                updateError = null,
                updateInstallMessage = null
            )
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { UpdateManager.checkForUpdate() }
            when (result) {
                is UpdateCheckResult.UpToDate -> _state.update {
                    it.copy(
                        updateCheck = UpdateCheckState.UP_TO_DATE,
                        update = null,
                        updateError = null,
                        showUpdatePrompt = false,
                        updateInstallMessage = null
                    )
                }
                is UpdateCheckResult.Available -> _state.update {
                    it.copy(
                        updateCheck = UpdateCheckState.AVAILABLE,
                        update = result.update,
                        updateError = null,
                        showUpdatePrompt = it.showUpdatePrompt || !manual
                    )
                }
                is UpdateCheckResult.Failed -> _state.update {
                    it.copy(
                        updateCheck = if (manual) UpdateCheckState.ERROR else UpdateCheckState.IDLE,
                        updateError = if (manual) result.message else null
                    )
                }
            }
        }
    }

    fun dismissUpdatePrompt() {
        _state.update { it.copy(showUpdatePrompt = false) }
    }

    fun downloadAndInstallUpdate() {
        val snapshot = _state.value
        val update = snapshot.update ?: return
        if (snapshot.updateDownloading) return
        if (!UpdateManager.canInstallPackages(ctx)) {
            _state.update {
                it.copy(updateInstallMessage = "Allow Latch to install unknown apps, then tap Update again.")
            }
            UpdateManager.openInstallPermissionSettings(ctx)
            return
        }
        _state.update {
            it.copy(
                updateDownloading = true,
                updateProgress = 0,
                updateError = null,
                updateInstallMessage = null
            )
        }
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    UpdateManager.downloadApk(ctx, update) { percent ->
                        _state.update { it.copy(updateProgress = percent) }
                    }
                }.getOrNull()
            }
            if (file == null) {
                _state.update {
                    it.copy(
                        updateDownloading = false,
                        updateProgress = 0,
                        updateError = "Could not download the update. Check your internet connection and try again."
                    )
                }
                return@launch
            }
            val started = UpdateManager.installApk(ctx, file)
            _state.update {
                if (started) {
                    it.copy(
                        updateDownloading = false,
                        updateProgress = 100,
                        showUpdatePrompt = false,
                        updateInstallMessage = "Installer opened. Follow the prompts to finish updating."
                    )
                } else {
                    it.copy(
                        updateDownloading = false,
                        updateError = "Could not open Android's installer. Try again."
                    )
                }
            }
        }
    }

    fun finishOnboarding() {
        store.setOnboardingDone(true)
        _state.update { it.copy(showOnboarding = false, showSetup = false) }
        refreshNow()
    }

    fun openOnboarding() {
        store.setOnboardingDone(true)
        _state.update { it.copy(showOnboarding = true, showSetup = false) }
        refreshNow()
    }

    fun recheckShizuku() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Privilege.refreshShizuku() }
            refreshNow()
            refresh()
        }
    }

    fun checkPrivileges(forceRoot: Boolean = true) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                Privilege.refreshShizuku()
                Privilege.probeRoot(forceRoot)
            }
            rootProbedOnce = true
            refreshNow()
            refresh()
        }
    }

    fun setBackend(backend: Backend) {
        store.setBackend(backend)
        refreshNow()
        checkPrivileges(forceRoot = backend == Backend.ROOT)
    }

    fun requestShizukuPermission() {
        try {
            Privilege.refreshShizuku()
            if (!Privilege.shizukuBinderAlive) {
                _state.update { it.copy(notice = "Start Shizuku first, then tap Grant again.") }
                return
            }
            if (Privilege.shizukuGranted) {
                _state.update { it.copy(notice = "Shizuku access is already granted.") }
                return
            }
            Shizuku.requestPermission(1001)
        } catch (t: Throwable) {
            _state.update { it.copy(notice = "Shizuku could not open its permission prompt.") }
        }
        viewModelScope.launch {
            delay(700L)
            refreshNow()
            refresh()
        }
    }

    fun runAutoSetup() {
        if (_state.value.busy) return
        val cfg = store.config()
        _state.update { it.copy(busy = true, notice = null) }
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) {
                Privilege.refreshShizuku()
                if (cfg.backend == Backend.ROOT && Privilege.rootMode == null) Privilege.probeRoot(true)
                rootProbedOnce = true
                val backend = Privilege.backend(ctx)
                    ?: return@withContext if (cfg.backend == Backend.SHIZUKU) {
                        "Open Shizuku and start it (or grant Latch access), then try again."
                    } else {
                        "Root access was not granted. Check your superuser manager and try again."
                    }
                val setupError = AppSetup.setupAll(ctx, backend)
                var ready = false
                for (i in 0 until 16) {
                    delay(250L)
                    if (LatchAccessibilityService.isRunning &&
                        AppSetup.isNotificationAccessGranted(ctx) &&
                        AppSetup.hasPhonePermission(ctx) &&
                        AppSetup.hasNotificationPermission(ctx)
                    ) {
                        ready = true
                        break
                    }
                }
                if (ready) null else setupError ?: missingManualSteps()
            }
            _state.update { it.copy(busy = false) }
            refreshNow()
            if (error != null) {
                _state.update { it.copy(notice = "Setup needs one more step: $error") }
            } else {
                _state.update { it.copy(notice = "Latch is ready. Pick an app and start.") }
            }
        }
    }

    private fun missingManualSteps(): String {
        val missing = mutableListOf<String>()
        if (!LatchAccessibilityService.isRunning) missing += "turn on Latch Guard in Accessibility settings"
        if (!AppSetup.isNotificationAccessGranted(ctx)) missing += "allow notification access"
        if (!AppSetup.hasPhonePermission(ctx) || !AppSetup.hasNotificationPermission(ctx)) missing += "allow phone and notification permissions"
        return missing.joinToString("; ").ifBlank { "check the switches below" }
    }

    fun onPermissionsResult() {
        viewModelScope.launch {
            delay(250L)
            refreshNow()
            refresh()
        }
    }

    fun openAccessibilitySettings() = AppSetup.openAccessibilitySettings(ctx)
    fun openNotificationAccessSettings() = AppSetup.openNotificationAccessSettings(ctx)
    fun openAppDetails() = AppSetup.openAppDetails(ctx)
    fun openShizuku() = AppSetup.openShizuku(ctx)

    fun openAppPicker() {
        _state.update { it.copy(showAppPicker = true) }
        if (_state.value.apps.isEmpty()) refresh(reloadApps = true)
    }

    fun closeAppPicker() = _state.update { it.copy(showAppPicker = false) }

    fun chooseTarget(app: AppEntry) {
        store.setTarget(TargetApp(app.packageName, app.label, app.component))
        _state.update { it.copy(showAppPicker = false) }
        refreshNow()
    }

    fun setMinutes(minutes: Int) {
        store.setMinutes(minutes)
        refreshNow()
    }

    fun toggleTouchLock() {
        store.setTouchLock(!store.config().touchLock)
        refreshNow()
    }

    fun toggleRotationLock() {
        store.setRotationLock(!store.config().rotationLock)
        refreshNow()
    }

    fun toggleBlockVolumeKeys() {
        store.setBlockVolumeKeys(!store.config().blockVolumeKeys)
        refreshNow()
    }

    fun toggleAutoDeactivate() {
        store.setAutoDeactivate(!store.config().autoDeactivate)
        refreshNow()
    }

    fun openPriority() {
        _state.update { it.copy(showPriority = true) }
        if (_state.value.apps.isEmpty()) refresh(reloadApps = true)
    }

    fun closePriority() = _state.update { it.copy(showPriority = false) }

    fun togglePriorityApp(pkg: String) {
        val current = store.config().priorityApps
        val next = if (pkg in current) current - pkg else current + pkg
        store.setPriorityApps(next)
        refreshNow()
    }

    fun openPin() {
        _state.update { it.copy(showPin = true) }
        refreshNow()
    }

    fun closePin() = _state.update { it.copy(showPin = false) }

    fun savePin(pin: String) {
        store.setPin(pin)
        refreshNow()
        _state.update { it.copy(showPin = false, notice = "Exit passcode saved.") }
    }

    fun clearPin() {
        store.clearPin()
        refreshNow()
        _state.update { it.copy(showPin = false, notice = "Exit passcode removed.") }
    }

    fun dismissLastEnd() {
        store.clearLastEnd()
        refreshNow()
    }

    fun onComboPressed() {
        if (SessionController.isActive) return
        val snapshot = _state.value
        if (snapshot.showOnboarding || snapshot.showSetup || snapshot.showSettings || snapshot.showUpdatePrompt ||
            snapshot.showAppPicker || snapshot.showPriority || snapshot.showPin
        ) return
        val cfg = store.config()
        if (cfg.target == null) {
            _state.update {
                it.copy(notice = "Choose an app first, then hold both volume keys.", showAppPicker = true)
            }
            return
        }
        startSession()
    }

    fun startSession() {
        if (SessionController.isActive || SessionController.isStarting) return
        val missing = SessionController.missingPrerequisites(ctx)
        if (missing.isNotEmpty()) {
            _state.update { it.copy(notice = "One step left: " + missing.joinToString("  ·  ")) }
            if (missing.any { it != "Choose an app to lock" }) _state.update { it.copy(showSetup = true) }
            refreshNow()
            refresh()
            return
        }
        if (SessionController.start()) {
            _state.update { it.copy(notice = null) }
        }
    }
}
