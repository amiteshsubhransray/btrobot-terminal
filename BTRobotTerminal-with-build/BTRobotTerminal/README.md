# BT Robot Terminal (Phase 1)

Kotlin / Jetpack Compose / Material 3 serial terminal for HC-05 (Classic SPP/RFCOMM).
Functional reference: Serial Bluetooth Terminal. All code here is original; no assets copied.

## Build
1. Open the folder in Android Studio (Ladybug or newer, JDK 17). Let it sync; it generates the Gradle wrapper.
   CLI alternative: `gradle wrapper --gradle-version 8.9 && ./gradlew assembleDebug`.
2. Run on a physical device (emulators have no Bluetooth radio).
3. Unit tests: `./gradlew testDebugUnitTest`.

## Pair the HC-05
1. Power the HC-05 (LED blinking fast = unpaired).
2. Android Settings > Bluetooth > pair "HC-05", PIN `1234` (some units `0000`).
3. App > menu > Devices > tap HC-05. Default is `00:00:13:01:A7:C3` / `HC-05`.
4. Connect. A foreground notification appears while linked.

## Permissions
- Android 12+: `BLUETOOTH_CONNECT` (runtime), `POST_NOTIFICATIONS` on 13+ (optional).
- Android 8-11: install-time `BLUETOOTH`, `BLUETOOTH_ADMIN`.
- `BLUETOOTH_SCAN` / location are declared for the discovery feature (Phase 3), not requested yet.

## Config import/export
Settings > Import/Export. Schema is the Serial Bluetooth Terminal export (`package`, `date`, `config`).
Missing keys take defaults, unknown keys (nested and top-level) are preserved, invalid types/values reject the import
with a list of errors. Sample: `samples/sbt_config.json`.

## Behavior notes
- Send newline `Auto` = same terminator as the receive newline setting (CR+LF if that is Auto/None).
- Receive newline `CR+LF` splits only on CR+LF; an unterminated tail is shown after 250 ms of silence.
- Buffer size counts characters (text length + 1 per line), oldest lines dropped first.
- Font family: 0 monospace, 1 sans-serif, 2 serif.
- `pref_device_le=true` currently logs a notice and still uses Classic SPP.

## Troubleshooting
- "Could not connect": HC-05 off/out of range/already connected to another phone; re-pair; try power cycle.
- "Permission denied": grant Nearby devices in system settings.
- Immediate "closed the connection": baud/wiring irrelevant to the phone link; check the HC-05 is not in AT mode.
- Notification missing on Android 13+: notification permission denied; the link still works.

## Status
Phase 1: config model/import/export, terminal UI, Classic connection, foreground service, permissions, unit tests.
Phase 2: macro engine (repeat/cancel), macro editor, full settings UI, reconnect. Phase 3: hex view, history, search, CSV/TXT export, discovery, profiles, loopback, BLE, widget, instrumentation checklist.
