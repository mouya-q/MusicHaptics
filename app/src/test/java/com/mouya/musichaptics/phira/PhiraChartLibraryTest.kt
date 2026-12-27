package com.mouya.musichaptics.phira

import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhiraChartLibraryTest {
    @Test
    fun readsDownloadedZipWithSingleRootDirectory() {
        val root = createTempDir(prefix = "phira-library-")
        try {
            val archive = File(root, "12345")
            writeArchive(
                archive,
                mapOf(
                    "12345/" to "",
                    "12345/info.yml" to "name: Archive Chart\nchart: chart.json\noffset: 0.125\nmusic: song.ogg\n",
                    "12345/chart.json" to """{"BPMList":[],"META":{},"judgeLineList":[]}"""
                )
            )

            val entry = PhiraChartLibrary.entryOf(archive, File(root, "cache"))

            assertNotNull(entry)
            assertEquals("Archive Chart", entry!!.name)
            assertEquals(125.0, entry.infoOffsetMs, 0.001)
            assertTrue(entry.chartFile.isFile)
            assertTrue(entry.chartFile.readText().contains("BPMList"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun readsLegacyInfoText() {
        val info = PhiraChartLibrary.parseInfo(
            "txt",
            "#\nName: Legacy Chart\nChart: chart.pec\nOffset: 0.25\n"
        )

        assertEquals("Legacy Chart", info["name"])
        assertEquals("chart.pec", info["chart"])
        assertEquals(250.0, info["offset"]!!.toDouble() * 1000.0, 0.001)
    }

    private fun writeArchive(file: File, entries: Map<String, String>) {
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                if (content.isNotEmpty()) zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
    }
}
