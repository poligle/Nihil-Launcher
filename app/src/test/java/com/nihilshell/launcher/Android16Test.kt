package com.nihilshell.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** What targeting Android 16 asks: back only through callbacks, and no orientation forced but the deck's. */
class Android16Test {
    private val android = "http://schemas.android.com/apk/res/android"

    private fun file(path: String): File =
        listOf(File(path), File("app", path)).firstOrNull { it.exists() } ?: throw AssertionError("no $path from " + File("").absolutePath)

    private val manifest by lazy {
        DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder()
            .parse(file("src/main/AndroidManifest.xml"))
    }

    private fun activities(): List<Element> {
        val nodes = manifest.getElementsByTagName("activity")
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun activity(name: String): Element = activities().first { it.getAttributeNS(android, "name") == name }

    @Test
    fun backComesOnlyThroughCallbacks() {
        val application = manifest.getElementsByTagName("application").item(0) as Element
        assertEquals("true", application.getAttributeNS(android, "enableOnBackInvokedCallback"))
        val sources = file("src/main/java").walk().filter { it.extension == "kt" }.toList()
        assertTrue(sources.isNotEmpty())
        for (source in sources) {
            val text = source.readText()
            if ("override fun onBackPressed" in text) {
                assertTrue("${source.name} handles back on Android 13 and later too", "registerOnBackInvokedCallback" in text)
            }
        }
    }

    @Test
    fun onlyTheDeckKeepsAnOrientation() {
        val fixed = activities().filter { it.getAttributeNS(android, "screenOrientation") !in setOf("", "user", "unspecified", "fullUser") }
        assertEquals(listOf(".DeckActivity"), fixed.map { it.getAttributeNS(android, "name") })
    }

    @Test
    fun thePairingCameraStaysOpenWhenTurned() {
        val changes = activity(".DeckScanActivity").getAttributeNS(android, "configChanges").split('|')
        assertTrue(changes.containsAll(listOf("orientation", "screenSize", "screenLayout", "smallestScreenSize")))
    }
}
