package com.nihilshell.launcher.core

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/** Pictures from elsewhere (a cover, an icon, a favicon), decoded no bigger than they are shown. */
object Pictures {
    const val MOST_PIXELS = 4L * 1024 * 1024

    /** The power of two to decode at: its longest side still [max] or more, and [pixels] at most in all. */
    fun sample(width: Int, height: Int, max: Int, pixels: Long = MOST_PIXELS): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= max) sample *= 2
        while ((width / sample).toLong() * (height / sample) > pixels) sample *= 2
        return sample
    }

    /** Null for what isn't a picture. */
    fun decode(bytes: ByteArray, max: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        val options = BitmapFactory.Options().apply { inSampleSize = sample(bounds.outWidth, bounds.outHeight, max) }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }.getOrNull()
}
