# AriaBoost (v1.0)

Android download manager built with Jetpack Compose (Material 3 Expressive) and a prebuilt `aria2c` 1.37.0 (`arm64-v8a`) child process driven over loopback JSON-RPC WebSocket.

## Modules

- `:app` — Navigation, adaptive list-detail UI, ViewModel, manifest, intent handling, onboarding, settings, licenses
- `:core:engine` — `Aria2ProcessManager`, `Aria2ConfigGenerator`, `CaCertExporter`, `Aria2RpcClient`
- `:core:data` — Room database (`DownloadDatabase`), `SettingsDataStore`, `CredentialVault` (Android Keystore AES-256-GCM), `DownloadRepository`, URL/filename utilities
- `:core:system` — `DownloadTransferJobService` (UIDT, API 34+), `DownloadForegroundService` (`dataSync`, API 26-33), `DownloadNotificationHelper`, `DownloadActionReceiver`, `StorageHelper`, `NetworkMonitor`
- `:core:design` — Material 3 Expressive theme, custom slate-teal seed palette, `SpeedGraph` Canvas chart, compact vector icons

## Prebuilt Engine Notice

`app/src/main/jniLibs/arm64-v8a/libaria2c.so` is the official upstream `aria2-1.37.0-aarch64-linux-android-build1` binary (SHA-256 `9397aac0de54c8c15b8166486eb80bfe27937bd6d6b6af4bb8383b155213bec1`).

- Links only to Android system libraries: `libm.so`, `libdl.so`, `libc.so`.
- Statically linked: `zlib/1.3`, `expat/2.5.0`, `OpenSSL/1.1.1w`, `c-ares/1.21.0`, `libssh2/1.11.0`.
- **16 KB alignment caveat:** Because this is the November 2023 upstream prebuilt binary, its ELF `LOAD` alignment is `0x1000` (4 KB), not `0x4000` (16 KB). Before distributing on Google Play (from Feb 2027) or running on 16 KB page-size devices, recompile aria2 with NDK r30 and 16 KB alignment flags.
- **Security caveat:** Upstream aria2 1.37.0 has known unpatched 2026 advisories noted in `plan.md` (CVE-2026-71832, CVE-2026-75421). Replace with a patched build before public release.

License texts are bundled in `app/src/main/assets/licenses/` and viewable in Settings -> Open source licenses.

## Building in Termux (`aarch64`)

1. Install dependencies:
   ```bash
   pkg install -y openjdk-21 aapt2 unzip curl
   ```
2. Set environment variables:
   ```bash
   export JAVA_HOME=/data/data/com.termux/files/usr/lib/jvm/java-21-openjdk
   export ANDROID_HOME="$HOME/Android/Sdk"
   ```
3. Build debug APK:
   ```bash
   sh ./gradlew :app:assembleDebug \
     -Pandroid.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2
   ```
4. Build release APK and enforce the 15 MB size limit:
   ```bash
   sh ./gradlew :app:checkApkSize \
     -Pandroid.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2
   ```
5. Run unit tests:
   ```bash
   sh ./gradlew :core:engine:testDebugUnitTest :core:data:testDebugUnitTest
   ```
