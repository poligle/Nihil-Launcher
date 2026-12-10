package com.nihilshell.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier
import javax.xml.parsers.DocumentBuilderFactory

/**
 * What R8 must not take from the release: each component the manifest names is a class of its
 * kind (AAPT2 keeps those by name), and what proguard-rules.pro keeps is there as it says.
 */
class ReleaseTest {
    private fun file(path: String): File =
        listOf(File(path), File("app", path)).firstOrNull { it.isFile } ?: throw AssertionError("no $path from " + File("").absolutePath)

    private fun load(name: String): Class<*> = Class.forName(name, false, javaClass.classLoader)

    @Test
    fun everyComponentInTheManifestIsAClassOfItsKind() {
        val document = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder()
            .parse(file("src/main/AndroidManifest.xml"))
        val android = "http://schemas.android.com/apk/res/android"
        val kinds = mapOf(
            "activity" to "android.app.Activity",
            "service" to "android.app.Service",
            "provider" to "android.content.ContentProvider",
            "receiver" to "android.content.BroadcastReceiver",
        )
        var seen = 0
        for ((tag, base) in kinds) {
            val nodes = document.getElementsByTagName(tag)
            for (i in 0 until nodes.length) {
                val name = (nodes.item(i) as org.w3c.dom.Element).getAttributeNS(android, "name")
                val full = if (name.startsWith(".")) "com.nihilshell.launcher$name" else name
                assertTrue("$full is a $base", load(base).isAssignableFrom(load(full)))
                seen++
            }
        }
        assertTrue(seen >= 10)
    }

    @Test
    fun whatTheRulesKeepIsThere() {
        val rules = file("proguard-rules.pro").readText()
        val keep = Regex("""-keep class (\S+) \{([^}]*)\}""").findAll(rules).toList()
        assertTrue(keep.isNotEmpty())
        for (rule in keep) {
            val owner = load(rule.groupValues[1])
            for (member in rule.groupValues[2].lines().map { it.trim().removeSuffix(";") }.filter { it.isNotEmpty() }) {
                val words = member.split(Regex("\\s+"))
                val field = owner.getField(words.last())
                assertEquals(member, words.dropLast(1).last(), field.type.name)
                assertEquals(member, "static" in words, Modifier.isStatic(field.modifiers))
            }
        }
    }
}
