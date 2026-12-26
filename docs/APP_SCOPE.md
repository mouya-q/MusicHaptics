# LSPosed Scope and Process Settings

MusicHapticsX does not maintain a second application whitelist. LSPosed is the only source of truth for which packages receive the hook.

## Scope source

The app reads the active scope from:

1. The libxposed service API, when it is available and bound.
2. LSPosed's configuration database under `/data/adb/lspd`, read with Root when the service API is unavailable.

The recommended package array in module metadata is only an LSPosed installation hint. It is never used as a runtime fallback. When neither source can be read, the UI reports the scope as unavailable instead of displaying a misleading app list.

The framework entries `system` and `android` are informational only. MusicHapticsX hooks each target app process, not system_server.

## Configuration precedence

The provider merges settings in this order:

```text
global preferences
    ↓ override
app preferences
    ↓ override
app-process preferences
```

The final preference map is passed to the process-local `HapticEngine`. `synchronizeParameters()` refreshes the merged values and updates the Kotlin synthesizer and native DSP/output configuration.

The process selector lists the app's declared application, activity, service, receiver, and provider processes. Process preference storage is keyed by the package and full process name, avoiding collisions between named processes.

Unspecified process values inherit from the app-level configuration. Unspecified app values inherit from the global configuration.

## Runtime refresh

Changes are written to the module's preference store and delivered by package-targeted refresh broadcast. Each injected process receives the broadcast and refreshes its own `HookConfigPreferences` before the next engine parameter synchronization.

## Phira

Phira is detected by the official package id `org.flos.phira` or a package name containing `phira`, allowing package-renamed builds to use the chart adapter. The chart root is resolved from the running application's own files directory.

Phira uses a Rust/Oboe audio path. The adapter monitors playback activity reported by Android instead of assuming the Java `AudioTrack` hook sees the music stream. The chart clock starts when the player becomes active and freezes while playback is inactive, so preloading and pause time are not counted as song time.

Android does not expose the exact Oboe media position through the public playback callback. The current clock is a monotonic playback-time estimate: pause/resume is handled, but arbitrary seek operations and non-1.0 playback speed still need a native stream-position hook for sample-accurate alignment.
