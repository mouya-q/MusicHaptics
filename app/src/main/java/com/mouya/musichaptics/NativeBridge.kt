package com.mouya.musichaptics

import android.content.Context
import android.util.Log
import java.nio.ByteBuffer

class NativeBridge {
    // P1: nativePtr visibility + mutex for hook/engine/release races.
    @Volatile private var nativePtr: Long = 0
    private val ptrLock = Any()

    companion object {
        @Volatile private var libraryPreloaded = false
        private const val LIB_NAME = "native-bridge"

        private val loadLock = Any()

        fun preloadLibrary(context: Context) {
            synchronized(loadLock) {
                if (libraryPreloaded) return
                try {

                    val pm = context.packageManager
                    val moduleInfo = pm.getApplicationInfo("com.mouya.musichaptics", 0)
                    val nativeLibDir = moduleInfo.nativeLibraryDir
                    val libFile = java.io.File(nativeLibDir, System.mapLibraryName(LIB_NAME))
                    if (libFile.exists()) {
                        System.load(libFile.absolutePath)
                        libraryPreloaded = true
                        Log.i("NativeBridge", "Library loaded from module APK: ${libFile.absolutePath}")
                        return
                    }
                } catch (t: Throwable) {
                    Log.e("NativeBridge", "Load from module APK failed: ${t.javaClass.name}: ${t.message}", t)
                }

                try {
                    System.loadLibrary(LIB_NAME)
                    libraryPreloaded = true
                    Log.i("NativeBridge", "Library loaded via System.loadLibrary")
                } catch (e: UnsatisfiedLinkError) {
                    Log.e("NativeBridge", "System.loadLibrary failed: ${e.message}")
                }
            }
        }

        fun isLibraryPreloaded(): Boolean = libraryPreloaded
    }

    init {
        try {
            try {
                nativePtr = nativeCreateEngine()
            } catch (e: UnsatisfiedLinkError) {
                if (!libraryPreloaded) {
                    synchronized(loadLock) {
                        if (!libraryPreloaded) {
                            System.loadLibrary(LIB_NAME)
                            libraryPreloaded = true
                        }
                    }
                }
                nativePtr = nativeCreateEngine()
            }

            if (nativePtr == 0L) {
                Log.w("NativeBridge", "Native engine init returned 0 — running in degraded mode")
            } else {
                Log.i("NativeBridge", "Native engine created successfully, ptr=$nativePtr")
            }
        } catch (e: UnsatisfiedLinkError) {
            Log.w("NativeBridge", "Native library not available yet (will retry on next launch): ${e.message}")
            nativePtr = 0L
        } catch (e: Exception) {
            Log.w("NativeBridge", "Native engine init failed (degraded mode): ${e.message}")
            nativePtr = 0L
        }
    }

    val isLoaded: Boolean
        get() = snapshotPtr() != 0L

    private fun snapshotPtr(): Long = synchronized(ptrLock) { nativePtr }

    fun configure(sampleRate: Float, lowCut: Float, highCut: Float, amplitude: Float, presetId: Int) {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            nativeConfigure(_ptr, sampleRate, lowCut, highCut, amplitude, presetId)
        }
    }

    fun configureOutput(
        styleAmpScale: Float,
        sharpness: Float,
        attackScale: Float,
        accentScale: Float,
        bassBoost: Float,
        impactGain: Float,
        continuousGain: Float,
        textureGain: Float,
        masterGain: Float,
        onsetThreshold: Float,
        attackImpactMs: Float,
        decayImpactMs: Float,
        attackContinuousMs: Float,
        decayContinuousMs: Float,
        releaseMs: Float,
        sustainLevel: Float,
        lraF0: Float,
        lraQ: Float,
        cooldownMs: Float,
        maxAmplitude: Float
    ) {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            nativeConfigureOutput(
                _ptr, styleAmpScale, sharpness, attackScale, accentScale, bassBoost,
                impactGain, continuousGain, textureGain, masterGain, onsetThreshold,
                attackImpactMs, decayImpactMs, attackContinuousMs, decayContinuousMs,
                releaseMs, sustainLevel, lraF0, lraQ, cooldownMs, maxAmplitude
            )
        }
    }

    fun configureProfile(profile: DeviceProfile) {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                nativeConfigureProfile(
                    _ptr,
                    profile.dspEnergyFloor,
                    profile.dspSubMult,
                    profile.dspKickMult,
                    profile.dspSnareMult,
                    profile.dspTickMult,
                    profile.dspBodyMult,
                    profile.dspRefractoryScale
                )
            } catch (t: Throwable) {
                Log.w("NativeBridge", "configureProfile failed: ${t.javaClass.simpleName}: ${t.message}")
            }
        }
    }

    /**
     * @param audibleNs CLOCK_MONOTONIC time at which the first frame of [buffer]
     *   becomes audible (0 = unknown). Onsets found in this block are stamped with
     *   it so the scheduler can fire the haptic with the sound, not with the write.
     */
    fun processAudioDirect(
        buffer: ByteBuffer, size: Int, outTelemetry: FloatArray, sampleRateHz: Int,
        audibleNs: Long = 0L
    ) {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {

                if (!buffer.isDirect || size <= 0 || size > buffer.capacity()) {
                    Log.e("NativeBridge", "Invalid buffer params: buffer=${buffer.isDirect} size=$size capacity=${buffer.capacity()}")
                    return
                }
                nativeProcessAudioDirect(_ptr, buffer, size, sampleRateHz.toFloat(), outTelemetry, audibleNs)
            } catch (e: Exception) {
                Log.e("NativeBridge", "processAudioDirect crashed: ${e.message}", e)

            }
        }
    }

    /** Haptic lead (+) or lag (-) trim in milliseconds, applied by the native scheduler. */
    fun setSyncOffsetMs(offsetMs: Int) {
        if (!isLoaded) return
        try { nativeSetSyncOffsetMs(offsetMs) } catch (e: Throwable) {
            Log.w("NativeBridge", "setSyncOffsetMs failed: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    /**
     * [fired on time, dropped late, fired without anchor, udp state, udp sent,
     * udp send failures, udp alive transitions, udp dead transitions, last errno,
     * errno of the last socket validation],
     * or null.
     */
    fun syncStats(): LongArray? {
        if (!isLoaded) return null
        return try { LongArray(10).also { nativeSyncStats(it) } } catch (_: Throwable) { null }
    }

    fun getSemanticFrames(outFrames: FloatArray, maxFrames: Int): Int {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                return nativeGetSemanticFrames(_ptr, outFrames, maxFrames)
            } catch (e: Exception) {
                Log.e("NativeBridge", "getSemanticFrames failed: ${e.message}")
            }
        }
        return 0
    }

    fun getOnsetFrames(outBuffer: FloatArray, maxFrames: Int): Int {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                return nativeGetOnsetFrames(_ptr, outBuffer, maxFrames)
            } catch (e: Exception) {
                Log.e("NativeBridge", "getOnsetFrames failed: ${e.message}")
            }
        }
        return 0
    }

    fun setDirectDriveNodes(nodes: String) {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                val ok = nativeSetDirectDriveNodes(nodes)
                Log.i("NativeBridge", "setDirectDriveNodes: result=$ok nodes=$nodes")
            } catch (e: Exception) {
                Log.e("NativeBridge", "setDirectDriveNodes failed: ${e.message}")
            }
        }
    }

    fun setDirectDriveFd(enableFd: Int, amplitudeFd: Int, enablePath: String, amplitudePath: String): Boolean {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                val ok = nativeSetDirectDriveFd(enableFd, amplitudeFd, enablePath, amplitudePath)
                Log.i("NativeBridge", "setDirectDriveFd: result=$ok enableFd=$enableFd ampFd=$amplitudeFd")
                return ok
            } catch (e: Exception) {
                Log.e("NativeBridge", "setDirectDriveFd failed: ${e.message}")
            }
        }
        return false
    }

    fun triggerDirectDriveStrike(durationMs: Int, amplitude: Int): Boolean {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                return nativeTriggerDirectDriveStrike(durationMs, amplitude)
            } catch (e: Exception) {
                Log.e("NativeBridge", "triggerDirectDriveStrike failed: ${e.message}")
            }
        }
        return false
    }
fun isDirectDriveAvailable(): Boolean {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                return nativeIsDirectDriveAvailable()
            } catch (e: Exception) {
                Log.e("NativeBridge", "isDirectDriveAvailable failed: ${e.message}")
            }
        }
        return false
    }

    fun initRootPipe(pipeFd: Int, enablePath: String, amplitudePath: String): Boolean {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                val ok = nativeInitRootPipe(pipeFd, enablePath, amplitudePath)
                Log.i("NativeBridge", "initRootPipe: result=$ok pipeFd=$pipeFd enablePath=$enablePath ampPath=$amplitudePath")
                return ok
            } catch (e: Exception) {
                Log.e("NativeBridge", "initRootPipe failed: ${e.message}")
            }
        }
        return false
    }

    fun isRootPipeAvailable(): Boolean {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                return nativeIsRootPipeAvailable()
            } catch (e: Exception) {
                Log.e("NativeBridge", "isRootPipeAvailable failed: ${e.message}")
            }
        }
        return false
    }

    fun initUdpHaptic(port: Int): Boolean {
        
        Log.w("NativeBridge", "initUdpHaptic: socket() blocked by seccomp, use initUdpHapticFromFd")
        return false
    }

    fun initUdpHapticFromFd(fd: Int, port: Int): Boolean {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                val ok = nativeInitUdpHapticFromFd(fd, port)
                Log.i("NativeBridge", "initUdpHapticFromFd: fd=$fd port=$port result=$ok")
                return ok
            } catch (e: Exception) {
                Log.e("NativeBridge", "initUdpHapticFromFd failed: ${e.message}")
            }
        }
        return false
    }

    fun testUdpHaptic(): Boolean {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                return nativeTestUdpHaptic()
            } catch (e: Exception) {
                Log.e("NativeBridge", "testUdpHaptic failed: ${e.message}")
            }
        }
        return false
    }

    fun isUdpHapticReady(): Boolean {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                return nativeIsUdpHapticReady()
            } catch (e: Exception) {
                Log.e("NativeBridge", "isUdpHapticReady failed: ${e.message}")
            }
        }
        return false
    }

    /**
     * Whether the Rust DSP core linked successfully and is ready to analyse.
     *
     * False means the C++ analyser is in use. Reported to the dashboard so a
     * failed static link shows up as a build problem rather than a silent
     * behaviour difference.
     */
    fun isRustCoreAvailable(): Boolean {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                return nativeIsRustCoreAvailable(_ptr)
            } catch (e: Exception) {
                Log.e("NativeBridge", "isRustCoreAvailable failed: ${e.message}")
            }
        }
        return false
    }

    /**
     * Select the analysis backend: 0 = Rust, 1 = C++.
     *
     * Returns the backend actually in effect. A request for Rust on an engine
     * without a linked core returns 1, so callers can log the fallback instead of
     * assuming the switch took.
     */
    fun setAnalysisBackend(backend: Int): Int {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                return nativeSetAnalysisBackend(_ptr, backend)
            } catch (e: Exception) {
                Log.e("NativeBridge", "setAnalysisBackend failed: ${e.message}")
            }
        }
        return 1
    }

    fun analysisBackend(): Int {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                return nativeGetAnalysisBackend(_ptr)
            } catch (e: Exception) {
                Log.e("NativeBridge", "analysisBackend failed: ${e.message}")
            }
        }
        return 1
    }

    /**
     * Milliseconds since the last PCM block reached the DSP, or -1 when no
     * block has ever arrived. Used to decide whether a latched pause should be
     * released: unlike the frame rings this reading is not consumed by anyone,
     * so it stays valid while the native scheduler drains them.
     */
    fun audioSilenceMs(): Long {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                return nativeAudioSilenceMs()
            } catch (e: Exception) {
                Log.e("NativeBridge", "audioSilenceMs failed: ${e.message}")
            }
        }
        return -1L
    }

    fun shutdownUdpHaptic() {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                nativeShutdownUdpHaptic()
            } catch (e: Exception) {
                Log.e("NativeBridge", "shutdownUdpHaptic failed: ${e.message}")
            }
        }
    }

    /** Reset analyser history after AudioIngress skips stale PCM.
     * Already timestamped onset events remain queued for the scheduler.
     */
    fun notifyAudioDiscontinuity() {
        val ptr = snapshotPtr()
        if (ptr != 0L) {
            try {
                nativeNotifyAudioDiscontinuity(ptr)
            } catch (e: Exception) {
                Log.e("NativeBridge", "notifyAudioDiscontinuity failed: ${e.message}", e)
            }
        }
    }

    fun clearHapticBuffer() {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                nativeClearHapticBuffer(_ptr)
            } catch (e: Exception) {
                Log.e("NativeBridge", "clearHapticBuffer failed: ${e.message}")
            }
        }
    }

    fun release() {
        val ptr: Long
        synchronized(ptrLock) {
            ptr = nativePtr
            nativePtr = 0L
        }
        // P1: Clear callback before destroying engine to avoid post-destroy callback.
        beatTriggerCallback = null
        _rootPipeCb = null
        if (ptr != 0L) {
            try {
                nativeDestroyEngine(ptr)
            } catch (e: Exception) {
                Log.e("NativeBridge", "nativeDestroyEngine failed: ${e.message}")
            }
        }
    }

    private external fun nativeCreateEngine(): Long
    private external fun nativeDestroyEngine(ptr: Long)
    private external fun nativeConfigure(ptr: Long, sampleRate: Float, lowCut: Float, highCut: Float, amplitude: Float, presetId: Int)
    private external fun nativeConfigureProfile(ptr: Long, dspFloor: Float, subMult: Float, kickMult: Float, snareMult: Float, tickMult: Float, bodyMult: Float, refractoryScale: Float)
    private external fun nativeConfigureOutput(
        ptr: Long, styleAmpScale: Float, sharpness: Float, attackScale: Float, accentScale: Float, bassBoost: Float,
        impactGain: Float, continuousGain: Float, textureGain: Float, masterGain: Float, onsetThreshold: Float,
        attackImpactMs: Float, decayImpactMs: Float, attackContinuousMs: Float, decayContinuousMs: Float,
        releaseMs: Float, sustainLevel: Float, lraF0: Float, lraQ: Float,
        cooldownMs: Float, maxAmplitude: Float
    )
    private external fun nativeProcessAudioDirect(ptr: Long, directBuffer: ByteBuffer, size: Int, sampleRateHz: Float, outTelemetry: FloatArray, audibleNs: Long)
    private external fun nativeSetSyncOffsetMs(offsetMs: Int)
    private external fun nativeSyncStats(out: LongArray)
    private external fun nativeAudioSilenceMs(): Long
    private external fun nativeGetSemanticFrames(ptr: Long, outFrames: FloatArray, maxFrames: Int): Int
    private external fun nativeClearHapticBuffer(ptr: Long)
    private external fun nativeNotifyAudioDiscontinuity(ptr: Long)
    private external fun nativeStartScheduler(ptr: Long): Boolean
    private external fun nativeStopScheduler()
    private external fun nativeGetOnsetFrames(ptr: Long, outBuffer: FloatArray, maxFrames: Int): Int
    private external fun nativeSetDirectDriveNodes(nodes: String): Boolean
    private external fun nativeSetDirectDriveFd(enableFd: Int, amplitudeFd: Int, enablePath: String, amplitudePath: String): Boolean
    private external fun nativeTriggerDirectDriveStrike(durationMs: Int, amplitude: Int): Boolean
    private external fun nativeIsDirectDriveAvailable(): Boolean
    private external fun nativeIsRustCoreAvailable(ptr: Long): Boolean
    private external fun nativeSetAnalysisBackend(ptr: Long, backend: Int): Int
    private external fun nativeGetAnalysisBackend(ptr: Long): Int
    private external fun nativeInitRootPipe(pipeFd: Int, enablePath: String, amplitudePath: String): Boolean
    private external fun nativeIsRootPipeAvailable(): Boolean
    private external fun nativeInitUdpHaptic(port: Int): Boolean
    private external fun nativeInitUdpHapticFromFd(fd: Int, port: Int): Boolean
    private external fun nativeTestUdpHaptic(): Boolean
    private external fun nativeIsUdpHapticReady(): Boolean
    private external fun nativeShutdownUdpHaptic()
    private external fun nativeEnableJavaPipe(): Boolean
    private external fun nativeDisableJavaPipe()

    @Volatile private var _rootPipeCb: ((Int, Int) -> Unit)? = null

    




    @Volatile var beatTriggerCallback: ((String, Int, Boolean) -> Unit)? = null

    fun enableRootPipe(cb: (Int, Int) -> Unit) {
        _rootPipeCb = cb
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                val ok = nativeEnableJavaPipe()
                Log.i("NativeBridge", "nativeEnableJavaPipe: $ok")
            } catch (e: Exception) {
                Log.e("NativeBridge", "nativeEnableJavaPipe failed: ${e.message}")
            }
        }
    }

    fun disableRootPipe() {
        try { nativeDisableJavaPipe() } catch (_: Exception) {}
        _rootPipeCb = null
    }

    fun onRootPipeTrigger(amplitude: Int, duration: Int) {
        _rootPipeCb?.invoke(amplitude, duration)
    }

    
    fun onBeatTrigger(event: String, intensity: Int, nativeDirectDriveSelected: Boolean) {
        beatTriggerCallback?.invoke(event, intensity, nativeDirectDriveSelected)
    }

    fun startScheduler(): Boolean {
        val _ptr = snapshotPtr()
        if (_ptr != 0L) {
            try {
                return nativeStartScheduler(_ptr)
            } catch (e: Throwable) {
                Log.e("NativeBridge", "startScheduler failed: ${e.javaClass.simpleName}: ${e.message}")
            }
        }
        return false
    }

    fun stopScheduler() {
        try {
            nativeStopScheduler()
        } catch (e: Throwable) {
            Log.e("NativeBridge", "stopScheduler failed: ${e.javaClass.simpleName}: ${e.message}")
        }
    }
}