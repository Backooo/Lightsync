package de.lichtsync.shield

import java.nio.ByteBuffer

/** HueStream v2: 16 Byte Kopf, 36 Byte Bereichs-ID, dann 7 Byte je Kanal (Big Endian). */
object HuePacket {
    /** [rgb] enthält je Kanal drei Werte von 0 bis 1. */
    fun build(areaId: String, channelIds: IntArray, rgb: FloatArray): ByteArray {
        val id = areaId.toByteArray(Charsets.US_ASCII)
        require(id.size == 36) { "Ungültige Bereichs-ID" }
        require(channelIds.size <= 20 && rgb.size == channelIds.size * 3)
        val b = ByteBuffer.allocate(52 + 7 * channelIds.size)
        b.put("HueStream".toByteArray(Charsets.US_ASCII))
        b.put(2).put(0)          // Version 2.0
        b.put(0)                 // Sequenz, wird von der Bridge ignoriert
        b.put(0).put(0)          // reserviert
        b.put(0)                 // Farbraum RGB
        b.put(0)                 // reserviert
        b.put(id)
        for (c in channelIds.indices) {
            b.put(channelIds[c].toByte())
            for (k in 0..2) b.putShort((rgb[c * 3 + k].coerceIn(0f, 1f) * 65535f).toInt().toShort())
        }
        return b.array()
    }
}
