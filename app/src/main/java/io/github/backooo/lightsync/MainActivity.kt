package io.github.backooo.lightsync

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.res.ColorStateList
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.net.Inet4Address
import kotlin.concurrent.thread

// CHARGE by Blender Studio, an openly licensed action short. SDR only: SmartTube on the Shield
// fails to decode the HDR version of SINGULARITY, so HDR test videos would break for some viewers.
private const val TEST_VIDEO = "https://www.youtube.com/watch?v=UXqq0ZvbOnk"

class MainActivity : Activity() {
    private lateinit var settings: Settings
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var update: Button
    private var newTag: String? = null
    private lateinit var start: Button
    private lateinit var bridge: Button
    private lateinit var area: Button
    private lateinit var bright: Button
    private lateinit var speed: Button
    private lateinit var color: Button
    private lateinit var autostart: Button
    private var message: String? = null
    private var auto = false        // the capture request came from opening the app, not from the start button
    private var returning = false   // onResume right after the capture dialog

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        settings = Settings(this)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(56), dp(32), dp(56), dp(32)) }
        box.addView(TextView(this).apply { text = getString(R.string.app_name); textSize = 30f; setTextColor(Color.WHITE) })
        status = TextView(this).apply { textSize = 17f; setTextColor(0xFFB8C4CE.toInt()); setPadding(0, dp(6), 0, dp(14)) }
        box.addView(status)
        update = button(box) { newTag?.let { t -> load(getString(R.string.updating), { Updater.install(this, t) }) { } } }
        update.visibility = View.GONE
        start = button(box) { toggle() }
        bridge = button(box) { findBridge() }
        area = button(box) { chooseArea() }
        bright = button(box) { settings.brightness = (settings.brightness + 1) % Settings.BRIGHTNESS.size; changed() }
        speed = button(box) { settings.speed = (settings.speed + 1) % Settings.SPEED.size; changed() }
        color = button(box) { settings.color = (settings.color + 1) % Settings.COLOR.size; changed() }
        autostart = button(box) {
            settings.autostart = !settings.autostart
            message = if (settings.autostart && !android.provider.Settings.canDrawOverlays(this)) getString(R.string.autostart_setup) else null
            changed()
        }
        button(box) { playTestVideo() }.text = getString(R.string.test_video)
        setContentView(ScrollView(this).apply { addView(box) })
        refresh()
        (if (settings.areaId != null) start else bridge).requestFocus()
        installResult(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        installResult(intent)
    }

    private val tick = object : Runnable { override fun run() { refresh(); ui.postDelayed(this, 1000) } }
    override fun onResume() {
        super.onResume()
        tick.run()
        checkUpdate()
        // Android ends syncing when memory runs low; opening the app asks for screen capture again right away.
        if (returning) returning = false
        else if (settings.wanted && !SyncService.running && settings.areaId != null) capture(auto = true)
    }
    override fun onPause() { ui.removeCallbacks(tick); super.onPause() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun button(box: LinearLayout, action: () -> Unit) = Button(this).apply {
        isAllCaps = false; textSize = 18f
        textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        setPadding(dp(18), 0, dp(18), 0)
        setBackgroundResource(R.drawable.button)
        setTextColor(ColorStateList(arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()), intArrayOf(Color.BLACK, Color.WHITE)))
        setOnClickListener { action() }
        box.addView(this, LinearLayout.LayoutParams(dp(520), dp(48)).apply { topMargin = dp(8) })
    }

    private fun refresh() {
        val s = settings
        val seen = SyncService.framesSeen
        val black = if (seen > 0) SyncService.framesBlack * 100 / seen else 0
        status.text = buildString {
            append(SyncService.status ?: getString(R.string.status_stopped))
            message?.let { append("\n" + it) }
            if (seen > 0) append("\n" + getString(R.string.frames, seen, black))
            if (seen > 100 && black > 80) append("\n" + getString(R.string.frames_black))
        }
        start.text = getString(if (SyncService.running) R.string.stop else R.string.start)
        bridge.text = if (s.appKey == null) getString(R.string.find_bridge) else getString(R.string.bridge_paired, s.host)
        area.text = getString(R.string.area, s.areaName ?: getString(R.string.area_none))
        bright.text = getString(R.string.brightness, Settings.BRIGHTNESS[s.brightness])
        speed.text = getString(R.string.speed, getString(Settings.SPEED[s.speed].first))
        autostart.text = getString(R.string.autostart, getString(if (s.autostart) R.string.on else R.string.off))
        color.text = getString(R.string.color, getString(Settings.COLOR[s.color].first))
    }

    private fun say(text: String?) { message = text; refresh() }

    private fun changed() {
        if (SyncService.running) startService(Intent(this, SyncService::class.java).setAction(SyncService.UPDATE))
        refresh()
    }

    private fun toggle() {
        when {
            SyncService.running -> { say(null); settings.wanted = false; stopService(Intent(this, SyncService::class.java)) }
            settings.appKey == null -> findBridge()
            settings.areaId == null -> chooseArea()
            else -> capture(auto = false)
        }
    }

    private fun capture(auto: Boolean) {
        this.auto = auto
        say(null)
        @Suppress("DEPRECATION")
        startActivityForResult(getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent(), 1)
    }

    @Deprecated("The direct route without AndroidX")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        if (request != 1) return
        returning = true
        if (!SyncService.start(this, result, data)) { say(getString(R.string.capture_needed)); return }
        if (auto) moveTaskToBack(true)   // back to the app the user came from
    }

    /** Runs work in the background and shows errors; [done] runs on the UI thread. */
    private fun <T> load(text: String, work: () -> T, done: (T) -> Unit) {
        say(text)
        thread {
            val r = runCatching(work)
            ui.post {
                if (isDestroyed) return@post
                r.onSuccess(done).onFailure { say(getString(R.string.error, (it as? HueException)?.describe(this) ?: it.message ?: it.javaClass.simpleName)) }
            }
        }
    }

    /** Shows the update button only when GitHub has a newer release; without network nothing happens. */
    private fun checkUpdate() {
        if (newTag != null) return
        @Suppress("DEPRECATION") val current = packageManager.getPackageInfo(packageName, 0).versionName ?: return
        thread {
            val tag = runCatching { Updater.latest() }.getOrNull() ?: return@thread
            ui.post {
                if (isDestroyed || !Updater.newer(tag, current)) return@post
                newTag = tag
                update.text = getString(R.string.update, tag.removePrefix("v"))
                update.visibility = View.VISIBLE
            }
        }
    }

    private fun installResult(intent: Intent) {
        if (intent.action != Updater.ACTION) return
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION") val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                confirm?.let(::startActivity)
            }
            PackageInstaller.STATUS_SUCCESS -> say(null)
            else -> say(getString(R.string.error, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""))
        }
    }

    private fun playTestVideo() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TEST_VIDEO)))
        } catch (e: ActivityNotFoundException) {
            say(getString(R.string.no_video_app))
        }
    }

    private fun findBridge() {
        say(getString(R.string.searching))
        val nsd = getSystemService(Context.NSD_SERVICE) as NsdManager
        var finished = false
        lateinit var listener: NsdManager.DiscoveryListener
        fun finish(host: String?) {
            if (finished) return
            finished = true
            runCatching { nsd.stopServiceDiscovery(listener) }
            if (isDestroyed) return
            if (host != null) askPair(host) else askHost()
        }
        listener = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(info: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                nsd.resolveService(info, object : NsdManager.ResolveListener {
                    // IPv6 addresses would break the URL; without IPv4 the manual input follows.
                    override fun onServiceResolved(i: NsdServiceInfo) { val h = (i.host as? Inet4Address)?.hostAddress; ui.post { if (h != null) finish(h) } }
                    override fun onResolveFailed(i: NsdServiceInfo, e: Int) {}
                })
            }
            override fun onServiceLost(i: NsdServiceInfo) {}
            override fun onDiscoveryStarted(t: String) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, e: Int) { ui.post { finish(null) } }
            override fun onStopDiscoveryFailed(t: String, e: Int) {}
        }
        nsd.discoverServices("_hue._tcp", NsdManager.PROTOCOL_DNS_SD, listener)
        ui.postDelayed({ finish(null) }, 8000)
    }

    private fun askHost() {
        say(getString(R.string.not_found))
        val input = EditText(this).apply { inputType = InputType.TYPE_CLASS_PHONE; hint = getString(R.string.ip_hint); setText(settings.host ?: "") }
        AlertDialog.Builder(this).setTitle(R.string.ip_title).setView(input)
            .setPositiveButton(R.string.next) { _, _ -> input.text.toString().trim().takeIf { it.isNotEmpty() }?.let(::askPair) }
            .setNegativeButton(R.string.cancel, null).show()
    }

    private fun askPair(host: String) {
        say(getString(R.string.bridge_found, host))
        AlertDialog.Builder(this).setTitle(getString(R.string.pair_title, host))
            .setMessage(R.string.pair_text)
            .setPositiveButton(R.string.pair) { _, _ ->
                load(getString(R.string.pairing), { val b = HueBridge(host); b.pair() to b.fingerprint }) { (p, fp) ->
                    settings.host = host; settings.fingerprint = fp
                    settings.appKey = p.appKey; settings.clientKey = p.clientKey
                    settings.areaId = null; settings.areaName = null
                    chooseArea()
                }
            }.setNeutralButton(R.string.other_ip) { _, _ -> askHost() }.setNegativeButton(R.string.cancel, null).show()
    }

    private fun chooseArea() {
        val host = settings.host
        if (settings.appKey == null || host == null) { findBridge(); return }
        load(getString(R.string.loading_areas), { HueBridge(host, settings.appKey, settings.fingerprint).areas() }) { list ->
            if (list.isEmpty()) { say(getString(R.string.no_areas)); return@load }
            say(getString(R.string.choose_area))
            AlertDialog.Builder(this).setTitle(R.string.choose_area)
                .setItems(list.map { getString(R.string.area_item, it.name, it.channels.size) }.toTypedArray()) { _, i ->
                    settings.areaId = list[i].id; settings.areaName = list[i].name
                    say(getString(if (SyncService.running) R.string.next_start else R.string.ready))
                    start.requestFocus()
                }.show()
        }
    }
}
