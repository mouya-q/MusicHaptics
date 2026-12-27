package com.mouya.musichaptics.phira

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.mouya.musichaptics.HapticEngine
import com.mouya.musichaptics.LogBroadcaster
import java.io.File
import java.util.concurrent.atomic.AtomicReference

class PhiraController(
    private val context: Context,
    private val engine: HapticEngine,
) {
    companion object {
        private const val TAG = "PhiraController"
        private const val SCAN_INTERVAL_MS = 250L
    }

    private val activeScheduler = AtomicReference<PhiraHapticScheduler?>(null)
    private val playbackClock = PhiraPlaybackClock()
    private val deviceProfile get() = engine.deviceProfile

    @Volatile private var currentEntry: PhiraChartLibrary.Entry? = null
    @Volatile private var schedulerSessionId = 0L
    @Volatile private var scanThread: Thread? = null
    @Volatile private var running = false
    @Volatile private var playbackManager: AudioManager? = null
    @Volatile private var playbackCallback: AudioManager.AudioPlaybackCallback? = null
    @Volatile private var observedPlaying = false

    fun start() {
        if (running) return
        running = true
        PhiraChartLibrary.startWatching(context)
        registerPlaybackObserver()
        scanThread = Thread({ scanLoop() }, "PhiraChartMonitor").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY
            start()
        }
        Log.i(TAG, "PhiraController started; watching chart files and Android playback state")
        LogBroadcaster.sendLog(context, "[Phira] Chart haptics active")
    }

    fun stop() {
        running = false
        val manager = playbackManager
        val callback = playbackCallback
        if (manager != null && callback != null) {
            runCatching { manager.unregisterAudioPlaybackCallback(callback) }
        }
        playbackCallback = null
        playbackManager = null
        PhiraChartLibrary.stopWatching()
        updatePlaybackState(false)
        scanThread?.join(1000)
        scanThread = null
        activeScheduler.getAndSet(null)?.stop()
    }

    private fun registerPlaybackObserver() {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        playbackManager = manager
        val callback = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) {
                val active = hasLocalPlayback(configs)
                Log.i(TAG, "Playback callback: configs=" + configs.size +
                    " local=" + configs.count { readInt(it, "getClientUid") == Process.myUid() } +
                    " chart=" + (PhiraChartLibrary.detectActiveChartDir()?.name ?: "none") +
                    " active=" + active)
                updatePlaybackState(active)
            }
        }
        playbackCallback = callback
        runCatching {
            manager.registerAudioPlaybackCallback(callback, Handler(Looper.getMainLooper()))
            updatePlaybackState(hasLocalPlayback(manager.activePlaybackConfigurations))
        }.onFailure {
            Log.w(TAG, "Audio playback callback unavailable: ${it.message}")
        }
    }

    private fun hasLocalPlayback(configs: List<AudioPlaybackConfiguration>): Boolean {
        val localConfigs = configs.filter { config ->
            val uid = readInt(config, "getClientUid")
            uid != null && uid >= 0 && uid == Process.myUid()
        }
        if (localConfigs.isNotEmpty()) {
            return localConfigs.any { readBoolean(it, "isActive") ?: true }
        }

        // Some Android builds anonymize the client UID even for in-process callbacks.
        // In that case, require both a Phira chart descriptor and a game/media player.
        val relevantUsage = configs.any {
            val usage = runCatching { it.audioAttributes.usage }.getOrDefault(AudioAttributes.USAGE_UNKNOWN)
            usage == AudioAttributes.USAGE_GAME || usage == AudioAttributes.USAGE_MEDIA
        }
        return relevantUsage && PhiraChartLibrary.detectActiveChartDir() != null
    }

    private fun readInt(target: Any, methodName: String): Int? =
        runCatching { target.javaClass.getMethod(methodName).invoke(target) as? Int }.getOrNull()

    private fun readBoolean(target: Any, methodName: String): Boolean? =
        runCatching { target.javaClass.getMethod(methodName).invoke(target) as? Boolean }.getOrNull()

    private fun updatePlaybackState(active: Boolean) {
        if (observedPlaying == active) return
        observedPlaying = active
        playbackClock.setPlaying(active)
        Log.i(TAG, "Phira audio ${if (active) "started/resumed" else "paused/stopped"}")
        LogBroadcaster.sendLog(context, "[Phira] Audio ${if (active) "playing" else "paused"}")
    }

    private fun scanLoop() {
        while (running) {
            try {
                tick()
            } catch (t: Throwable) {
                Log.w(TAG, "scan tick error: ${t.message}")
            }
            try {
                Thread.sleep(SCAN_INTERVAL_MS)
            } catch (_: InterruptedException) {
                running = false
            }
        }
    }

    private fun tick() {
        PhiraChartLibrary.refreshWatching(context)
        val activeDir = PhiraChartLibrary.detectActiveChartDir()
        if (activeDir == null) {
            val old = activeScheduler.getAndSet(null)
            if (old != null) {
                Log.i(TAG, "No active chart file — stopping scheduler (fired=${old.stats.fired})")
                old.stop()
                currentEntry = null
                LogBroadcaster.sendLog(context, "[Phira] Chart stream closed — ${old.stats}")
            }
            return
        }

        val entryId = runCatching { activeDir.canonicalPath }.getOrDefault(activeDir.absolutePath)
        if (entryId == currentEntry?.id) {
            val currentScheduler = activeScheduler.get()
            if (currentScheduler?.isComplete == true &&
                playbackClock.sessionId() > schedulerSessionId
            ) {
                currentEntry?.let(::switchChart)
            }
            return
        }

        val entry = PhiraChartLibrary.entryOf(activeDir, PhiraChartLibrary.cacheFor(context))

        if (entry == null) {
            Log.w(TAG, "No chart metadata for active directory ${activeDir.name}")
            return
        }
        switchChart(entry)
    }

    private fun switchChart(entry: PhiraChartLibrary.Entry) {
        activeScheduler.getAndSet(null)?.stop()
        currentEntry = null

        Log.i(TAG, "Loading chart: ${entry.name} (${entry.chartFile.name})")
        val startedAt = SystemClock.elapsedRealtime()
        val parsed = PhiraChart.parse(entry.chartFile)
        if (parsed == null) {
            Log.w(TAG, "Chart parse failed: ${entry.chartFile.name}")
            LogBroadcaster.sendLog(context, "[Phira] Chart parse failed")
            return
        }

        if (parsed.notes.isEmpty()) {
            Log.w(TAG, "Chart has no playable notes: ${entry.name}")
            return
        }

        val cfg = PhiraHapticTimeline.configFor(deviceProfile)
        val (beats, stats) = PhiraHapticTimeline.compile(parsed.notes, cfg)
        val elapsed = SystemClock.elapsedRealtime() - startedAt
        if (beats.isEmpty()) {
            Log.w(TAG, "No haptic events after chart compilation: ${entry.name}")
            return
        }

        // Re-anchor after parsing so chart compilation time is not counted as music time.
        playbackClock.reset()
        val leadMs = PhiraHapticScheduler.leadMsFor(deviceProfile)
        val position = PhiraHapticScheduler.PositionSource {
            playbackClock.positionMs()?.plus(entry.infoOffsetMs.toLong())
        }
        val emit: (PhiraHapticTimeline.Beat) -> Unit = { beat ->
            val intensity = PhiraHapticTimeline.intensityOf(beat, base = when (beat.event.uppercase()) {
                "KICK" -> 255
                "SNARE" -> 200
                "BODY" -> 180
                "TICK" -> 120
                else -> 160
            })
            engine.emitPhiraBeat(beat.event, intensity)
        }

        val scheduler = PhiraHapticScheduler(
            beats = beats,
            leadMs = leadMs,
            position = position,
            emit = emit
        )
        schedulerSessionId = playbackClock.sessionId()
        currentEntry = entry
        activeScheduler.set(scheduler)
        scheduler.start()

        Log.i(TAG, "Scheduler ready: ${entry.name}, notes=${parsed.notes.size}, events=${beats.size}, took=${elapsed}ms, $stats")
        LogBroadcaster.sendLog(
            context,
            "[Phira] ${entry.name}: ${beats.size} events, lead=${leadMs}ms, gap=${cfg.minGapMs.toInt()}ms"
        )
    }
}