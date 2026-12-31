# Android Download Manager (aria2 core): Build Plan

Working name: **Swiftload** (placeholder). Facts checked on 31 December 2026.

## 1. Goals and limits

| Item | Target |
|---|---|
| Engine | aria2 1.37.0, built from source with our patches |
| UI | Jetpack Compose, Material 3 Expressive |
| APK size | **15 MB hard limit** per installable APK, 12 MB working target |
| Android | minSdk 26, compileSdk 37, targetSdk 37 |
| ABIs | arm64-v8a (main), armeabi-v7a, x86_64, each as a separate APK |
| Protocols | HTTP, HTTPS, FTP, SFTP, BitTorrent, magnet, Metalink |

Assumption: the 15 MB limit applies to each per-ABI download, not to a universal APK or to installed size.

**Out of scope for v1:** built-in browser, video site extraction (yt-dlp), media player, cloud sync, ads. The first three would likely break the size limit or add store policy risk.

## 2. Features

### v1.0 (must have)
- Add by URL, share sheet, link intent, magnet link, `.torrent` or `.metalink` file, paste from clipboard (on user tap only)
- Pause, resume, retry, remove, delete with file
- Multi-connection and segmented downloads, mirrors
- Queue with a limit on simultaneous downloads and reordering
- Global and per-task speed limits
- Wi-Fi only mode, pause on metered network
- Torrent file selection, seeding ratio and time limits
- Progress notifications with pause and resume actions
- Custom headers, cookies, referrer, user agent, HTTP auth
- Categories by file type, search, sort, filter
- Light, dark and dynamic color themes

### v1.x (later)
- Scheduled downloads, checksum verification, tracker list updates
- Home screen widget, Quick Settings tile
- Control of a remote aria2 server
- Backup and restore of settings and history

## 3. Architecture

```
Compose UI  ->  ViewModel  ->  DownloadRepository  ->  Room (history, settings per task)
                                      |
                                      v
                              EngineController  <->  JSON-RPC over WebSocket (127.0.0.1)
                                      |                          |
              Job / Foreground service (process host)     aria2c child process
```

### Engine integration: child process, not JNI

| Option | For | Against | Decision |
|---|---|---|---|
| `aria2c` executable with JSON-RPC | Unmodified interface, engine crash does not kill the UI, easy upgrades | Must manage a process | **Use this** |
| `libaria2` through JNI | No RPC layer | Custom C++ bridge, crash takes the app down, less tested path | No |

Rules for the executable:
- Name it `libaria2c.so`, place it in `jniLibs/<abi>/`, and set `useLegacyPackaging = true` so Android extracts it. Run it from `applicationInfo.nativeLibraryDir`. Apps cannot execute binaries copied into their writable data folder.
- Bind RPC to loopback only (`--rpc-listen-all=false`), with a random port and a random `--rpc-secret` for each launch. Pass the secret through a private config file, not the command line.
- Use `--stop-with-process=<app pid>` so no orphan engine remains.
- Save state with `--save-session` and `--save-session-interval=30`. Keep `--continue=true`.

Android-specific fixes:
- **DNS:** build against bionic without c-ares, so the system resolver is used (including Private DNS; verify in Phase 0).
- **TLS certificates:** export trusted roots from `AndroidCAStore` to a private PEM file and pass it with `--ca-certificate`. Refresh after OS updates. Never turn certificate checks off by default.
- **Network changes:** on switching networks, pause and resume active tasks.

### State ownership
- aria2 owns live transfer state. Room owns history, categories, user metadata and the URL needed to re-add a task.
- Map tasks by our own ID. An aria2 GID can change (magnet metadata creates a follow-up task).
- Poll `tellActive` once per second only while the UI is visible, every 3 to 5 seconds for notifications. Use WebSocket events for state changes.

### Modules
```
:app            navigation, DI, manifest
:core:engine    process manager, RPC client, config
:core:data      Room, DataStore, repository
:core:system    job, service, notifications, storage, network monitor
:core:design    theme, shared components
:feature:downloads  :feature:add  :feature:details  :feature:settings
:native         scripts that build aria2 and dependencies
```

## 4. Background execution

| Android version | Host for the engine |
|---|---|
| 14+ (API 34+) | User-initiated data transfer (UIDT) job with a notification |
| 8 to 13 | Foreground service, type `dataSync` |

- On Android 15+, a `dataSync` foreground service is limited to 6 hours in 24. This is why newer versions use UIDT.
- UIDT jobs can only be scheduled while the app is visible, and need `RUN_USER_INITIATED_JOBS`.
- Automatic work (scheduled start, retry after reboot) is not user-initiated. Use WorkManager for it, or show a "Tap to resume" notification.
- One shared engine hosts all tasks. Stop the job or service when the queue is empty.
- Handle system stop callbacks by saving the session first.
- Request `POST_NOTIFICATIONS` on the first download, not at launch.

## 5. Storage

aria2 needs real file paths, while the Storage Access Framework (SAF) gives content URIs. This is the **highest technical risk**, so test it first.

| Destination | Method |
|---|---|
| `Download/Swiftload/` (default) | Write directly by path (Android 11+), scan into MediaStore on completion |
| Android 10 and lower | Legacy storage flag and permission |
| User-picked folder or SD card (SAF) | Download to app-specific storage, then copy and verify, then delete the temp file |

- Check free space before starting (the SAF route needs about twice the file size).
- Do not request `MANAGE_EXTERNAL_STORAGE`; Play restricts it.
- Sanitize filenames from servers and torrents. Block path traversal.
- Test file access after uninstall and reinstall, when the app no longer owns old files.

## 6. UI: Material 3 Expressive

Use `androidx.compose.material3` **1.5.0** (stable, includes the Expressive APIs) with Compose 1.13.x. Do not ship 1.6 alphas.

### Theme
- `MaterialExpressiveTheme` with `MotionScheme.expressive()`
- Dynamic color on Android 12+, a custom seed palette below
- System font with emphasized type styles (no bundled fonts, to save space)
- Large rounded containers, shape changes on press and selection

### Screens

| Screen | Contents and components |
|---|---|
| Downloads (home) | Segmented list, wavy progress on active items, filter button group (All, Active, Done, Failed), floating toolbar for multi-select, FAB menu (URL, file, magnet) |
| Add download | Bottom sheet: URL, filename, folder, connections; advanced section; split button (Start / Add paused) |
| Details | Tabs: Overview, Files, Peers and trackers, Log; speed graph drawn on Canvas |
| Torrent file picker | Tree with checkboxes and total selected size |
| Settings | Network, storage, BitTorrent, appearance, advanced, licenses |
| Onboarding | One screen: folder and battery note |

### UX rules
- Swipe to remove, with Undo. Confirm before deleting files.
- Every error shows a plain cause and one action (Retry, Change URL, Free space).
- Adaptive list-detail layout on tablets and foldables.
- TalkBack labels, 48 dp touch targets, font scale up to 200%, reduced motion support.
- Edge to edge with predictive back.

## 7. Size budget (arm64-v8a)

These are estimates to check in Phase 0, not measurements.

| Part | Estimated APK share |
|---|---|
| aria2c with OpenSSL, libssh2, expat, SQLite, zlib (compressed) | 3 to 4.5 MB |
| Kotlin code and libraries after R8 (Compose, Room, etc.) | 3 to 5 MB |
| Resources and assets | under 1 MB |
| Signing and overhead | under 0.5 MB |
| **Total** | **about 7 to 11 MB** |

How to stay small:
- ABI splits (APK) or App Bundle (Play)
- R8 full mode and resource shrinking
- Native flags: `-Os`, LTO, `--gc-sections`, stripped symbols; OpenSSL with unused algorithms and apps disabled
- Vector icons only; include only the icons used, not `material-icons-extended`
- `kotlinx.serialization`, a small WebSocket client (measure OkHttp), manual DI or Hilt after measuring
- No analytics or ads SDKs
- CI fails the build if any release APK exceeds 15 MB, and warns above 12 MB

## 8. Native build

- NDK r30, CMake or autotools scripts, run in Docker for reproducible builds
- Pin every dependency version and checksum
- **16 KB page support:** verify every ELF with `readelf -lW` (LOAD alignment 0x4000). Google Play blocks non-compliant updates from 1 February 2027.
- Start from aria2's `Dockerfile.android`, then update its dependencies

## 9. Security and privacy

- aria2's last upstream release is 1.37.0 (November 2023). Two 2026 CVEs affect it: CVE-2026-71832 (divide by zero in BitTorrent code) and CVE-2026-75421 (buffer underflow in file line reading). Debian lists both as unfixed. Review and carry patches, and track new advisories monthly.
- A maintained fork (Aria2 Next) exists. Consider it only after a code and provenance review.
- Exported intent activity: accept only `http`, `https`, `ftp`, `sftp`, `magnet` and torrent content. Always show a confirmation sheet.
- Never log cookies, auth headers or the RPC secret. Encrypt stored credentials with an Android Keystore key.
- Android 17: downloading from a LAN server needs the `ACCESS_LOCAL_NETWORK` runtime permission. Ask only when the user adds a local address. Check that BitTorrent local peer discovery stays off without it.

## 10. Licensing and distribution

- aria2 is GPLv2 (with an OpenSSL linking exception). Plan to release the whole app under a GPL-compatible license and publish the exact engine source, patches and build scripts. If you want a closed-source app, get legal advice first.
- Channels: GitHub Releases, F-Droid (must build from source), Google Play.
- Play: target API 36 or higher is required (we target 37). No YouTube downloading and no listing text that suggests piracy.

## 11. Testing

| Level | What |
|---|---|
| Unit | RPC parsing, state mapping, filename cleaning, queue rules |
| Integration | Real aria2c against a local test server: resume, redirects, no Range support, auth, 4xx/5xx, checksum |
| UI | Compose tests, screenshot tests for light, dark, large font, tablet |
| Device | API 26, 29, 33, 34, 35, 37; a 16 KB emulator; at least two aggressive-battery OEM phones |
| Stress | 100 queued tasks, a file over 4 GB, disk full, network switching, process kill, reboot |

## 12. Roadmap

Rough estimate for one experienced Android developer. Revise after Phase 0.

| Phase | Weeks | Work | Done when |
|---|---|---|---|
| 0. Spikes | 2 | Build aria2 for arm64; run it from the APK; HTTPS, DNS, storage, UIDT tests; measure size | A file downloads to Downloads with the screen off, and size is within budget |
| 1. Engine | 2 | Process manager, RPC client, Room, session recovery | Tasks survive process death |
| 2. Core UI | 3 | Theme, list, add sheet, details, notifications | HTTP downloads fully usable |
| 3. System | 2 | Job and service, network rules, SAF copy, intents | Passes background tests on all API levels |
| 4. BitTorrent | 2 | Magnet, file picker, peers, seeding limits | Magnet flow works end to end |
| 5. Settings and polish | 2 | Settings, adaptive layout, accessibility, localization (English, Bangla) | Accessibility checks pass |
| 6. Release | 2 | Beta, crash fixes, store assets, licenses | All release criteria met |

**Total: about 15 weeks.**

## 13. Main risks

| Risk | Response |
|---|---|
| Storage paths and SAF | Spike first; ship default folder only if SAF copy is unreliable |
| OEM battery killers | Session saving, auto resume, in-app guidance |
| Unmaintained engine code | Own patch set; keep engine behind an interface so it can be replaced |
| Size growth | CI size gate from the first build |
| Play review rejection | Keep GitHub and F-Droid channels ready |

## 14. Release criteria

- [ ] Every release APK is 15 MB or smaller
- [ ] Resume works after app kill, reboot and network change
- [ ] 16 KB alignment check passes
- [ ] No plaintext secrets in logs
- [ ] Crash-free sessions of at least 99.5% in beta
- [ ] GPL source and license notices published
