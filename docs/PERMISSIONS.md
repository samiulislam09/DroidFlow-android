# Permissions and platform roles

Android declares INTERNET and ACCESS_NETWORK_STATE for local connectivity. CHANGE_WIFI_MULTICAST_STATE supports the connected-device foreground service prerequisite. FOREGROUND_SERVICE and FOREGROUND_SERVICE_CONNECTED_DEVICE cover the user-started sharing session. CAMERA is used by the QR scanner only. Users can paste a private code instead. POST_NOTIFICATIONS on Android 13+ is optional and requested from the notification control. A connection notification is posted while sharing. No boot receiver starts sharing. Android stops when the user disconnects or the service is terminated.

macOS declares Bonjour and Local Network usage for the listener. Allow incoming local connections when starting sharing. Bluetooth is used only in the separately launched feasibility tool. Other permissions below belong to future features.

| Feature | Intended consent / permission | Restriction |
|---|---|---|
| Local connectivity | INTERNET, ACCESS_NETWORK_STATE, NSD/Bonjour, macOS Local Network as applicable | Recheck local-network protection on newer Android releases; service is not public internet |
| Persistent Android connection | User-started connectedDevice foreground service and required connected-device prerequisites | Do not use an unbounded dataSync service; Android 15 dataSync timeouts apply |
| QR scanner | CAMERA, requested on scanner entry | Manual QR-data entry remains available in Phase 1 |
| Notifications | User enables NotificationListenerService in Settings | Per-app opt-in/filtering, sensitive content excluded where detectable |
| Native Mac alerts | UserNotifications authorization | No alerts without consent |
| SMS | READ_SMS, RECEIVE_SMS, SEND_SMS as supported | Google Play restricted-permission eligibility; sideloading may be required; only default SMS app writes provider |
| Contacts | READ_CONTACTS | No write/delete behavior |
| Calls | Default dialer ROLE_DIALER, InCallService, CALL_PHONE, relevant phone permissions | Must implement a full on-phone dialer and incoming-call UI before offering role; emergency calling remains Telecom |
| Bluetooth calls | Bluetooth runtime permissions, paired HFP roles and verified SCO route | No ordinary app cellular capture API |
| Clipboard | Foreground user action | Background clipboard access is restricted; no bypass |
| Files/photos | SAF, Photo Picker, user-approved Mac destination | No broad storage permission |
| Screen | MediaProjection consent each applicable session; appropriate foreground service | Protected content remains protected; no remote touch capability |
| Login | ServiceManagement user-controlled login item | Optional, not implemented |

Do not request a permission for an unimplemented feature. Runtime revocation must immediately withdraw its advertised capability. Explain Samsung battery optimization only when diagnosing an observed reliability issue; never change settings silently.

Sources: [Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types), [SMS/Call Log policy](https://support.google.com/googleplay/android-developer/answer/10208820), [InCallService](https://developer.android.com/reference/android/telecom/InCallService), [Clipboard privacy](https://developer.android.com/privacy-and-security/risks/secure-clipboard-handling).
