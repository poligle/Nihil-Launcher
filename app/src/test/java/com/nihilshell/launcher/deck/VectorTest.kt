package com.nihilshell.launcher.deck

import android.content.ClipDescription
import org.junit.Assert.assertEquals
import org.junit.Test

class VectorTest {
    @Test
    fun aSecretIsMarkedAsAndroidMarksIt() {
        assertEquals(ClipDescription.EXTRA_IS_SENSITIVE, Vector.SENSITIVE)
    }
}
