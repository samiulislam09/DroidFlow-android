# Hardware acceptance checklist

No item below has passed on physical devices in this session. Record date, device/model, Android/One UI version, Mac model/macOS version, build commit, granted permissions, network topology and observed results. Redact all personal data. Use a consenting second caller; do not record audio without consent and never use emergency numbers for testing.

## Phase 0 call-audio gate

- [ ] Build CallAudioProbe for Intel and arm64; package with Bluetooth usage description when required.
- [ ] User pairs Galaxy A52s in macOS Bluetooth Settings and enables call-audio profile if offered.
- [ ] Explicitly run probe; record HFP service establishment/failure, SCO status and CoreAudio stream IDs.
- [ ] Compare CoreAudio devices before/after connection. Presence of SCO is not proof of accessible duplex audio.
- [ ] Later implement an explicitly routed duplex CoreAudio harness; verify remote caller reaches Mac headphones, Mac microphone reaches remote caller and neither direction is merely phone-speaker acoustic pickup.
- [ ] Verify mute, audio selection, volume, hangup, Bluetooth disconnection, narrow/wideband behavior, app exit and route restoration.
- [ ] Repeat on locked phone, One UI power saving and after sleep/wake. Record exact public API return/error if blocked.

## Phase 1 secure connectivity

- [ ] Launch actual native apps; verify the local device facts match Settings.
- [ ] Pair with QR then manual endpoint fallback; both sides require explicit approval.
- [ ] Deny, expire and reuse a QR; all must fail. Reject a wrong pin, wrong identity, forged signature and unauthenticated feature request.
- [ ] Reconnect after Wi-Fi/IP change without rescanning QR. Test no-internet LAN, IPv4/IPv6 and client isolation.
- [ ] Revoke from either device; close active session and reject future reconnect.
- [ ] Inject duplicated/replayed/stale/oversized messages and incompatible versions/capabilities.
- [ ] Test Mac sleep/wake, Android lock/Doze, process death, restart, permission revocation and overlapping attempts.
- [ ] Measure idle CPU/memory/network and battery change with documented observation periods; no invented benchmarks.

## Subsequent feature gates

- [ ] Notification title/body/icon/group/removal/dismiss/actions/reply/per-app filters and sensitive-content exclusions against representative apps.
- [ ] SMS incoming/outgoing/multipart/delivery/failure/multi-SIM, pagination, unread, search, reconnect catchup and permission revocation. Separately assert MMS/RCS unavailable.
- [ ] Contacts incremental sync/search/avatars/deduplication; no Android contact mutation.
- [ ] Calls role consent and complete phone-side call UI; incoming/outgoing/decline/accept/hangup/history/duration; show only supported controls.
- [ ] Clipboard foreground/manual fallback, sensitive exclusion, size cap and loop prevention.
- [ ] SAF/Photo Picker/drag-drop transfers in both directions, cancellation, integrity, filename collisions, path/symlink defense, resume and low storage.
- [ ] Menu bar survives window closure, login opt-in, keyboard navigation, VoiceOver, scaling, light/dark and reduced motion.
- [ ] MediaProjection consent/revocation/protected content and hardware video encode/decode; remote touch remains unavailable unless separately implemented and authorized.
