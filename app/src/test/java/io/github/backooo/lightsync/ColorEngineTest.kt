package io.github.backooo.lightsync

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer

class ColorEngineTest {
    private val left = Channel(0, -1f, 1f, 0f)
    private val right = Channel(1, 1f, 1f, 0f)

    /** Includes row padding, like real ImageReader buffers. */
    private fun ColorEngine.feed(color: (Int, Int) -> Int): Boolean {
        val stride = 160 * 4 + 64
        val b = ByteBuffer.allocateDirect(stride * 90)
        for (y in 0 until 90) for (x in 0 until 160) {
            val c = color(x, y)
            b.put(y * stride + x * 4, (c shr 16).toByte()).put(y * stride + x * 4 + 1, (c shr 8).toByte()).put(y * stride + x * 4 + 2, c.toByte())
        }
        return frame(b, 160, 90, stride, 4)
    }

    @Test fun leftAndRightLampsFollowTheirSide() {
        val e = ColorEngine(listOf(left, right)).apply { saturation = 1f }
        assertFalse(e.feed { x, _ -> if (x < 80) 0xFF0000 else 0x0000FF })
        assertArrayEquals(floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f), e.step(10f), 0.01f)
    }

    @Test fun topAndBottomFollowHeight() {
        val e = ColorEngine(listOf(Channel(0, 0f, 1f, 1f), Channel(1, 0f, 1f, -1f))).apply { saturation = 1f }
        e.feed { _, y -> if (y < 45) 0x00FF00 else 0xFF0000 }
        val c = e.step(10f)
        assertTrue(c[1] > c[0] && c[3] > c[4])
    }

    @Test fun letterboxDoesNotDimLamps() {
        val e = ColorEngine(listOf(Channel(0, 0f, 1f, 1f))).apply { saturation = 1f }
        repeat(15) { e.feed { _, y -> if (y < 12 || y >= 78) 0 else 0xFFFFFF } }
        assertEquals(1f, e.step(10f)[0], 0.01f)
    }

    @Test fun blackFrameIsReportedAndLampsGoDark() {
        val e = ColorEngine(listOf(left, right))
        assertTrue(e.feed { _, _ -> 0 })
        assertEquals(0f, e.step(10f).max(), 0.001f)
    }

    @Test fun nearBlackFrameKeepsLampsDark() {
        val e = ColorEngine(listOf(left, right))
        e.feed { _, _ -> 0x101010 }   // video black is often 16, not 0
        assertEquals(0f, e.step(10f).max(), 0.001f)
    }

    @Test fun fadeToBlackNeverTurnsIntoAPureColor() {
        for (scene in listOf(0x303438, 0x283430, 0x403830)) {   // almost grey, tinted blue, green and red
            val e = ColorEngine(listOf(left))
            e.feed { _, _ -> scene }
            e.step(10f)
            e.feed { _, _ -> 0 }
            repeat(150) {
                val sent = e.step(0.02f).map { (it * 65535f).toInt() }   // as in HuePacket
                assertTrue("$sent", sent.max() == 0 || sent.min() > sent.max() / 2)
            }
            assertEquals(0f, e.step(0.02f).max(), 0f)
        }
    }

    @Test fun smoothingApproachesGradually() {
        val e = ColorEngine(listOf(left)).apply { saturation = 1f }
        e.feed { _, _ -> 0xFFFFFF }
        val first = e.step(0.02f)[0]
        assertTrue(first in 0.05f..0.3f)
        repeat(100) { e.step(0.02f) }
        assertEquals(1f, e.step(0.02f)[0], 0.01f)
    }

    @Test fun packetLayout() {
        val p = HuePacket.build("1a8d99cc-967b-44f2-9202-43f976c0fa6b", intArrayOf(0, 5), floatArrayOf(1f, 0f, 0f, 0f, .5f, 1f))
        assertEquals(66, p.size)
        assertEquals("HueStream", String(p, 0, 9))
        assertEquals(2, p[9].toInt())
        assertEquals("1a8d99cc-967b-44f2-9202-43f976c0fa6b", String(p, 16, 36))
        assertArrayEquals(byteArrayOf(0, -1, -1, 0, 0, 0, 0, 5, 0, 0, 0x7F, -1, -1, -1), p.copyOfRange(52, 66))
    }
}
