package com.oriondev.moneywallet.ui.drawable

import org.junit.BeforeClass
import org.junit.Test

import java.io.File
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.ArrayList

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail

/**
 * Reads the shipped asset and the drawable folder straight from the module, so a grid that goes
 * missing or out of shape fails here and not as a classic icon or a crash on a phone.
 */
class DotMatrixGridsTest {

    companion object {

        private lateinit var sGrids: Map<String, IntArray>
        private lateinit var sLines: List<String>

        @BeforeClass
        @JvmStatic
        @Throws(IOException::class)
        fun readAsset() {
            val asset = File("src/main/assets", DotMatrixDrawable.ASSET)
            Files.newBufferedReader(asset.toPath(), StandardCharsets.UTF_8).use { reader ->
                sGrids = DotMatrixDrawable.parse(reader)
            }
            sLines = String(Files.readAllBytes(asset.toPath()), StandardCharsets.UTF_8).split("\n")
        }
    }

    @Test
    fun everyShippedIconHasAGrid() {
        val drawables = File("src/main/res/drawable").listFiles()
        assertTrue("drawable folder not found", drawables != null && drawables.size > 0)
        val missing: MutableList<String> = ArrayList()
        var icons = 0
        for (file in drawables) {
            val name = file.name
            if (!name.startsWith(DotMatrixDrawable.RESOURCE_PREFIX)) {
                continue
            }
            icons++
            val key = name.substring(DotMatrixDrawable.RESOURCE_PREFIX.length, name.lastIndexOf('.'))
            if (!sGrids.containsKey(key)) {
                missing.add(key)
            }
        }
        assertTrue("no ic_icon_ drawables found", icons > 0)
        assertTrue("no grid for " + missing, missing.isEmpty())
    }

    @Test
    fun everyGridHasADrawable() {
        val stale: MutableList<String> = ArrayList()
        for (name in sGrids.keys) {
            if (!File("src/main/res/drawable", DotMatrixDrawable.RESOURCE_PREFIX + name + ".xml").isFile) {
                stale.add(name)
            }
        }
        assertTrue("no drawable for " + stale, stale.isEmpty())
    }

    @Test
    fun theAssetIsANameLineAndSeventeenRowsOfHexCoveragePerGrid() {
        assertEquals("the asset does not end in one line feed", "", sLines.last())
        val lines = sLines.dropLast(1)
        assertEquals("lines", sGrids.size * (DotMatrixDrawable.ICON_GRID + 1), lines.size)
        val row = Regex("[0-9a-f]{34}")
        var i = 0
        while (i < lines.size) {
            val name = lines[i]
            assertTrue("line " + (i + 1) + " is not a grid name: \"" + name + "\"", sGrids.containsKey(name))
            for (r in 1..DotMatrixDrawable.ICON_GRID) {
                if (!lines[i + r].matches(row)) {
                    fail(name + " row " + (r - 1) + " is \"" + lines[i + r] + "\"")
                }
            }
            i += DotMatrixDrawable.ICON_GRID + 1
        }
    }

    @Test
    fun everyGridHasALitCell() {
        val blank: MutableList<String> = ArrayList()
        for (entry in sGrids.entries) {
            if (entry.value.none { it >= 31 }) {
                blank.add(entry.key)
            }
        }
        assertTrue("no lit cell in " + blank, blank.isEmpty())
    }

    @Test
    fun parseGivesEveryCellsCoverageFromItsHex() {
        for (name in arrayOf("abacus", "pos")) {
            val first = sLines.indexOf(name)
            assertTrue("no grid named " + name, first >= 0)
            val levels = sGrids[name] ?: throw AssertionError("parse gave no levels for " + name)
            assertEquals(name, 289, levels.size)
            for (r in 0 until 17) {
                val line = sLines[first + 1 + r]
                for (c in 0 until 17) {
                    val hex = line.substring(2 * c, 2 * c + 2)
                    assertEquals(name + " cell " + r + "," + c, Integer.parseInt(hex, 16), levels[r * 17 + c])
                }
            }
        }
    }
}
