package io.github.backooo.lightsync

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/** Carries a string resource, so the message can be shown in the device language. */
class HueException(val text: Int, private val detail: String = "") : IOException(detail) {
    fun describe(context: Context): String = context.getString(text, detail)
}
data class Pairing(val appKey: String, val clientKey: String)
data class Area(val id: String, val name: String, val active: Boolean, val channels: List<Channel>)

/**
 * REST access to the bridge. Its certificate is not publicly signed, so it is stored
 * during pairing ([fingerprint]), and only that exact certificate is accepted afterwards.
 */
class HueBridge(private val host: String, private val appKey: String? = null, fingerprint: String? = null) {
    var fingerprint: String? = fingerprint
        private set

    private val sockets = SSLContext.getInstance("TLS").apply {
        init(null, arrayOf(object : X509TrustManager {
            override fun getAcceptedIssuers() = emptyArray<X509Certificate>()
            override fun checkClientTrusted(c: Array<X509Certificate>, a: String) = throw CertificateException()
            override fun checkServerTrusted(c: Array<X509Certificate>, a: String) {
                val fp = MessageDigest.getInstance("SHA-256").digest(c[0].encoded).joinToString("") { "%02x".format(it) }
                val known = this@HueBridge.fingerprint
                if (known == null) this@HueBridge.fingerprint = fp
                else if (known != fp) throw CertificateException("The certificate of the bridge has changed")
            }
        }), SecureRandom())
    }.socketFactory

    fun pair(): Pairing {
        val body = JSONObject().put("devicetype", "lightsync#shield").put("generateclientkey", true)
        val first = JSONArray(call("POST", "/api", body).first).getJSONObject(0)
        first.optJSONObject("error")?.let {
            throw if (it.optInt("type") == 101) HueException(R.string.err_button)
            else HueException(R.string.err_bridge, it.optString("description"))
        }
        val ok = first.getJSONObject("success")
        return Pairing(ok.getString("username"), ok.getString("clientkey"))
    }

    /** Used as the identity for the encrypted light stream. */
    fun applicationId(): String = call("GET", "/auth/v1").second ?: throw HueException(R.string.err_app_id)

    fun areas(): List<Area> = parseAreas(call("GET", AREAS).first)
    fun area(id: String): Area = parseAreas(call("GET", "$AREAS/$id").first).firstOrNull()
        ?: throw HueException(R.string.err_area_gone)

    fun setStreaming(areaId: String, on: Boolean) {
        call("PUT", "$AREAS/$areaId", JSONObject().put("action", if (on) "start" else "stop"))
    }

    private fun call(method: String, path: String, body: JSONObject? = null): Pair<String, String?> {
        val c = URL("https://$host$path").openConnection() as HttpsURLConnection
        try {
            c.sslSocketFactory = sockets
            c.setHostnameVerifier { _, _ -> true }   // the fingerprint is checked instead
            c.requestMethod = method
            c.connectTimeout = 4000
            c.readTimeout = 4000
            appKey?.let { c.setRequestProperty("hue-application-key", it) }
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = c.responseCode
            val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (code == 401 || code == 403) throw HueException(R.string.err_denied)
            if (code >= 400) {
                val why = runCatching { JSONObject(text).getJSONArray("errors").getJSONObject(0).getString("description") }.getOrNull()
                throw HueException(R.string.err_bridge, "$code${why?.let { ": $it" } ?: ""}")
            }
            return text to c.getHeaderField("hue-application-id")
        } finally {
            c.disconnect()
        }
    }

    companion object {
        private const val AREAS = "/clip/v2/resource/entertainment_configuration"

        fun parseAreas(json: String): List<Area> {
            val data = JSONObject(json).getJSONArray("data")
            return (0 until data.length()).map { i ->
                val a = data.getJSONObject(i)
                val ch = a.getJSONArray("channels")
                Area(a.getString("id"),
                    a.optJSONObject("metadata")?.optString("name") ?: a.optString("name"),
                    a.optString("status") == "active",
                    (0 until ch.length()).map { k ->
                        val c = ch.getJSONObject(k)
                        val p = c.getJSONObject("position")
                        Channel(c.getInt("channel_id"), p.getDouble("x").toFloat(), p.getDouble("y").toFloat(), p.getDouble("z").toFloat())
                    })
            }
        }
    }
}
