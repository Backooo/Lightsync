package de.lichtsync.shield

import android.content.Context

class Settings(context: Context) {
    private val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private fun s(key: String) = p.getString(key, null)
    private fun set(key: String, v: String?) = p.edit().putString(key, v).apply()

    var host get() = s("host"); set(v) = set("host", v)
    var fingerprint get() = s("fingerprint"); set(v) = set("fingerprint", v)
    var appKey get() = s("appKey"); set(v) = set("appKey", v)
    var clientKey get() = s("clientKey"); set(v) = set("clientKey", v)
    var areaId get() = s("areaId"); set(v) = set("areaId", v)
    var areaName get() = s("areaName"); set(v) = set("areaName", v)
    var brightness get() = p.getInt("brightness", 2); set(v) = p.edit().putInt("brightness", v).apply()
    var speed get() = p.getInt("speed", 1); set(v) = p.edit().putInt("speed", v).apply()
    var color get() = p.getInt("color", 1); set(v) = p.edit().putInt("color", v).apply()

    fun applyTo(e: ColorEngine) {
        e.brightness = BRIGHTNESS[brightness].second
        e.smoothing = SPEED[speed].second
        e.saturation = COLOR[color].second
    }

    companion object {
        val BRIGHTNESS = listOf("25 %" to .25f, "50 %" to .5f, "75 %" to .75f, "100 %" to 1f)
        val SPEED = listOf("Ruhig" to .45f, "Normal" to .15f, "Schnell" to .05f)
        val COLOR = listOf("Natürlich" to 1f, "Kräftig" to 1.3f, "HDR-Ausgleich" to 1.8f)
    }
}
