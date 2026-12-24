# Changelog

All notable changes to this project will be documented in this file.
Format: [keepachangelog.com](https://keepachangelog.com/en/1.1.0/) · [semver.org](https://semver.org/)

## [Unreleased]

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
