# Security model and review gates

## Current implementation

Offline wire parsing checks size, protocol version, UUID fields, sequence range and the currently supported payload shapes. SessionGuard binds device/session, checks ±120-second freshness, rejects sequence replay and altered duplicates, limits 30 messages/second and caps its deduplication ledger at 100,000 entries. It requires a single serialized owner. AuthenticationProof verifies standard P-256 ECDSA/SHA-256 DER signatures; it does not itself authorize devices. File helpers validate filenames and stream SHA-256, but are not a safe destination allocator.

macOS includes a Keychain storage boundary and a self-signed certificate builder using Security.framework. The certificate builder does not invent cryptography. These primitives are not an integrated pairing protocol or a security audit. The application does not start a listener, generate a QR secret or create a persistent identity yet. Android cryptographic identity, encrypted DataStore trust, pinning, pairing confirmation and device revocation are pending.

## Intended threat model

Treat local Wi-Fi, mDNS responses, notifications, filenames and paired-device commands as hostile. Protect message/contact/clipboard confidentiality, identity keys, consent and authorization. An attacker controlling an already-unlocked paired endpoint remains outside the transport guarantee. Pairing QR interception before expiry is a threat: display it locally, require confirmation, expire in two minutes, atomically consume it, and never log or persist it.

Use pinned local TLS with certificate validity and server-key binding, not an accept-all trust manager or a disabled hostname-verifier workaround. For local certificates a verified out-of-band fingerprint is the trust anchor; implement and test that verifier explicitly. Never fall back to plaintext or silently accept a changed key. Use modern TLS and established libraries. Device identity proves possession, not user permission.

Persistent trust must be stored in Keychain / Keystore-encrypted DataStore, separate from nonsensitive preferences. Revoke locally first, close current sessions, remove grants and queued work, erase pending secrets, and refuse reconnects. No backups of trust material. Private keys must not be exported from production stores. Certificates and public keys are not secrets, but avoid unneeded logging.

All feature operations require authenticated identity, version/session validation and a per-device capability grant that follows runtime permissions. Revocation must take effect immediately. Limits must be enforced before expensive decoding; total frame size 64 KiB. Future binary transfers use bounded chunks and separate quotas. Limit unauthenticated connections/attempts and handshakes; no remote command execution. Persist idempotency for outgoing SMS, call placement and other effects across reconnects.

File destinations must use a user-approved directory, single filename components, exclusive creation, symlink defenses, quotas, cancellation cleanup and integrity verification. Current filename helper alone does not establish those guarantees. Do not deserialize or open received executable content automatically.

Default logs may include error codes, counters and connection state only. Never log message bodies, notifications, OTPs, numbers, contact names, clipboard, public pairing codes, secrets or raw device identifiers. Diagnostics export must be explicit and redact content. Sensitive notifications/clipboard must default to excluded where detectable; users must also be able to disable entire applications.

## Release blockers

Integrated TLS/pinning/identity/confirmation, encrypted trust storage, revocation, application-level authorization, pre-auth throttling, durable idempotency, encrypted feature caches, dependency review, fuzz/security testing and hardware validation remain mandatory before a production release. No signing keys, credentials or certificates with private keys belong in source control.
