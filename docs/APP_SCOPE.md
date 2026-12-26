# LSPosed scope and process settings

The active LSPosed scope controls which applications receive the hook. MusicHapticsX does not keep a second application allowlist.

## Scope source

The dashboard reads the scope from:

1. The libxposed service API, when the service is available.
2. The LSPosed database under `/data/adb/lspd`, copied with Root when the service API is unavailable.

The recommended package array in module metadata is an installation hint only. It is not used at runtime. If neither source is readable, the dashboard reports the scope as unavailable.

The `system` and `android` entries are informational. MusicHapticsX hooks target application processes, not `system_server`.

## Configuration

The provider merges preferences in this order:

```text
Global → App → Process
```

A process value overrides the app value. An unset process value inherits from the app; an unset app value inherits from the global configuration.

Each hooked process requests its own merged settings. The provider checks the caller package against the requested target package and confirms that the package is present in the active LSPosed scope. Hardware profile and direct-drive details remain available only to the module process.

Process settings are stored using the package name and full process name. The selector lists processes declared by the application's application, activity, service, receiver and provider components. It does not discover processes created dynamically at runtime.

## Refresh

Dashboard changes are persisted by the module and delivered to scoped packages through targeted broadcasts. Each hooked process reloads its configuration and calls `HapticEngine.synchronizeParameters()`.

## Phira

The adapter recognises `org.flos.phira` and package names containing `phira`. Chart files are resolved from the running application's private files directory.

Phira uses Rust/Oboe for audio. The adapter follows Android playback activity and advances a monotonic chart clock while playback is active. Paused time is excluded.

Android's public playback callback does not expose the exact Oboe media position. Seeking and playback-speed changes therefore remain approximate until the adapter can read the native stream position.
