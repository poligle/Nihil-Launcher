package com.nihilshell.launcher.home

import com.nihilshell.launcher.ui.LineIcon

/**
 * What can be put on the home, in the order + shows it: NIHIL's own, one line each. One that there can be
 * only one of and is already on leads to its page; the rest go where the page in sight has room, or on a
 * new page at the end ([Arrange.add]).
 */
object Catalog {
    class Offer(val kind: String, val icon: LineIcon.Shape)

    val NIHIL = listOf(
        Offer("clock", LineIcon.Shape.ALARM),
        Offer("apps", LineIcon.Shape.HOME),
    )
}
