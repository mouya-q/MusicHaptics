package com.mouya.musichaptics

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.SystemClock
import android.util.Log
import java.io.File
import java.util.concurrent.TimeUnit

/** Reads the active package scope from the LSPosed database. */
object LspScopeReader {
    private const val TAG = "LspScopeReader"
    private const val DB_NAME = "modules_config.db"
    private const val CACHE_TTL_MS = 10_000L
    private val DB_DIRS = listOf("/data/adb/lspd/config", "/data/adb/lspd")

    @Volatile private var cachedPackages: Set<String>? = null
    @Volatile private var cachedAtMs = 0L

    @Volatile
    var lastError: String? = null
        private set

    internal fun buildCopyScript(destinationPath: String): String {
        val destinationFile = shellQuote(File(destinationPath, DB_NAME).absolutePath)
        val directories = DB_DIRS.joinToString(" ")
        return """
            set -eu
            source_dir=''
            for candidate in $directories; do
                if [ -s "${'$'}candidate/$DB_NAME" ]; then
                    source_dir="${'$'}candidate"
                    break
                fi
            done
            if [ -z "${'$'}source_dir" ]; then
                echo "LSPosed database not found" >&2
                exit 20
            fi
            for suffix in '' '-wal' '-shm'; do
                source_file="${'$'}source_dir/$DB_NAME${'$'}suffix"
                target_file=$destinationFile${'$'}suffix
                if [ -f "${'$'}source_file" ]; then
                    cat "${'$'}source_file" > "${'$'}target_file"
                    chmod 666 "${'$'}target_file"
                fi
            done
            [ -s $destinationFile ]
        """.trimIndent()
    }

    private fun shellQuote(value: String): String =
        "'" + value.replace("'", "'\\''") + "'"

    /** Returns null when the database cannot be read. */
    fun contains(context: Context, packageName: String): Boolean? {
        val now = SystemClock.elapsedRealtime()
        val snapshot = cachedPackages
        if (snapshot != null && now - cachedAtMs < CACHE_TTL_MS) return packageName in snapshot
        synchronized(this) {
            val current = cachedPackages
            val currentTime = SystemClock.elapsedRealtime()
            if (current != null && currentTime - cachedAtMs < CACHE_TTL_MS) {
                return packageName in current
            }
            val names = read(context) ?: return null
            cachedPackages = names.toSet()
            cachedAtMs = currentTime
            return packageName in names
        }
    }

    fun cacheScope(packages: Collection<String>) {
        synchronized(this) {
            cachedPackages = packages.toSet()
            cachedAtMs = SystemClock.elapsedRealtime()
            lastError = null
        }
    }

    fun invalidateCache() {
        synchronized(this) {
            cachedPackages = null
            cachedAtMs = 0L
        }
    }

    /** Returns the packages selected for this module. */
    fun read(context: Context): List<String>? {
        val work = File(context.cacheDir, "lspd").apply { mkdirs() }
        lastError = null
        try {
            work.listFiles()?.forEach { it.delete() }

            val process = ProcessBuilder("su", "-c", buildCopyScript(work.absolutePath))
                .redirectErrorStream(true)
                .start()

            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return fail("Root database copy timed out")
            }

            val commandOutput = process.inputStream.bufferedReader().use { it.readText().trim() }
            if (process.exitValue() != 0) {
                val detail = commandOutput.take(180).ifBlank { "exit ${process.exitValue()}" }
                return fail("Root database copy failed: $detail")
            }

            val db = File(work, DB_NAME)
            if (!db.isFile || db.length() == 0L) {
                return fail("LSPosed database was not copied")
            }

            SQLiteDatabase.openDatabase(
                db.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            ).use { database ->
                val enabled = database.rawQuery(
                    "SELECT enabled FROM modules WHERE module_pkg_name = ?",
                    arrayOf(context.packageName)
                ).use { cursor ->
                    if (cursor.moveToFirst()) cursor.getInt(0) != 0 else null
                }

                if (enabled == null) {
                    return fail("This package is not registered as an LSPosed module")
                }
                if (!enabled) {
                    return fail("LSPosed reports this module as disabled")
                }

                val names = LinkedHashSet<String>()
                database.rawQuery(
                    "SELECT DISTINCT s.app_pkg_name FROM scope s " +
                        "JOIN modules m ON s.mid = m.mid WHERE m.module_pkg_name = ?",
                    arrayOf(context.packageName)
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        cursor.getString(0)?.trim()?.takeIf { it.isNotEmpty() }?.let(names::add)
                    }
                }
                Log.i(TAG, "Read ${names.size} LSPosed scope entries")
                return names.toList()
            }
        } catch (error: Throwable) {
            return fail("LSPosed scope read failed: ${error.javaClass.simpleName}: ${error.message ?: "unknown error"}")
        } finally {
            runCatching { work.listFiles()?.forEach { it.delete() } }
        }
    }

    private fun fail(message: String): List<String>? {
        lastError = message
        Log.w(TAG, message)
        return null
    }
}
