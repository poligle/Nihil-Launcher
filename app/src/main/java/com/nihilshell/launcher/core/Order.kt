package com.nihilshell.launcher.core

/** Putting things in order without dragging them: one place at a time. */
object Order {
    /** Where one step [by] takes the item at [index] of [size]; null past either end. */
    fun step(index: Int, by: Int, size: Int): Int? = (index + by).takeIf { index in 0 until size && it in 0 until size }

    /** [list] with the item at [from] taken to [to]. */
    fun <T> move(list: List<T>, from: Int, to: Int): List<T> {
        if (from !in list.indices || to !in list.indices) return list
        return list.toMutableList().apply { add(to, removeAt(from)) }
    }
}
