# Roadmap and gates

| Phase | Scope | Status |
|---|---|---|
| 0 | Environment, independent repositories, native project setup, architecture, call-audio investigation/probe | Setup checkpoint; physical feasibility proof pending |
| 1 | NSD/Bonjour, pinned TLS/WSS, QR/manual pairing, trusted-device revocation, negotiation, health/reconnect, real dashboard | Client, listener and offline integration tested at protocol level. APK, live TLS and hardware checks pending |
| 2 | NotificationListenerService, native Mac alerts, removal/dismiss/reply/per-app filters | Planned |
| 3 | Contacts, SMS history/live/send/multi-SIM, native messaging and persistence | Planned |
| 4 | Telecom role-gated call controls, native call window, verified audio | Planned; audio hardware gate open |
| 5 | Clipboard, files/photos, progress/integrity/resume, menu bar/login/recovery | Planned; file safety helpers only |
| 6 | MediaProjection/hardware H.264/VideoToolbox, optional scrcpy | Planned |
| 7 | Security/accessibility/performance/battery/hardware/dependency/release reviews | Planned |

Do not declare Phase 1 complete from unit tests. Require two real endpoints, adversarial pairing/transport tests, reconnect/permission checks and recorded hardware evidence. Run a build before implementing dependent features. Publish no production release until security controls and hardware acceptance pass. No production release has been made.
