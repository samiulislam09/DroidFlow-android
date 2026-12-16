# DroidFlow protocol 1.0 — draft revision 2

The foundation messages below implement pairing and device status. Reserved types have no handlers and never grant access. The two protocol implementations exchange frames in an offline integration test. Real TLS and hardware interoperability remain unverified.

## Transport and envelope

The Mac advertises `DroidFlow-{serverId}` over Bonjour `_droidflow._tcp` on an ephemeral port. The phone connects by WSS to `droidflow.local` at that port with path `/v1`. The name is a fixed logical TLS hostname. A per-connection DNS implementation maps it to one RFC 1918 IPv4 address from a pairing code, manual input, NSD or saved endpoint. Discovery cannot change a pin. No fixed IP, system DNS entry or HTTP proxy is required. The Mac uses Network.framework, rejects browser Origin headers and requires TLS 1.2 or newer. It authenticates the session independently of the URL path.

Android requires exactly one certificate with the provisioned SHA-256 DER fingerprint. It checks validity, the self-signature, leaf constraints, digital signature usage, TLS server extended key usage and the DNS SAN. OkHttp also performs normal hostname verification. A public CA certificate or new self-signed certificate cannot silently replace a pin.

Every envelope requires protocolVersion, UUID id, type, Unix-millisecond timestamp, UUID deviceId, UUID sessionId, positive sequence ≤ 9007199254740991, and object payload. IDs are fresh UUIDs; send lowercase, accept either case. JSON uses UTF-8; maximum complete text frame 65,536 bytes. Sender sequence increases per direction/session, starting at 1. Handshake messages use the same envelope. Server chooses a new sessionId per TLS connection. Clocks must be within 120 seconds; surface a clock error instead of widening the window.

## Bootstrap and authentication transcript

1. User explicitly opens pairing on Mac. Generate a 32-byte CSPRNG secret, hold it in memory for 120 seconds, display a QR JSON object: version, serverId, host (current private IPv4 address), port, certificateSHA256 (64 hex characters), secret (standard base64), expiresAt. Never include this secret in Bonjour. Android validates expiry/format, shows the chosen Mac endpoint/fingerprint and requires user confirmation. Manual entry accepts this same authenticated data; an IP alone cannot create trust.
2. Android connects using the QR certificate fingerprint as its local TLS trust anchor. Validate certificate validity, exact SHA-256 DER fingerprint and the pinned server identity. Server sends auth.challenge: 32-byte base64 nonce, serverId, expiresAt, versions. Authentication deadlines: 15 seconds normally, at most 120 seconds while a human confirms pairing. Cap unauthenticated connections and attempts before verification.
3. Android signs the exact UTF-8 bytes below using its nonexportable Keystore P-256 key and SHA256withECDSA (ASN.1 DER signature). Public key is the uncompressed 65-byte SEC1 X9.63 form encoded as standard base64. Nonce is the exact base64 string from the challenge; no trailing newline in the signed bytes.

```text
DroidFlow/1.0
{serverId}
{sessionId}
{nonce}
{androidDeviceId}
```

4. On first pairing send pairing.request with publicKey, signature, display name (1–128 UTF-8 bytes) and secret. Mac checks expiry/nonce/session/signature, compares the 32-byte secret in constant time, atomically consumes it, presents the device name/key fingerprint and requires approval. Denial/timeout closes the connection and erases the pending secret. Acceptance persists Android identity and grants in Keychain, then sends pairing.confirm and auth.accepted. Android persists server pin and identity only after acceptance using Keystore-encrypted storage. Never trust a name or device ID without the matching signature/key.
5. Reconnect uses auth.proof with the same fields except secret. Mac must match the stored device ID/public key before accepting. Android must match its stored Mac pin/serverId. No automatic re-pairing on a changed key. Authentication is bound to the fresh nonce/session and the signed server ID; a signature cannot be reused in a new session. Revocation closes existing sessions and rejects future authentication.
6. auth.accepted carries the permission-based capability intersection. Android sends actual device.info only after authentication. Revoke capabilities immediately when permissions change. Reserved message families cannot be enabled until implemented and verified.

## Delivery and limits

SessionGuard checks ±120-second freshness, device/session binding, monotonically increasing sequence, 30 frames/second, and maximum 100,000 remembered IDs (then reconnect). An identical duplicate receives another ACK referencing the original ID without reapplying effects; changed content under an existing ID is replay and rejected. A fresh ID with an old sequence is replay. Known senders may include unknown additive fields; unknown types and incompatible versions fail closed. JSON payload types and limits require validation before dispatch.

The integrated session must send heartbeat at 30-second idle intervals; close after 75 seconds without authenticated traffic, use connection/ACK deadlines, and reconnect with jittered exponential delay 0.5–60 seconds. ACK uses messageId. ACKs/errors/heartbeats are not themselves retried/ACKed recursively. Bound outstanding messages, retry the identical envelope at most three times within the same session, and then reconnect/resynchronize. Side-effect commands such as sms.send MUST use persistent idempotency records across sessions before retries are enabled. SessionGuard does not provide persistent delivery or retry scheduling. The Mac caps connections at six and permits 24 attempts per minute across clients. Only one phone supplies the current dashboard. Android keeps one outstanding snapshot, coalesces later changes, and retries every five seconds up to three times. Mac and Android bound outgoing writes and incoming frames respectively. OkHttp delivers complete messages before the application can reject oversized input. The Mac limits incoming WebSocket messages at the transport layer.

In this revision the only accepted feature list is exactly `["device.info"]`. There is no dynamic feature expansion. Android checks for version 1.0 in the server challenge. Missing, changed or excess grants close the session. Device facts use the model as the default display name. Duplicate ACKs for the last delivered snapshot are ignored. Declining a pairing closes the connection. Forgetting a phone removes that key from Mac trust and disconnects it. Forgetting the Mac removes the encrypted Android record and rotates the phone key. These are local actions. Remove stale records on the other endpoint separately.

## Feature constraints

Notification keys/actions reference only current Android notification objects, never arbitrary intents. Exclude sensitive content by default where detectable; per-app authorization precedes sync. No third-party history access. SMS uses supported provider/send APIs and appropriate consent; MMS/RCS are absent. PageRequest limit is 1–100; cursors are opaque and locally validated. Capability grants must gate reads as well as effects. CallState includes controls and audioRoute; never emit a supported audio route without physical verification. Clipboard text limit is 16 KiB, sensitive payloads must be rejected by default and originId prevents loops. FileOffer uses safe single-component filename, explicit size/quota and lowercase SHA-256. Contact avatars reference transfers instead of unbounded JSON.

## Reserved binary transfer framing

Proposed binary WebSocket chunk: 16 raw UUID transfer-ID bytes, unsigned 64-bit big-endian byte offset, then up to 65,536 raw data bytes. Control acceptance/windowing, resumable integrity and safe destination allocation remain to be specified before files.transfer can be advertised. Final SHA-256 covers the complete file, not encoded chunks. Binary transport is deliberately disabled at this checkpoint. No screen video capability is defined yet.

## Evolution and errors

Version 1.0 currently negotiates only exact 1.0. Add optional fields compatibly, ignore unknown additive fields, and use new capabilities for behavior changes; incompatible envelope/auth changes require a major version and explicit rejection. Never infer feature permission from merely understanding its schema. Error codes are bounded strings without user content; use unsupported, incompatible_version, malformed, unauthorized, expired, replay, rate_limited, permission_denied or internal. Application failures are not transport success; acknowledgements confirm validated receipt, not completion of an external side effect.

## Registry

| Type | Payload | Direction | Capability | Implementation |
|---|---|---|---|---|
| auth.challenge | Challenge | mac-to-android | handshake/session | foundation |
| pairing.request | Authentication | android-to-mac | handshake/session | foundation |
| pairing.confirm | PairingConfirmation | mac-to-android | handshake/session | foundation |
| auth.proof | Authentication | android-to-mac | handshake/session | foundation |
| auth.accepted | Accepted | mac-to-android | handshake/session | foundation |
| device.info | DeviceInfo | android-to-mac | device.info | foundation |
| device.capabilities | Capabilities | both | handshake/session | foundation |
| heartbeat | Heartbeat | both | handshake/session | foundation |
| ack | Acknowledgement | both | handshake/session | foundation |
| error | ProtocolFailure | both | handshake/session | foundation |
| notification.posted | NotificationPayload | android-to-mac | notifications.read | reserved |
| notification.removed | NotificationControl | android-to-mac | notifications.read | reserved |
| notification.dismiss | NotificationControl | mac-to-android | notifications.control | reserved |
| notification.action | NotificationControl | mac-to-android | notifications.control | reserved |
| sms.sync | PageRequest | mac-to-android | sms.read | reserved |
| sms.page | SMSPage | android-to-mac | sms.read | reserved |
| sms.received | SMSMessage | android-to-mac | sms.read | reserved |
| sms.send | SMSSend | mac-to-android | sms.send | reserved |
| contacts.sync | PageRequest | mac-to-android | contacts.read | reserved |
| contacts.page | ContactPage | android-to-mac | contacts.read | reserved |
| call.state | CallState | android-to-mac | calls.read | reserved |
| call.control | CallControl | mac-to-android | calls.control | reserved |
| clipboard.push | ClipboardPayload | both | clipboard.manual | reserved |
| file.offer | FileOffer | both | files.transfer | reserved |
| file.progress | FileProgress | both | files.transfer | reserved |
| file.cancel | FileProgress | both | files.transfer | reserved |
| battery.status | BatteryStatus | android-to-mac | device.info | reserved |
| network.status | NetworkStatus | android-to-mac | device.info | reserved |

Foundation identifies session and status contracts. The standalone error and capabilities models remain reserved for later negotiation. Protocol violations currently close the connection. Fixtures are entirely synthetic. Both native suites consume the same cases.json; scripts/check_contracts.py checks integrity and optional companion equality.
