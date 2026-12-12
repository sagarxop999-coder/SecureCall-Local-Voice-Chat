# SecureCall — Private Offline Local Wi-Fi & Hotspot Voice + Messaging App

SecureCall is an offline Android voice calling and encrypted messaging app built with **Kotlin** and **Jetpack Compose**. Nearby Android devices can communicate over a **Portable Hotspot**, **local Wi-Fi router**, or **Wi-Fi Direct** without mobile data or internet access.

---

## Key Features

- **Host Mode**:
  - Start an encrypted local TCP + UDP session on your device's Hotspot or Wi-Fi network.
  - Generate an offline **QR Code** (`securecall://join?...`) for quick joining.
  - View live connected participants, remove/kick users, or end the session.
  - Includes quick shortcuts for Android Hotspot Settings, `LocalOnlyHotspot`, and Wi-Fi Direct Group creation.
- **Join Mode**:
  - Scan the Host QR code (offline CameraX + ZXing), auto-discover hosts via **NSD/mDNS** (`_securecall._tcp.`), connect via **Wi-Fi Direct**, or enter `IP:Port` manually.
  - Enter your display name and optional self-entered phone number.
- **Encrypted Voice Calling & Messaging**:
  - Full-duplex **16 kHz PCM** voice over **UDP** with hardware **Acoustic Echo Canceler (AEC)**, **Noise Suppressor (NS)**, and **Automatic Gain Control (AGC)** where supported.
  - **ECDH (secp256r1) + AES-128-GCM** encryption on TCP signaling/chat and UDP voice frames.
  - Full-screen Incoming Call screen (Accept / Reject), Active Call screen (Mute, Speaker, End Call, live duration, waveform visualizer), and graceful disconnect handling.
  - Encrypted session text messaging (group room & direct messages).
- **Privacy by Design**:
  - Phone numbers are **NOT exposed** to other participants by default (must be explicitly enabled in Settings).
  - Entering a phone number never claims ownership verification.
  - Active peer lists and session chat messages exist **only while connected** and are wiped on disconnect.
  - Microphone permission (`RECORD_AUDIO`) is requested only before placing/accepting a call.
- **Local Features & Bilingual UI**:
  - **English** and **नेपाली (Nepali)** instant language switching.
  - Offline **Room** storage for local call history and custom contact nicknames.
  - Low-RAM / Battery Saver toggle for older Android devices.

---

## Two-Device Setup Instructions

1. **Device A (Host)**:
   - Turn on Android **Portable Hotspot** (or connect both phones to the same offline Wi-Fi router).
   - Open **SecureCall**, enter your Display Name, and tap **Start Host Session**.
   - Share the displayed **QR Code** (or IP:Port).
2. **Device B (Joiner)**:
   - Connect Device B's Wi-Fi to Device A's Hotspot (or the same Wi-Fi router).
   - Open **SecureCall**, enter your Display Name (and optional phone number).
   - Tap **Scan QR Code** or **Scan Nearby** to join immediately.
3. **Call or Message**:
   - Open the **Session** tab, tap any connected user to start an encrypted **Voice Call** or send **Messages**.

> **Range & Limits**: Works strictly within local Wi-Fi / Hotspot / Wi-Fi Direct range (~10–50m depending on walls and hardware). Does not support calls over the internet or unlimited distances.

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Navigation, permission gates, adaptive layout, overlays
├── audio/VoiceCallEngine.kt         # Full-duplex UDP PCM audio + AEC/NS/AGC + ringtone
├── crypto/SessionCrypto.kt          # ECDH P-256 handshake + AES-GCM frame encryption
├── data/
│   ├── local/SecureCallDatabase.kt  # Room DB (call history + local nicknames)
│   ├── prefs/UserPreferencesStore.kt# DataStore (profile, privacy toggle, language, battery opt)
│   └── repository/SecureCallRepository.kt
├── localization/AppStrings.kt       # English & Nepali strings
├── model/SecureCallModels.kt        # Domain models
├── network/
│   ├── LocalDiscoveryManager.kt     # NSD/mDNS, Wi-Fi Direct, LocalOnlyHotspot
│   ├── LocalIpUtils.kt              # Hotspot / WLAN IPv4 interface detection
│   ├── LocalSessionManager.kt       # Host TCP server, client, signaling, chat, call state
│   └── QrCodeUtils.kt               # Offline ZXing QR generator & YUV frame decoder
├── service/CallForegroundService.kt # Keeps active calls/hosting alive when screen locks
├── ui/
│   ├── components/SecureCallComponents.kt
│   ├── screens/{ConnectScreen,SessionScreen,CallOverlays,HistoryAndSettingsScreens}.kt
│   └── theme/{Color,Theme,Type}.kt
└── viewmodel/SecureCallViewModel.kt
```

---

## Building & Publishing APKs on GitHub

This project includes a ready-to-run GitHub Actions workflow at `.github/workflows/build-apk.yml` that builds the Android APK automatically on every push or release tag without requiring any external API keys or Firebase config files.

### Local APK Build Commands

1. **Debug APK (for direct sideloading & testing):**
   ```bash
   ./gradlew assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`

2. **Signed Release APK (for public GitHub Releases):**
   Generate an upload keystore (once):
   ```bash
   keytool -genkeypair -v -keystore my-upload-key.jks -alias upload \
     -keyalg RSA -keysize 2048 -validity 10000
   ```
   Build the release APK:
   ```bash
   export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
   export STORE_PASSWORD="your-store-password"
   export KEY_PASSWORD="your-key-password"
   ./gradlew assembleRelease
   ```
   Output APK: `app/build/outputs/apk/release/app-release.apk`

### GitHub Releases (CI/CD)
- Push this repository to GitHub.
- GitHub Actions (`.github/workflows/build-apk.yml`) automatically runs `./gradlew assembleDebug` and uploads `SecureCall-debug.apk` as a workflow artifact.
- If you add repository secrets `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` and push a tag like `v1.0.0`, the workflow also builds and attaches the signed release APK to your GitHub Release.
