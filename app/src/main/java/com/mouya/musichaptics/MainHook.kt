package com.mouya.musichaptics

import android.util.Log
import com.mouya.musichaptics.hook.HookCoordinator
import com.mouya.musichaptics.phira.PhiraController
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam

class MainHook : IXposedHookLoadPackage {
    companion object {
        private const val TAG = "MusicHapticsX-Hook"
        private const val MODULE_PACKAGE = "com.mouya.musichaptics"
        private const val PHIRA_PACKAGE = "org.flos.phira"
        private val BLOCKED = setOf("android", "com.android.systemui", "com.android.phone")
    }

    override fun handleLoadPackage(lpparam: LoadPackageParam) {
        val pkg = lpparam.packageName ?: return
        if (pkg.isBlank() || pkg in BLOCKED || pkg == MODULE_PACKAGE) return
        val loader = lpparam.classLoader ?: return
        val processName = lpparam.processName?.takeIf { it.isNotBlank() } ?: pkg

        // LSPosed scope is the only application-level injection filter. Each process
        // receives its own coordinator and reads its own scoped configuration.
        val coordinator = HookCoordinator(
            contextProvider = { null },
            targetPackage = pkg,
            targetProcess = processName
        )
        coordinator.install(lpparam)
        Log.i(TAG, "HookCoordinator installed for $pkg/$processName")

        if (isPhira(pkg)) {
            installPhiraController(loader, coordinator, processName)
        }
    }

    /** Phira forks and mirrors may use a different package id. */
    private fun isPhira(pkg: String): Boolean =
        pkg == PHIRA_PACKAGE || pkg.contains("phira", ignoreCase = true)

    private fun installPhiraController(classLoader: ClassLoader, coordinator: HookCoordinator, processName: String) {
        val started = java.util.concurrent.atomic.AtomicBoolean(false)
        runCatching {
            val applicationClass = XposedHelpers.findClass("android.app.Application", classLoader)
            XposedBridge.hookAllMethods(applicationClass, "attach", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    if (!started.compareAndSet(false, true)) return
                    Thread({
                        runCatching {
                            val application = param.thisObject as? android.content.Context
                                ?: return@runCatching
                            val appContext = application.applicationContext ?: application
                            var attempts = 0
                            var activeEngine: HapticEngine? = null
                            while (activeEngine == null && !Thread.currentThread().isInterrupted) {
                                activeEngine = coordinator.engine()
                                if (activeEngine == null) {
                                    attempts++
                                    if (attempts % 20 == 0) {
                                        Log.w(TAG, "[Phira] waiting for HapticEngine in $processName (attempt=$attempts)")
                                    }
                                    Thread.sleep(500L)
                                }
                            }
                            val readyEngine = activeEngine ?: return@runCatching
                            PhiraController(appContext, readyEngine).start()
                            Log.i(TAG, "[Phira] controller active in $processName after attempts=$attempts")
                        }.onFailure { Log.w(TAG, "[Phira] controller init failed: ${it.message}") }
                    }, "MusicHapticsX-Phira").apply {
                        isDaemon = true
                        start()
                    }
                }
            })
        }.onFailure {
            Log.w(TAG, "[Phira] Application.attach hook failed: ${it.message}")
        }
    }
}