# Architecture

## Runtime

`HookCoordinator` captures supported audio streams.

`AudioIngress` validates PCM encoding, bounds ByteBuffer reads, downmixes to finite mono floats, and tracks accepted, processed, stale-dropped, and overflow-dropped frames. It publishes at most 1024 frames per slot and limits each batch to approximately 22 ms across supported source rates and keeps 64 slots for pre-buffered playback. Timestamped batches are retained until their entire audible interval is more than 150 ms late; unknown-timestamp input is held to four pending batches. Producer-side overflow marks the first later accepted sequence, while consumer-side stale trimming marks the next retained sequence. Both backends reset filter/spectral recurrence at that exact boundary without deleting already published timed onsets. The Rust analyser consumes non-overlapping windows; the compatibility C++ analyser processes the full ingress batch as 256-frame windows.

`NativeBridge` runs FFT, band analysis, onset detection, and direct-drive timing.

`HapticEngine` applies style, gain, device, software thermal-estimate, and envelope policy. The thermal model is an algorithmic derating estimate, not a physical temperature sensor or a driver/HAL safety limit.

`HapticSynthesizer` shapes semantic events into short envelopes.

`VibrateProxy` selects direct drive, vendor effect, waveform, or primitive fallback. All waveform paths apply segment-count/duration limits and retain explicit silent gaps when the hardware cannot control amplitude.

## Configuration

Dashboard preferences are persisted, exposed through `ConfigProvider`, refreshed in hooked processes, and consumed by the runtime engine. Slider-driven writes and targeted refresh broadcasts are debounced so a drag produces one settled update instead of repeated IPC. Global and per-app settings use the same keys. The unused synthesis-rate setting was removed; its legacy preference is deleted on the next dashboard sync. Advanced controls are grouped by actuator/drive, envelope, software thermal estimate and gain; the thermal section explicitly applies only to Kotlin amplitude synthesis.

## Device adaptation

`DeviceProfile` describes the actuator. `DeviceTuning` supplies runtime gains, thresholds, timing, and driver policy for each supported profile. The API 33+ unknown-device fallback is an intentional OEM-maintenance cohort prior; it infers a newer maintained-device family and is not presented as a direct actuator capability probe. Older unknown devices retain the conservative default profile.
