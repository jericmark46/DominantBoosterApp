package com.gameboost.session

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.gameboost.MainActivity
import com.gameboost.R
import com.gameboost.data.GameProfiles
import com.gameboost.data.PackageRules
import com.gameboost.data.Prefs
import com.gameboost.diag.ReportBuilder
import com.gameboost.diag.ReportFactory
import com.gameboost.diag.ReportUploader
import com.gameboost.diag.RunLog
import com.gameboost.dnd.DndController
import com.gameboost.net.PrivateDnsController
import com.gameboost.thermal.HeatReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Session coordinator. It is a VpnService because network focus needs one, but
 * it only establishes a tunnel when the user enabled network focus. The plain
 * session (DND, heat advice, stop action) still runs as a foreground service.
 */
class BoostService : VpnService() {

    private lateinit var prefs: Prefs
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var heatJob: Job? = null
    private var tunnel: ParcelFileDescriptor? = null
    private var cleanedUp = false
    private var lastHeatNotifyAt = 0L

    override fun onCreate() {
        super.onCreate()
        RunLog.init(this)
        prefs = Prefs(this)
        createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action

        if (action == ACTION_STOP) {
            cleanup()
            stopSelf()
            return START_NOT_STICKY
        }

        if (!prefs.sessionActive) {
            stopSelf()
            return START_NOT_STICKY
        }

        cleanedUp = false
        startAsForeground()

        SessionManager.update {
            it.copy(
                active = true,
                gamePackage = prefs.gamePackage,
                networkFocus = prefs.networkFocus,
                startedAt = if (it.startedAt > 0L) it.startedAt else System.currentTimeMillis(),
                notice = null,
            )
        }

        RunLog.log(
            "SESSION",
            "service started game=${prefs.gamePackage} networkFocus=${prefs.networkFocus} " +
                "dnd=${prefs.dnd} dnsAuto=${prefs.dnsAutoApply}",
        )

        if (prefs.dnd) {
            val on = DndController.enable(this, prefs)
            SessionManager.update { it.copy(dndActive = on) }
            RunLog.log("DND", if (on) "enabled for the session" else "not applied (access missing)")
        }

        val dnsApplied = if (prefs.dnsAutoApply) {
            PrivateDnsController.applyFromPrefs(this, prefs)
        } else {
            true
        }
        RunLog.log(
            "DNS",
            when {
                !prefs.dnsAutoApply -> "auto apply off"
                dnsApplied -> "applied ${prefs.dnsProviderId} from prefs"
                else -> "auto apply failed"
            },
        )

        val vpn = if (prefs.networkFocus) establishVpn() else false
        RunLog.log(
            "VPN",
            when {
                !prefs.networkFocus -> "network focus off"
                vpn -> "local tunnel established"
                else -> "local tunnel failed to establish"
            },
        )
        val notices = buildList {
            if (prefs.dnsAutoApply && !dnsApplied) {
                add("Private DNS could not be applied. Check the Private DNS card.")
            }
            if (prefs.networkFocus && !vpn) {
                add("Network focus could not start. VPN permission may have been revoked.")
            }
        }
        SessionManager.update {
            it.copy(
                vpnEstablished = vpn,
                notice = notices.takeIf { it.isNotEmpty() }?.joinToString(" "),
            )
        }

        startHeatLoop()

        return START_STICKY
    }

    override fun onRevoke() {
        RunLog.log("VPN", "Android revoked the local VPN")
        SessionManager.update {
            it.copy(
                vpnEstablished = false,
                notice = "Android disconnected the local VPN. Network focus is off.",
            )
        }
        cleanup()
        stopSelf()
        super.onRevoke()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Swiping the booster out of recents is an exit: end the session and
        // restore the previous DND filter instead of leaving the phone silent.
        RunLog.log("SESSION", "task removed from recents; stopping session")
        cleanup()
        // Closing the app also turns MLBB mode off, including the preset's
        // focus/DND/DNS switches. Only touch them when the mode was actually on.
        if (prefs.activeProfileId == GameProfiles.mobileLegends.id) {
            prefs.activeProfileId = null
            prefs.networkFocus = false
            prefs.dnd = false
            prefs.dnsAutoApply = false
            prefs.dnsProviderId = Prefs.DNS_AUTO
            prefs.dnsHostname = ""
            RunLog.log("PROFILE", "MLBB mode off because the task was removed")
        }
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        cleanup()
        scope.cancel()
        super.onDestroy()
    }

    private fun startAsForeground() {
        val type = if (Build.VERSION.SDK_INT >= 34) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIF_ID, buildSessionNotification(), type)
    }

    private fun establishVpn(): Boolean {
        if (prepare(this) != null) return false

        val excluded = PackageRules.networkExclusions(
            ownPackage = packageName,
            gamePackage = prefs.gamePackage,
            userAllowList = prefs.allowPackages,
            keepGoogleDefaults = !prefs.blockGoogleServices,
        )

        val builder = Builder()
            .setSession("Dominant Booster network focus")
            .setMtu(1500)
            .addAddress("10.111.222.1", 32)
            .addRoute("0.0.0.0", 0)

        try {
            builder.addAddress("fd00:1:fd00:1:fd00:1:fd00:1", 128)
            builder.addRoute("::", 0)
        } catch (_: IllegalArgumentException) {
            // IPv6 is not available on every network; IPv4 focus still works.
        }

        excluded.forEach { pkg ->
            runCatching { builder.addDisallowedApplication(pkg) }
        }

        return runCatching {
            runCatching { tunnel?.close() }
            tunnel = builder.establish()
            tunnel != null
        }.getOrDefault(false)
    }

    private fun startHeatLoop() {
        if (heatJob?.isActive == true) return
        heatJob = scope.launch {
            while (isActive) {
                val reading = HeatReader.read(this@BoostService)
                SessionManager.update { it.copy(heat = reading) }
                if (HeatReader.isHot(reading)) notifyHeat(reading)
                delay(HEAT_POLL_MS)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun notifyHeat(reading: com.gameboost.thermal.HeatReading) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastHeatNotifyAt < HEAT_NOTIFY_COOLDOWN_MS) return
        val baseAdvice = HeatReader.advice(reading) ?: return
        val advice = if (prefs.networkFocus) {
            "$baseAdvice Network focus is on: blocked apps retrying their connections can add " +
                "heat and battery drain, so turn it off if you do not need it."
        } else {
            baseAdvice
        }
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return

        val notification = NotificationCompat.Builder(this, CHANNEL_HEAT)
            .setSmallIcon(R.drawable.ic_stat_boost)
            .setContentTitle("Device is getting hot")
            .setContentText(advice)
            .setStyle(NotificationCompat.BigTextStyle().bigText(advice))
            .setContentIntent(contentIntent())
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()

        getSystemService(NotificationManager::class.java)?.notify(HEAT_NOTIF_ID, notification)
        lastHeatNotifyAt = now
        RunLog.log("HEAT", advice)
    }

    private fun buildSessionNotification(): Notification {
        val gameLabel = prefs.gamePackage?.let { pkg ->
            runCatching {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0))
                    .toString()
            }.getOrNull()
        }
        val activeBits = buildList {
            if (prefs.networkFocus) add("network focus")
            if (prefs.dnd) add("DND")
            if (prefs.dnsSessionApplied) add("Private DNS")
        }
        val text = if (activeBits.isEmpty()) {
            "Session running"
        } else {
            "Running: " + activeBits.joinToString(" + ")
        }

        val stopIntent = Intent(this, BoostService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_SESSION)
            .setSmallIcon(R.drawable.ic_stat_boost)
            .setContentTitle(gameLabel ?: "Dominant Booster")
            .setContentText(text)
            .setContentIntent(contentIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, "Stop boost", stopPending)
            .build()
    }

    private fun contentIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java)
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SESSION,
                "Boost session",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Ongoing boost session with a stop action"
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_HEAT,
                "Heat warnings",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Advice when the battery or thermal sensors report heat"
            },
        )
    }

    private fun cleanup() {
        if (cleanedUp) return
        cleanedUp = true
        val hadSession = prefs.sessionActive
        RunLog.log("SESSION", "cleanup (hadSession=$hadSession)")
        heatJob?.cancel()
        heatJob = null
        runCatching { tunnel?.close() }
        tunnel = null
        DndController.restore(this, prefs)
        // Apply now is temporary and Apply when boost starts is session-scoped,
        // so both are put back here whenever the session/app ends.
        if (prefs.dnsOverridden) {
            PrivateDnsController.restore(this, prefs)
            RunLog.log("DNS", "temporary DNS change restored")
        }
        prefs.clearSession()
        SessionManager.reset()
        if (hadSession) autoUploadReport()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    /**
     * When auto-upload is on, write the end-of-session report and send it to the
     * Apps Script bridge in the background. Without a configured URL it does
     * nothing; reports are never uploaded by surprise.
     */
    private fun autoUploadReport() {
        val url = prefs.reportWebUrl.trim()
        if (!prefs.reportAutoUpload || url.isBlank() || !url.startsWith("https://")) return
        val snapshot = runCatching {
            ReportFactory.snapshot(this, prefs, "Automatic report after a boost session ended.")
        }.getOrNull() ?: return
        val appContext = applicationContext
        Thread {
            val text = ReportBuilder.render(snapshot)
            val file = runCatching { ReportBuilder.write(appContext, text) }.getOrNull()
                ?: return@Thread
            val result = ReportUploader.upload(url, file.name, text)
            RunLog.log(
                "REPORT",
                if (result.ok) {
                    "auto-upload ok: ${file.name}"
                } else {
                    "auto-upload failed: ${result.message}"
                },
            )
        }.apply { isDaemon = true }.start()
    }

    companion object {
        const val ACTION_START = "com.gameboost.action.START"
        const val ACTION_STOP = "com.gameboost.action.STOP"

        private const val CHANNEL_SESSION = "session"
        private const val CHANNEL_HEAT = "heat"
        private const val NOTIF_ID = 1001
        private const val HEAT_NOTIF_ID = 1002
        private const val HEAT_POLL_MS = 30_000L
        private const val HEAT_NOTIFY_COOLDOWN_MS = 5 * 60_000L

        fun start(context: Context) {
            val intent = Intent(context, BoostService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, BoostService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(intent) }
        }
    }
}
