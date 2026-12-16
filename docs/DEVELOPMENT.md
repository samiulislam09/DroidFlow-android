# Development

## Android toolchain

Install Android Studio and its SDK through normal user-managed setup, JDK 17, SDK platform 36 and build-tools 35.0.0. AGP 8.11.1 supports API 36 and requires Gradle 8.13/JDK 17 ([official compatibility](https://developer.android.com/build/releases/agp-8-11-0-release-notes)). The checked-in official wrapper bootstraps Gradle 8.13 with a SHA-256-pinned distribution. It requires dependency-download access on a first build. Set ANDROID_HOME or an untracked local.properties sdk.dir; do not commit host paths.

```sh
./gradlew --version
./gradlew ktlintFormat
./gradlew ktlintCheck detekt :core:protocol:test testDebugUnitTest lintDebug :app:assembleDebug
```

The Android client uses Compose, Hilt, DataStore, OkHttp, NSD, Android Keystore and a connected-device foreground service. Room and WorkManager are reserved for later features. Run JVM tests separately with `./gradlew :core:protocol:test`.

Install a generated debug APK only after the user authorizes the target device and ADB access:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Do not launch ADB or alter a phone's permissions/settings automatically. In the initial restricted session the wrapper failed with UnknownHostException before Gradle launched; the Gradle tasks could not start. See IMPLEMENTATION_STATUS.md for independent compiler and test results. Cached Gradle 9.x is not substituted for the pinned toolchain.

## Release candidates

```sh
./gradlew :app:assembleRelease :app:bundleRelease
```

Release outputs are unsigned. Public Android installation requires a securely managed signing key; configure that privately outside source control. No keys, credentials, signing passwords or automatic publishing are configured. A local debug install uses the SDK-generated development key outside the repository. Google Play SMS/call policy eligibility must be established separately before distributing those features. The workflow builds unsigned candidate artifacts only; no GitHub Release or store publishing is automatic.

## Contracts and handoff

```sh
python3 scripts/check_contracts.py
python3 scripts/check_contracts.py --companion ../droidflow-macos
```

The second command is optional; a companion checkout is not required for building this repository. Keep protocol source files and manifests byte-identical.

## Optional protocol interoperability test

From a workspace containing both repositories, run the following commands with Swift and a working Android Gradle environment. The normal build and unit suites do not need the companion checkout.

```sh
droidflow-macos/scripts/verify-core.sh --build-interop
DF_SWIFT_TEST_PEER="$PWD/droidflow-macos/.build/interop-peer" droidflow-android/gradlew -p droidflow-android :core:protocol:interopPeer
```

If DF_BUILD_ROOT is set, use the absolute peer path printed by the first command. The Kotlin test launches the Swift executable locally. It exchanges synthetic protocol frames through pipes and validates an ephemeral Swift certificate using the same verifier as the Android app. No production Keychain identity, phone, socket or remote service participates.
