# Implementation status

## Phase 1 · Secure connectivity in progress

The two projects are on main. Setup was committed by the owner. This phase has source implementations and an offline interoperability test. The owner reported that the first local Android test build timed out after 10–15 seconds with the Mac still displaying the QR code. The failing transport stage was not recorded. A live connection remains unverified.

### TLS and concurrent listeners · Test build 3

The owner reported “TLS failed” on Android after reopening Build 2. The generic message does not establish whether the certificate was rejected. Vault now signs and verifies a test challenge using the selected Keychain identity before advertising. LinkModel explicitly advertises HTTP/1.1 via ALPN for the WebSocket upgrade and displays the system TLS error. SecureChannel, PinnedServer and ConnectionManager distinguish certificate checks from timeouts and failures after certificate verification. InteropPeer checks the exact rejection reason for a changed pin.

Standalone developer checks passed TLS 1.2 and 1.3 handshakes with Java SSLEngine, the Kotlin verifier, HTTP/1.1 ALPN and an ephemeral certificate from the Swift generator. This temporary in-memory harness used neither the actual Keychain identity nor the Android TLS provider. No direct access to the live certificate or a phone handshake was available from the sandbox. Verify with the new Mac bundle alone using the existing APK first, then install the local test APK v3 for more precise errors if needed. Never install a trust profile or turn off certificate checks.

Two DroidFlow app bundles were observed listening on different ports on the same Mac. Each invitation belongs to one running process even when both share a Keychain identity. Only Build 2 was left listening after a restart. No successful connection was observed during this check. The duplicate processes have not been proven to cause the timeout.

ConnectionManager now keeps every initial pairing attempt on the reviewed endpoint, including its one transient retry. Only trusted reconnects use NSD. ConnectionFailureTest covers both rules. LinkModel and DroidFlowApp warn about another running copy and explain the confirmation step. These changes compile in the standalone Kotlin and SwiftPM debug checks. Test with one running copy and a new QR after each listener restart. Compare the displayed address, port and fingerprint before tapping Trust and pair. Check for Mac approval and a first acknowledged snapshot.

### Pairing timeout follow-up · Test build 2

- LinkModel explicitly requests IPv4 for the private IPv4 QR address. It allows transient network waits within the setup deadline. DroidFlowApp displays incoming connection, secure WebSocket and verification progress. Use DF_DIST_ROOT=dist/test-2 with scripts/package.sh to keep the running development app intact.
- SecureChannel tracks TCP, TLS and WebSocket upgrade separately. ConnectionManager starts the challenge timer after opening the socket, retries a transient pairing transport failure once with NSD lookup, and prevents replaying a dispatched invitation on network changes. MacSession reports expired challenges distinctly. SessionTest and ConnectionFailureTest cover deadlines, retry decisions and error redaction. TLS pinning and Mac approval are unchanged.
- Quit the previous Mac app, launch the new bundle, start sharing and generate a fresh code. The separately signed DroidFlow Test APK requires removing the previous test installation, which clears its local trust. Check both devices on the same private Wi-Fi. If the Mac stays at “Waiting for a connection” while Android reports TCP timeout, check Local Network access, VPN routing and client isolation. If the Mac sees a connection, record the stage shown on both sides without sharing the QR or pairing payload. Pairing, a confirmed status snapshot, reconnect and revocation still need a real-device pass before moving to notifications.

### Implemented

- The Mac starts a Network.framework WSS listener on request, advertises an ephemeral Bonjour port and creates a private two-minute pairing code. It can display a QR or manual code, compare phone fingerprints, approve or deny an invitation, store and remove trusted phones in Keychain and show authenticated device status.
- Android provides an embedded QR scanner, manual address fallback, explicit Mac fingerprint review, NSD discovery for saved servers, Android Keystore signing and AES-GCM encrypted DataStore trust. A user-started foreground service observes Wi-Fi and Ethernet changes. It sends event-driven facts, waits for ACKs and retries transient network failures.
- The Swift and Kotlin session handlers bind each connection to a challenge and verify sequence, freshness, identity and capability. Only device.info is authorized. Heartbeats start after 30 idle seconds. Sessions time out after 75 seconds without fresh traffic. Identical snapshot retries are acknowledged without updating the dashboard twice.
- The Mac handles sleep, wake and network changes. Android can remove its saved Mac and rotate the signing key. Mac revocation disconnects the active phone and removes its record locally. Interrupted pairing or a stale record may require manual cleanup on both sides.

### Files changed

Android changes cover the app manifest, platform and feature build definitions, DeviceInfoRepository, ConnectionManager, Discovery, IdentityStore, LinkService, SecureChannel, TrustModule, DeviceDashboard, DeviceViewModel and the protocol module including MacSession, PinnedServer, SessionTest and InteropPeer.

Mac changes cover the Xcode project, DroidFlowApp, LinkModel, Vault, Certificate, PhoneSession, Protocol and scripts/verify-core.* and scripts/interop-peer.swift. Both checkouts update the implementation notes, developer instructions, architecture, security, permissions, README, changelog and protocol manifest. See the local Git diff for the complete set.

### Evidence from this session

| Check | Observed result |
|---|---|
| Native Mac SwiftPM debug build and Release packaging | Passed. lipo verified x86_64 and arm64 in both development bundles. No GUI or Apple Silicon execution was tested. |
| Swift smoke checks | Passed all 15 contract cases and the delivery, freshness, signature, size, key-binding and transfer-helper checks. |
| Kotlin JVM JUnit | 23 protocol tests and 5 connection failure tests passed using the compiler bundled with Android Studio (2.3.20), JDK 17 and installed serialization 1.9.0. Project Gradle uses Kotlin 2.2.20. |
| Kotlin platform compilation | Standalone compilation passed for the connection manager, OkHttp 4.12 channel, NSD, Keystore, device facts and service body against API 36. The temporary service copy omitted the Hilt annotation and import. Hilt generation, TrustModule, DataStore, Compose and scanner integration still require Gradle. |
| Cross-language integration | Passed through local pipes. Kotlin accepted the Swift certificate and rejected a changed pin. Pairing, mandatory approval, status, identical retry, duplicate ACK, signed reconnect, heartbeat, expiry and revoked identity rejection passed. The peer used synthetic facts and ephemeral keys. |
| Contract consistency | 20 manifest hashes, 28 registry entries, 15 fixtures and byte equality between copies passed. |
| Certificate diagnostics | Added RFC 5280 time encoding and droidflow.local SAN. OpenSSL 3 verified hostname, server purpose and self-signature. SecTrust returned OSStatus -26276 for both the app certificate and an unrelated valid root from /etc/ssl/cert.pem. This points to an environment issue. Repeat the mandatory trust check on an unrestricted Mac. |
| Gradle, APK and Android lint | Blocked before bootstrap by UnknownHostException for services.gradle.org. Gradle 8.13 and Android project dependencies are uncached. A separate offline engineering APK passed signature and alignment verification. It uses the actual connection, Keystore and protocol code with a local Views UI, manual injection and encrypted SharedPreferences. The ignored build/local-test files and APK are local artifacts outside the Gradle release pipeline. |
| XCTest and xcodebuild | Command Line Tools reports no such module XCTest. Full Xcode is unavailable. The project file passes plutil syntax checking. |
| Live TLS, Bonjour, UI, permissions and device storage | Unverified. This workspace denied even an IPv4 loopback socket bind. A user-reported timeout is under investigation. The sandbox prevented a direct socket test of the running listener. |

### Limits and next work

Only private IPv4 addresses, one saved Mac per Android profile and one live phone dashboard are supported. A user starts sharing again after process termination. The Mac prefers the first active private en interface. Manual override may be necessary on a multihomed Mac. OkHttp size enforcement occurs after message assembly. The only supported version and capability are 1.0 and device.info. No performance, battery, security audit or release readiness claims are made.

1. Restore Gradle download access, run the full Android build and checks, and fix any integration issues. Use Xcode to run the Mac tests and schemes.
2. Test TLS and certificate persistence on real devices, then run docs/HARDWARE_TESTING.md for pairing, changed pins, revocation, reconnect after address changes, interrupted approval, permission loss and sleep. The opt-in HFP/SCO probe and duplex proof are still open independently.
3. Phase 2 is notification mirroring after the connection works on hardware. SMS, contacts, calls, clipboard, files, screen mirroring and production hardening remain planned.

## Phase 0 · Initial setup

The initial commits established the two Git repositories, native project configurations, protocol contract, test targets, release workflows, documentation and a separate opt-in Bluetooth feasibility probe. SwiftPM built the Intel and arm64 Mac artifacts. The initial contract checks and 15 Swift smoke fixtures passed. Gradle downloads, full Xcode and ADB access were unavailable. Only the probe help path ran. Public HFP and SCO APIs are present, but two-way call audio on the Samsung phone remains unverified. See CALL_AUDIO_FEASIBILITY.md for the decision and HARDWARE_TESTING.md for the outstanding steps.
