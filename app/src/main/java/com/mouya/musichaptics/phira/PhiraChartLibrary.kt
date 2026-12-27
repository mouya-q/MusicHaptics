package com.mouya.musichaptics.phira

import android.content.Context
import android.os.FileObserver
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

object PhiraChartLibrary {
    private const val TAG = "PhiraChartLibrary"
    private const val MAX_CHART_BYTES = 48L * 1024L * 1024L
    const val PACKAGE = "org.flos.phira"
    const val DEFAULT_ROOT = "/data/user/0/$PACKAGE/files/data"

    data class Entry(
        val id: String,
        val dir: File,
        val chartFile: File,
        val musicFile: File?,
        val name: String,
        val infoOffsetMs: Double,
    )

    private val latestOpenedSource = java.util.concurrent.atomic.AtomicReference<File?>(null)
    private val observers = CopyOnWriteArrayList<FileObserver>()
    private val observedDirectories = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var waitingForFoldersLogged = false

    private fun rootCandidates(context: Context): List<File> {
        val external = context.getExternalFilesDir(null)
        return listOfNotNull(
            File(context.filesDir, "data"),
            context.filesDir,
            external?.let { File(it, "data") },
            external,
            File(context.applicationInfo.dataDir, "files/data"),
            File(context.applicationInfo.dataDir, "data")
        ).distinctBy { it.absolutePath }
    }

    fun rootFor(context: Context): String =
        rootCandidates(context).firstOrNull { File(it, "charts").isDirectory }?.absolutePath
            ?: rootCandidates(context).first().absolutePath

    fun cacheFor(context: Context): File =
        File(context.cacheDir, "phira-chart-cache")

    fun startWatching(context: Context) {
        stopWatching()
        refreshWatching(context)
    }

    fun refreshWatching(context: Context) {
        val candidates = rootCandidates(context)
        val chartRoots = candidates.map { File(it, "charts") }
        val roots = chartRoots.flatMap { chartsRoot ->
            val download = File(chartsRoot, "download")
            val custom = File(chartsRoot, "custom")
            listOf(download, custom) + custom.listFiles()?.filter { it.isDirectory }.orEmpty()
        }
        val additions = roots.filter { it.isDirectory }
            .distinctBy { it.absolutePath }
            .filter { observedDirectories.add(it.absolutePath) }

        additions.forEach { watchedDir ->
            val observer = object : FileObserver(watchedDir.absolutePath, FileObserver.OPEN) {
                override fun onEvent(event: Int, path: String?) {
                    if ((event and FileObserver.OPEN) == 0 || path.isNullOrBlank()) return
                    val opened = File(watchedDir, path)
                    val candidate = when {
                        opened.name.equals("info.yml", true) ||
                            opened.name.equals("info.txt", true) ||
                            opened.name.equals("info.csv", true) -> opened.parentFile
                        opened.extension.equals("json", true) ||
                            opened.extension.equals("pec", true) -> opened.parentFile
                        else -> opened
                    } ?: return
                    if (candidate.exists()) {
                        latestOpenedSource.set(candidate)
                        Log.i(TAG, "Phira chart source opened: " + candidate.absolutePath)
                    }
                }
            }
            runCatching { observer.startWatching() }
                .onSuccess { observers += observer }
                .onFailure { observedDirectories.remove(watchedDir.absolutePath) }
        }

        if (additions.isNotEmpty()) {
            waitingForFoldersLogged = false
            Log.i(TAG, "Watching Phira chart folders: " + additions.joinToString { it.absolutePath })
        } else if (observers.isEmpty() && !waitingForFoldersLogged) {
            waitingForFoldersLogged = true
            Log.w(TAG, "Waiting for Phira chart folders under " + candidates.joinToString { it.absolutePath })
        }
    }

    fun stopWatching() {
        observers.forEach { runCatching { it.stopWatching() } }
        observers.clear()
        observedDirectories.clear()
        waitingForFoldersLogged = false
        latestOpenedSource.set(null)
    }

    fun scan(root: String = DEFAULT_ROOT, cacheRoot: File = File(root, ".mhx-chart-cache")): List<Entry> {
        val charts = File(root, "charts")
        return listOf(File(charts, "download"), File(charts, "custom"))
            .flatMap { dir -> dir.listFiles()?.toList().orEmpty() }
            .mapNotNull { entryOf(it, cacheRoot) }
            .distinctBy { it.id }
    }

    fun entryOf(source: File, cacheRoot: File = File(source.parentFile ?: source, ".mhx-chart-cache")): Entry? {
        if (!source.exists()) return null
        return if (source.isDirectory) entryOfDirectory(source) else entryOfArchive(source, cacheRoot)
    }

    fun detectActiveChartDir(): File? {
        latestOpenedSource.get()?.takeIf { it.exists() }?.let { return it }

        val fds = File("/proc/self/fd").listFiles() ?: return null
        for (fd in fds) {
            val target = runCatching { fd.canonicalPath }.getOrNull() ?: continue
            val marker = listOf("/charts/download/", "/charts/custom/")
                .firstOrNull { target.contains(it) } ?: continue
            val index = target.indexOf(marker)
            val relative = target.substring(index + marker.length)
            val chartId = relative.substringBefore('/')
            if (chartId.isBlank()) continue
            return File(target.substring(0, index + marker.length) + chartId)
        }
        return null
    }

    private fun entryOfDirectory(dir: File): Entry? {
        val info = readDirectoryInfo(dir)
        val chart = info["chart"]?.let { File(dir, it) }?.takeIf { it.isFile }
            ?: dir.listFiles()?.firstOrNull {
                it.isFile && (it.extension.equals("json", true) || it.extension.equals("pec", true))
            }
            ?: return null
        val music = info["music"]?.let { File(dir, it) }?.takeIf { it.isFile }
        return Entry(
            id = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath),
            dir = dir,
            chartFile = chart,
            musicFile = music,
            name = info["name"] ?: dir.name,
            infoOffsetMs = offsetMs(info["offset"])
        )
    }

    private fun entryOfArchive(source: File, cacheRoot: File): Entry? {
        return try {
            ZipFile(source).use { zip ->
                val entries = zip.entries().asSequence().filterNot { it.isDirectory }.toList()
                if (entries.isEmpty()) return null

                val root = archiveRoot(zip)
                val infoEntry = zip.getEntry(root + "info.yml")
                    ?: zip.getEntry(root + "info.txt")
                    ?: zip.getEntry(root + "info.csv")
                val info = if (infoEntry != null) {
                    zip.getInputStream(infoEntry).use { input ->
                        val bytes = input.readBytes()
                        parseInfo(infoEntry.name.substringAfterLast('.'), bytes.toString(Charsets.UTF_8))
                    }
                } else {
                    emptyMap()
                }

                val chartName = info["chart"]?.replace('\\', '/')?.trimStart('/')
                val chartEntry = chartName?.let { zip.getEntry(root + it) }
                    ?: entries.firstOrNull { entry ->
                        entry.name.startsWith(root) &&
                            (entry.name.substringAfterLast('/').endsWith(".json", true) ||
                                entry.name.substringAfterLast('/').endsWith(".pec", true))
                    }
                    ?: return null

                val extractedChart = extractChart(zip, chartEntry, source, cacheRoot) ?: return null
                Entry(
                    id = runCatching { source.canonicalPath }.getOrDefault(source.absolutePath),
                    dir = source.parentFile ?: source,
                    chartFile = extractedChart,
                    musicFile = null,
                    name = info["name"]?.takeIf { it.isNotBlank() } ?: source.nameWithoutExtension,
                    infoOffsetMs = offsetMs(info["offset"])
                )
            }
        } catch (error: Throwable) {
            Log.w(TAG, "Chart archive rejected: " + source.name + ": " + error.message)
            null
        }
    }

    private fun archiveRoot(zip: ZipFile): String {
        val roots = zip.entries().asSequence()
            .map { it.name }
            .filter { it.endsWith("/") && !it.dropLast(1).contains('/') }
            .distinct()
            .toList()
        return roots.singleOrNull().orEmpty()
    }

    private fun extractChart(zip: ZipFile, entry: ZipEntry, source: File, cacheRoot: File): File? {
        if (entry.size > MAX_CHART_BYTES) {
            Log.w(TAG, "Chart entry too large: " + entry.size)
            return null
        }
        val extension = entry.name.substringAfterLast('.', "json").lowercase()
            .takeIf { it == "json" || it == "pec" } ?: return null
        cacheRoot.mkdirs()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest((source.absolutePath + "|" + entry.name).toByteArray())
            .joinToString("") { "%02x".format(it) }
        val target = File(cacheRoot, digest + "." + extension)
        if (target.isFile && target.length() > 0L) return target
        val temporary = File(cacheRoot, digest + ".part")
        var total = 0L
        zip.getInputStream(entry).use { input ->
            FileOutputStream(temporary).use { output ->
                val buffer = ByteArray(32 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_CHART_BYTES) {
                        temporary.delete()
                        return null
                    }
                    output.write(buffer, 0, count)
                }
                output.fd.sync()
            }
        }
        if (total == 0L || !temporary.renameTo(target)) {
            temporary.delete()
            return null
        }
        return target
    }

    private fun readDirectoryInfo(dir: File): Map<String, String> {
        val yaml = File(dir, "info.yml")
        if (yaml.isFile) return parseInfo("yml", runCatching { yaml.readText() }.getOrDefault(""))
        val txt = File(dir, "info.txt")
        if (txt.isFile) return parseInfo("txt", runCatching { txt.readText() }.getOrDefault(""))
        return emptyMap()
    }

    internal fun parseInfo(format: String, text: String): Map<String, String> {
        val values = LinkedHashMap<String, String>()
        when (format.lowercase()) {
            "txt" -> text.lineSequence().forEach { line ->
                val value = line.trim()
                val index = value.indexOf(": ")
                if (index > 0 && !value.startsWith("#")) {
                    values[value.substring(0, index).trim().lowercase()] =
                        value.substring(index + 2).trim().trim('"', '\'')
                }
            }
            "csv" -> {
                val lines = text.lineSequence().filter { it.isNotBlank() }.toList()
                if (lines.size >= 2) {
                    val keys = splitCsv(lines.first())
                    val fields = splitCsv(lines.last())
                    keys.zip(fields).forEach { (key, value) ->
                        values[key.trim().lowercase()] = value.trim().trim('"')
                    }
                }
            }
            else -> text.lineSequence().forEach { line ->
                if (line.isBlank() || line[0].isWhitespace() || line.trimStart().startsWith("#")) return@forEach
                val index = line.indexOf(':')
                if (index <= 0) return@forEach
                val key = line.substring(0, index).trim().lowercase()
                val value = line.substring(index + 1).trim().trim('"', '\'')
                if (value.isNotBlank() && value != "null" && value != "|" && value != "|-") {
                    values[key] = value
                }
            }
        }
        return values
    }

    private fun splitCsv(line: String): List<String> {
        val output = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                char == '"' && quoted && index + 1 < line.length && line[index + 1] == '"' -> {
                    cell.append('"')
                    index++
                }
                char == '"' -> quoted = !quoted
                char == ',' && !quoted -> {
                    output += cell.toString()
                    cell.setLength(0)
                }
                else -> cell.append(char)
            }
            index++
        }
        output += cell.toString()
        return output
    }

    private fun offsetMs(value: String?): Double =
        (value?.toDoubleOrNull() ?: 0.0).let { seconds ->
            if (seconds.isFinite()) seconds * 1000.0 else 0.0
        }
}
