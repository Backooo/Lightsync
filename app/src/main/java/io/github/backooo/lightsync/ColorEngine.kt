package io.github.backooo.lightsync

import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Position in the Hue area: x left/right, y back/front, z bottom/top, each from -1 to 1. */
data class Channel(val id: Int, val x: Float, val y: Float, val z: Float)

/** Turns screen frames into smoothed light colors. Independent of Android. */
class ColorEngine(private val channels: List<Channel>) {
    @Volatile var brightness = 1f
    @Volatile var saturation = 1.3f
    @Volatile var smoothing = 0.15f      // time constant in seconds

    @Volatile private var target = FloatArray(channels.size * 3)
    private val current = FloatArray(channels.size * 3)

    // Black bars in pixels; applied only after staying stable for a few frames.
    private var barX = 0
    private var barY = 0
    private var candX = 0
    private var candY = 0
    private var stable = 0

    /** Processes an RGBA frame. Returns true if the frame is entirely black. */
    fun frame(buf: ByteBuffer, width: Int, height: Int, rowStride: Int, pixelStride: Int): Boolean {
        val rowLit = BooleanArray(height)
        val colLit = BooleanArray(width)
        for (y in 0 until height) for (x in 0 until width) {
            val o = y * rowStride + x * pixelStride
            val r = buf.get(o).toInt() and 255
            val g = buf.get(o + 1).toInt() and 255
            val b = buf.get(o + 2).toInt() and 255
            if (max(r, max(g, b)) > BLACK) { rowLit[y] = true; colLit[x] = true }
        }
        val black = rowLit.none { it }
        if (!black) updateBars(rowLit, colLit)

        val w = width - 2 * barX
        val h = height - 2 * barY
        val out = FloatArray(channels.size * 3)
        for ((i, c) in channels.withIndex()) {
            // Lights at the back of the room get a larger, calmer section.
            val far = (1f - c.y) / 2f
            val halfW = 0.15f + 0.25f * far
            val halfH = 0.30f + 0.20f * far
            val u = ((c.x + 1f) / 2f).coerceIn(halfW, 1f - halfW)
            val v = ((1f - c.z) / 2f).coerceIn(halfH, 1f - halfH)
            average(buf, rowStride, pixelStride,
                barX + ((u - halfW) * w).toInt(), barX + ((u + halfW) * w).toInt(),
                barY + ((v - halfH) * h).toInt(), barY + ((v + halfH) * h).toInt(), out, i * 3)
        }
        target = out
        return black
    }

    /** Moves the current colors towards the latest frame and returns them ready to send. */
    fun step(dt: Float): FloatArray {
        val a = 1f - exp(-dt / smoothing)
        val t = target
        for (i in current.indices) current[i] += (t[i] - current[i]) * a
        val out = FloatArray(current.size)
        for (i in channels.indices) {
            val r = current[i * 3]; val g = current[i * 3 + 1]; val b = current[i * 3 + 2]
            val grey = 0.299f * r + 0.587f * g + 0.114f * b
            for (k in 0..2) out[i * 3 + k] =
                ((grey + (current[i * 3 + k] - grey) * saturation).coerceIn(0f, 1f) * brightness).coerceIn(0f, 1f)
            // Rounding a fade's last steps leaves a single channel, which lamps show as a flash of pure blue or green.
            if (max(out[i * 3], max(out[i * 3 + 1], out[i * 3 + 2])) < DARK) out.fill(0f, i * 3, i * 3 + 3)
        }
        return out
    }

    /** Reads straight from the frame buffer, so no copy of the frame is kept in memory. */
    private fun average(buf: ByteBuffer, rowStride: Int, pixelStride: Int, x0: Int, x1: Int, y0: Int, y1: Int, out: FloatArray, at: Int) {
        var r = 0f; var g = 0f; var b = 0f; var sum = 0f
        for (y in y0 until max(y1, y0 + 1)) for (x in x0 until max(x1, x0 + 1)) {
            val o = y * rowStride + x * pixelStride
            val pr = buf.get(o).toInt() and 255; val pg = buf.get(o + 1).toInt() and 255; val pb = buf.get(o + 2).toInt() and 255
            // Vivid colors count more, otherwise mixed scenes quickly turn grey.
            val w = 0.3f + (max(pr, max(pg, pb)) - min(pr, min(pg, pb))) / 255f
            r += LINEAR[pr] * w; g += LINEAR[pg] * w; b += LINEAR[pb] * w; sum += w
        }
        // Video black is rarely exactly 0; without this floor, dark scenes leave the lights dim white.
        val m = gamma(max(r, max(g, b)) / sum)
        val k = if (m > FLOOR) (m - FLOOR) / (1f - FLOOR) / m else 0f
        out[at] = gamma(r / sum) * k; out[at + 1] = gamma(g / sum) * k; out[at + 2] = gamma(b / sum) * k
    }

    private fun updateBars(rows: BooleanArray, cols: BooleanArray) {
        fun bar(lit: BooleanArray, limit: Float): Int {
            val n = min(lit.indexOfFirst { it }, lit.size - 1 - lit.indexOfLast { it })
            return if (n > lit.size * limit) 0 else n
        }
        val x = bar(cols, 0.36f)   // up to portrait videos
        val y = bar(rows, 0.22f)   // up to very wide cinema formats
        if (abs(x - candX) <= 1 && abs(y - candY) <= 1) stable++ else { stable = 0; candX = x; candY = y }
        if (stable >= 10) { barX = candX; barY = candY }
    }

    private companion object {
        const val BLACK = 20
        const val FLOOR = BLACK / 255f
        const val DARK = 0.01f
        val LINEAR = FloatArray(256) { (it / 255f).pow(2.2f) }
        fun gamma(v: Float) = v.pow(1f / 2.2f)
    }
}
