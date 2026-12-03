package com.hiennv.flutter_callkit_incoming

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.content.ContextCompat

/**
 * Background of the incoming call screen: the Wimi dark blue gradient with the
 * caller picture enlarged on top, blurred together into a soft gradient.
 *
 * Drawn small then blurred (box blur), the ImageView scales it up: cheap,
 * smooth, and the same on every Android version.
 */
object CallBackgroundWimi {
    private const val WIDTH = 72
    private const val HEIGHT = 128

    /** Caller picture width, as a fraction of the background width. */
    private const val PICTURE_SCALE = 1.6f

    /** Caller picture opacity over the blue. */
    private const val PICTURE_ALPHA = 150

    private const val BLUR_RADIUS = 6
    private const val BLUR_PASSES = 3

    private const val SCRIM = 0x40000000

    /** [picture] (or the blue only when null) blurred into the background. */
    fun create(context: Context, picture: Bitmap?): Bitmap {
        val out = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val gradient = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, HEIGHT.toFloat(),
                ContextCompat.getColor(context, R.color.call_background_top_wimi),
                ContextCompat.getColor(context, R.color.call_background_bottom_wimi),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), gradient)

        if (picture != null && picture.width > 0 && picture.height > 0) {
            // Enlarged, centered on the upper part of the screen (caller picture area).
            val scale = WIDTH * PICTURE_SCALE / picture.width
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(
                    (WIDTH - picture.width * scale) / 2f,
                    HEIGHT * 0.4f - picture.height * scale / 2f,
                )
            }
            val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = PICTURE_ALPHA }
            canvas.drawBitmap(picture, matrix, paint)
        }

        val pixels = IntArray(WIDTH * HEIGHT)
        out.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
        repeat(BLUR_PASSES) {
            boxBlur(pixels, WIDTH, HEIGHT, BLUR_RADIUS, horizontal = true)
            boxBlur(pixels, WIDTH, HEIGHT, BLUR_RADIUS, horizontal = false)
        }
        out.setPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
        // Darkened so the white texts stay readable on a bright picture.
        canvas.drawColor(SCRIM)
        return out
    }

    /** One box blur pass of [radius] along rows ([horizontal]) or columns, edges clamped. */
    private fun boxBlur(pixels: IntArray, width: Int, height: Int, radius: Int, horizontal: Boolean) {
        val lines = if (horizontal) height else width
        val length = if (horizontal) width else height
        val line = IntArray(length)
        val window = radius * 2 + 1
        for (l in 0 until lines) {
            fun index(i: Int) = if (horizontal) l * width + i else i * width + l
            for (i in 0 until length) line[i] = pixels[index(i)]
            var a = 0
            var r = 0
            var g = 0
            var b = 0
            for (k in -radius..radius) {
                val c = line[k.coerceIn(0, length - 1)]
                a += c ushr 24; r += (c shr 16) and 0xff; g += (c shr 8) and 0xff; b += c and 0xff
            }
            for (i in 0 until length) {
                pixels[index(i)] =
                    ((a / window) shl 24) or ((r / window) shl 16) or ((g / window) shl 8) or (b / window)
                val outgoing = line[(i - radius).coerceIn(0, length - 1)]
                val incoming = line[(i + radius + 1).coerceIn(0, length - 1)]
                a += (incoming ushr 24) - (outgoing ushr 24)
                r += ((incoming shr 16) and 0xff) - ((outgoing shr 16) and 0xff)
                g += ((incoming shr 8) and 0xff) - ((outgoing shr 8) and 0xff)
                b += (incoming and 0xff) - (outgoing and 0xff)
            }
        }
    }
}
