package com.blockbot.app.vision

import android.graphics.Bitmap

/**
 * Pure-Kotlin ARGB image buffer so [BoardReader] runs identically in Android and JVM unit tests.
 */
class PixelImage(
    val width: Int,
    val height: Int,
    val pixels: IntArray
) {
    init {
        require(width > 0 && height > 0) { "Invalid image dimensions ${width}x$height" }
        require(pixels.size >= width * height) {
            "Pixel buffer too small: ${pixels.size} < ${width * height}"
        }
    }

    fun getPixel(x: Int, y: Int): Int {
        val cx = x.coerceIn(0, width - 1)
        val cy = y.coerceIn(0, height - 1)
        return pixels[cy * width + cx]
    }

    fun red(argb: Int): Int = (argb ushr 16) and 0xFF
    fun green(argb: Int): Int = (argb ushr 8) and 0xFF
    fun blue(argb: Int): Int = argb and 0xFF

    fun luminance(x: Int, y: Int): Float {
        val p = getPixel(x, y)
        return 0.299f * red(p) + 0.587f * green(p) + 0.114f * blue(p)
    }

    companion object {
        fun fromBitmap(bitmap: Bitmap): PixelImage {
            val software = if (bitmap.config == Bitmap.Config.HARDWARE) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                bitmap
            }
            val w = software.width
            val h = software.height
            val buf = IntArray(w * h)
            software.getPixels(buf, 0, w, 0, 0, w, h)
            if (software !== bitmap) software.recycle()
            return PixelImage(w, h, buf)
        }
    }
}
