# Compatibility

| Target | Intended baseline | Verified here |
|---|---|---|
| Galaxy A52s 5G, ARM64, One UI | Android 12 / API 31+ | Not tested; no ADB/device access |
| Other Android devices | API 31+, compatible required hardware/permissions | Not tested |
| Intel MacBook Pro 2019 | macOS 14+, specifically requested Sequoia 15.7.7 | Compile checks only; no phone interoperability verified |
| Apple Silicon Mac | macOS 14+, native arm64 | Release cross-build and lipo passed. Execution requires hardware |

Environment inspection on 2026-12-16: x86_64 macOS, Darwin 24.6.0; Swift 6.1.2; Command Line Tools selected, no full Xcode installed; macOS SDK 14.5 and 15.5; JDK 17.0.20.1; Android SDK platforms 36 and 37.0, build-tools 35.0.0/36.0.0/37.0.0; ADB 37.0.1 installed. Cached Gradle distributions are 9.3.1/9.4.1/9.6.0; the required Gradle 8.13 and Android Maven dependencies are uncached. Dependency downloads cannot resolve hosts in this restricted environment. ADB daemon startup was denied; no device inventory is available.

The project pins a stable Android toolchain (AGP 8.11.1 / Gradle 8.13 / JDK 17, Kotlin 2.2.20) and compile/target SDK 36, independent of installed preview SDK 37. No host toolchain changes were made. Minimum supported macOS is 14; architecture verification uses separate x86_64 and arm64 builds and lipo. An unsigned development bundle is distinct from a signed/notarized public release.

Capabilities under development: notifications only expose what apps publish; no complete WhatsApp/Telegram/Gmail history. SMS is distinct from MMS and RCS; neither MMS nor RCS is implemented. Calls/control/audio are not implemented. Clipboard background reading may be unavailable. Wi-Fi client isolation blocks discovery/transport; sleeping Macs cannot accept sessions. Bluetooth availability does not prove HFP/SCO support. Hardware checklists are evidence collection, not passed results.
