#!/usr/bin/env python3
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "app" / "src" / "main"
JAVA = APP / "java"
CPP = APP / "cpp"
errors = []

required = [
    ROOT / "README.md", ROOT / "CHANGED.md",
    ROOT / "SECURITY.md", ROOT / "THIRD_PARTY_NOTICES.md", ROOT / "docs" / "ARCHITECTURE.md",
    ROOT / "LICENSE", CPP / "jni" / "NativeBridge.cpp",
]
for path in required:
    if not path.exists(): errors.append(f"missing: {path.relative_to(ROOT)}")

for path in ROOT.rglob("*"):
    if not path.is_file(): continue
    rel = path.relative_to(ROOT).as_posix()
    low = rel.lower()
    if any(token in low for token in ("pingfang", "pingfangsc", "pingfang_hack")):
        errors.append(f"font residue: {rel}")
    if path.suffix.lower() in {".bak", ".orig", ".patch", ".tmp", ".apk", ".aab"}:
        errors.append(f"temporary artifact: {rel}")

for rel in ("app/src/main/cpp/cpp", "app/src/main/cpp_disabled", "app/build"):
    if (ROOT / rel).exists(): errors.append(f"obsolete directory: {rel}")

legacy = [
    "RootActivationActivity.kt", "HapticEventGenerator.kt", "HapticComposer.kt",
    "HapticPrimitive.kt", "MusicStructureAnalyzer.kt", "InstrumentFeatures.kt", "TelemetryHub.kt",
]
for rel in legacy:
    if (JAVA / "com" / "mouya" / "musichaptics" / rel).exists():
        errors.append(f"legacy file remains: {rel}")

kt_files = list(JAVA.rglob("*.kt"))
kt_text = "\n".join(p.read_text(encoding="utf-8", errors="ignore") for p in kt_files)
cpp_text = "\n".join(p.read_text(encoding="utf-8", errors="ignore") for p in CPP.rglob("*.cpp"))

kt_jni = set(re.findall(r"external fun (native[A-Za-z0-9_]+)", kt_text))
cpp_jni = set(re.findall(r"Java_com_mouya_musichaptics_NativeBridge_(native[A-Za-z0-9_]+)", cpp_text))
for name in sorted(kt_jni - cpp_jni): errors.append(f"missing JNI implementation: {name}")

profile_text = (JAVA / "com/mouya/musichaptics/DeviceProfile.kt").read_text(encoding="utf-8")
tuning_text = (JAVA / "com/mouya/musichaptics/haptic/DeviceTuning.kt").read_text(encoding="utf-8")
profiles = set(re.findall(r"\bval\s+([A-Z0-9_]+)\s*=\s*DeviceProfile\(", profile_text)) - {"DEFAULT"}
tuning = set(re.findall(r"DeviceProfile\.([A-Z0-9_]+)\s*->\s*DeviceTuning", tuning_text))
for name in sorted(profiles - tuning): errors.append(f"device tuning missing: {name}")

settings = [
    "master_switch", "selected_preset", "haptic_amplitude", "haptic_bass_boost", "sync_offset_ms", "dynamics_contrast", "style_preset",
    "force_default_amplitude", "synth_lra_f0", "synth_lra_q",
    "synth_attack_impact", "synth_decay_impact", "synth_attack_continuous",
    "synth_decay_continuous", "synth_release", "synth_sustain", "synth_thermal_warn",
    "synth_thermal_crit", "synth_thermal_rth", "synth_thermal_cth", "synth_impact_gain",
    "synth_continuous_gain", "synth_texture_gain", "synth_master_gain",
]
dash = (JAVA / "com/mouya/musichaptics/HapticDashboardActivity.kt").read_text(encoding="utf-8")
engine = (JAVA / "com/mouya/musichaptics/HapticEngine.kt").read_text(encoding="utf-8")
proxy = (JAVA / "com/mouya/musichaptics/VibrateProxy.kt").read_text(encoding="utf-8")
provider = (JAVA / "com/mouya/musichaptics/ConfigProvider.kt").read_text(encoding="utf-8")
for key in settings:
    if key not in dash: errors.append(f"setting missing from dashboard: {key}")
    if key not in provider: errors.append(f"setting missing from provider: {key}")
    consumer = proxy if key == "force_default_amplitude" else engine
    if key not in consumer: errors.append(f"setting missing runtime consumer: {key}")

# Every fingerprint ID emitted by RootHardwareProbe must resolve to a persisted profile.
probe = (JAVA / "com/mouya/musichaptics/RootHardwareProbe.kt").read_text(encoding="utf-8")
probe_ids = set(re.findall(r'return "([A-Z0-9_]+)"', probe)) - {"DEFAULT"}
profile_router = profile_text[profile_text.find("when (rootProfileId)"):profile_text.find("val model = Build.MODEL")]
router_ids = set(re.findall(r'"([A-Z0-9_]+)"\s*->\s*return DeviceProfile\.', profile_router))
for name in sorted(probe_ids - router_ids):
    errors.append(f"root hardware profile has no persisted-ID route: {name}")

# The audio ingress is freshness-first: short chunks and bounded pending latency.
ingress = (JAVA / "com/mouya/musichaptics/audio/AudioIngress.kt").read_text(encoding="utf-8")
if "MAX_BATCH_FRAMES = 1024" not in ingress or "MAX_BATCH_DURATION_NS = 22_000_000L" not in ingress:
    errors.append("audio ingress does not bound batches by frame count and duration")
if "batchFrameLimit(sampleRateHz)" not in ingress:
    errors.append("audio ingress batch size is not scaled for low source sample rates")
if "MAX_UNKNOWN_PENDING_BATCHES = 4" not in ingress: errors.append("audio ingress unknown-timestamp latency budget is missing")
if "MAX_STALE_LATENESS_NS = 150_000_000L" not in ingress: errors.append("audio ingress stale-frame deadline is missing")
if "discardStaleBacklog" not in ingress: errors.append("audio ingress stale backlog trimming is missing")
if "slot.discontinuityBefore = producerGapPending" not in ingress:
    errors.append("overflow discontinuity is not attached to the first post-gap PCM slot")
if "nativeBridge.notifyAudioDiscontinuity()" not in ingress:
    errors.append("audio ingress does not reset analyser history after a gap")

# A 1024-frame ingress batch must be fully consumed by the 256-frame C++ fallback.
if "for (int offset = 0; offset < size; offset += 256)" not in cpp_text or "inputPtr + offset" not in cpp_text:
    errors.append("C++ analyser fallback may truncate batches larger than 256 frames")
if "nativeNotifyAudioDiscontinuity" not in cpp_text:
    errors.append("native discontinuity JNI bridge is missing")
if "resetAnalysisAfterGap" not in cpp_text:
    errors.append("C++ analysis history reset is missing")
engine_header = (CPP / "haptic" / "HapticEngine.hpp").read_text(encoding="utf-8")
if "retainedCoilTemp" not in engine_header or "retainedMagnetTemp" not in engine_header:
    errors.append("C++ gap reset may incorrectly clear the software thermal estimate")
if "sampleRateHz.coerceIn(8000, 384000)" not in ingress:
    errors.append("audio ingress audible-time conversion does not use the same clamped sample rate as DSP")
if '"synth_rate_hz"' in kt_text.replace('remove("synth_rate_hz")', ''):
    errors.append("no-op synthesis-rate setting remains in runtime source")
if "isAppearanceLightStatusBars = !darkTheme" not in dash or "isAppearanceLightNavigationBars = !darkTheme" not in dash:
    errors.append("transparent system bars are not theme-aware")
if "delay(180)" not in dash or "delay(160)" not in dash:
    errors.append("settings persistence/refresh debounce is missing")
if ".height(48.dp)" not in dash:
    errors.append("slider touch target is below the 48 dp accessibility target")
if "private fun AdvancedSettingsSection" not in dash or dash.count("AdvancedSettingsSection(") < 5:
    errors.append("advanced controls are not grouped into expandable sections")


# The active LSPosed scope replaces the former module-owned whitelist.
if "WhitelistManager" in kt_text: errors.append("legacy application whitelist mechanism remains")
hook_prefs = (JAVA / "com/mouya/musichaptics/hook/HookConfigPreferences.kt").read_text(encoding="utf-8")
coordinator = (JAVA / "com/mouya/musichaptics/hook/HookCoordinator.kt").read_text(encoding="utf-8")
if 'putString("target_process", targetProcess)' not in hook_prefs:
    errors.append("hooked process name is not passed to ConfigProvider")
if "ScopedConfigStore.processPrefsName" not in provider:
    errors.append("process-scoped preferences are not merged by ConfigProvider")
if "LspScopeReader.contains" not in provider:
    errors.append("ConfigProvider does not validate LSPosed scope")
if "targetProcess" not in coordinator:
    errors.append("HookCoordinator does not keep a process identity")
phira = (JAVA / "com/mouya/musichaptics/phira/PhiraController.kt").read_text(encoding="utf-8")
if "AudioPlaybackCallback" not in phira or "playbackClock.positionMs()" not in phira:
    errors.append("Phira playback state is not connected to the chart scheduler")
if not (ROOT / "app/src/test/java/com/mouya/musichaptics/phira/PhiraPlaybackClockTest.kt").exists():
    errors.append("Phira playback clock regression tests are missing")

# Per-app settings must share keys with the engine.
scoped = dash[dash.find("private fun ScopedAppSettings"):]
for key in ("master_switch", "haptic_amplitude", "haptic_bass_boost", "sync_offset_ms", "dynamics_contrast"):
    if key not in scoped: errors.append(f"scoped setting missing: {key}")

if "点击复制" in kt_text: errors.append("QQ copy hint remains")
if "RootActivationActivity" in kt_text: errors.append("root onboarding symbol remains")
if any(x in kt_text for x in ("HapticEventGenerator", "MusicStructureAnalyzer", "InstrumentFeatures")):
    errors.append("legacy runtime symbol remains")
if "runtime-livedata" in (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8"):
    errors.append("unused runtime-livedata dependency remains")

def comment_cjk(text):
    in_block = False
    for number, line in enumerate(text.splitlines(), 1):
        # Ignore quoted strings so URLs and UI text are not parsed as comments.
        code = re.sub(r'"(?:\\\\.|[^"\\\\])*"', '""', line)
        cursor = 0
        while cursor < len(code):
            if in_block:
                close = code.find("*/", cursor)
                comment = code[cursor:] if close < 0 else code[cursor:close]
                if re.search(r"[\\u3400-\\u9fff]", comment):
                    return number
                if close < 0:
                    break
                in_block = False
                cursor = close + 2
                continue

            line_start = code.find("//", cursor)
            block_start = code.find("/*", cursor)
            if line_start >= 0 and (block_start < 0 or line_start < block_start):
                if re.search(r"[\\u3400-\\u9fff]", code[line_start + 2:]):
                    return number
                break
            if block_start >= 0:
                close = code.find("*/", block_start + 2)
                comment = code[block_start + 2:] if close < 0 else code[block_start + 2:close]
                if re.search(r"[\\u3400-\\u9fff]", comment):
                    return number
                if close < 0:
                    in_block = True
                    break
                cursor = close + 2
                continue
            break
    return None

for path in list(JAVA.rglob("*.kt")) + list(CPP.rglob("*.cpp")) + list(CPP.rglob("*.hpp")) + list(CPP.rglob("*.h")):
    hit = comment_cjk(path.read_text(encoding="utf-8", errors="ignore"))
    if hit: errors.append(f"non-English comment: {path.relative_to(ROOT)}:{hit}")

cmake = (CPP / "CMakeLists.txt").read_text(encoding="utf-8", errors="ignore")
for flag in ("max-page-size=16384", "common-page-size=16384"):
    if flag not in cmake: errors.append(f"missing 16KB flag: {flag}")

# --- Rust DSP core -----------------------------------------------------------
#
# The Rust core is linked into libnative-bridge.so as a static archive, so a
# missing or desynced build breaks the whole native library at link time rather
# than at runtime. These checks fail fast with a clear message.
RUST = APP / "rust"
rust_src = RUST / "src"
for rel in ("Cargo.toml", "src/lib.rs", "src/engine.rs", "src/onset.rs",
            "src/filter.rs", "src/ring.rs", "src/ffi.rs", "src/chain.rs",
            "build-android.sh"):
    if not (RUST / rel).exists():
        errors.append(f"missing rust source: {rel}")

abi_header = CPP / "jni" / "mhx_dsp_abi.h"
if not abi_header.exists():
    errors.append("missing Rust ABI header: app/src/main/cpp/jni/mhx_dsp_abi.h")

if rust_src.exists() and abi_header.exists():
    rust_text = "\n".join(
        p.read_text(encoding="utf-8", errors="ignore")
        for p in rust_src.glob("*.rs")
    )
    header_text = abi_header.read_text(encoding="utf-8", errors="ignore")

    # Every extern "C" symbol declared in the header must be defined with
    # #[no_mangle] in Rust, and vice versa. A mismatch links to a null reference
    # and presents as "analysis returns zeros" -- silent by nature.
    header_symbols = set(re.findall(r"\b(mhx_[a-z0-9_]+)\s*\(", header_text))
    rust_exports = set(re.findall(r"#\[no_mangle\]\s*pub\s+(?:unsafe\s+)?extern\s+\"C\"\s+fn\s+(mhx_[a-z0-9_]+)", rust_text))
    for name in sorted(header_symbols - rust_exports):
        errors.append(f"rust symbol not exported: {name}")
    for name in sorted(rust_exports - header_symbols):
        errors.append(f"rust symbol missing from abi header: {name}")

    # The telemetry array size is duplicated in three places; assert they agree.
    m = re.search(r"MHX_TELEMETRY_LEN\s*=\s*(\d+)", header_text)
    if m:
        header_len = int(m.group(1))
        m2 = re.search(r"TELEMETRY_LEN:\s*usize\s*=\s*(\d+)", rust_text)
        if m2 and int(m2.group(1)) != header_len:
            errors.append(
                f"telemetry length mismatch: header={header_len} rust={m2.group(1)}"
            )

    # The ABI version must match too, otherwise a stale archive is accepted.
    m = re.search(r"MHX_DSP_ABI_VERSION\s*=\s*(\d+)", header_text)
    m2 = re.search(r"fn\s+mhx_abi_version\s*\(\s*\)\s*->\s*u32\s*\{\s*(\d+)", rust_text)
    if m and m2 and m.group(1) != m2.group(1):
        errors.append(f"ABI version mismatch: header={m.group(1)} rust={m2.group(1)}")

# The Rust archive must be produced before CMake configures, or the build dies
# with the FATAL_ERROR in CMakeLists. Check the CI workflow still sequences it.
workflow = ROOT / ".github" / "workflows" / "build.yml"
if workflow.exists():
    wf = workflow.read_text(encoding="utf-8", errors="ignore")
    if "build-android.sh" not in wf:
        errors.append("CI workflow does not build the Rust core")
    if "cargo test" not in wf:
        errors.append("CI workflow does not run the Rust tests")

# R8 must keep every Kotlin method the native code looks up by name. A stale
# signature in the keep rule lets R8 delete the method and GetMethodID then fails
# at runtime, which silently disabled all haptic events in release builds.
_cpp = (ROOT / "app/src/main/cpp/jni/NativeBridge.cpp").read_text(encoding="utf-8", errors="ignore")
_pro = (ROOT / "app/proguard-rules.pro").read_text(encoding="utf-8", errors="ignore")
_jtypes = {"V": "void", "I": "int", "Z": "boolean", "J": "long", "F": "float", "D": "double"}
def _java_sig(desc):
    args, ret = re.match(r"\((.*)\)(.*)", desc).groups()
    out, i = [], 0
    while i < len(args):
        if args[i] == "L":
            j = args.index(";", i); out.append(args[i + 1:j].replace("/", ".")); i = j + 1
        else:
            out.append(_jtypes[args[i]]); i += 1
    return _jtypes.get(ret, ret), ", ".join(out)
for name, desc in re.findall(r'GetMethodID\([^,]+,\s*"(\w+)",\s*"([^"]+)"\)', _cpp):
    ret, params = _java_sig(desc)
    if f"{ret} {name}({params});" not in _pro:
        errors.append(f"proguard-rules.pro lacks a keep rule for JNI callback: {ret} {name}({params});")

# Upstream AndroidLiquidGlass 2.0.2 source fixes kept on the current toolchain.
#
# The per-corner refraction SDF fix is pure AGSL text and applies unchanged.
# The Paint/color-uniform migration does NOT: upstream targets Compose
# Multiplatform, which exposes `Paint.nativePaint` and `Color.toColorLong()`.
# AndroidX Compose ui-graphics has neither -- `nativePaint` is internal to the
# module and `toColorLong` does not exist at all (checked against the 1.7.8 and
# 1.8.2 AARs), so copying that line breaks :liquidglass:compileDebugKotlin.
# This project keeps the Android/Compose toolchain, so the portable spellings
# (`asFrameworkPaint()` / `toArgb()`) are the correct form here.
glass_runtime = (ROOT / "liquidglass/src/main/kotlin/com/kyant/backdrop/RuntimeShader.kt").read_text(encoding="utf-8")
glass_shaders = (ROOT / "liquidglass/src/main/kotlin/com/kyant/backdrop/internal/Shaders.kt").read_text(encoding="utf-8")
if "toColorLong" in glass_runtime:
    errors.append("LiquidGlass RuntimeShader uses Color.toColorLong(), absent from AndroidX Compose")
if "color.toArgb()" not in glass_runtime:
    errors.append("LiquidGlass RuntimeShader lost its AndroidX-compatible color uniform")
if "radiusAt(float2 centeredCoord" not in glass_shaders or glass_shaders.count("radiusAt(centeredCoord, cornerRadii)") != 4:
    errors.append("LiquidGlass per-corner refraction coordinates are not consistently centered")
glass_paint = (ROOT / "liquidglass/src/main/kotlin/com/kyant/backdrop/internal/Paint.kt").read_text(encoding="utf-8")
if "nativePaint" in glass_paint:
    errors.append("LiquidGlass Paint uses Paint.nativePaint, internal to AndroidX Compose ui-graphics")
if "asFrameworkPaint()" not in glass_paint:
    errors.append("LiquidGlass Paint lost its AndroidX-compatible framework-paint accessor")

if errors:
    print("repository check failed")
    for error in errors: print("-", error)
    sys.exit(1)

print("repository check passed")
print(f"JNI declarations checked: {len(kt_jni)}")
print(f"Device profiles checked: {len(profiles)}")
print(f"Runtime settings checked: {len(settings)}")