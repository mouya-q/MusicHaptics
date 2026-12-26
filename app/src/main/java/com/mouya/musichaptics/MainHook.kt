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
                            val appContext = (param.thisObject as? android.content.Context)?.applicationContext
                                ?: return@runCatching
                            var engine = coordinator.engine()
                            for (attempt in 0 until 10) {
                                if (engine != null) break
                                Thread.sleep(100L)
                                engine = coordinator.engine()
                            }
                            val activeEngine = engine ?: return@runCatching
                            PhiraController(appContext, activeEngine).start()
                            Log.i(TAG, "[Phira] controller active in $processName")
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