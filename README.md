# AriaBoost

Android download manager built with Jetpack Compose (Material 3) and a bundled `aria2c` 1.37.0 (`arm64-v8a`) process controlled over loopback JSON-RPC WebSocket.

**Version:** 1.0.0 (`com.ariaboost.app`) | **Android:** 8.0+ (API 26), target SDK 37 | **ABI:** `arm64-v8a`

## What it does

### Downloads and engine
- Drives `aria2c` over loopback JSON-RPC WebSocket with an `OkHttp` fallback engine.
- Supports HTTP, HTTPS, FTP, SFTP, magnet links, `.torrent` files, and Metalink (`metalink4+xml`, `metalink+xml`).
- Shows a live multipart progress bar, per-download speed graph, and a torrent file tree view.
- Manages per-domain connection and part limits, global and per-task speed throttling, IP filters, and tracker lists.
- Exports and imports download lists, and runs background transfers via `DownloadTransferJobService` (User-Initiated Data Transfer on API 34+) and `DownloadForegroundService` (`dataSync` on API 26 to 33).

### Scheduler and automation
- Schedules start and stop windows with recurring rules using `AlarmManager`.
- Includes an old-link cleanup worker (`WorkManager`), optional Wi-Fi toggle helper, and power/wake guards.
- Provides a troubleshooting dialog for alarm and background restrictions.

### Link grabber and extractors
- Crawls web pages for downloadable links with configurable depth and filter rules.
- Generates batch URL sequences from patterns.
- Includes extractors for Google Drive, Dropbox, Mega (with client-side crypto), and multi-post social links.

### Built-in browser, adblock, and userscripts
- Multi-tab WebView browser with incognito mode (separate task affinity and toggleable launcher icon), bookmarks, history, QR code scanning/generation, reverse image search, search suggestions, and web archive saving.
- URL-to-app mapping so specific links open in installed apps instead of the WebView.
- Adblocker with filter list compilation, cosmetic hide-element filters, manual rules, per-site whitelisting, popup policy control, and a page resource recorder.
- Userscript engine with metadata parsing, persistent script storage, per-script permissions, automatic updates, and an execution log viewer.
- Built-in article reader and text viewer modules (`:feature:reader`, `:feature:textviewer`).

### System integration
- Translucent overlay activity (`DownloaderActivity`) for `SEND`, `SENDTO`, and `VIEW` intents from other apps.
- Four Quick Settings tiles, app shortcuts, Android TV (`LEANBACK_LAUNCHER`) banner, boot receiver, clipboard monitoring, and an `Open With` sheet.
- Toggleable launcher and URL handler aliases for the downloader, normal browser, and incognito browser.
- Bound SDK service (`DownloaderSdkService`) with per-caller signature tracking and a permission manager screen in Settings.

### Settings, security, and diagnostics
- Stores saved credentials in `CredentialVault` (Android Keystore).
- Searchable settings UI with redacted diagnostics, logcat capture, notification opt-outs, and feedback dialog.
- Adaptive list-detail layout built with Material 3 Adaptive libraries.

## Tech stack

Exact versions from `gradle/libs.versions.toml` and `app/build.gradle.kts`:

- **Language & runtime:** Kotlin 2.2.20, Java 21, Coroutines 1.10.2, `kotlinx.serialization` 1.9.0
- **Build:** Android Gradle Plugin 9.1.1, KSP 2.3.16, `build-logic` convention plugins
- **UI:** Jetpack Compose BOM 2026.12.00, Material 3 1.5.0, Material 3 Adaptive 1.3.0, Navigation Compose 2.9.8
- **Data & background:** Room 2.8.5, DataStore Preferences 1.2.1, WorkManager 2.11.2, DocumentFile 1.1.0
- **Networking & web:** OkHttp 5.3.2, AndroidX WebKit 1.12.1, ZXing Core 3.5.3

## Project structure

The project is split into 23 Gradle modules declared in `settings.gradle.kts`:

| Module | Responsibility |
| --- | --- |
| `:app` | Entry point, navigation, manifest, intent aliases, QS tiles, boot receiver, foreground and UIDT services |
| `:common:ui` | Material 3 theme, `SpeedGraph` canvas chart, `MultipartProgressBar` |
| `:common:utils` | Shared download utility helpers |
| `:component:engine` | `Aria2ProcessManager`, `Aria2ConfigGenerator`, `Aria2RpcClient`, `CaCertExporter`, `OkHttpDownloadEngine`, `SpeedLimiter`, `TrackerManager`, `IpFilterParser`, torrent helpers |
| `:component:downloads` | Room database (`DownloadDatabase`), entities, classifiers, queue filtering/sorting, capture rules, `CredentialVault` |
| `:component:settings` | `AppSettings` and `SettingsDataStore` |
| `:component:system` | Notifications, storage and file operations, network monitor, clipboard monitor, data usage, power guard, overlay progress, diagnostics, logcat capture |
| `:component:scheduler` | `SchedulerAlarmManager`, `SchedulerReceiver`, `RecurrenceCalculator`, `AutomationRunner`, `OldLinksCleanupWorker`, `WifiToggleHelper` |
| `:component:extractors` | Website crawler, HTML link parser, batch URL generator, Google Drive, Dropbox, Mega, and social post extractors |
| `:component:browser` | WebView pool and configurator, tab manager and database, bookmarks, search engines, web archive, QR helper, URL-to-app matcher |
| `:component:adblock` | Filter compiler and matcher, cosmetic filters, popup policy engine, page resource recorder, redirect resources |
| `:component:userscript` | Userscript repository, metadata parser, bridge, permission store, storage, updater, log store |
| `:component:sdk` | Bound `DownloaderSdkService`, models, and caller access store |
| `:integration:download-engine` | `DownloadRepository`, `Aria2OptionBuilder`, `DomainLimiter`, export/import |
| `:feature:onboarding` | First-run onboarding flow |
| `:feature:downloads` | Main download list, add download/torrent sheets, row menus, properties and storage dialogs |
| `:feature:details` | Download details view, torrent details, and file tree tab |
| `:feature:scheduler` | Scheduler UI, recurrence picker, and troubleshooting dialog |
| `:feature:grabber` | Link grabber UI, batch download sheet, depth/filter dialogs, cloud auth and folder pickers |
| `:feature:browser` | Browser UI, tabs, bookmarks, history, incognito activity, adblock and userscript management screens |
| `:feature:settings` | Settings hub, search sheet, automation, limits, credentials, SDK access, overlay, notifications, changelog, feedback |
| `:feature:reader` | Article text extraction, reading view, and archive screen |
| `:feature:textviewer` | Plain text viewer screen |

## Building

### Prerequisites

- JDK 21
- Android SDK with `platforms;android-37.0` and `build-tools;37.0.0`
- No NDK or Rust toolchain is required for normal builds because `libaria2c.so` is prebuilt in `app/src/main/jniLibs/arm64-v8a/`.

### Standard Gradle / Android Studio

```bash
# Debug APK (package: com.ariaboost.app.debug)
./gradlew :app:assembleDebug

# Release APK (package: com.ariaboost.app)
./gradlew :app:assembleRelease

# Release APK with size gate (warns above 12 MB, fails above 15 MB)
./gradlew :app:checkApkSize
```

> Release builds in `app/build.gradle.kts` read signing credentials from `ANDROID_KEYSTORE_PATH` / `ANDROID_KEYSTORE_PASSWORD` / `ANDROID_KEY_ALIAS` / `ANDROID_KEY_PASSWORD` environment variables or a gitignored `keystore.properties` file (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). When no release keystore is configured, Gradle builds an unsigned release APK (`app-release-unsigned.apk`) unless you explicitly pass `-PallowDebugSigning=true`.

### Building in Termux (`aarch64`)

Termux needs `sh ./gradlew` and its native `aapt2` override so Gradle does not execute the `x86_64` Maven binary. See [termuxbuildguide.md](termuxbuildguide.md) for full SDK setup and `su` install/debugging steps.

```bash
pkg install -y openjdk-21 aapt2 unzip curl

export JAVA_HOME=/data/data/com.termux/files/usr/lib/jvm/java-21-openjdk
export ANDROID_HOME="$HOME/Android/Sdk"

# Helper script for debug builds (passes extra arguments through to Gradle)
bash ./builddebugtermux.sh

# Release APK with size check
sh ./gradlew :app:checkApkSize \
  -Pandroid.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2
```

### Tests

```bash
sh ./gradlew :component:engine:testDebugUnitTest \
  -Pandroid.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2
```

Drop the `-Pandroid.aapt2FromMavenOverride=...` flag on `x86_64` desktop hosts.

## Prebuilt engine notice and release caveats

`app/src/main/jniLibs/arm64-v8a/libaria2c.so` is the official upstream `aria2-1.37.0-aarch64-linux-android-build1` binary:

- **SHA-256:** `9397aac0de54c8c15b8166486eb80bfe27937bd6d6b6af4bb8383b155213bec1`
- **System libraries:** `libm.so`, `libdl.so`, `libc.so`
- **Statically linked:** `zlib/1.3`, `expat/2.5.0`, `OpenSSL/1.1.1w`, `c-ares/1.21.0`, `libssh2/1.11.0`
- **Packaging:** `useLegacyPackaging = true` is set in `app/build.gradle.kts` so Android extracts `libaria2c.so` into `nativeLibraryDir` where it can be executed.
- **16 KB page-size alignment:** This November 2023 upstream binary uses `0x1000` (4 KB) ELF `LOAD` alignment instead of `0x4000` (16 KB). Run the [Build Patched aria2 (arm64-v8a & armeabi-v7a)](.github/workflows/build-aria2.yml) GitHub Actions workflow to compile 16 KB-aligned `arm64-v8a` and 32-bit `armeabi-v7a` replacements (verified for `0x4000` alignment on `arm64-v8a`).
- **Known advisories:** Upstream `aria2` 1.37.0 has known unpatched 2026 advisories (CVE-2026-71832, CVE-2026-75421). Upstream patches are vendored in `scripts/aria2-patches/` and applied automatically by `.github/workflows/build-aria2.yml`.
- **Multi-ABI / universal APKs:** Place the built `armeabi-v7a/libaria2c.so` into `app/src/main/jniLibs/armeabi-v7a/`. `app/build.gradle.kts` automatically detects it and enables `splits.abi` to emit `arm64-v8a`, `armeabi-v7a`, and `universal` APKs.

## Licenses

Bundled third-party license texts are stored in `app/src/main/assets/licenses/` and are viewable in the app under Settings -> Open source licenses:

- `aria2_GPLv2.txt`
- `aria2_OpenSSL.txt`
- `aria2_AUTHORS.txt`
