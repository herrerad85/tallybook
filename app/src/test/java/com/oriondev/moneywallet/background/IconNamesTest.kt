package com.oriondev.moneywallet.background

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.model.VectorIcon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.w3c.dom.Element

import java.io.File

import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
class IconNamesTest {

    companion object {

        private const val ICON_PREFIX = "ic_icon_"
        private const val NAME_PREFIX = "icon_name_"
    }

    @Test
    fun everyIconHasItsName() {
        val icons = readIconKeys()
        val names = readNames()
        assertEquals("ic_icon_ drawables", 458, icons.size)
        for (key in icons) {
            val name = names[key]
            assertNotNull("no icon_name_ string for $key", name)
            assertFalse("blank name for $key", name!!.isBlank())
        }
    }

    @Test
    fun everyNameHasAnIcon() {
        val icons = readIconKeys()
        val orphans = readNames().keys.filter { !icons.contains(it) }
        assertTrue("icon_name_ strings without a drawable: $orphans", orphans.isEmpty())
    }

    @Test
    fun theLoaderGivesEveryIconItsName() {
        val names = readNames()
        val groups = IconGroupLoader(ApplicationProvider.getApplicationContext()).loadInBackground()
        var loaded = 0
        for (group in groups!!) {
            for (i in 0 until group.size()) {
                val key = (group.getGroupIcons()[i] as VectorIcon).getResourceName()!!.removePrefix(ICON_PREFIX)
                assertEquals(key, names[key], group.getIconName(i))
                loaded++
            }
        }
        assertEquals(458, loaded)
    }

    private fun readIconKeys(): Set<String> {
        val drawables = File("src/main/res/drawable").listFiles()
        assertTrue("drawable folder not found", drawables != null && drawables.size > 0)
        return drawables!!.map { it.name }
                .filter { it.startsWith(ICON_PREFIX) && it.endsWith(".xml") }
                .map { it.removePrefix(ICON_PREFIX).removeSuffix(".xml") }
                .toSet()
    }

    private fun readNames(): Map<String, String> {
        val file = File("src/main/res/values/strings.xml")
        assertTrue("values file not found", file.isFile)
        val strings = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
        val names = LinkedHashMap<String, String>()
        for (i in 0 until strings.length) {
            val string = strings.item(i) as Element
            val name = string.getAttribute("name")
            if (name.startsWith(NAME_PREFIX)) {
                assertTrue("duplicate $name", names.put(name.removePrefix(NAME_PREFIX), string.textContent.trim().removeSurrounding("\"")) == null)
            }
        }
        return names
    }
}
