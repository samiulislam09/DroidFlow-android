# Development

## Android toolchain

Install Android Studio and its SDK through normal user-managed setup, JDK 17, SDK platform 36 and build-tools 35.0.0. AGP 8.11.1 supports API 36 and requires Gradle 8.13/JDK 17 ([official compatibility](https://developer.android.com/build/releases/agp-8-11-0-release-notes)). The checked-in official wrapper bootstraps Gradle 8.13 with a SHA-256-pinned distribution. It requires dependency-download access on a first build. Set ANDROID_HOME or an untracked local.properties sdk.dir; do not commit host paths.

```sh
./gradlew --version
./gradlew ktlintFormat
./gradlew ktlintCheck detekt :core:protocol:test testDebugUnitTest lintDebug :app:assembleDebug
```

The app is a genuine Compose/Hilt activity with event-driven local device facts. There is no transport yet. Room, DataStore, WorkManager and OkHttp dependencies are configured for their planned adapters, not active features. Production has no fake remote devices or fabricated messages. Pure JVM protocol tests require only JDK plus resolved Gradle/dependencies; Android integration/database/permission tests are future work.

Install a generated debug APK only after the user authorizes the target device and ADB access:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Do not launch ADB or alter a phone's permissions/settings automatically. In the initial restricted session the wrapper failed with UnknownHostException before Gradle launched; no Kotlin compilation, tests, lint, static analysis or APK build has passed. Cached Gradle 9.x is not substituted for the pinned toolchain.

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

The second command is optional; a companion checkout is not required for building this repository. Keep protocol source files and manifests byte-identical. See AGENTS.md for the user-directed commit checkpoint. No remote repository is configured and no commits were made by the agent.
