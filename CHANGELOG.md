# Changelog

All notable changes to this project will be documented in this file.
Format: [keepachangelog.com](https://keepachangelog.com/en/1.1.0/) · [semver.org](https://semver.org/)

## [Unreleased]

### Changed

- Renamed project from PanoLite to Open360: package `app.panolite` → `app.open360`, downloads now go to `DCIM/Open360`, signing env vars `PANOLITE_*` → `OPEN360_*`.

## [0.3.0] - 2026-12-24

### Added

- Automatic pairing in the setup wizard: BLE scan starts on entry/resume, permissions and Bluetooth-enable are requested inline, a single camera-like result (e.g. `X5 <serial>`) is auto-selected, optional Wi-Fi password field, setup advances automatically after a successful Wi-Fi join.
- Camera Wi-Fi SSID guess from the BLE name (`.OSC` suffix for camera-like names; verified on X5: `X5 8HJ96U` → `X5 8HJ96U.OSC`).
- Wi-Fi connection checker: transport, SSID match/mismatch against the expected camera SSID, and gateway — live in pairing, camera remote, and diagnostics.
- OSC camera remote over the camera Wi-Fi (`192.168.42.1:80`): info, state (battery/card), photo/video modes, `takePicture`, start/stop video, `listFiles` (with mandatory `maxThumbSize=0`). Verified on Insta360 X5, firmware `A3_1.14.21.523_build1` (photo `IMG_20261224_153227_00_005.jpg`, video `VID_20261224_153335_00_006.mp4`).
- File download from the camera file list to `DCIM/PanoLite` via MediaStore (tap-to-download, completeness check, pending-publish verification).
- 61 unit tests covering all pure-logic classes.

### Fixed

- `/osc/info` and `/osc/state` unwrap OSC error envelopes instead of misparsing errors as data.
- Diagnostics probing no longer targets `0.0.0.0`.

### Security

- Session-only file access (no persistable URI grants).
- BLE advertised names and diagnostics HTTP snippets sanitized before display.
- Corrupt `SharedPreferences` self-heal to defaults instead of crash-looping.
- Downloads restricted to the configured camera host; incomplete transfers are deleted, never published.

## [0.2.1] - 2026-12-24

- Wi-Fi connection checker, security hardening, expanded unit tests (see 0.3.0 for details; checker introduced here).

## [0.2.0] - 2026-12-24

- Automatic pairing improvements and the OSC camera remote (see 0.3.0).

## [0.1.0] - 2026-12-24

### Added

- First-setup wizard (welcome → permissions rationale → camera-or-demo → BLE/Wi-Fi pairing → test panorama → done), skippable and resumable.
- Synthetic demo panorama viewer (generated in-code, clearly labelled DEMO) with drag/pinch 360° navigation.
- Equirectangular image/video viewer for files opened via system picker or `ACTION_VIEW` (GL sphere, `MediaPlayer` video path).
- Camera diagnostics screen: radio/permission state plus honest TCP/HTTP probing of candidate camera addresses, copyable report.
- BLE scan listing (framework only) and manual camera Wi-Fi join (`WifiNetworkSpecifier`) during setup.
- German and English UI, zero third-party dependencies, Apache-2.0.

### Known limitations

- Camera control/preview protocols are unverified without real hardware (see README honesty table).
- Raw dual-fisheye recording stitching is not included; viewer plays already-stitched equirectangular media.
