package com.oriondev.moneywallet.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

import java.io.File

import javax.xml.parsers.DocumentBuilderFactory

class IconDiscColorsTest {

    companion object {

        private const val ICON_PREFIX = "ic_icon_"
        private const val DISC_COLOR_PREFIX = "icon_disc_"
        private const val DISC_ARC = "a63.333,63.333"
    }

    @Test
    fun everyIconHasItsDiscColor() {
        val entries = readEntries()
        val discs = readDiscColors()
        assertEquals("ic_icon_ drawables", 258, discs.size)
        for ((name, fill) in discs) {
            val entry = entries[DISC_COLOR_PREFIX + name]
            assertNotNull("no disc color for $name", entry)
            assertTrue("$name: entry $entry, drawable $fill", fill.equals(entry, ignoreCase = true))
        }
    }

    @Test
    fun everyDiscColorHasAnIcon() {
        val discs = readDiscColors()
        val orphans = readEntries().keys.filter { !discs.containsKey(it.removePrefix(DISC_COLOR_PREFIX)) }
        assertTrue("disc colors without a drawable: $orphans", orphans.isEmpty())
    }

    private fun readEntries(): Map<String, String> {
        val file = File("src/main/res/values/icon_disc_colors.xml")
        assertTrue("values file not found", file.isFile)
        val colors = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("color")
        val entries = LinkedHashMap<String, String>()
        for (i in 0 until colors.length) {
            val color = colors.item(i) as Element
            assertTrue("duplicate " + color.getAttribute("name"), entries.put(color.getAttribute("name"), color.textContent.trim()) == null)
        }
        return entries
    }

    private fun readDiscColors(): Map<String, String> {
        val drawables = File("src/main/res/drawable").listFiles()
        assertTrue("drawable folder not found", drawables != null && drawables.size > 0)
        val discs = LinkedHashMap<String, String>()
        for (file in drawables!!) {
            if (!file.name.startsWith(ICON_PREFIX) || !file.name.endsWith(".xml")) {
                continue
            }
            val paths = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("path")
            val fills = ArrayList<String>()
            for (i in 0 until paths.length) {
                val path = paths.item(i) as Element
                if (path.getAttribute("android:pathData").contains(DISC_ARC)) {
                    fills.add(path.getAttribute("android:fillColor"))
                }
            }
            assertEquals(file.name + " discs", 1, fills.size)
            discs[file.name.removeSuffix(".xml")] = fills[0]
        }
        return discs
    }
}
