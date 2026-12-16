# Architecture — ADRs, setup checkpoint

DroidFlow — **Android meets macOS** — is a local-first Android/macOS companion. There are two independently cloneable repositories, no shared binary module, cloud requirement, external database, telemetry, subscription or account. The versioned JSON specification and synthetic contract fixtures are intentionally duplicated.

## ADR 001: Mac listens, Android connects (accepted design, not integrated)

A Network.framework TLS/WebSocket listener on macOS advertises `_droidflow._tcp` through Bonjour. Android NSD resolves the current endpoint and initiates pinned WSS using OkHttp. This avoids an inbound Android server competing with Doze/background limits. DNS names, service resolution and manual endpoint entry avoid fixed IP requirements. Discovery is unauthenticated routing information, never identity.

A sleeping Mac is unreachable; sleep tears down sessions, wake restarts advertisement/listening on an ephemeral port. No keep-awake assertion is planned. Android uses network callbacks and backoff (0.5–60 seconds, jitter) when a user-started foreground connected-device session is active. Disconnection during Doze is expected; reliable wakeup is not guaranteed. No automatic boot foreground-service start. Evaluate CompanionDeviceManager association later. A current activity can always initiate reconnection. Samsung battery controls are explained, never changed silently.

## ADR 002: Native service boundaries

Android modules: `app` (composition root, permissions and navigation), `core:protocol` (pure JVM contracts/policies), `core:platform` (Android adapters, security, storage), `feature:connection` (StateFlow/ViewModel presentation). Hilt constructs dependencies. Device facts use battery broadcasts and connectivity callbacks, not polling. Future platform adapters and features are separate modules as they become real.

macOS package: DroidFlowCore (wire types, validation, security policies), DroidFlow executable (SwiftUI/AppKit and Keychain boundary), CallAudioProbe executable (explicit hardware investigation), XCTest target. Future connection/session services serialize state with actors; MVVM depends on service protocols. Swift 5 language mode under Swift tools 6 supports the installed Swift 6.1.2 toolchain without prematurely claiming strict-concurrency review. No Apple Silicon-only requirement.

Room stores Android feature indexes; DataStore stores nonsensitive preferences, with Keystore-encrypted trust records. SQLite is the intended macOS feature store with file protection and explicit retention. Trust and private keys belong in Keystore/Keychain. Storage APIs are not yet integrated. App caches cannot become a plaintext message archive. No feature database exists at this checkpoint.

## ADR 003: Trust and protocol

TLS 1.2 minimum; prefer TLS 1.3. Mac P-256 identity and local self-signed certificate, exchanged by QR fingerprint; Android Keystore P-256 identity signs session-specific authentication challenges. Security.framework/JCA/CryptoKit supply algorithms; DER code only encodes X.509. The QR bootstrap authenticates the server and uses a one-time 256-bit secret, with explicit confirmation on both devices. See PROTOCOL.md for the draft transcript and SECURITY.md for pending controls. There is no insecure network fallback.

The server must reject unauthenticated feature messages, enforce negotiated permission-based capabilities, bound frames/clients/queues, protect against stale/session replay and de-duplicate operations. Mutating requests require durable idempotency before retries across sessions. SessionGuard alone is not a durable delivery system.

## ADR 004: Cellular audio gate

Android InCallService manages calls only with the default-dialer role; it is not a general cellular audio API. Mac HFP HF / Android AG over SCO is a candidate requiring hardware validation. Public Apple headers exist; operational interoperability and two-way routing are unverified. Probe code is outside the application. No audio/call capability is advertised in the shell. See CALL_AUDIO_FEASIBILITY.md.

## Delivery gates

Phase 0 setup → verified Phase 1 secure connectivity → notifications → SMS/contacts → calls → clipboard/files/menu bar → mirroring → production hardening. A build configuration or type declaration is not a shipped feature. User requested a commit checkpoint after setup.
