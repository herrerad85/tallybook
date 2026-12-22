package com.oriondev.moneywallet.background

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.util.Xml

import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.ChangeLog
import com.oriondev.moneywallet.storage.preference.PreferenceManager

import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.xmlpull.v1.XmlPullParser

import java.io.StringReader
import java.lang.reflect.Proxy
import java.util.Locale
import java.util.TimeZone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class ChangeLogLoaderTest {

    companion object {

        private const val CHANGE_LOG = """<changelog>
                <version versionName="4" versionDate="Dec 16, 2026"><change>d</change></version>
                <version versionName="3" versionDate="Aug 01, 2026"><change>c</change></version>
                <version versionName="2" versionDate="Dec 2, 2026"><change>b</change></version>
                <version versionName="1" versionDate="Next week"><change>a</change></version>
                </changelog>"""
    }

    private val systemTimeZone: TimeZone = TimeZone.getDefault()

    private val systemLocale: Locale = Locale.getDefault()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PreferenceManager.initialize(context)
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tehran"))
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(systemTimeZone)
        Locale.setDefault(systemLocale)
    }

    @Test
    fun gregorianVersionDatesAreTheTextInTheFile() {
        assertEquals(listOf("Dec 16, 2026", "Aug 01, 2026", "Dec 2, 2026", "Next week"),
                versionDates(contextWith(CHANGE_LOG)))
        assertTrue(versionDates(context).contains("Aug 01, 2026"))
    }

    @Test
    fun jalaliVersionDatesAreConverted() {
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        assertEquals(listOf("25 Azar 1405", "10 Mordad 1405", "11 Azar 1405", "Next week"),
                versionDates(contextWith(CHANGE_LOG)))
    }

    @Test
    fun everyShippedVersionDateIsConverted() {
        val shipped = versionDates(context)
        PreferenceManager.setCurrentCalendar(PreferenceManager.CALENDAR_JALALI)
        val converted = versionDates(context)
        assertEquals(shipped.size, converted.size)
        for ((text, date) in shipped.zip(converted)) {
            assertTrue("$text $date", Regex("\\d{2} [A-Z][a-z]+ 1[34]\\d{2}").matches(date!!))
        }
    }

    private fun versionDates(context: Context): List<String?> {
        return ChangeLogLoader(context).loadInBackground()!!
                .filter { it.getType() == ChangeLog.TYPE_HEADER }
                .map { it.getVersionDate() }
    }

    private fun contextWith(changeLog: String): Context {
        val resources = context.resources
        return object : ContextWrapper(context) {

            override fun getApplicationContext(): Context {
                return this
            }

            override fun getResources(): Resources {
                @Suppress("DEPRECATION")
                return object : Resources(resources.assets, resources.displayMetrics, resources.configuration) {

                    override fun getXml(id: Int): XmlResourceParser {
                        assertEquals(R.xml.changelog, id)
                        return parser(changeLog)
                    }
                }
            }
        }
    }

    private fun parser(text: String): XmlResourceParser {
        val parser: XmlPullParser = Xml.newPullParser()
        parser.setInput(StringReader(text))
        return Proxy.newProxyInstance(XmlResourceParser::class.java.classLoader,
                arrayOf(XmlResourceParser::class.java)) { _, method, arguments ->
            XmlPullParser::class.java.getMethod(method.name, *method.parameterTypes)
                    .invoke(parser, *(arguments ?: emptyArray()))
        } as XmlResourceParser
    }
}
