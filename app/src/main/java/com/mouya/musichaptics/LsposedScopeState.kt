package com.mouya.musichaptics

import android.app.Application
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper

object LsposedScopeState {
    private const val TAG = "LsposedScopeState"

    enum class Source { SERVICE, LSPOSED_DB, UNAVAILABLE }

    val packages = mutableStateOf<List<String>?>(null)
    val source = mutableStateOf(Source.UNAVAILABLE)
    val error = mutableStateOf<String?>(null)

    fun isFramework(packageName: String): Boolean =
        packageName == "system" || packageName == "android"

    @Volatile private var refreshing = false

    /** Read the active LSPosed scope. Call from a worker thread. */
    fun refreshFromRoot(app: Application) {
        if (refreshing || source.value == Source.SERVICE) return
        refreshing = true
        try {
            val scope = LspScopeReader.read(app)
            if (scope != null) {
                packages.value = scope.distinct().sorted()
                source.value = Source.LSPOSED_DB
                LspScopeReader.cacheScope(scope)
                error.value = null
            } else if (source.value != Source.SERVICE) {
                packages.value = null
                source.value = Source.UNAVAILABLE
                error.value = LspScopeReader.lastError ?: "Unknown LSPosed scope error"
            }
        } finally {
            refreshing = false
        }
    }
}

class MusicHapticsApplication : Application(), XposedServiceHelper.OnServiceListener {
    override fun onCreate() {
        super.onCreate()
        try {
            XposedServiceHelper.registerListener(this)
        } catch (e: Exception) {
            Log.w("MusicHapticsApplication", "XposedServiceHelper unavailable: ${e.message}")
        }
    }

    override fun onServiceBind(service: XposedService) {
        val scope = try { service.scope?.toList()?.distinct()?.sorted() } catch (e: Exception) {
            Log.w("MusicHapticsApplication", "Could not read LSPosed service scope: ${e.message}")
            null
        }
        if (scope != null) {
            LsposedScopeState.packages.value = scope
            LsposedScopeState.source.value = LsposedScopeState.Source.SERVICE
            LspScopeReader.cacheScope(scope)
            LsposedScopeState.error.value = null
            Log.i("MusicHapticsApplication", "Service API connected; ${scope.size} scoped packages.")
        }
    }

    override fun onServiceDied(service: XposedService) {
        LsposedScopeState.source.value = LsposedScopeState.Source.UNAVAILABLE
        LsposedScopeState.packages.value = null
        LsposedScopeState.error.value = "LSPosed service disconnected; refresh to retry the database fallback"
        LspScopeReader.invalidateCache()
    }
}