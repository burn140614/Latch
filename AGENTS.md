# AGENTS.md — Latch project instructions

These instructions apply to every chat, AI coding tool, or developer that changes this repository.

## Versioning and releases (always follow)

Decide the size of the change before you build a release:

| Change size | Examples | New version |
| --- | --- | --- |
| Small change | Bug fix, small tweak | Add `0.1` to the current version: `1.0 → 1.1`, `1.1 → 1.2`, `1.9 → 2.0`. |
| Big change | Whole-app redesign, major design change | Add `1` and remove all decimal numbers: `1.1 → 2.0`, `2.0 → 3.0`, `9.3 → 10.0`. The result always reads `X.0`, or `XX.0` for two-digit numbers, and so on. |

For every release:

1. Set `versionName` in `app/build.gradle.kts` to the new version (for example `"1.1"`).
2. Increase `versionCode` in `app/build.gradle.kts` by 1.
3. Use the same version in the release title (`Latch v<version>`), the git tag (`v<version>`) and the APK asset name (`latch-<version>.apk`).
4. Update the release notes with the version, what changed, what was tested, and the APK SHA-256.
5. Update the status line in `README.md` to the new version.
6. Never reuse, skip or change a released version number.

Current version: **2.3** (`versionCode` 10).
