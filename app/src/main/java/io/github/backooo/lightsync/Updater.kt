package io.github.backooo.lightsync

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import org.json.JSONObject
import java.io.InputStream
import java.net.URL

/** Finds newer releases on GitHub and installs them. Android only accepts an APK signed with the same key. */
object Updater {
    const val ACTION = "update"
    private const val REPO = "Backooo/Lightsync"

    /** Tag of the latest release, e.g. "v1.1". */
    fun latest(): String = JSONObject(open("https://api.github.com/repos/$REPO/releases/latest").bufferedReader().use { it.readText() })
        .getString("tag_name")

    fun newer(tag: String, current: String): Boolean {
        val a = tag.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        val b = current.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val d = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }

    /** Downloads the release APK into an install session; the result arrives at MainActivity with [ACTION]. */
    fun install(context: Context, tag: String) {
        val installer = context.packageManager.packageInstaller
        val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
        installer.openSession(id).use { s ->
            try {
                open("https://github.com/$REPO/releases/download/$tag/lightsync.apk").use { input ->
                    s.openWrite("lightsync.apk", 0, -1).use { input.copyTo(it); s.fsync(it) }
                }
            } catch (e: Exception) {
                s.abandon()
                throw e
            }
            // The installer adds the status to this intent, so it must stay mutable from Android 12 on.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            s.commit(PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java).setAction(ACTION), flags).intentSender)
        }
    }

    private fun open(url: String): InputStream = URL(url).openConnection().apply { connectTimeout = 5000; readTimeout = 15000 }.getInputStream()
}
