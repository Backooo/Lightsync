package io.github.backooo.lightsync

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle

/** Invisible. Only an activity can ask for screen capture, so a restart without opening the app goes through here. */
class AutoStartActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        @Suppress("DEPRECATION")
        if (state == null) startActivityForResult(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent(), 1)
    }

    @Deprecated("The direct route without AndroidX")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        SyncService.start(this, result, data)
        finish()
    }

    companion object {
        /** Android silently ignores this from the background unless the app may display over other apps. */
        fun launch(c: Context) {
            val s = Settings(c)
            if (s.autostart && s.areaId != null) c.startActivity(Intent(c, AutoStartActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { if (i.action == Intent.ACTION_BOOT_COMPLETED) AutoStartActivity.launch(c) }
}
