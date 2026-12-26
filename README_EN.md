<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp" alt="MusicHapticsX" width="120">
</p>

<h1 align="center">MusicHapticsX</h1>

<p align="center">
  <a href="https://www.android.com/">Android</a> ·
  <a href="https://github.com/LSPosed/LSPosed">LSPosed</a> ·
  <a href="https://github.com/mouya-q/MusicHaptics/actions">Build</a> ·
  <a href="LICENSE">MIT License</a>
</p>

<p align="center"><a href="README.md">简体中文</a> | [English]</p>

MusicHapticsX is an Android music-haptics module. It reads PCM audio from supported players, analyses rhythm and transients, then schedules haptic events using the output capabilities of the device.

This is an independent project and is not affiliated with Xiaomi, HyperOS, Apple, LSPosed or any music service provider.

## Features

- Hooks common `AudioTrack.write()` paths through LSPosed and uses player PCM when available.
- Uses Rust DSP for band, transient, spectral-flux and rhythm analysis. The C++ layer handles JNI and haptic output.
- Classifies events as `KICK`, `SNARE`, `VOCAL` and `BODY`, with separate intensity and duration.
- Schedules haptics against an estimated audible time derived from `AudioTrack.getTimestamp()`.
- Applies device profiles to gain, cooldown, duration and output selection.
- Supports Android Vibrator, haptic primitives, waveforms and Root direct drive on compatible devices.
- Reads the active LSPosed scope; it does not maintain a separate package allowlist.
- Supports global, app and process settings. Process values override app values; unset values inherit from the next level.
- Includes a Phira chart adapter driven by Android playback state.

## Runtime

```text
LSPosed Hook
    │
    ▼
AudioTrack PCM
    │
    ▼
AudioIngress
    │
    ▼
Rust DSP / C++ fallback
    │
    ▼
Semantic Events
    │
    ▼
HapticEngine
    │
    ├── Root direct drive
    └── Android Vibrator
```

The hook copies the required audio data and submits it to a worker thread. DSP and haptic scheduling do not run on the player's audio write thread.

## Installation

**Requirements**

- Android 9.0 (API 28) or later
- ARM64 device
- LSPosed or a framework compatible with Xposed API 82+
- Rooted device with LSPosed or a compatible framework installed; direct drive is optional

**Steps**

1. Install the MusicHapticsX APK.
2. Enable the module in LSPosed.
3. Add the players to the MusicHapticsX scope in LSPosed.
4. Open the module settings and confirm that the listed packages match the manager scope.
5. Configure global, per-app or per-process values.
6. Force-stop the target player and start it again.

## Configuration precedence

```text
Global settings
      ↓
App settings
      ↓
Process settings
```

Process values take precedence. Unset process values inherit app values; unset app values inherit global values.

The process selector lists processes declared by the application's application, activity, service, receiver and provider components. Runtime processes not declared in the manifest are not listed.

## Phira

The adapter recognises the official package id `org.flos.phira` and package names containing `phira`. It reads charts from the running app's private directory and advances the chart clock from Android playback state.

Phira uses Rust/Oboe for audio. Android's public playback callback does not expose the exact Oboe media position. The current clock handles play and pause, but arbitrary seeking and non-1.0 playback speed can drift. The adapter still needs device testing.

## Build

Required: JDK 17, Android SDK Platform 35, NDK `27.0.12077973`, CMake `3.22.1` and the Gradle Wrapper.

```bash
./gradlew assembleDebug
./gradlew assembleRelease
python3 scripts/repo_check.py
```

APK output: `app/build/outputs/apk/`.

Native ABI: `arm64-v8a`.

## Device support and limitations

Actuator values in device profiles are tuning baselines, not manufacturer measurements. Output varies by device, ROM, driver and motor and needs device-level testing.

When direct drive is unavailable, the module uses the Android Vibrator path. Phira seek and variable-speed synchronisation are not connected to the native Oboe stream position.

## License

MIT License. See the relevant files in the repository for LiquidGlass and other third-party notices.
