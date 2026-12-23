package de.lichtsync.shield

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.net.ServerSocket
import java.nio.file.Files

/** Kompletter Ablauf gegen tools/fake_bridge.py; der DTLS-Server ist dort OpenSSL. Braucht python3 und openssl. */
class BridgeIntegrationTest {
    private fun freePort() = ServerSocket(0).use { it.localPort }

    @Test fun pairStartAndStream() {
        val dir = Files.createTempDirectory("bridge").toFile()
        val http = freePort(); val dtls = freePort()
        val script = listOf(File("../tools/fake_bridge.py"), File("tools/fake_bridge.py")).first { it.exists() }
        val proc = ProcessBuilder("python3", script.path, "$http", "$dtls", dir.path).redirectError(ProcessBuilder.Redirect.INHERIT).start()
        try {
            assertEquals("ready", proc.inputStream.bufferedReader().readLine())
            val host = "127.0.0.1:$http"
            val fresh = HueBridge(host)
            assertTrue(assertThrows(HueException::class.java) { fresh.pair() }.message!!.contains("Taste"))
            val pairing = fresh.pair()
            val bridge = HueBridge(host, pairing.appKey, fresh.fingerprint)
            val area = bridge.areas().single()
            assertEquals("TV", area.name); assertEquals(2, area.channels.size); assertFalse(area.active)
            bridge.setStreaming(area.id, true)
            assertTrue(bridge.area(area.id).active)

            val packet = HuePacket.build(area.id, intArrayOf(0, 1), floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f))
            HueStream("127.0.0.1", bridge.applicationId(), pairing.clientKey, dtls).use { s ->
                repeat(50) { s.send(packet); Thread.sleep(5) }
                Thread.sleep(300)
            }
            val got = File(dir, "stream.bin").readBytes()
            assertEquals(File(dir, "dtls.log").readText(), 50 * packet.size, got.size)
            assertArrayEquals(packet, got.copyOf(packet.size))

            assertThrows(java.io.IOException::class.java) { HueBridge(host, pairing.appKey, "falsch").areas() }
            assertThrows(HueException::class.java) { HueBridge(host, "falsch", fresh.fingerprint).areas() }
            bridge.setStreaming(area.id, false)
            assertFalse(bridge.area(area.id).active)
        } finally {
            proc.destroy()
        }
    }
}
