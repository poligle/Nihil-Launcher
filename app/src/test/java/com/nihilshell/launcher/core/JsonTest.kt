package com.nihilshell.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JsonTest {
    @Test
    fun readsWhatItWrites() {
        val v = linkedMapOf(
            "s" to "a \"q\" \\ / \n\t é 😀 \u2028",
            "n" to 12L,
            "d" to 43.0125,
            "b" to true,
            "z" to null,
            "l" to listOf("x", 1L, listOf<Any>()),
            "o" to mapOf<String, Any>(),
        )
        assertEquals(v, Json.parse(Json.write(v)))
        assertEquals("""{"w":2}""", Json.write(mapOf("w" to 2.0)))
    }

    @Test
    fun nullForWhatIsntJson() {
        for (bad in listOf("", "{", "[1,]", "{\"a\":1,}", "01", "1.", "\"\u0001\"", "tru", "{} x", "[" .repeat(100) + "]".repeat(100))) {
            assertNull(bad, Json.parse(bad))
        }
        assertEquals(listOf(1L, -2.5, 1e3), Json.parse(" [1, -2.5, 1e3] "))
        assertEquals("é", Json.parse("\"\\u00e9\""))
    }
}
