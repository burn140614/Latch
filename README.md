# Latch — Guided Access for Android

Latch brings an iPhone Guided Access–style session lock to any Android phone, with a full **One UI** look in light and dark themes. Pick one app, hold **Volume Up + Volume Down** together to enter the session, and leave only through the same combo (plus your passcode, if you set one).

It works without Device Owner by using **Shizuku** or **root** to drive Android's own screen pinning, system-bar lockdown and settings.

> **Status:** Latch 2.5. Built for Android 8.0+ (API 26+). Tested on a **Samsung Galaxy Z Fold 8 Ultra running One UI 9** and on an Android 15 emulator with Shizuku. It is not a hardware security boundary — see [Limits](#limits).

## Features

| Feature | What Latch does |
| --- | --- |
| One UI design | Light and dark themes follow the phone. Rounded cards, pill buttons, One UI blue accents, and a matching app icon, exit sheet and touch shield. |
| Silent pin and unpin | Android's "App pinned" and "App unpinned" toasts do not appear when a session starts or ends. Latch briefly mutes SystemUI toasts around the pin change and restores the setting a few seconds later. |
| Enter with a button combo | Hold **Vol ↑ + Vol ↓** together for ~0.9 s on the Latch deck to start a session. |
| Exit with a button combo | Hold **Vol ↑ + Vol ↓** together for ~0.9 s in the locked app to open the exit sheet. |
| Passcode | Optional 4-digit code. When set, the exit sheet needs the code before it ends the session. |
| Lock to any app | Launches any installed app with a launcher icon, pins its task, and keeps it there. |
| Block the top bar | Disables the status bar expansion, notification shade, quick settings, notification peeks, search, and status icons through `cmd statusbar`. |
| Block the navigation bar | Screen pinning plus Home/Recents disable flags seal the navigation bar; hardware Home/Recents/Assistant keys are filtered too. |
| Keep hidden bars from coming back | Edge swipes are not blocked, so the locked app still gets swipes and taps at the top and bottom edges (for example an emulator's swipe up from the bottom). While the session runs, Latch Guard watches for window changes, and Latch asks Android to hide the transient status and navigation bars as soon as the system reveals them, so a bar is cleared right away instead of staying on screen and blocking touches. A single safety call runs every 0.5 s in case an event is missed. |
| Auto-re-pin watchdog | Every ~0.65 s Latch checks the foreground app and lock-task state, using direct binder calls through Shizuku when available (the `dumpsys` shell check is the fallback). If Android drops the pin or another app appears, it re-launches and re-pins the locked app and re-seals the bars. |
| Deactivate on calls | Polls the call state and listens for `CATEGORY_CALL` alerts. An incoming or ongoing call ends the session, unpins the app, restores the bars, and lets the call UI through. |
| Deactivate on important notifications | A notification listener ends the session when a chosen **wake-up app** posts an alert (ignores low-importance and ongoing service notifications). Calls and alarms always count. |
| Time limit | Off, 1, 5, 15, 30 or 60 minutes. The session ends and returns to Latch when time is up. |
| Touch lock | Optional full-screen accessibility shield that ignores touches while the session runs underneath. Release it from the exit sheet. |
| Rotation lock | Freezes the current screen angle while the session is active and restores your setting afterwards. |
| Volume-key mute | Optional blocking of single volume presses. Holding both keys still opens the exit sheet. |
| One-tap setup | Shizuku/root enables Latch Guard (accessibility), the notification watch, and grants phone + notification permissions. |
| First-run setup guide | The first time Latch opens, a four-step guide walks through installing and starting Shizuku, granting access, switching on the guard, and how to start and exit a session. Reopen it any time from **Set up** → **Open setup guide**. |
| Auto updater and settings | When the app opens, Latch asks GitHub for the latest release and shows an update prompt if a newer version exists. The round settings button in the top bar opens **Settings**, with the current version, **Check for updates**, and a **Check for updates on start** switch. **Update** downloads the release APK, checks its SHA-256 when GitHub provides one, and opens Android's installer. Every release from 2.4 uses the same release key, so the installer updates Latch in place and keeps your data. |

## Requirements

- Android 8.0 (API 26) or newer. The UI and behaviour are tuned for Samsung One UI, and the privileged commands are AOSP commands that One UI keeps.
- One of:
  - **Shizuku** installed and running, or
  - **Root** through Magisk, KernelSU, APatch or a similar superuser manager.
- Scoped storage / Device Owner is **not** required.

## Setup

1. Install the APK from the release.
2. Start Shizuku (or make sure root is available):
   - **Shizuku:** install [Shizuku](https://shizuku.rikka.app/) and start it from its app. Keep Shizuku running.
   - **Root:** make sure your superuser manager grants root to Latch.
3. Open **Latch**. On first launch the setup guide opens. It walks through installing and starting Shizuku, granting Shizuku access, switching on the guard, and how to start and exit a session. Tap **I'll do it later** or **Skip** to leave it; reopen it any time from **Set up** → **Open setup guide**.
4. To set up without the guide, tap **Set up** in the top-right corner (or the **Finish setup** button).
5. Choose **Shizuku** or **Root**.
   - Shizuku: tap **Open Shizuku** if it is not running, then **Grant access** and allow Latch in the Shizuku prompt.
   - Root: tap **Check root** and approve the superuser prompt.
6. Tap **Set it up for me**. Latch appends its own guard service to accessibility, enables its notification listener, and grants phone state + notification permissions.
7. If any row still has a blue dot, use its **Open** / **Allow** button to finish that step by hand. Then tap **Done**.

The guard needs:
- **Latch Guard** (accessibility): reads the hardware combo, filters hardware Home/Recents keys, draws the touch shield and exit sheet, and watches window changes so revealed system bars are cleared.
- **Notification watch**: ends a session for priority alerts.
- **Phone state + notifications**: detects calls and shows the ongoing guard notification.

## Use

1. **Pick an app** under *Locked app*.
2. Set **Guardrails**: time limit, touch lock, rotation lock, block volume keys, end for calls & alerts, wake-up apps and an optional exit passcode.
3. Start in either way:
   - tap **Start session**, or
   - hold **Vol ↑ + Vol ↓** together for about a second on the Latch screen.
4. The app launches into screen pinning. The top bar and navigation bar are blocked, edge swipes still reach the app, any transient bar Android reveals is cleared right away, and the watchdog holds the app in front.
5. To leave, hold **Vol ↑ + Vol ↓** together for about a second. The Latch exit sheet appears over the locked app:
   - no passcode: tap **End session**;
   - with passcode: type your 4 digits;
   - touch lock on: tap **Release touch lock** to unlock touches without ending the session.
6. Latch unpins the app, restores the status bar, rotation setting and pin setting, saves a short session summary, and returns to the deck.

### Exit rules

- **Combo:** the only manual way out.
- **Passcode:** if enabled, required after the combo.
- **Calls:** incoming or ongoing call ends the session automatically.
- **Wake-up apps:** select them under *Wake-up apps*. Calls and alarms always end a session; low-importance and ongoing service notifications are ignored.
- **Time limit:** reaching the limit ends the session.
- **Guard stops:** if Latch Guard or its watchdog stops, Latch ends the session cleanly instead of leaving it half-locked.

## How the lock works

| Layer | Mechanism |
| --- | --- |
| Pin the app | `am task lock <taskId>` through Shizuku shell or root. This puts the chosen task into Android's pinned lock-task mode. With Shizuku, Latch calls the activity-task binder (`startSystemLockTaskMode` / `stopSystemLockTaskMode` / `getLockTaskModeState` / `getFocusedRootTaskInfo`) directly instead of starting a shell command for each check. |
| Seal the system bars | `cmd statusbar send-disable-flag statusbar-expansion home recents notification-peek search system-icons clock notification-icons`. On exit: `cmd statusbar send-disable-flag none` and `cmd statusbar collapse`. |
| Pin setting | Ensures `secure lock_to_app_enabled=1` during the session and restores the previous value. |
| Silent pin and unpin | Before `am task lock` or `am task lock stop`, Latch saves SystemUI's `TOAST_WINDOW` app op, sets it to `ignore`, and restores the saved mode about 4 seconds later, after the queued system toast expires. The saved mode is kept in preferences so a process restart can restore it on the next launch. |
| Combo | Hardware key filter in Latch Guard (`onKeyEvent`) detects both volume keys held for 0.9 s. On the Latch deck, the activity's `dispatchKeyEvent` handles the same combo. |
| Exit sheet | A `TYPE_ACCESSIBILITY_OVERLAY` window, because Android blocks normal activities from appearing over a pinned task. |
| Touch lock | A full-screen `TYPE_ACCESSIBILITY_OVERLAY` that consumes all touches; the exit sheet sits above it when opened. |
| Transient bars | Hiding the bars for the locked app does not stop Android from revealing them for a moment after an edge swipe. Latch Guard receives a window-changed accessibility event when the system reveals the bars; Latch then calls the window manager's hidden `hideTransientBars(int)` method about every millisecond for about 0.3 s, plus one safety call every 0.5 s, through Shizuku (a binder call) or root (a small helper process started with `app_process`). Edge touches reach the locked app, and any bar the system reveals is cleared within a moment. The calls stop when the session ends. |
| Rotation lock | Sets `system accelerometer_rotation=0` for the session and restores the saved value afterwards. |
| Watchdog | `LatchSessionService` foreground service checks the foreground package + lock state (direct binder calls through Shizuku when available, otherwise `dumpsys` shell checks), re-applies bar flags every third tick, and re-launches/re-pins if needed. |
| Crash recovery | The active session and any changed settings are saved before launch. If Android restarts Latch's process mid-session, Latch restores the bars/settings, unpins and records the session as ended by guard loss. |

## What has been tested

**Real device:** tested on a **Samsung Galaxy Z Fold 8 Ultra running One UI 9**, where it works as intended.

**Emulator:** tested on an Android 15 (API 35) emulator, 720 × 1600, with both 3-button and gesture navigation, using the **release APK** where noted:

| Area | Result |
| --- | --- |
| Entry combo | Injecting real Volume Up + Volume Down key events from the kernel input device starts a session (tested on debug and release APKs). |
| Lock state | Locked app is foreground, `mLockTaskModeState=PINNED`, `mDisabled1=0x7bf0000` (status bar expansion, Home, Recents, Back, notification peek, search, icons and clock disabled). |
| Escape attempts | Hardware Home, Recents and Back keys, swipe-down from the top, `cmd statusbar expand-notifications` and `cmd statusbar expand-settings` all fail to leave the app or open the shade. |
| Exit flow | Exit combo opens the accessibility overlay sheet; wrong passcode keeps the session locked; right passcode or **End session** unpins, restores `mDisabled1=0x0`, rotation and pin settings, and returns to Latch (debug and release APKs). |
| Exit sheet reuse | Closing the sheet with × and pressing the combo again reopens it. |
| Touch lock / volume mute / rotation lock | Touch shield ignores input until **Release touch lock**; single volume presses are swallowed and media volume stays unchanged; rotation lock toggles `accelerometer_rotation` 1 → 0 → 1. |
| Edge touches and transient bars (2.2) | On the Android 15 emulator with gesture navigation, Shizuku and the debug and release builds, started a TouchProbe session (a fullscreen test app that hides the bars and logs touches). Bottom-edge swipes (y=1585 → 700, 400 ms and 1200 ms) reached the app as DOWN + MOVE events, `dumpsys window` showed InsetsPolicy `WINDOW_STATE_HIDDEN` 0.1 s later, and the test app's screen showed no bars right after the swipe. Without a session, the same swipe shows the transient bars for about 2 s. During a slow 1.2 s swipe, one of six `dumpsys` samples caught the transient state before the next poll cleared it. The session ended cleanly with the volume combo and **End session** (`mLockTaskModeState=NONE`, `mDisabled1=0x0`, poll thread gone), and a forced stop mid-session recovered on the next launch. The `app_process` helper (the root path) was also run from the installed APK as the shell user: it cleared the transient bars after a bottom-edge swipe and exited when its input pipe closed. |
| Automatic exit | Ends on a simulated incoming call (`adb emu gsm call`), on a priority notification from a wake-up app, and on the 1-minute time limit (60 s). |
| Crash recovery | A session left active by a killed process is unpinned and its settings restored on the next launch, with the summary marked as guard lost. |
| Helper restart during exit | With Shizuku killed mid-session, cleanup retries until Shizuku is back, then completes the unpin and restore without losing the record. |
| First-run setup guide | On a fresh install (release APK), the guide opened at the welcome step. The Shizuku step detected "running, permission not granted" and switched to connected after the Shizuku prompt was allowed. One-tap setup turned all four rows green. **Start using Latch** opened the home screen, and the guide did not show again after a force-stop and relaunch. **Open setup guide** in Set up reopened it. |
| Auto updater and settings | On the Android 15 emulator with internet: the 1.3 release APK's start check and **Check for updates** both reported "You are on the latest version" against the published v1.2 release. A debug build labeled 1.1 showed the **Latch 1.2 is ready** prompt after onboarding, the Settings update card after **Later**, and no prompt after the start-check switch was turned off and the app was force-stopped and relaunched. **Check for updates** then found v1.2; **Download and install** opened Android's "Install unknown apps" screen first, then downloaded `latch-1.2.apk` (6,674,671 bytes, SHA-256 matched the release) and opened the package installer's "Do you want to update this app?" prompt. The installer confirmation was cancelled, so a full in-place install was not completed. The switch value was saved in preferences (`auto_check_updates`). |
| One UI redesign (2.0) | On the Android 15 emulator with Shizuku, checked the light and dark themes on the home screen, all four onboarding steps, Setup, app picker, wake-up apps, passcode dialog, Settings, the touch-lock shield and the exit sheet (button and passcode). Started and ended sessions with the exit combo and passcode; pinning, touch lock, bar lock, `auto_check_updates` and passcode storage all worked. |
| Update flow (2.0 UI) | With a debug build labeled 1.2, the new update dialog appeared on launch against the published 1.3 release. **Later** closed it; **Settings** showed the update card, and **Check for updates on start** saved `auto_check_updates="false"` and back on. **Download and install** opened Android's "Install unknown apps" screen until allowed, then downloaded `latch-1.3.apk` (6,691,523 bytes, matching the release) with the progress bar, verified it, and opened the package installer's "Do you want to update this app?" prompt. The final install was cancelled. |
| Silent pin and unpin (2.1) | On the Android 15 emulator with Shizuku and the release APK, started a Clock session from **Start session** and ended it with the volume combo and **End session**. No "App pinned" or "App unpinned" toast appeared in screenshots 2–6 s after each change. SystemUI's `TOAST_WINDOW` app op was `ignore` during the change and back to `default` about 4 s later. Startup recovery was also checked on the debug build: a simulated saved mute (`original_mode=allow`) changed the app op from `ignore` to `allow` on launch, and the saved value was cleared. |
| Transient bar speed and setup text (2.3) | On the Android 15 emulator with gesture navigation, Shizuku and the release APK, started a TouchProbe session and swiped up from the bottom. After a 400 ms swipe, `dumpsys window` showed InsetsPolicy `WINDOW_STATE_HIDDEN` with no transient types at 0.0 s and 0.1 s; during a slow 1.2 s swipe, 8 of 8 `dumpsys` samples showed no transient state (the 2.2 build let 1 of 6 samples catch it). All swipe touches reached TouchProbe, the screenshot showed no bars, and the session ended cleanly with the volume combo and **End session** (`mLockTaskModeState=NONE`, `mDisabled1=0x0`, poll thread gone). Without a session, the same swipe left the transient bars on screen for about 2 s. The setup guide's Shizuku step showed **Start Shizuku** and **Allow Latch** only, with no Wireless debugging text, and the Setup sheet showed "Shizuku is not running. Open it and start it, then tap Recheck." The updated `app_process` helper was run from the installed APK as the shell user: it hid the transient bars after a bottom-edge swipe and exited when its input pipe closed. |
| In-place update (2.4) | On the Android 15 emulator, the published **2.3 release APK** was installed and used (locked app TouchProbe, a session summary, wake-up apps). The **2.4 release APK** was installed over it without uninstalling (`adb install -r`): the install succeeded, the package changed from versionCode 10 / 2.3 to versionCode 11 / 2.4, `firstInstallTime` did not change, the shared-preference files kept the same SHA-256, and the launched 2.4 app still showed **TouchProbe** as the locked app, **Last session**, and **Messaging, Phone** as wake-up apps. The 2.3 and 2.4 APKs have the same signing certificate (SHA-256 `43c4f3aaef3a340feb28e3da025e9bf5f15ae6b455e5888d728f2fe8d41d3fdd`). A release build without the release key now fails before it can make an APK. Android's installer prompt was not clicked on the emulator; `adb install -r` uses the same package-manager update path. |
| Resource use and event-driven bars (2.5) | On the Android 15 emulator with Shizuku and the release APK, measured CPU ticks (`/proc/<pid>/stat`, 100 ticks = 1 core-second) during an idle TouchProbe session. In 2.4 (per 10 s) Latch used 198, Shizuku 177 and system_server 213 ticks (588 ticks, about 59% of one core); in 2.5 (per 20 s) Latch used 14, Shizuku 15 and system_server 38 ticks (67 ticks, about 3.4% of one core). The earlier 1-second Shizuku ping in the Latch UI refresh was removed; opening the Latch UI used 6 Latch, 1 Shizuku and 15 system_server ticks over 10 s. Slow 1.2 s bottom-edge swipes (4 runs, 5 `dumpsys window` InsetsPolicy samples each) showed `WINDOW_STATE_HIDDEN` in 20 of 20 samples; 3 quick bottom swipes and 1 top-edge swipe also showed `WINDOW_STATE_HIDDEN`; the screenshot showed only TouchProbe's screen with no bars. A shorter 80 ms burst let 2 of 8 samples catch the transient state once, so the burst was lengthened to 300 ms to cover the gaps between window-change events. Releasing the exit combo left the media volume unchanged (15 before and after), and after the session ended TouchProbe got 0 `dispatchVolumeKeyEvent` lines in 3 s (the build before the fix produced 61 stuck Volume Up repeats in 3 s); with **Block volume keys** on, holding and releasing the combo kept the volume at 8. The session ended with the combo and **End session** (`mLockTaskModeState=NONE`, `mDisabled1=0x0`). With the Shizuku server changed to run as the shell user (uid 2000, as on a phone using wireless debugging), a session used 12 / 16 / 30 ticks over 15 s, and a fresh app process logged `Direct task bridge is ready`, pinned and unpinned TouchProbe with no `pin failed` or watchdog warnings, hid the bars on a slow swipe (5 of 5 samples), and exited with the combo. The root helper (`TransientBarPoller` from the installed APK, run as the shell user) kept `WINDOW_STATE_HIDDEN` during a swipe while fed `b` bytes, exited with code 0 when its input pipe closed, and left no process. 2.5 test builds (versionCode 12, same signing certificate `43c4f3aaef3a340feb28e3da025e9bf5f15ae6b455e5888d728f2fe8d41d3fdd` as 2.4) installed over the 2.4 release with `adb install -r` and kept the app data; the final 2.5 APK has the same certificate. |

**Not separately verified by us:** the Root backend end to end (the test emulator's `su` is only executable by the `shell` group, so it cannot be driven from an app; its helper command was tested as the shell user), real carrier calls (the emulator call is simulated), the transient-bar hiding on a real One UI 9 phone, the first-run setup guide on a real One UI 9 phone, the auto updater on a real One UI 9 phone, the One UI redesign on a real One UI 9 phone, the silent pin and unpin on a real One UI 9 phone, and completing the final installer confirmation for an in-place update (the update itself was verified with `adb install -r`), the 2.4 in-place update on a real One UI 9 phone, the 2.5 CPU figures and event-driven bar timing on a real One UI 9 phone, the direct-binder watchdog path through Shizuku as a non-root shell user on a real phone (it was checked on the emulator with the Shizuku server running as the shell user), and the volume-release fix on a real One UI 9 phone. The transient-bar hiding, the setup guide, the updater and the One UI redesign are verified on the Android 15 emulator only. On the Galaxy Z Fold 8 Ultra running One UI 9, confirm that bottom-edge swipes now reach the locked app (for example an emulator's swipe up from the bottom), that no status or navigation bar stays on screen after an edge swipe, that the setup guide and new One UI layout read well on the phone, that the pinned and unpinned toasts are gone, and that the update prompt appears and installs cleanly.

## Limits

Latch deliberately uses Android screen pinning, not Device Owner provisioning, so it works on a normal phone with Shizuku or root. That has honest limits:

- **Not a security boundary.** Someone with adb access, a rooted shell, the ability to reboot the phone, or the ability to force-stop Latch can still escape. A reboot clears pinning and the system-bar flags.
- **No Device Owner.** True unescapable lock-task mode requires a Device Owner / fully managed device or a custom ROM. Latch does not factory-reset or provision your phone.
- **Call auto-exit depends on Android reporting the call state and the priority app posting a notification.** If phone permission is missing or the dialer uses a non-standard path, the call notification category is still checked.
- **One UI versions vary.** Latch is tested on One UI 9 and targets AOSP commands that One UI ships. If a Samsung build removes `cmd statusbar` flag support, the pin itself still hides the bars, but the extra flag layer may be ignored. Please report the model and build.
- **Overlay-heavy apps and games.** Screen pinning may block or interfere with apps that launch other activities (camera, file picker, custom tabs, in-app updates). Test your target app.
- **Transient bar hiding uses a hidden Android call.** Latch Guard must receive window-change accessibility events, and Latch calls the window manager's hidden `hideTransientBars(int)` method through Shizuku or root in short bursts when the bars are revealed, with one safety call every 0.5 s. If the helper stops mid-session, if Android does not deliver window-change events, or if an Android build reveals the bars in a different way, the hidden bars can still slide in after an edge swipe and block touches until a safety call or the next event clears them, or until they hide themselves (a couple of seconds). A revealed bar can still flash for a moment before the next call clears it.
- **The low-CPU watchdog path uses hidden binder calls.** With Shizuku, Latch calls the activity-task binder directly instead of running `dumpsys` shell commands. If a phone denies those calls, Latch logs the denial and falls back to the shell check, which still works but uses more CPU during a session.
- **The helper must be reachable to exit cleanly.** If Shizuku or root stops mid‑session, the exit sheet still opens, but unpin and bar restore retry for about 10 seconds with a fresh helper connection. If the helper stays down, the active-session record is kept and the next launch of Latch cleans it up. If Latch Guard itself is switched off, Latch ends the session as soon as it notices.
- **Updates come from GitHub, not the Play Store.** Update checks need internet access and read the latest release from `github.com/burn140614/Latch`. Latch checks when the app opens (if the switch is on) or when you tap **Check for updates**. It does not update in the background without you opening the app, and Android always asks you to confirm the install. On Android 8+ you must allow “Install unknown apps” for Latch once. All releases from 2.4 use the same release key, so they install over the old version in place and keep app data. Versions up to 2.3 were signed with temporary debug keys that changed between build machines, so a phone on 2.3 can update to 2.4 in place, but a phone on 2.2 or older must uninstall once before installing 2.4 (the old keys are lost).
- **Reporting problems.** Please open an issue with logs (`adb logcat -s LatchSession LatchTaskOps LatchGuard LatchPrivilege LatchTransientBars`).

## Versioning

Every release follows these rules:

- **Small change** (bug fix, small tweak): add `0.1` to the current version. Examples: `1.0 → 1.1`, `1.9 → 2.0`.
- **Big change** (new design, whole-app redesign): add `1` and remove all decimal numbers. Examples: `1.1 → 2.0`, `2.0 → 3.0`, `9.3 → 10.0`. The result always reads `X.0`, or `XX.0` for two-digit numbers, and so on.
- Every release increases `versionCode` in `app/build.gradle.kts` by 1.
- `versionName`, the release title (`Latch v<version>`), the git tag (`v<version>`) and the APK asset name (`latch-<version>.apk`) all use the same version.
- Put the APK SHA-256 in the release notes and update this README's status line.
- Every release must be signed with the project release key so it installs over the previous version and keeps app data. Never publish a debug-signed APK.
- Never skip or reuse a version number.

`AGENTS.md` repeats these rules for AI coding tools and new chats. Current version: **2.5** (`versionCode` 12).

## Build from source

Requirements: JDK 17 and Android SDK platform 35 + build-tools 35.0.0.

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:assembleDebug
# release build (fails if the release key is not configured)
./gradlew :app:assembleRelease
```

Release builds must be signed with the project release key. Without it, `assembleRelease` fails with an error instead of falling back to the debug key. Put the key details in `keystore.properties` (untracked) or set the same environment variables:

```properties
LATCH_KEYSTORE=signing/latch-release.jks
LATCH_KEYSTORE_PASSWORD=…
LATCH_KEY_ALIAS=androiddebugkey
LATCH_KEY_PASSWORD=…
```

`LATCH_KEYSTORE` is a path from the repository root. The release keystore is `signing/latch-release.jks`; both it and `keystore.properties` are untracked and must never be committed. Keep the same keystore for every release so updates install over the previous version and keep app data.

## Project layout

```
app/src/main/java/com/burn140614/latch/
  LatchApp.kt                 notifications, Shizuku listeners, crash recovery
  core/                       config store, privileges, task ops, setup, updater, session controller
  access/                     Latch Guard accessibility service, exit sheet, touch shield
  notify/                     notification listener + priority alert rules
  service/                    foreground session watchdog
  ui/                         Jetpack Compose dashboard, onboarding guide, settings, sheets, passcode dialog
```

## Credits

- [Shizuku](https://github.com/RikkaApps/Shizuku) by RikkaApps for the unrooted shell bridge.
- Android's `am task lock` and `cmd statusbar` shell interfaces, and the hidden activity-task binder and window-manager `hideTransientBars` call.

## License

MIT — see [LICENSE](LICENSE).
