# DroidFlow for Android

**Android meets macOS**

DroidFlow is an MIT-licensed, local-first native Android-to-Mac connectivity project. The goal is secure phone integration over local Wi-Fi, with Bluetooth investigated for cellular calls. It requires no account, mandatory cloud, external database, subscription, paid API, advertising or default telemetry.

**Current state: initial development setup, not a production-ready connectivity application.** The user requested a commit checkpoint before continuing. Secure pairing and phone-to-Mac connectivity are not implemented yet. This is not a release announcement or a claim that the full feature set works.

## What exists

A modular Kotlin/Compose/Material 3 application with Hilt, a real event-driven device-information source, and pure JVM protocol/security policies. Room, DataStore, WorkManager and OkHttp are configured for future adapters.

Both repositories contain the same versioned protocol specification, typed payload contracts, synthetic fixtures, automated test suites, documentation, CI and unsigned release-candidate configurations. Local build and test evidence, including blockers, is in [implementation status](docs/IMPLEMENTATION_STATUS.md).

| Capability | Actual implementation status |
|---|---|
| Native project and protocol/security foundations | Implemented setup; verification varies by toolchain |
| Actual local phone information | Android source implemented; device execution unverified |
| QR pairing, discovery, pinned TLS/WSS, trusted devices, reconnect | Planned Phase 1; no end-to-end connection |
| Notifications and supported actions/replies | Planned Phase 2; no third-party message history access |
| SMS and contacts | Planned Phase 3; MMS/RCS unavailable |
| Cellular controls and two-way audio | Planned Phase 4; hardware feasibility open |
| Clipboard, files/photos, menu bar/login | Planned Phase 5; file-safety helpers only |
| Screen mirroring | Planned Phase 6; no remote touch control |
| Production hardening/signing/hardware acceptance | Not completed |

## Requirements and installation

Android 12/API 31 or newer, including the intended Galaxy A52s 5G / One UI. Development requires JDK 17, Android SDK 36/build-tools 35.0.0 and Gradle 8.13 (wrapper included). No APK has been built here because dependency downloads are blocked; no device compatibility has been verified.

No public binaries or remote repository URLs are configured. After a successful local build, install the debug APK on a user-authorized device using Android Studio or adb install. See [development instructions](docs/DEVELOPMENT.md) for commands, toolchain blockers, architecture checks and release differences.

## Build and test

```sh
./gradlew :core:protocol:test testDebugUnitTest lintDebug :app:assembleDebug
./gradlew ktlintCheck detekt
python3 scripts/check_contracts.py
```

First builds need network access to Gradle/Google Maven/Maven Central. Kotlin compilation and native tests are unverified here.

## Pairing

Pairing is not available at this checkpoint. Phase 1 will display a short-lived single-use QR on Mac containing the endpoint, server identity/fingerprint and random secret; Android will verify it and both users will explicitly confirm trust. Manual entry must carry the same authenticated pairing data; an IP alone cannot establish trust. Discovery will find new addresses without a fixed IP. See [protocol](docs/PROTOCOL.md).

## Permissions and security

The current Android shell uses only network-state permission. The macOS shell requests no runtime permissions. No SMS/default dialer/microphone/contacts/storage access is silently requested. Future capabilities must follow explicit permission grants; [permission details](docs/PERMISSIONS.md) distinguish roles, Google Play restrictions and sideloading considerations.

The intended transport uses pinned TLS and device-specific P-256 identities, Android Keystore/macOS Keychain trust, consent-based pairing and revocation. Only offline foundations exist so far; [security model and remaining release gates](docs/SECURITY.md) distinguish working primitives from pending integration. Never disable TLS verification or log private message contents, numbers, OTPs or pairing secrets.

## Troubleshooting and limits

- Missing Gradle/dependencies or UnknownHostException: restore normal dependency-download access; do not replace the pinned toolchain with cached incompatible versions.
- Missing XCTest/xcodebuild: full Xcode is required; Command Line Tools alone is insufficient.
- No phone connection: connectivity is not implemented at this checkpoint. There is no hidden demo session.
- Call audio: macOS public HFP/SCO APIs warrant testing; two-way audio on Galaxy A52s/Sequoia is unverified. Ordinary Android microphone permissions cannot capture cellular audio. Read [the investigation](docs/CALL_AUDIO_FEASIBILITY.md).
- Future local networking requires a reachable same LAN; client isolation, sleeping Macs, Android Doze/One UI power controls and revoked permissions can limit reliability. No hardware compatibility or performance result is fabricated.

## Companion and contributions

Companion repository: [droidflow-macos](../droidflow-macos/README.md) (local sibling link until you create remotes). Each project has its own Git repository and builds without the companion checkout; no submodule/shared package is used. No automatic commits or pushes are made.

Read [CONTRIBUTING.md](CONTRIBUTING.md), [architecture](docs/ARCHITECTURE.md), [hardware checklist](docs/HARDWARE_TESTING.md), [roadmap](docs/ROADMAP.md) and [AGENTS.md](AGENTS.md). The project is [MIT licensed](LICENSE); dependencies retain their own licenses. See [SECURITY.md](SECURITY.md) before sharing vulnerability reports.
