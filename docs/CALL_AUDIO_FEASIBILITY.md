# Cellular call audio feasibility — investigation open

Status: **public API candidate found; hardware proof NOT performed**. This document does not commit DroidFlow to a working cellular audio architecture. No production audio capability, Bluetooth command integration or ADB mode exists.

## Android findings

A default dialer implements Telecom/InCallService for call state, answer/reject/disconnect, dialing and supported audio-route controls. The app must satisfy ROLE_DIALER and provide a complete phone-side dialer/in-call UI before asking the user to replace their dialer. InCallService does not supply raw cellular PCM. RECORD_AUDIO or AudioRecord with VOICE_CALL does not grant access to cellular uplink/downlink. Android documents privileged CAPTURE_AUDIO_OUTPUT for voice-call capture. Do not request a signature permission as if a sideloaded app could obtain it, use private APIs, or label microphone-only audio a two-way bridge. AudioPlaybackCapture and MediaProjection are not cellular audio APIs. Android acts as Bluetooth Audio Gateway for a headset/HF; an ordinary application cannot simply register as a privileged AG implementation.

Sources: [InCallService](https://developer.android.com/reference/android/telecom/InCallService), [Sharing audio input](https://developer.android.com/media/platform/sharing-audio-input), [Bluetooth profiles](https://developer.android.com/develop/connectivity/bluetooth/profiles).

## macOS findings

CoreBluetooth is BLE/GATT, not classic HFP/SCO call audio. The installed public IOBluetooth headers expose IOBluetoothHandsFreeDevice as the local HF-role manager, with connect/acceptCall/dialNumber/endCall and inherited connectSCO/isSCOConnected. Apple documents IOBluetoothAddSCOAudioDevice, which requires a paired device and SCO-capable hardware and describes exposing an audio driver. This is a reason to test, not evidence that current macOS Sequoia + Galaxy A52s exposes an operational duplex audio route. Header presence, successful compilation, HFP signaling and SCO establishment each fall short of a two-way audio proof.

Sources: [IOBluetoothHandsFreeDevice](https://developer.apple.com/documentation/iobluetooth/iobluetoothhandsfreedevice), [connectSCO](https://developer.apple.com/documentation/iobluetooth/iobluetoothhandsfree/connectsco()), [IOBluetoothAddSCOAudioDevice](https://developer.apple.com/documentation/iobluetooth/iobluetoothaddscoaudiodevice).

## Minimal probe implemented in companion macOS repository

`CallAudioProbe` uses only public IOBluetooth and CoreAudio APIs. It requires `--connect-paired-phone ADDRESS`, connects HFP, requests SCO after service connection, enumerates CoreAudio input/output stream counts, disconnects, and exits within 30 seconds. It never places/accepts calls, changes the default dialer, captures microphone audio or launches automatically. Connection attempts may change phone audio routing. The user must explicitly run it on an already paired phone. Bluetooth privacy permission may require the bundled probe with its usage description; use the documented packaging script. Exit 0 means SCO establishment only, never audio acceptance.

Run instructions are in the macOS docs/DEVELOPMENT.md. No probe was executed against hardware: ADB/physical device access is unavailable. The current probe does not route or measure audio and therefore is only the first stage of the required proof of concept.

## Remaining decision / exact blocker criteria

First establish service-level HFP, then SCO, then a CoreAudio input/output device/stream, then a routed duplex harness and actual remote-caller test. Samsung One UI profile advertisement, hardware/codec behavior, Bluetooth privacy, SCO access and simultaneous Mac microphone/output routing require real-device evidence. If any stage fails, capture the exact OS/API/error and identify whether it is a permission, role, hardware or public audio-access restriction. There is not enough evidence to claim public macOS APIs categorically cannot work. The exact blocker to a current production audio commitment is missing real-device and duplex-route verification, not an assumed absent API.

## Open-source evaluation and licenses

- [scrcpy](https://github.com/Genymobile/scrcpy) is Apache-2.0 ([license](https://github.com/Genymobile/scrcpy/blob/master/LICENSE)); useful for a later optional, separately consented ADB screen-mirroring integration. Its shell-assisted media capture is not proof of cellular-call PCM access on One UI. No scrcpy code is copied or bundled.
- [KDE Connect](https://invent.kde.org/network/kdeconnect-kde) has GPL-2.0-or-later components ([license](https://github.com/KDE/kdeconnect-kde/blob/master/LICENSES/GPL-2.0-or-later.txt)); it is a reference for feature boundaries, not MIT-compatible code to copy. Notification/call-state integration does not establish duplex cellular audio. No KDE code is copied.
- BlueZ HF/AG implementations target Linux; they do not provide a macOS CoreAudio route. No dependency is selected. Review individual component licenses before any reuse.

## Optional ADB mode

Not implemented. ADB requires explicit developer-options/USB-debugging consent and a separately enabled experimental mode. Shell privileges vary by OS/vendor; scrcpy does not remove Android cellular capture/injection restrictions. Do not enable ADB, accept host keys, run shell commands on a phone or install an agent automatically. If audio fails its gate, preserve independently verified call notifications/controls and label audio unsupported.
