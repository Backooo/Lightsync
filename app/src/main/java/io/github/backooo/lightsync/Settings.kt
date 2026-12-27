package io.github.backooo.lightsync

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
    /** True from a confirmed start until the user stops; survives Android ending the app. */
    var wanted get() = p.getBoolean("wanted", false); set(v) = p.edit().putBoolean("wanted", v).apply()

    /** Start after boot and after Android ended syncing. */
    var autostart get() = p.getBoolean("autostart", false); set(v) = p.edit().putBoolean("autostart", v).apply()

    fun applyTo(e: ColorEngine) {
        e.brightness = BRIGHTNESS[brightness] / 100f
        e.smoothing = SPEED[speed].second
        e.saturation = COLOR[color].second
    }

    companion object {
        val BRIGHTNESS = listOf(25, 50, 75, 100)   // percent
        val SPEED = listOf(R.string.speed_calm to .45f, R.string.speed_normal to .15f, R.string.speed_fast to .05f)
        val COLOR = listOf(R.string.color_natural to 1f, R.string.color_vivid to 1.3f, R.string.color_hdr to 1.8f)
    }
}
