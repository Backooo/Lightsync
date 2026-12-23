package io.github.backooo.lightsync

import org.bouncycastle.tls.BasicTlsPSKIdentity
import org.bouncycastle.tls.CipherSuite
import org.bouncycastle.tls.DTLSClientProtocol
import org.bouncycastle.tls.DTLSTransport
import org.bouncycastle.tls.PSKTlsClient
import org.bouncycastle.tls.ProtocolVersion
import org.bouncycastle.tls.UDPTransport
import org.bouncycastle.tls.crypto.impl.bc.BcTlsCrypto
import java.io.Closeable
import java.net.DatagramSocket
import java.net.InetAddress
import java.security.SecureRandom

/** Encrypted light stream to the bridge (DTLS 1.2 with PSK, UDP 2100). */
class HueStream(host: String, identity: String, clientKeyHex: String, port: Int = 2100) : Closeable {
    private val socket = DatagramSocket()
    private val dtls: DTLSTransport

    init {
        try {
            socket.connect(InetAddress.getByName(host), port)
            val key = clientKeyHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val client = object : PSKTlsClient(BcTlsCrypto(SecureRandom()), BasicTlsPSKIdentity(identity.toByteArray(), key)) {
                override fun getSupportedVersions(): Array<ProtocolVersion> = ProtocolVersion.DTLSv12.only()
                override fun getSupportedCipherSuites() = intArrayOf(CipherSuite.TLS_PSK_WITH_AES_128_GCM_SHA256)
                override fun getHandshakeTimeoutMillis() = 8000
            }
            dtls = DTLSClientProtocol().connect(client, UDPTransport(socket, 1400))
        } catch (e: Throwable) {
            socket.close()
            throw e
        }
    }

    fun send(packet: ByteArray) = dtls.send(packet, 0, packet.size)

    override fun close() {
        runCatching { dtls.close() }
        socket.close()
    }
}
