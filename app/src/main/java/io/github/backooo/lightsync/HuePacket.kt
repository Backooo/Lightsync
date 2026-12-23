package io.github.backooo.lightsync

import java.nio.ByteBuffer

/** HueStream v2: 16-byte header, 36-byte area ID, then 7 bytes per channel (big endian). */
object HuePacket {
    /** [rgb] holds three values from 0 to 1 per channel. */
    fun build(areaId: String, channelIds: IntArray, rgb: FloatArray): ByteArray {
        val id = areaId.toByteArray(Charsets.US_ASCII)
        require(id.size == 36) { "Invalid area ID" }
        require(channelIds.size <= 20 && rgb.size == channelIds.size * 3)
        val b = ByteBuffer.allocate(52 + 7 * channelIds.size)
        b.put("HueStream".toByteArray(Charsets.US_ASCII))
        b.put(2).put(0)          // Version 2.0
        b.put(0)                 // sequence, ignored by the bridge
        b.put(0).put(0)          // reserved
        b.put(0)                 // color space RGB
        b.put(0)                 // reserved
        b.put(id)
        for (c in channelIds.indices) {
            b.put(channelIds[c].toByte())
            for (k in 0..2) b.putShort((rgb[c * 3 + k].coerceIn(0f, 1f) * 65535f).toInt().toShort())
        }
        return b.array()
    }
}
