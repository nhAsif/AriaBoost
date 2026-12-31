# Building AriaBoost in Termux (`aarch64`)

This guide documents how to build, install, and debug the **AriaBoost** `arm64-v8a` Android APK natively on an Android device inside **Termux**.

AriaBoost is a multi-module Android/Jetpack Compose project (`:app`, `:common:*`, `:component:*`, `:integration:download-engine`, `:feature:*`) that bundles a prebuilt `arm64-v8a` `libaria2c.so` binary in `app/src/main/jniLibs/arm64-v8a/`. No Rust or NDK compilation is required for normal builds.

---

## 1. Install Termux Dependencies

Update packages and install JDK 21, Termux's native `aapt2`, `unzip`, `curl`, and `python` (useful for inspecting SQLite databases during debugging):

```bash
pkg update && pkg upgrade -y
pkg install -y openjdk-21 aapt2 unzip curl python
```

Verify the installed tools:

```bash
java -version    # OpenJDK 21
aapt2 version
```

---

## 2. Set Up the Android SDK

1. **Download Android Command-Line Tools** into `$TMPDIR` (in Termux, `/tmp` is not writable; always use `$TMPDIR`):

   ```bash
   mkdir -p "$HOME/Android/Sdk/cmdline-tools"
   curl -L -o "$TMPDIR/cmdline-tools.zip" \
     "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
   unzip -q "$TMPDIR/cmdline-tools.zip" -d "$HOME/Android/Sdk/cmdline-tools"
   mv "$HOME/Android/Sdk/cmdline-tools/cmdline-tools" "$HOME/Android/Sdk/cmdline-tools/latest"
   rm "$TMPDIR/cmdline-tools.zip"
   ```

2. **Fix script shebangs** (Termux does not have `/usr/bin/env`):

   ```bash
   sed -i '1s|^#!/usr/bin/env |#!/data/data/com.termux/files/usr/bin/env |' \
     "$HOME/Android/Sdk/cmdline-tools/latest/bin/"*
   ```

3. **Set environment variables** (you can add these to `~/.bashrc`):

   ```bash
   export JAVA_HOME=/data/data/com.termux/files/usr/lib/jvm/java-21-openjdk
   export ANDROID_HOME="$HOME/Android/Sdk"
   ```

4. **Install Android SDK Platform and Build-Tools** (check `compileSdk` in `app/build.gradle.kts`, currently `37`):

   ```bash
   "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" \
     --sdk_root="$ANDROID_HOME" \
     "platforms;android-37" \
     "build-tools;36.0.0"
   ```

   Accept the license prompt (`y`) when asked.

---

## 3. Native Engine Binary (`libaria2c.so`)

AriaBoost bundles the prebuilt `arm64-v8a` aria2 executable as a JNI library so Android extracts it into `nativeLibraryDir` (`useLegacyPackaging = true` in `app/build.gradle.kts`):

```text
app/src/main/jniLibs/arm64-v8a/libaria2c.so
```

Nothing needs to be compiled separately as long as this file is present.

---

## 4. Build the Android APK with Gradle

Two Termux-specific adjustments are required when running Gradle:

1. Invoke `./gradlew` with `sh ./gradlew` (the script uses `#!/bin/sh`, which does not exist in Termux).
2. Override `aapt2` with `-Pandroid.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2`, because the `aapt2` binary downloaded by AGP from Maven is `x86_64` and will fail with `Exec format error` on `aarch64`.

### Debug APK (recommended for development & testing)

Always prefer `:app:assembleDebug` while iterating — it skips R8 minification and builds much faster than release:

```bash
export JAVA_HOME=/data/data/com.termux/files/usr/lib/jvm/java-21-openjdk
export ANDROID_HOME="$HOME/Android/Sdk"

sh ./gradlew :app:assembleDebug \
  -Pandroid.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2
```

- Output APK: `app/build/outputs/apk/debug/app-debug.apk`
- Package ID: `com.ariaboost.app.debug`

### Release APK (only when verifying R8 / final size)

```bash
sh ./gradlew :app:assembleRelease \
  -Pandroid.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2
```

- Output APK: `app/build/outputs/apk/release/app-release.apk`
- Package ID: `com.ariaboost.app`
- To also verify the APK size limit (warn > 12 MB, fail > 15 MB), run `:app:checkApkSize`.

### Unit Tests

```bash
sh ./gradlew :component:engine:testDebugUnitTest \
  -Pandroid.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2
```

---

## 5. Install and Debug with `su`

`system_server` cannot read APKs directly from `/sdcard` due to SELinux. Copy the APK to `/data/local/tmp/` with `0644` permissions before installing:

```bash
su -c 'cp /sdcard/AriaBoost/app/build/outputs/apk/debug/app-debug.apk /data/local/tmp/ariaboost.apk && chmod 644 /data/local/tmp/ariaboost.apk && pm install -r /data/local/tmp/ariaboost.apk && rm -f /data/local/tmp/ariaboost.apk'
```

Launch a test download URL directly into the debug build:

```bash
su -c 'am start -a android.intent.action.VIEW -d "https://example.com/file.apk" -n com.ariaboost.app.debug/com.ariaboost.app.MainActivity'
```

Watch engine and repository logs:

```bash
su -c 'logcat -d | grep -iE "Aria2Process|DownloadRepo|AndroidRuntime|FATAL"'
```

Inspect aria2's config, log, and session files (replace `.debug` with empty string for release builds):

```bash
su -c 'tail -n 40 /data/data/com.ariaboost.app.debug/files/aria2/aria2.log'
su -c 'cat /data/data/com.ariaboost.app.debug/files/aria2/aria2.conf'
su -c 'cat /data/data/com.ariaboost.app.debug/files/aria2/aria2.session'
```

---

## 6. Tips for Faster Builds

- **Keep the Gradle daemon alive** (omit `--no-daemon`) so repeated builds reuse the warm JVM and cached task outputs.
- **Use `:app:assembleDebug`** for day-to-day testing instead of `:app:assembleRelease` (R8 is slow on Termux).
- **Pass `--offline`** to `sh ./gradlew` once Maven dependencies are cached if you only changed local Kotlin/Compose code.
