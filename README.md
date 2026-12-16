# DroidFlow for Android

**Android meets macOS**

DroidFlow is an MIT-licensed, local-first native Android-to-Mac connectivity project. The goal is secure phone integration over local Wi-Fi, with Bluetooth investigated for cellular calls. It requires no account, mandatory cloud, external database, subscription, paid API, advertising or default telemetry.

**Phase 1 is in development.** The Swift and Kotlin session handlers pass an offline interoperability test. Live pairing, Android installation and operation on the target devices still need verification. See [build evidence and limitations](docs/IMPLEMENTATION_STATUS.md).

## Current features

The Mac advertises a local TLS WebSocket listener over Bonjour. Android discovers a trusted Mac with NSD, checks its pinned certificate and signs a fresh challenge using Android Keystore. Both devices require approval for initial pairing. The Mac dashboard displays the phone’s reported battery, power, network, storage and Android version. The Android foreground service handles network changes and retries interrupted sessions. Sharing starts only when requested.

| Capability | Actual implementation status |
|---|---|
| Native project and protocol/security foundations | Implemented setup; verification varies by toolchain |
| Actual local phone information | Android source implemented; device execution unverified |
| QR pairing, discovery, pinned TLS/WSS, trusted devices, reconnect | Implemented in source. Live validation pending |
| Notifications and supported actions/replies | Planned Phase 2; no third-party message history access |
| SMS and contacts | Planned Phase 3; MMS/RCS unavailable |
| Cellular controls and two-way audio | Planned Phase 4; hardware feasibility open |
| Clipboard, files/photos, menu bar/login | Planned Phase 5; file-safety helpers only |
| Screen mirroring | Planned Phase 6; no remote touch control |
| Production hardening/signing/hardware acceptance | Not completed |

## Requirements and installation

Android 12/API 31 or newer, including the intended Galaxy A52s 5G / One UI. Development requires JDK 17, Android SDK 36/build-tools 35.0.0 and Gradle 8.13 (wrapper included). No APK has been built here because dependency downloads are blocked; no device compatibility has been verified.

After a successful local build, install the debug APK on a user-authorized device using Android Studio or adb install. See [development instructions](docs/DEVELOPMENT.md) for commands, toolchain blockers, architecture checks and release differences.

## Build and test

```sh
./gradlew :core:protocol:test testDebugUnitTest lintDebug :app:assembleDebug
./gradlew ktlintCheck detekt
python3 scripts/check_contracts.py
```

First builds need network access to Gradle/Google Maven/Maven Central. The JVM tests passed using the locally installed Kotlin compiler. The complete Gradle build remains unverified.

## Pairing

1. Join the same private IPv4 network. Open DroidFlow on the Mac, click **Start sharing**, allow local network access and choose **Pair an Android phone**.
2. In Android DroidFlow, choose **Scan QR code**. For manual entry, expand **Manual pairing code** on the Mac and enter the full private code on Android. You can override the IPv4 address if the Mac has several network interfaces.
3. Compare the Mac fingerprint on both devices. Tap **Trust and pair** only if they match. Compare the phone key on both screens before choosing **Trust phone** on the Mac. Codes expire after two minutes.
4. Leave sharing enabled for automatic recovery. For a saved Mac, tap **Connect** to start a new session. If discovery fails, enter the current IP and port shown on the Mac.
5. Choose **Disconnect** to end a session. To revoke access, use **Forget Mac** on Android and **Trusted phones → Forget phone** on the Mac. Each action removes the local trust record.

## Permissions and security

Camera access is needed only for scanning. Android uses a foreground service for active sharing and offers notification controls. The Mac uses Keychain for its identity and trusted phones. Android protects saved trust with a Keystore-backed AES-GCM key. Keep the pairing code private. Only device information is authorized. See [permissions](docs/PERMISSIONS.md), [security](docs/SECURITY.md) and [protocol](docs/PROTOCOL.md).

## Troubleshooting and limits

- If Gradle reports UnknownHostException, allow access to the pinned Gradle distribution, Google Maven, Maven Central and the plugin portal for the first build.
- Install full Xcode for XCTest and xcodebuild. The Command Line Tools can build the Swift package.
- Check device clocks, Local Network permission, incoming firewall access and Wi-Fi client isolation. This version uses private IPv4 addresses and allows one active phone. Restart sharing after app termination. Samsung battery restrictions or Mac sleep can interrupt a session.
- A changed certificate stops the connection. Verify the identity locally before removing trust and pairing again.
- Cellular audio requires [hardware validation](docs/CALL_AUDIO_FEASIBILITY.md). Notification mirroring, SMS, contacts, call controls, file transfer and screen mirroring are still planned.

## Companion and contributions

Companion repository [DroidFlow-mac](https://github.com/samiulislam09/DroidFlow-mac). Each repository builds independently. The optional interoperability test uses both checkouts.

Read [CONTRIBUTING.md](CONTRIBUTING.md), [architecture](docs/ARCHITECTURE.md), [hardware checklist](docs/HARDWARE_TESTING.md), [roadmap](docs/ROADMAP.md) and [AGENTS.md](AGENTS.md). The project is [MIT licensed](LICENSE); dependencies retain their own licenses. See [SECURITY.md](SECURITY.md) before sharing vulnerability reports.
