package com.nihilshell.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrderTest {
    @Test
    fun aStepStaysInTheList() {
        assertEquals(0, Order.step(1, -1, 3))
        assertEquals(2, Order.step(1, 1, 3))
        assertNull(Order.step(0, -1, 3))
        assertNull(Order.step(2, 1, 3))
        assertNull(Order.step(-1, 1, 3))
    }

    @Test
    fun moveTakesOneItemAndKeepsTheRest() {
        val webs = listOf("a", "b", "c", "d")
        assertEquals(listOf("b", "a", "c", "d"), Order.move(webs, 1, 0))
        assertEquals(listOf("a", "c", "b", "d"), Order.move(webs, 1, 2))
        assertEquals(listOf("b", "c", "d", "a"), Order.move(webs, 0, 3))
        assertEquals(webs, Order.move(webs, 1, 4))
    }
}
