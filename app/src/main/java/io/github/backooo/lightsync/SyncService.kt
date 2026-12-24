package io.github.backooo.lightsync

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log

/** Captures the screen and streams its colors to the bridge while other apps are in the foreground. */
class SyncService : Service() {
    private lateinit var settings: Settings
    private val main = Handler(Looper.getMainLooper())
    private val captureThread = HandlerThread("capture").apply { start() }
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var worker: Thread? = null
    private var wake: PowerManager.WakeLock? = null
    @Volatile private var engine: ColorEngine? = null
    @Volatile private var alive = true
    @Volatile private var screenOn = true

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { screenOn = i.action == Intent.ACTION_SCREEN_ON }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
        registerReceiver(screen, IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) })
    }

    @SuppressLint("WakelockTimeout")   // held for as long as syncing runs, released in onDestroy
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == UPDATE) {
            engine?.let(settings::applyTo)
            if (projection == null) stopSelf()
            return START_NOT_STICKY
        }
        if (projection != null) return START_NOT_STICKY
        startForeground(1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        @Suppress("DEPRECATION") val data = intent?.getParcelableExtra<Intent>(DATA)
        val p = data?.let { getSystemService(MediaProjectionManager::class.java).getMediaProjection(intent.getIntExtra(CODE, 0), it) }
        if (p == null) { finish(getString(R.string.status_capture_denied)); return START_NOT_STICKY }
        projection = p
        // The Shield ends running apps when it goes to sleep, which also ends the screen capture.
        wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Lightsync:sync")
            .apply { setReferenceCounted(false); acquire() }
        p.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { if (alive) finish(getString(R.string.status_capture_ended)) }
        }, main)
        running = true
        framesSeen = 0; framesBlack = 0
        report(getString(R.string.status_connecting))
        startCapture(p)
        worker = Thread(::stream, "hue-stream").apply { start() }
        return START_NOT_STICKY
    }

    private fun startCapture(p: MediaProjection) {
        val r = ImageReader.newInstance(W, H, PixelFormat.RGBA_8888, 3)
        r.setOnImageAvailableListener({
            val image = runCatching { it.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            try {
                val plane = image.planes[0]
                val black = engine?.frame(plane.buffer, W, H, plane.rowStride, plane.pixelStride) ?: return@setOnImageAvailableListener
                framesSeen++
                if (black) framesBlack++
            } finally { image.close() }
        }, Handler(captureThread.looper))
        reader = r
        display = p.createVirtualDisplay("lightsync", W, H, 160,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, null)
    }

    private fun stream() {
        var failures = 0
        while (alive) {
            if (!screenOn) { pause(500); continue }
            val began = System.nanoTime()
            try {
                session()
                failures = 0
            } catch (e: Exception) {
                if (!alive) return
                Log.w(TAG, "Connection interrupted", e)
                val why = (e as? HueException)?.describe(this) ?: e.message ?: e.javaClass.simpleName
                if (System.nanoTime() - began > 60_000_000_000L) failures = 0   // was stable, start counting again
                if (++failures >= 10) { finish(why); return }
                report(getString(R.string.status_retry, why))
                pause(minOf(1000L * failures, 10000L))
            }
        }
    }

    /** A single connection; returns on standby or stop, throws otherwise. */
    private fun session() {
        val host = settings.host!!
        val areaId = settings.areaId!!
        val bridge = HueBridge(host, settings.appKey, settings.fingerprint)
        val area = bridge.area(areaId)
        // New for every connection: the area and its channels may have changed in the meantime.
        val e = ColorEngine(area.channels).also { settings.applyTo(it); engine = it }
        val ids = area.channels.map { it.id }.toIntArray()
        bridge.setStreaming(areaId, true)
        var watchdog: Thread? = null
        try {
            HueStream(host, bridge.applicationId(), settings.clientKey!!).use { s ->
                report(getString(R.string.status_active, area.name))
                // UDP does not report a lost connection, so a separate thread polls the state.
                var state = 0   // 1 = stopped externally, 2 = network was lost
                val lock = Any()
                watchdog = Thread {
                    var lost = false
                    try {
                        while (true) {
                            Thread.sleep(5000)
                            val active = try { bridge.area(areaId).active } catch (x: java.io.IOException) { lost = true; continue }
                            if (!active) { synchronized(lock) { state = if (lost) 2 else 1 }; return@Thread }
                            lost = false
                        }
                    } catch (_: InterruptedException) { }
                }.apply { isDaemon = true; start() }
                var last = System.nanoTime()
                while (alive && screenOn) {
                    when (synchronized(lock) { state }) {
                        1 -> { finish(getString(R.string.status_external)); return }
                        2 -> throw HueException(R.string.err_lost)
                    }
                    val now = System.nanoTime()
                    s.send(HuePacket.build(areaId, ids, e.step((now - last) / 1e9f)))
                    last = now
                    pause(20)
                }
            }
        } finally {
            watchdog?.interrupt()
            Thread.interrupted()
            runCatching { bridge.setStreaming(areaId, false) }
        }
        if (alive) report(getString(R.string.status_paused))
    }

    private fun pause(ms: Long) { try { Thread.sleep(ms) } catch (_: InterruptedException) { } }

    private fun finish(why: String) { report(why); alive = false; main.post { stopSelf() } }

    private fun report(text: String) { status = text }

    override fun onDestroy() {
        if (alive) report(getString(R.string.status_stopped))
        alive = false
        running = false
        worker?.interrupt()
        unregisterReceiver(screen)
        display?.release()
        projection?.stop()
        reader?.setOnImageAvailableListener(null, null)
        captureThread.quitSafely()
        wake?.release()
        super.onDestroy()
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("sync", getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW))
        return Notification.Builder(this, "sync").setSmallIcon(R.drawable.icon).setContentTitle(getString(R.string.notification))
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true).build()
    }

    companion object {
        private const val TAG = "Lightsync"
        private const val W = 160
        private const val H = 90
        const val UPDATE = "update"
        const val CODE = "code"
        const val DATA = "data"
        @Volatile var running = false; private set
        @Volatile var status: String? = null; private set
        @Volatile var framesSeen = 0; private set
        @Volatile var framesBlack = 0; private set
    }
}
