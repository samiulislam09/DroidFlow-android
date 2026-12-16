# DroidFlow engineering handoff

## User-directed checkpoint

The user asked: "if the project setup is done then let me know i will commit then you continue again."
Stop after setup validation and documentation. Leave files uncommitted. Resume Phase 1 only after the user requests continuation. Never automatically push or create remotes. The parent workspace must not be a Git repository. There must be exactly two project directories, with no shared package or submodule.

## Current state

Read docs/IMPLEMENTATION_STATUS.md before editing. Phase 0 setup exists; hardware feasibility and Android build verification remain blocked. Phase 1 is NOT complete. No network session or production phone feature works yet. Shells explicitly report the development state and do not show simulated phone data. Do not describe setup as the completed platform.

## Constraints

- Android Kotlin/Compose/Material 3/Hilt/Room/DataStore; API 31 minimum, compile/target 36. JDK 17, Gradle 8.13, AGP 8.11.1. No root/private API default paths.
- macOS SwiftUI/AppKit, Swift Concurrency services; macOS 14 minimum; x86_64 and arm64. SwiftPM is the native source of truth; use Xcode package schemes for full-Xcode verification.
- Keep docs/PROTOCOL.md and protocol/** byte-identical between repositories. Update the protocol manifest after intentional spec edits. Both builds must work independently.
- Never weaken TLS validation or log personal data/secrets. No test fixtures in production targets. Capability advertising must follow implementation AND permissions.
- No call audio claims until hardware probe AND two-way cellular audio pass. No ordinary Android AudioRecord cellular bridge. No default-dialer replacement without explicit consent.
- Do not add dependent feature implementations before resolving build failures. Preserve known gaps in status docs. No benchmark or hardware claims without evidence.
- Network and ADB were blocked in the restricted execution environment. Full Xcode was absent. Do not install toolchains, switch xcode-select, request inaccessible privilege escalation, or change host settings automatically.

## Commands

See docs/DEVELOPMENT.md. Run python3 scripts/check_contracts.py in either checkout; provide --companion PATH to compare copies. A matching manifest is an integrity check, not schema validation. Native suites validate wire cases.

## Next implementation order

Resolve Android dependency access/build; complete physical call-audio probe; implement macOS Keychain TLS listener, Android NSD/OkHttp pinned WSS, QR/manual pairing with explicit confirmation, secure trust persistence, identity challenge, session actor, heartbeat/ACK/reconnect/network lifecycle. Test this end to end before Phase 2 notifications, Phase 3 SMS/contacts, Phase 4 calls, Phase 5 clipboard/files/menu bar/login, Phase 6 mirroring, Phase 7 hardening.
