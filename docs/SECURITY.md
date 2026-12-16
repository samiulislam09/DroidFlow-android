# Security model and review gates

## Current implementation

Both applications implement the version 1.0 pairing transcript. Android checks the QR-provisioned leaf pin and logical hostname before it sends a proof, and signs a new challenge with an Android Keystore P-256 key. The Mac verifies the signature and consumes the invitation before opening a confirmation prompt. Compare both fingerprints. Only Mac approval writes the phone key to Keychain. Android waits for confirmation and acceptance before storing the Mac identity in AES-GCM encrypted DataStore. The app keeps the pairing secret in memory. Avoid clipboard history when using the manual fallback.

Both apps support local revocation. One Android profile trusts one Mac. The Mac retains a list of approved phones and displays one live session. The only allowed grant is device.info. SessionGuard checks device, session, sequence, freshness, duplicate content and message rate. See PROTOCOL.md for exact timeouts and limits.

## Intended threat model

Treat local Wi-Fi, mDNS responses, notifications, filenames and paired-device commands as hostile. Protect message/contact/clipboard confidentiality, identity keys, consent and authorization. An attacker controlling an already-unlocked paired endpoint remains outside the transport guarantee. Pairing QR interception before expiry is a threat: display it locally, require confirmation, expire in two minutes, atomically consume it, and never log or persist it.

Use pinned local TLS with certificate validity and server-key binding, not an accept-all trust manager or a disabled hostname-verifier workaround. For local certificates a verified out-of-band fingerprint is the trust anchor; implement and test that verifier explicitly. Never fall back to plaintext or silently accept a changed key. Use modern TLS and established libraries. Device identity proves possession, not user permission.

Persistent trust must be stored in Keychain / Keystore-encrypted DataStore, separate from nonsensitive preferences. Revoke locally first, close current sessions, remove grants and queued work, erase pending secrets, and refuse reconnects. No backups of trust material. Private keys must not be exported from production stores. Certificates and public keys are not secrets, but avoid unneeded logging.

All feature operations require authenticated identity, version/session validation and a per-device capability grant that follows runtime permissions. Revocation must take effect immediately. Limits must be enforced before expensive decoding; total frame size 64 KiB. Future binary transfers use bounded chunks and separate quotas. Limit unauthenticated connections/attempts and handshakes; no remote command execution. Persist idempotency for outgoing SMS, call placement and other effects across reconnects.

File destinations must use a user-approved directory, single filename components, exclusive creation, symlink defenses, quotas, cancellation cleanup and integrity verification. Current filename helper alone does not establish those guarantees. Do not deserialize or open received executable content automatically.

Default logs may include error codes, counters and connection state only. Never log message bodies, notifications, OTPs, numbers, contact names, clipboard, public pairing codes, secrets or raw device identifiers. Diagnostics export must be explicit and redact content. Sensitive notifications/clipboard must default to excluded where detectable; users must also be able to disable entire applications.

## Release blockers

Test real Keystore and Keychain persistence, TLS on the target devices, rejection of changed identities, local revocation during active transfers and behavior after interrupted pairing. Network.framework limits frame size before application decoding. OkHttp can allocate a complete message from a pinned Mac before the Android size check. The server advertises a stable random identifier on the LAN. Assess discoverability and rotate identities safely before distribution. Require feature-specific grants, durable idempotency for side effects and secure feature storage before adding those features. Complete dependency, hardware and security reviews before release.
