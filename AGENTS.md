# DroidFlow engineering handoff

## Current state

Work on main in each independent repository. Do not create a parent repository, third package or submodules. Do not push automatically. Read docs/IMPLEMENTATION_STATUS.md and docs/DEVELOPMENT.md. Phase 1 is active. The prior setup pause ended after the user committed the initial projects. Check the actual environment each session.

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

## Next steps

Resolve Android Gradle access, build and test the entire app, and check XCTest with Xcode. Run the optional protocol interoperability test. Verify on a private LAN with a real Mac and phone before moving to dependent features. The Bluetooth probe remains opt-in and the duplex audio feasibility decision is open. See docs/ROADMAP.md for subsequent phases.
