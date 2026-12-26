# Architecture

## Audio path

```text
LSPosed
  ↓
HookCoordinator
  ↓
AudioIngress
  ↓
Rust DSP
  ↓
Semantic events
  ↓
HapticEngine
  ↓
VibrateProxy / Root direct drive
```

`HookCoordinator` hooks supported `AudioTrack.write()` overloads. It snapshots the input and submits it to a worker thread; DSP does not run on the player's audio thread.

`AudioIngress` converts PCM to mono float frames and tracks accepted, processed, stale and overflow-dropped data. It uses a 64-slot ring and batches up to 1024 frames. Filter and onset history are reset at the first retained frame after a skipped block.

The Rust analyser handles the primary DSP path. The C++ analyser remains available as a compatibility backend.

## Haptic path

`HapticEngine` applies style, gain, device profile, envelope and output policy. Kotlin and native parameters are refreshed from the same merged process configuration.

`VibrateProxyService` validates Binder callers and bounds waveform and composition requests. Root direct drive runs in the module process; hooked player processes send events to its local receiver.

## Settings

Settings are persisted by the dashboard and exposed through `ConfigProvider`. Values merge as global, app and process settings. Targeted refresh broadcasts update each injected process.

## Device adaptation

`DeviceProfile` describes the configured actuator. `DeviceTuning` supplies gain, thresholds, timing and output policy. Unknown devices use the default profile unless an OEM-maintenance profile is selected.
