package com.gameboost.diag

import android.content.Context
import android.os.Build
import com.gameboost.BuildConfig
import com.gameboost.closeapps.DeveloperOptionsHelper
import com.gameboost.closeapps.ProcessLimitController
import com.gameboost.closeapps.ProcessLimitOptions
import com.gameboost.data.GameProfiles
import com.gameboost.data.Prefs
import com.gameboost.data.UsageAccessReader
import com.gameboost.dnd.DndController
import com.gameboost.net.PrivateDnsController
import com.gameboost.session.SessionManager
import java.util.Locale
import java.util.TimeZone

/**
 * Collects the fixed device/settings part of a report. The ViewModel enriches
 * this with live UI state (detected games, ping result, heat) and the service
 * uses the plain version when a session ends while the app is closed.
 */
object ReportFactory {

    fun snapshot(context: Context, prefs: Prefs, note: String): ReportSnapshot {
        val packageInfo = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
        val versionCode = if (Build.VERSION.SDK_INT >= 28) {
            packageInfo?.longVersionCode ?: BuildConfig.VERSION_CODE.toLong()
        } else {
            packageInfo?.versionCode?.toLong() ?: BuildConfig.VERSION_CODE.toLong()
        }
        val session = SessionManager.state.value
        val dns = PrivateDnsController.read(context)
        val profile = GameProfiles.byId(prefs.activeProfileId ?: "")

        return ReportSnapshot(
            appVersion = packageInfo?.versionName ?: BuildConfig.VERSION_NAME,
            appCode = versionCode,
            packageName = context.packageName,
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            product = Build.PRODUCT.orEmpty(),
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            abi = Build.SUPPORTED_ABIS?.firstOrNull() ?: "unknown",
            locale = Locale.getDefault().toLanguageTag(),
            timezone = TimeZone.getDefault().id,
            generatedAt = System.currentTimeMillis(),
            session = ReportSnapshot.Session(
                active = session.active || prefs.sessionActive,
                game = appLabel(context, prefs.gamePackage),
                startedAt = session.startedAt,
                networkFocus = prefs.networkFocus,
                vpnEstablished = session.vpnEstablished,
                dndActive = session.dndActive,
                notice = session.notice,
            ),
            settings = ReportSnapshot.Settings(
                networkFocus = prefs.networkFocus,
                blockGoogleServices = prefs.blockGoogleServices,
                dnd = prefs.dnd,
                dndAccess = DndController.hasAccess(context),
                dnsProvider = PrivateDnsController.providerById(prefs.dnsProviderId).label,
                dnsHostname = prefs.dnsHostname,
                dnsAutoApply = prefs.dnsAutoApply,
                dnsSystem = dns.summary,
                dnsControl = dns.controlGranted,
                pingHost = prefs.pingHost,
                pingPort = prefs.pingPort,
                pingAutoPort = prefs.pingAutoPort,
                pingProtocol = prefs.pingProtocol,
                pingAttempts = prefs.pingAttempts,
                developerOptions = DeveloperOptionsHelper.isDeveloperOptionsEnabled(context),
                secureSettings = PrivateDnsController.hasControl(context),
                batteryExempt = DeveloperOptionsHelper.isIgnoringBatteryOptimizations(context),
                closePackages = prefs.closePackages.sorted(),
                allowPackages = prefs.allowPackages.sorted(),
                usageAccess = UsageAccessReader.hasAccess(context),
                autoProcessLimit = prefs.autoProcessLimit,
                processLimitChoice = ProcessLimitOptions.label(prefs.processLimitValue),
                currentProcessLimit = ProcessLimitController.readCurrentLimit()
                    ?.let(ProcessLimitOptions::label) ?: "unreadable",
                setProcessLimitGranted = ProcessLimitController.hasLimitPermission(context),
            ),
            games = emptyList(),
            appCount = 0,
            profile = profile?.let { "${it.title} (local profile)" },
            memory = null,
            prep = null,
            lastPing = null,
            heat = null,
            note = note,
            log = RunLog.snapshot(),
        )
    }

    private fun appLabel(context: Context, packageName: String?): String? {
        if (packageName.isNullOrBlank()) return null
        val label = runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        }.getOrNull()
        return if (label.isNullOrBlank()) packageName else "$label ($packageName)"
    }
}
