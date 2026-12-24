# PanoLite

A lightweight, open-source Android companion for 360° cameras — the opposite of the official app's 1.7 GB install, account, and cloud bloat. It focuses on the essentials: a guided first setup, connecting to your camera, and viewing 360° media locally, in a small auditable app you can build yourself. A built-in demo mode with a synthetic panorama lets anyone try the UI without hardware.

> **Deutsch (Kurzfassung):** Leichtgewichtige Open-Source-Alternative zur offiziellen 360°-Kamera-App (1,7 GB → wenige hundert KB). Mit geführter Ersteinrichtung (Willkommen → Berechtigungen → Kamera oder Demo → Koppeln → Test-Panorama → Fertig), Demo-Panorama ohne Hardware, 360°-Viewer für bereits gestitchte Bilder/Videos und ehrlicher Kamera-Diagnose. Kein Konto, keine Cloud, kein Tracking. Hardware-Steuerung ist experimentell und unverifiziert — Details unten.

PanoLite is an independent, unofficial project. It is not affiliated with or endorsed by Insta360. "Insta360" is a trademark of its owner and is used only descriptively to identify compatible cameras. Compatibility is not guaranteed.

## Why not the official app?

The reference APK analysed for this project (`Insta360_v2.39.0_614916.apk`, 1,754,305,499 bytes) breaks down as:

| Part | Size (compressed, in APK) |
|---|---|
| `assets/` (1,428 MiB; 875 MiB AI models alone) | 85% |
| `lib/arm64-v8a/` (113 native libraries) | 146 MiB |
| `classes.dex` (single packed dex) | 68 MiB |
| `res/` + `resources.arsc` | 27 MiB |

PanoLite ships **none** of that: no AI models, no native libraries, no JavaScript bundles, no bundled fonts — just framework Java code and generated demo content. Target: < 5 MiB (hard cap 10 MiB, enforced in CI).

## Features

### Available now (v0.1.0)

- **First-setup wizard** — welcome → permission rationale → camera-or-demo → BLE scan / Wi-Fi join → synthetic test panorama → done. Skippable at every step, resumable if the app is killed.
- **Demo mode** — synthetic equirectangular panorama generated in code (no assets), clearly labelled `DEMO MODE` on screen. Works entirely offline, no permissions, no hardware.
- **360° viewer** — drag/pinch inverted-sphere GL viewer for already-stitched equirectangular images (JPEG/PNG/WebP) and videos (platform `MediaPlayer`/`MediaCodec` path), opened via the system picker (SAF) or "Open with".
- **Camera diagnostics** — radio/permission state plus TCP/HTTP probing of candidate camera addresses (manual IP first, then gateway, then candidates). Results are shown verbatim and can be copied as a report. Nothing is claimed as verified until tested on hardware.
- **BLE discovery** during setup (framework `android.bluetooth.le` only, no GATT control yet).
- **Privacy by design** — no account, no cloud, no analytics, no ads, no tracking SDKs. The only network peer is your camera on its own Wi-Fi. Backup is disabled (`allowBackup=false`).

### Planned / not yet

| Feature | Status |
|---|---|
| Live preview from camera | Not implemented — protocol unverified (needs hardware capture) |
| Remote capture / settings control | Not implemented — protocol unverified |
| Dual-fisheye (`.insv`/`.insp`) stitching | Not implemented — plays already-stitched equirect media; stitching needs per-device calibration |
| Gyro stabilisation / reframing editor | Not implemented |
| Firmware update | Intentionally dropped — use the official app |

## Primary target device

The main hardware target for this project is the **Insta360 X5**. Priorities (OSC identity probe at `192.168.42.1:80`, `.insv`/`.insp` handling, future stitching research) are driven by X5 behaviour first; other models (X4/X3, GO series, Ace) are best-effort. X5 raw files are dual-fisheye (`.insv` video / `.insp` photo, 2×5632×5632-class frames) and are labelled "stitching not supported yet" in the viewer until a stitcher exists.

## Hardware status (honesty table)

| Feature | Device + firmware tested | Status | Notes |
|---|---|---|---|
| Demo panorama viewer | — (synthetic) | Works (emulator/unit-verified) | Generated in-app |
| File viewer (image/video) | — (local files) | Works | Platform codecs; HEVC support varies by device |
| First-setup wizard | — | Works | BLE/Wi-Fi steps degrade gracefully without hardware |
| BLE scan + auto-select | Insta360 X5 (fw A3_1.14.21.523_build1) | Works (hardware-verified) | Auto-scan and auto-select of the X5 during setup; discovery only — camera control is via Wi-Fi/OSC |
| Wi-Fi join (`WifiNetworkSpecifier`) | Insta360 X5 (fw A3_1.14.21.523_build1) | Works (manual join) | User confirms the system join dialog; SSID shown redacted without location permission. Verified SSID format: `<BLE name>.OSC` |
| Wi-Fi connection checker | Insta360 X5 | Works | Live verdict (SSID match/mismatch) + gateway in pairing, camera remote, and diagnostics. SSID may read "unknown" without location/nearby permission (Android redaction) — the OSC identity below is the real proof |
| Diagnostics probe | Insta360 X5 | Works | TCP/HTTP probing incl. OSC `/osc/info` identity (serial always redacted); `192.168.42.1:6666` remains TCP-probe only (UCD framing unverified) |
| OSC info/state | Insta360 X5 (fw A3_1.14.21.523_build1) | Works (hardware-verified) | Model/manufacturer/firmware/battery/card via documented OSC API |
| Photo/video modes + capture | Insta360 X5 | Works (hardware-verified) | `takePicture` produced `IMG_20261224_153227_00_005.jpg`; start/stop produced `VID_20261224_153335_00_006.mp4` |
| `listFiles` (`maxThumbSize=0`) | Insta360 X5 | Works (hardware-verified) | Returned 5 images + 2 videos; `maxThumbSize` is mandatory on this firmware |
| Download to `DCIM/PanoLite` | Insta360 X5 | Implemented (on-device tap verification pending) | Tap a listed file to download via MediaStore with completeness check |

## First setup

1. Install the APK (see Build).
2. **Welcome** — what PanoLite is/isn't. Skip anytime.
3. **Permissions** — rationale shown first; "Nearby devices" (Bluetooth/Wi-Fi) is requested here. Location is only requested on Android ≤ 11 where the system requires it for BLE/Wi-Fi scanning; it is never read or stored. Denying never blocks the wizard.
4. **Camera or demo?** — pick a real camera or the demo panorama.
5. **Pairing** — turn the camera on, enable its Wi-Fi/pairing mode, then either Scan (Bluetooth) and tap your camera, or type the camera Wi-Fi name (SSID) and join. Diagnostics is one tap away if anything fails.
6. **Test panorama** — a labelled synthetic sample to verify drag/pinch and the 180° seam.
7. **Done** — you're in. Restart setup anytime from the main screen.

## Build from source

Requirements: JDK 17+ (21 recommended), Android SDK platform 35 + build-tools 35.0.0. No other downloads beyond Gradle/AGP (which the wrapper fetches).

```bash
./gradlew testDebugUnitTest assembleDebug   # debug APK (auto-signed with debug key)
adb install app/build/outputs/apk/debug/app-debug.apk
```

Release (unsigned unless you configure signing — see `app/build.gradle`):

```bash
./gradlew assembleRelease
```

### NixOS

Stock SDK binaries (`aapt2`, `zipalign`) cannot run on NixOS (generic ELF interpreter). `scripts/build-nixos.sh` creates a `patchelf`-patched SDK farm under `/tmp/opencode/panolite-sdk` and builds offline against the cached Gradle/AGP artifacts:

```bash
scripts/build-nixos.sh   # unit tests + debug + release APKs, size-gated at 10 MB
```

## Project structure

```
app/src/main/java/app/panolite/
  MainActivity.java        Home screen (launcher, forwards to wizard on first run)
  SetupActivity.java       First-setup wizard (6 steps, resumable)
  ViewerActivity.java      Equirect image/video/demo viewer host
  SphereView.java          GLSurfaceView: drag/pinch touch handling
  SphereRenderer.java      Inverted-sphere GL renderer (bitmap + OES video)
  SamplePano.java          Synthetic demo panorama generator (no assets)
  DiagnosticsActivity.java Radio state + camera address probing, copyable report
  BleScan.java             Framework-only BLE scan (discovery only)
  PrefsStore.java          SharedPreferences wrapper (Settings model)
  Settings.java            Pure settings model + defaults
  WizardState.java         Pure wizard state machine (unit-tested)
  ProbeTargets.java        Pure candidate-address logic (unit-tested)
  Matrix.java              Pure 4x4 math helpers (unit-tested)
app/src/test/              JUnit4 unit tests (pure logic, no Android runtime)
```

## Privacy & security

- No analytics, ads, accounts, cloud sync, push, or self-updates. Zero third-party dependencies.
- Permissions: `INTERNET` + network-state (normal, for the camera link), `BLUETOOTH_SCAN/CONNECT` (API 31+, `neverForLocation`), legacy Bluetooth/location only up to API 30, `NEARBY_WIFI_DEVICES` (API 33+, `neverForLocation`). No storage permission — files go through the system picker.
- Camera Wi-Fi credentials are never stored (the SSID you type is remembered as a name only).
- Diagnostics reports may contain IPs/SSIDs — redact before sharing.

## Troubleshooting

- **No camera found in BLE scan** — camera powered? Pairing mode on? Bluetooth on? On Android ≤ 11, system Location must also be on for scanning (system requirement, PanoLite never reads location).
- **Wi-Fi join fails** — check SSID/password, distance, and that the camera AP is actually up. Or join manually in system Wi-Fi settings, then run Diagnostics.
- **Probe times out** — see the diagnostics screen: it shows exactly which addresses/ports answered. Share the copied report when filing issues.

## Contributing

Issues and PRs welcome. When reporting camera problems, include: device model + firmware, Android version, steps taken, and the copied diagnostics report (redact serials). Unit tests (`./gradlew testDebugUnitTest`) must pass; keep the APK under 10 MB.

## License

Apache-2.0 — see [LICENSE](LICENSE). SPDX headers: `SPDX-License-Identifier: Apache-2.0`.

## Disclaimer

Unofficial project, not affiliated with Insta360. Use at your own risk; in particular, do not use experimental pairing features in ways that could affect camera warranty or firmware state.
