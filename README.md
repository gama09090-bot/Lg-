# LG Bluetooth Remote Pro

A 100% offline, native Android Bluetooth HID remote control and **Advanced Bluetooth TV Control Engine** engineered exclusively for the **LG 32LQ640BPTA (2024, webOS 22, Bluetooth 5.0, India)** television.

## Core Engineering Guarantees

- **Bluetooth ONLY**: Uses Android's official public `BluetoothHidDevice` (`BluetoothProfile.HID_DEVICE`) and SDP UUID inspection APIs directly over Bluetooth.
- **Zero Network Footprint**: No Wi-Fi, no LAN discovery, no Internet permission, no cloud APIs, no WebSockets, and no LG ThinQ integration.
- **Hardware Honesty**: Strictly separates:
  - **Bluetooth Connected** (real `BluetoothProfile.STATE_CONNECTED`)
  - **Command Transmitted (YELLOW)** (`sendReport()` returned `true`, TV execution unverified)
  - **TV Response Verified (GREEN)** (physically confirmed by you on the LG TV and saved offline per TV MAC address)
  - **Unsupported / Failed (RED)** (missing HID Device profile, unavailable in active descriptor mode, `sendReport()` failed, or physically unsupported by webOS 22)
- **Stuck-Key Prevention**: Every button press emits a guaranteed zeroed/neutral release report across Keyboard, Consumer Control, and Gamepad collections on pointer up, pointer cancel, disconnect, or app backgrounding, plus an explicit **Release All Keys** action in Diagnostics.

## Bluetooth Profile Investigation (Public Android APIs)

1. **Bluetooth AVRCP (A)**:
   - Public Android SDK does **not** expose `BluetoothAvrcpController` (`@hide` / `@SystemApi`).
   - `BluetoothProfileInspector.kt` uses public `BluetoothDevice.uuids` and `fetchUuidsWithSdp()` (`ACTION_UUID`) to inspect whether the paired LG TV actually advertises **AVRCP Target** (`0000110C` / `0000110E`) versus **A2DP Audio** (`0000110A` / `0000110B`) versus **HID** (`00001124`)—never assuming AVRCP support or confusing A2DP audio streaming with AVRCP remote control.
2. **Bluetooth HID Keyboard (B — Report ID 1)**:
   - 8-byte boot-compatible USB HID Keyboard (`Usage Page 0x07`) for D-Pad arrows, OK/Enter, Escape, Tab, App Switch, ASCII text typing, and on-device Voice Command dictation.
3. **Bluetooth HID Consumer Control (C — Report ID 2)**:
   - 2-byte little-endian Consumer Page (`0x0C`) for Power (`0x0030`), Volume (`0x00E9`/`0x00EA`), Mute (`0x00E2`), Channel (`0x009C`/`0x009D`), Media (`0x00B0`, `0x00B1`, `0x00CD`, `0x00B7`, `0x00B5`, `0x00B6`), AC Back (`0x0224`), AC Home (`0x0223`), App List (`0x01A2`), Input (`0x0080`), Live TV (`0x0089`), Menu (`0x0040`), and Settings (`0x0183`).
4. **Bluetooth HID Gamepad (D — Report ID 3)**:
   - 2-byte Gamepad (`Usage Page 0x01`, `Usage 0x05`) with Hat Switch (`0=Up, 2=Right, 4=Down, 6=Left, 8=Neutral`) + 8 Buttons (`A=0x01, B=0x02`) available in **Full Engine** descriptor mode.

## Advanced TV Control Features

- **3 Descriptor Modes**:
  - **Full Engine (`KB + Consumer + Gamepad`)**: Report IDs 1, 2, and 3.
  - **Composite (`KB + Consumer`)**: Report IDs 1 and 2 (fallback if webOS 22 rejects Gamepad).
  - **Keyboard-Only Safe Mode**: Strict Report ID 1 only (fallback if webOS 22 rejects Consumer Control).
- **LG webOS Application Navigation (`AppNavigationEngine.kt`)**:
  - Standards-based workflow: transmits `HOME (0x0223)` → waits for the webOS Home ribbon → sends user-configurable `RIGHT` arrow steps → sends `OK / ENTER (0x28)` to open YouTube, Netflix, Prime Video, Disney+ Hotstar, or Live TV. Never claims direct app launch or invented shortcuts.
- **Smart Command Database (`SmartCommandDatabase.kt`)**:
  - Tracks every command's HID usage identifier, report descriptor, exact press & release hex payloads, live transmission status, and physical TV verification (persisted per TV MAC via DataStore) with individual **Send**, **Worked (GREEN)**, and **No Resp (RED)** testing.
- **Automatic 7-Category Compatibility Suite**:
  - Automatically runs SDP profile inspection and a non-disruptive HID channel probe on TV connection, plus a 1-tap **Run Active 7-Suite** test covering: Bluetooth HID Connection, Keyboard Navigation, Gamepad Navigation, Consumer Control, Volume, Media, and Channel commands.
- **Voice Command to HID Keyboard (`VoiceHidInputManager.kt`)**:
  - Captures speech via microphone (`RECORD_AUDIO`) using Android `SpeechRecognizer` (preferring offline/on-device recognition) and converts recognized US-ASCII text into Report ID 1 keystrokes for webOS search fields.

## Requirements & Build Instructions

- **Minimum Android Version**: Android 9.0 Pie (API 28) — required for `BluetoothHidDevice`.
- **Target / Compile SDK**: API 36.
- **Permissions**:
  - Android 12+ (API 31+): `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` (`neverForLocation`), `BLUETOOTH_ADVERTISE`
  - Android 9–11 (API 28–30): `BLUETOOTH`, `BLUETOOTH_ADMIN`
  - Voice Command (runtime): `RECORD_AUDIO`

```bash
# Assemble debug APK locally
gradle :app:assembleDebug

# Run Bluetooth HID protocol & engine unit tests
gradle :app:testDebugUnitTest --tests "com.example.BluetoothHidProtocolTest"
```

### Automated APK Build (GitHub Actions `.github/workflows/build.yml`)

- Push this repository to GitHub (or trigger **Actions → Build LG Bluetooth Remote Pro APK → Run workflow**) to accept Android SDK licenses cleanly, cache Gradle 9.3.1 dependencies, run the Bluetooth HID unit tests, and generate a complete installable Debug APK (`LG-Bluetooth-Remote-Pro-debug.apk`) downloadable from **Artifacts**.
- To also build and sign a **Release APK** using the existing `release` signing configuration (`alias: upload`), add repository secrets `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD`.
- You can also export an APK/AAB directly from the AI Studio settings menu.

## Physical Testing Notes (LG 32LQ640BPTA / webOS 22)

> Real TV verification must be performed on a physical Android 9+ phone paired with an actual **LG 32LQ640BPTA** television. Never mark any button **GREEN** until you visually observe the TV executing the command.

- **Power (`0x0030`)**: May place a connected TV into standby, but standard Bluetooth HID cannot wake a fully powered-off TV unless hardware Wake-on-Bluetooth standby is active.
- **Channel (`0x009C`/`0x009D`) & Smart TV Keys (`0x0080`, `0x0089`, `0x0183`, `0x01A2`)**: Standard USB HID Consumer Page usages; LG webOS 22 firmware may ignore vendor-specific Magic Remote equivalents. Test individually in **Diagnostics → Smart Command Database** and mark **No Resp (RED)** if ignored.
- **Foreground Operation**: Keep **LG Bluetooth Remote Pro** in the foreground while controlling the TV; backgrounding automatically releases all held HID reports.
