package com.gameboost

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gameboost.closeapps.CloseAppsHelper
import com.gameboost.closeapps.DeveloperOptionsHelper
import com.gameboost.closeapps.ProcessLimitController
import com.gameboost.closeapps.ProcessLimitOptions
import com.gameboost.data.AppEntry
import com.gameboost.data.AppRepository
import com.gameboost.data.BackgroundAdvisor
import com.gameboost.data.GameProfile
import com.gameboost.data.GameProfiles
import com.gameboost.data.PackageRules
import com.gameboost.data.Prefs
import com.gameboost.data.UsageAccessReader
import com.gameboost.diag.ReportBuilder
import com.gameboost.diag.ReportFactory
import com.gameboost.diag.ReportSharer
import com.gameboost.diag.ReportSnapshot
import com.gameboost.diag.ReportUploader
import com.gameboost.diag.RunLog
import com.gameboost.dnd.DndController
import com.gameboost.net.DnsMode
import com.gameboost.net.DnsProvider
import com.gameboost.net.PingProtocol
import com.gameboost.net.PingResult
import com.gameboost.net.PingTester
import com.gameboost.net.PrivateDnsController
import com.gameboost.net.PrivateDnsState
import com.gameboost.prep.MemoryReading
import com.gameboost.prep.PrepController
import com.gameboost.prep.PrepResult
import com.gameboost.session.BoostService
import com.gameboost.session.ExternalCommandSpec
import com.gameboost.session.SessionManager
import com.gameboost.thermal.HeatReader
import com.gameboost.thermal.HeatReading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app: Application = application
    private val repo = AppRepository(application)
    private val prefs = Prefs(application)

    val session = SessionManager.state

    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    var selectedGame by mutableStateOf<AppEntry?>(null)
        private set
    var networkFocus by mutableStateOf(prefs.networkFocus)
        private set
    var blockGoogleServices by mutableStateOf(prefs.blockGoogleServices)
        private set
    var dndEnabled by mutableStateOf(prefs.dnd)
        private set
    var closePackages by mutableStateOf(prefs.closePackages)
        private set
    var allowPackages by mutableStateOf(prefs.allowPackages)
        private set
    var dndAccess by mutableStateOf(DndController.hasAccess(application))
        private set
    var heat by mutableStateOf<HeatReading?>(null)
        private set
    var message by mutableStateOf<String?>(null)

    var pingHost by mutableStateOf(prefs.pingHost)
    var pingPort by mutableStateOf(prefs.pingPort.toString())
    var pingAutoPort by mutableStateOf(prefs.pingAutoPort)
        private set
    var pingProtocol by mutableStateOf(
        runCatching { PingProtocol.valueOf(prefs.pingProtocol) }.getOrDefault(PingProtocol.TCP),
    )
        private set
    var pingAttempts by mutableStateOf(prefs.pingAttempts)
        private set
    var pingResult by mutableStateOf<PingResult?>(null)
        private set
    var pingBusy by mutableStateOf(false)
        private set

    var dnsState by mutableStateOf(PrivateDnsController.read(application))
        private set
    var dnsProviderId by mutableStateOf(prefs.dnsProviderId)
        private set
    var dnsHostname by mutableStateOf(prefs.dnsHostname)
        private set
    var dnsAutoApply by mutableStateOf(prefs.dnsAutoApply)
        private set

    /** True while "Apply now" has temporarily replaced the device-wide setting. */
    var dnsOverrideActive by mutableStateOf(prefs.dnsOverridden)
        private set

    /** True when the Mobile Legends profile last set the dashboard settings. */
    var mlbbMode by mutableStateOf(false)
        private set

    /** Id of the active game preset (MLBB, PUBG, Free Fire, CODM, ...), null for custom. */
    var activeProfileId by mutableStateOf<String?>(prefs.activeProfileId)
        private set

    /** True once the initial launchable-app list has been loaded. */
    var appsLoaded by mutableStateOf(false)
        private set

    /** Installed OEM Game Space / Game Mode app we can connect with (open alongside boost). */
    var oemGameModeApp by mutableStateOf<AppEntry?>(null)
        private set

    var reportNote by mutableStateOf("")
    var reportWebUrl by mutableStateOf(prefs.reportWebUrl)
        private set
    var reportAutoUpload by mutableStateOf(prefs.reportAutoUpload)
        private set
    var uploadBusy by mutableStateOf(false)
        private set
    var uploadStatus by mutableStateOf<String?>(null)
        private set

    var memory by mutableStateOf<MemoryReading?>(null)
        private set
    var prep by mutableStateOf<PrepResult?>(null)
        private set
    var prepOnOpen by mutableStateOf(prefs.prepOnOpen)
        private set
    var aggressiveRamClear by mutableStateOf(prefs.aggressiveRamClear)
        private set

    var usageAccessGranted by mutableStateOf(false)
        private set
    var recentActivity by mutableStateOf<Map<String, BackgroundAdvisor.ActivityInfo>>(emptyMap())
        private set

    var developerOptionsEnabled by mutableStateOf(
        DeveloperOptionsHelper.isDeveloperOptionsEnabled(application),
    )
        private set
    var secureSettingsGranted by mutableStateOf(false)
        private set
    var autoProcessLimit by mutableStateOf(prefs.autoProcessLimit)
        private set
    var closeDevOptionsAfter by mutableStateOf(prefs.closeDevOptionsAfter)
        private set
    var autoCloseOutOfGame by mutableStateOf(prefs.autoCloseOutOfGame)
        private set
    var allowExternalApps by mutableStateOf(prefs.allowExternalApps)
        private set
    var processLimitValue by mutableStateOf(ProcessLimitOptions.sanitize(prefs.processLimitValue))
        private set
    var limitControlGranted by mutableStateOf(ProcessLimitController.hasLimitPermission(application))
        private set
    var currentProcessLimit by mutableStateOf(ProcessLimitController.readCurrentLimit())
        private set
    var batteryExempt by mutableStateOf(
        DeveloperOptionsHelper.isIgnoringBatteryOptimizations(application),
    )
        private set

    private var protectedBase: Set<String> = emptySet()

    /** Games detected on this phone (category or known publisher). */
    val games: List<AppEntry>
        get() = apps.filter { it.isGame }

    /** Apps offered in the "close apps" picker: user apps only, never protected ones. */
    val stoppableApps: List<AppEntry>
        get() = apps.filter {
            !it.isSystem &&
                it.packageName !in protectedBase &&
                it.packageName != selectedGame?.packageName
        }

    /** Apps that can be added to the network-focus allow list. */
    val allowCandidates: List<AppEntry>
        get() = apps.filter {
            it.packageName != selectedGame?.packageName && it.packageName != app.packageName
        }

    val selectedDnsProvider: DnsProvider
        get() = PrivateDnsController.providerById(dnsProviderId)

    /**
     * Non-system, non-protected user apps that Android usage stats say were used in
     * the last 30 minutes, most recent first. Stopping only these avoids the
     * restart churn (and heat) of killing sleeping cached apps.
     */
    val activeBackgroundApps: List<AppEntry>
        get() {
            if (!usageAccessGranted || recentActivity.isEmpty()) return emptyList()
            val now = System.currentTimeMillis()
            val protectedAll = buildSet {
                addAll(protectedBase)
                selectedGame?.packageName?.let(::add)
            }
            return apps.asSequence()
                .filter { !it.isSystem }
                .filter { it.packageName !in protectedAll }
                .filter { it.packageName !in allowPackages }
                .mapNotNull { entry ->
                    val info = recentActivity[entry.packageName] ?: return@mapNotNull null
                    if (BackgroundAdvisor.isUsedWithin(info, now)) entry to info else null
                }
                .sortedByDescending { it.second.lastTimeUsedMs }
                .map { it.first }
                .toList()
        }

    val adbGrantCommand: String
        get() = PrivateDnsController.adbGrantCommand(app.packageName)

    /** Single-line ADB command granting both process-limit and Developer-options control. */
    val processLimitAdbCommand: String
        get() = ProcessLimitController.adbGrantCommand(app.packageName)

    /** The Mobile Legends install found on this phone, if any. */
    val mlbbGame: AppEntry?
        get() = apps.find {
            GameProfiles.forPackage(it.packageName)?.id == GameProfiles.mobileLegends.id
        }

    val mlbbInstalled: Boolean
        get() = mlbbGame != null

    /** The currently active game preset object, if any. */
    val activeGameProfile: GameProfile?
        get() = GameProfiles.byId(activeProfileId ?: "")

    /** First installed launchable variant of [profile] on this phone. */
    fun installedGameForProfile(profile: GameProfile): AppEntry? =
        profile.packages.firstNotNullOfOrNull { pkg -> apps.find { it.packageName == pkg } }
            ?: apps.firstOrNull { GameProfiles.forPackage(it.packageName)?.id == profile.id }

    /** Quick-Settings tile label / help text builders for external connections. */
    val externalStartAction: String get() = ExternalCommandSpec.ACTION_EXTERNAL_START
    val externalStopAction: String get() = ExternalCommandSpec.ACTION_EXTERNAL_STOP
    val externalToggleAction: String get() = ExternalCommandSpec.ACTION_EXTERNAL_TOGGLE

    init {
        RunLog.init(application)
        RunLog.log(
            "APP",
            "opened ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) on " +
                "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
        )
        viewModelScope.launch {
            val loadedApps = withContext(Dispatchers.IO) { repo.launchableApps() }
            protectedBase = withContext(Dispatchers.IO) {
                repo.protectedPackages(prefs.gamePackage)
            }
            apps = loadedApps
            selectedGame = apps.find { it.packageName == prefs.gamePackage }
            if (selectedGame == null && prefs.gamePackage != null) {
                prefs.gamePackage = null
            }
            val savedProfile = GameProfiles.byId(prefs.activeProfileId ?: "")
            val matchesGame = savedProfile != null && selectedGame != null &&
                savedProfile.packages.any { known ->
                    selectedGame!!.packageName == known || selectedGame!!.packageName.startsWith("$known.")
                }
            if (savedProfile != null && matchesGame) {
                activeProfileId = savedProfile.id
                mlbbMode = savedProfile.id == GameProfiles.mobileLegends.id
            } else {
                activeProfileId = null
                mlbbMode = false
                prefs.activeProfileId = null
            }
            oemGameModeApp = withContext(Dispatchers.IO) { repo.findOemGameMode() }
            appsLoaded = true
            RunLog.log(
                "APPS",
                "loaded ${apps.size} launchable apps, ${games.size} games; " +
                    "MLBB installed=$mlbbInstalled",
            )
            val installed = apps.mapTo(HashSet()) { it.packageName }
            closePackages = closePackages.filter { it in installed }.toSet()
            allowPackages = allowPackages.filter { it in installed }.toSet()
            prefs.closePackages = closePackages
            prefs.allowPackages = allowPackages
            refreshEnvironment()

            // Safety net: DND belongs to a boost session. If a previous process
            // died without restoring it, put the old filter back now.
            if (!prefs.sessionActive && prefs.dndApplied) {
                DndController.restore(app, prefs)
                RunLog.log("DND", "restored leftover DND on app open (no active session)")
                dndAccess = DndController.hasAccess(app)
            }

            // Same safety net for process limit / Developer options if a previous
            // process died without running cleanup (reboot also resets the limit).
            if (!prefs.sessionActive && prefs.limitOverridden) {
                val restored = ProcessLimitController.restore(app, prefs)
                RunLog.log(
                    "PROCESS",
                    "leftover process-limit override on app open: " +
                        if (restored) "restored" else "restore incomplete",
                )
                refreshDeveloper()
            }

            if (prefs.prepOnOpen) {
                prep = performPrep(allowAggressive = false)
            }
        }
    }

    fun selectGameByPackage(packageName: String) {
        val entry = apps.find { it.packageName == packageName } ?: return
        selectedGame = entry
        prefs.gamePackage = entry.packageName
        if (entry.packageName in closePackages) {
            closePackages = closePackages - entry.packageName
            prefs.closePackages = closePackages
        }
        if (entry.packageName in allowPackages) {
            allowPackages = allowPackages - entry.packageName
            prefs.allowPackages = allowPackages
        }
        val profile = GameProfiles.forPackage(entry.packageName)
        if (profile?.id != activeProfileId) {
            activeProfileId = null
            mlbbMode = false
            prefs.activeProfileId = null
        } else {
            mlbbMode = profile?.id == GameProfiles.mobileLegends.id
        }
        RunLog.log("GAME", "selected ${entry.label} (${entry.packageName})")
    }

    fun updateNetworkFocus(enabled: Boolean) {
        networkFocus = enabled
        prefs.networkFocus = enabled
        RunLog.log("SETTING", "network focus ${if (enabled) "on" else "off"}")
        if (SessionManager.state.value.active) {
            message = if (enabled) {
                "Network focus is saved, but this session started without it. Stop the boost " +
                    "and tap Boost & Play again to start the local VPN now."
            } else {
                "Network focus is saved off, but the running session keeps its VPN until you " +
                    "stop the boost."
            }
        }
    }

    /**
     * Strict mode also drops Google Play services traffic. That stops Google push
     * notifications, but it can break Google sign-in, Play Games and purchases.
     */
    fun updateBlockGoogleServices(enabled: Boolean) {
        blockGoogleServices = enabled
        prefs.blockGoogleServices = enabled
        RunLog.log("SETTING", "block Google Play services ${if (enabled) "on" else "off"}")
        message = if (enabled) {
            "Strict network focus will also block Google Play services on the next boost. " +
                "Google push notifications stop, and game sign-in, Play Games or purchases may fail."
        } else {
            "Google Play services will be allowed again on the next boost, so push " +
                "notifications can return."
        }
    }

    /**
     * The honest "Mobile Legends mode": selects the installed game and turns on
     * the local settings that can actually help. It never claims a special
     * connection to Moonton or a lower in-match ping.
     */
    fun applyMobileLegendsProfile() {
        applyGameProfile(GameProfiles.mobileLegends.id)
    }

    /**
     * Applies any preset in [GameProfiles.all] to its installed game: selects the
     * game, sets heat-safe switches (network focus OFF, Google push allowed, DND
     * on when granted, auto process limit ON, Cloudflare DNS when granted).
     */
    fun applyGameProfile(profileId: String): Boolean {
        val profile = GameProfiles.byId(profileId) ?: run {
            message = "Unknown game profile: $profileId"
            return false
        }
        val game = installedGameForProfile(profile) ?: run {
            message = "${profile.title} is not installed on this phone."
            return false
        }
        selectGameByPackage(game.packageName)

        networkFocus = profile.enableNetworkFocus
        prefs.networkFocus = networkFocus
        // Strict Google push blocking is off with heat-safe presets: dropped
        // push traffic makes Play services retry and warm the radio.
        blockGoogleServices = false
        prefs.blockGoogleServices = false

        dndEnabled = profile.enableDnd
        prefs.dnd = dndEnabled
        dndAccess = DndController.hasAccess(app)

        autoProcessLimit = profile.enableAutoProcessLimit
        prefs.autoProcessLimit = autoProcessLimit

        selectDnsProvider(profile.dnsProviderId)
        val control = PrivateDnsController.hasControl(app)
        secureSettingsGranted = control
        dnsAutoApply = profile.applyDnsWhenGranted && control
        prefs.dnsAutoApply = dnsAutoApply

        mlbbMode = profile.id == GameProfiles.mobileLegends.id
        activeProfileId = profile.id
        prefs.activeProfileId = profile.id
        limitControlGranted = ProcessLimitController.hasLimitPermission(app)
        RunLog.log(
            "PROFILE",
            "${profile.id} applied game=${game.packageName} networkFocus=$networkFocus " +
                "blockGoogle=$blockGoogleServices dnd=$dndEnabled " +
                "autoLimit=$autoProcessLimit limitValue=$processLimitValue " +
                "dns=${selectedDnsProvider.label} dnsAuto=$dnsAutoApply",
        )

        val notes = buildList {
            add("${profile.shortName} preset applied for ${game.label}. Network focus left OFF to avoid VPN retry heat.")
            if (limitControlGranted) {
                add(
                    "Background process limit will switch to " +
                        "${ProcessLimitOptions.label(processLimitValue)} during boost and restore after.",
                )
            } else {
                add(
                    "Auto background limit is ON, but needs the one-time ADB grant in " +
                        "'Background apps & battery limits' to switch automatically.",
                )
            }
            if (!dndAccess) add("Grant DND access so calls stay silent during a match.")
            if (dnsAutoApply) {
                add("Cloudflare Private DNS will apply when the boost starts.")
            } else {
                add("Private DNS is unchanged; grant ADB control or use the DNS card to enable it.")
            }
        }
        message = notes.joinToString(" ")
        return true
    }

    fun toggleGameProfile(profileId: String) {
        if (activeProfileId == profileId) clearActiveGameProfile() else applyGameProfile(profileId)
    }

    /** The MLBB card button is a real toggle: on turns it off, off turns it on. */
    fun toggleMobileLegendsProfile() {
        if (activeProfileId == GameProfiles.mobileLegends.id || mlbbMode) {
            clearActiveGameProfile()
        } else {
            applyMobileLegendsProfile()
        }
    }

    /**
     * Turns the active game preset off and undoes the switches it set. The
     * selected game and the close/allow lists are left untouched.
     */
    fun clearMobileLegendsProfile(notify: Boolean = true) = clearActiveGameProfile(notify)

    fun clearActiveGameProfile(notify: Boolean = true) {
        val presetName = activeGameProfile?.shortName
            ?: GameProfiles.byId(prefs.activeProfileId ?: "")?.shortName
            ?: "Game preset"
        val wasOn = activeProfileId != null || mlbbMode || prefs.activeProfileId != null
        activeProfileId = null
        mlbbMode = false
        prefs.activeProfileId = null
        if (!wasOn) return

        networkFocus = false
        prefs.networkFocus = false

        dndEnabled = false
        prefs.dnd = false
        if (prefs.dndApplied) {
            DndController.restore(app, prefs)
        }
        SessionManager.update { it.copy(dndActive = false) }
        dndAccess = DndController.hasAccess(app)

        autoProcessLimit = false
        prefs.autoProcessLimit = false
        if (!SessionManager.state.value.active && !prefs.sessionActive && prefs.limitOverridden) {
            ProcessLimitController.restore(app, prefs)
        }
        if (!prefs.limitOverridden) {
            SessionManager.update {
                it.copy(processLimitActive = false, processLimitLabel = null, developerOptionsSessionOn = false)
            }
        }
        refreshDeveloper()

        selectDnsProvider(Prefs.DNS_AUTO)
        dnsAutoApply = false
        prefs.dnsAutoApply = false

        RunLog.log("PROFILE", "$presetName preset off; focus/dnd/dns/auto-limit preset reset")
        if (notify) {
            message = if (SessionManager.state.value.active) {
                "$presetName preset off. Network focus, DND, auto process limit and the DNS preference " +
                    "are reset. The running session keeps its VPN until you stop it."
            } else {
                "$presetName preset off. Network focus, DND, auto process limit and the DNS preference " +
                    "are reset; previous process limit restored."
            }
        }
    }

    fun openPlayStore(packageName: String) {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { app.startActivity(market) }.isSuccess) return
        val web = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$packageName"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { app.startActivity(web) }.isFailure) {
            message = "Could not open the Play Store."
        }
    }

    fun updateDndEnabled(enabled: Boolean) {
        dndEnabled = enabled
        prefs.dnd = enabled
        RunLog.log("SETTING", "Do Not Disturb ${if (enabled) "on" else "off"}")

        if (!enabled) {
            // Turning it off during a running session must release the system
            // filter immediately, not only when the session stops.
            if (prefs.dndApplied) {
                DndController.restore(app, prefs)
                SessionManager.update { it.copy(dndActive = false) }
                RunLog.log("DND", "released immediately because the toggle was turned off")
            }
            return
        }

        dndAccess = DndController.hasAccess(app)
        if (!dndAccess) {
            message = "Grant Do Not Disturb access, then boost again."
            return
        }
        if (SessionManager.state.value.active) {
            val on = DndController.enable(app, prefs)
            SessionManager.update { it.copy(dndActive = on) }
            RunLog.log("DND", if (on) "enabled for the running session" else "enable failed")
        }
    }

    fun toggleClosePackage(packageName: String) {
        val add = packageName !in closePackages
        closePackages = if (add) closePackages + packageName else closePackages - packageName
        prefs.closePackages = closePackages
        RunLog.log("SETTING", "close list ${if (add) "add" else "remove"} $packageName")
    }

    fun toggleAllowPackage(packageName: String) {
        val add = packageName !in allowPackages
        allowPackages = if (add) allowPackages + packageName else allowPackages - packageName
        prefs.allowPackages = allowPackages
        RunLog.log("SETTING", "allow list ${if (add) "add" else "remove"} $packageName")
    }

    fun persistConfig() {
        prefs.gamePackage = selectedGame?.packageName
        prefs.networkFocus = networkFocus
        prefs.dnd = dndEnabled
        prefs.closePackages = closePackages
        prefs.allowPackages = allowPackages
        prefs.pingHost = pingHost.trim()
        pingPort.toIntOrNull()?.let { prefs.pingPort = it }
        prefs.pingAutoPort = pingAutoPort
        prefs.pingProtocol = pingProtocol.name
        prefs.pingAttempts = pingAttempts
        prefs.dnsProviderId = dnsProviderId
        prefs.dnsHostname = dnsHostname.trim()
        prefs.dnsAutoApply = dnsAutoApply
        prefs.autoProcessLimit = autoProcessLimit
        prefs.processLimitValue = processLimitValue
    }

    fun startSession() {
        val game = selectedGame ?: run {
            message = "Choose a game first."
            return
        }
        if (dndEnabled && !DndController.hasAccess(app)) {
            dndAccess = false
            message = "Do Not Disturb is on but access is not granted. Grant it, then boost again."
            requestDndAccess()
            return
        }
        prep = performPrep()
        dndAccess = DndController.hasAccess(app)
        persistConfig()
        prefs.sessionActive = true
        RunLog.log(
            "SESSION",
            "start requested game=${game.packageName} networkFocus=$networkFocus " +
                "dnd=$dndEnabled dnsAuto=$dnsAutoApply " +
                "autoLimit=$autoProcessLimit processLimit=$processLimitValue",
        )
        try {
            BoostService.start(app)
        } catch (t: Throwable) {
            prefs.sessionActive = false
            RunLog.log("SESSION", "start failed: ${t.message}")
            message = "Could not start the boost service: ${t.message}"
            return
        }

        // Apply DND before the game opens so notifications never cover the match.
        // The service applies it again, which is harmless; it remembers the
        // previous filter once and restores it when the session stops.
        if (dndEnabled) {
            val dndOn = DndController.enable(app, prefs)
            dndAccess = DndController.hasAccess(app)
            RunLog.log("DND", if (dndOn) "pre-applied before game launch" else "pre-apply failed")
        }

        // Set the background process limit BEFORE launching MLBB so Android trims
        // idle cached apps before the game loads its own memory. Snapshot was saved
        // once and is restored on Stop / exit / swipe-away. BoostService re-applies
        // idempotently so the session still gets it if started from a service restart.
        if (autoProcessLimit) {
            val limitRes = ProcessLimitController.applyForSession(app, prefs, processLimitValue)
            RunLog.log(
                "PROCESS",
                "pre-applied before game launch: limitOk=${limitRes.limitApplied} " +
                    "target=${ProcessLimitOptions.label(processLimitValue)} " +
                    "devOptionsOn=${limitRes.developerOptionsOn}",
            )
            SessionManager.update {
                it.copy(
                    processLimitActive = limitRes.limitApplied,
                    processLimitLabel = if (limitRes.limitApplied) {
                        ProcessLimitOptions.label(limitRes.activeLimit)
                    } else {
                        null
                    },
                    developerOptionsSessionOn = limitRes.developerOptionsOn,
                )
            }
            refreshDeveloper()
        }

        val launch = app.packageManager.getLaunchIntentForPackage(game.packageName)
        if (launch == null) {
            RunLog.log("SESSION", "no launch intent for ${game.packageName}")
            message = "${game.label} has no launch intent."
        } else {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { app.startActivity(launch) }
                .onFailure {
                    RunLog.log("SESSION", "could not open ${game.packageName}: ${it.message}")
                    message = "Boost started, but ${game.label} could not be opened."
                }
        }
    }

    fun stopSession() {
        RunLog.log("SESSION", "stop requested")
        if (SessionManager.state.value.active) {
            BoostService.stop(app)
        } else {
            DndController.restore(app, prefs)
            PrivateDnsController.restore(app, prefs)
            prefs.clearSession()
            SessionManager.reset()
        }
        // Synchronous guarantee so Developer options / limit never stay changed
        // waiting on an async service intent. Restore is a no-op once done.
        if (prefs.limitOverridden) {
            val restored = ProcessLimitController.restore(app, prefs)
            RunLog.log("PROCESS", "restore on stop: ok=$restored")
        }
        SessionManager.update {
            it.copy(processLimitActive = false, processLimitLabel = null, developerOptionsSessionOn = false)
        }
        refreshDeveloper()
    }

    /**
     * DND belongs to the boost session only. When the app is left without a
     * running session, any leftover filter is put back so the phone is never
     * left silent after the booster closes.
     */
    fun releaseDndIfNoSession() {
        if (SessionManager.state.value.active || prefs.sessionActive) return
        if (prefs.limitOverridden) {
            ProcessLimitController.restore(app, prefs)
            SessionManager.update {
                it.copy(processLimitActive = false, processLimitLabel = null, developerOptionsSessionOn = false)
            }
            RunLog.log("PROCESS", "restored limit/Developer options on leaving app with no session")
        }
        if (!prefs.dndApplied) return
        DndController.restore(app, prefs)
        SessionManager.update { it.copy(dndActive = false) }
        RunLog.log("DND", "restored on leaving the app with no active session")
    }

    /**
     * Called when the activity is really finished (Back or swipe away). The
     * session and DND must not outlive the app when the user exits; if the game
     * session is running it is stopped and the old interruption filter restored.
     */
    fun onAppExit() {
        val sessionRunning = SessionManager.state.value.active || prefs.sessionActive
        RunLog.log(
            "APP",
            "activity finished; ${if (sessionRunning) "stopping session" else "no session"}",
        )
        if (sessionRunning) {
            stopSession()
        }
        // Restore synchronously as a guarantee, even if the service has not
        // finished its asynchronous cleanup yet.
        DndController.restore(app, prefs)
        SessionManager.update { it.copy(dndActive = false) }
        RunLog.log("DND", "restored on app exit")

        if (prefs.limitOverridden) {
            val restored = ProcessLimitController.restore(app, prefs)
            RunLog.log("PROCESS", if (restored) "limit and Developer options restored on app exit" else "limit restore incomplete on app exit")
        }
        SessionManager.update {
            it.copy(processLimitActive = false, processLimitLabel = null, developerOptionsSessionOn = false)
        }
        refreshDeveloper()

        // "Apply now" is only a temporary override: put the phone's own Private
        // DNS mode back when the app is really closed. Restore is a no-op if the
        // user never changed it.
        if (prefs.dnsOverridden) {
            val restored = PrivateDnsController.restore(app, prefs)
            refreshDns()
            RunLog.log("DNS", if (restored) "temporary override restored on app exit" else "restore failed on app exit")
        }

        // Game presets never survive closing the app.
        if (activeProfileId != null || mlbbMode || prefs.activeProfileId != null) {
            clearActiveGameProfile(notify = false)
            RunLog.log("PROFILE", "game preset off on app exit")
        }
    }

    fun refreshEnvironment() {
        dndAccess = DndController.hasAccess(app)
        refreshHeat()
        refreshDns()
        refreshDeveloper()
        refreshUsageStats()
        memory = PrepController.readMemory(app)
        batteryExempt = DeveloperOptionsHelper.isIgnoringBatteryOptimizations(app)
    }

    fun refreshUsageStats() {
        val granted = UsageAccessReader.hasAccess(app)
        usageAccessGranted = granted
        if (!granted) {
            recentActivity = emptyMap()
            return
        }
        viewModelScope.launch {
            recentActivity = withContext(Dispatchers.IO) { UsageAccessReader.readActivity(app) }
        }
    }

    fun updatePrepOnOpen(enabled: Boolean) {
        prepOnOpen = enabled
        prefs.prepOnOpen = enabled
        RunLog.log("PREP", "tidy on app open ${if (enabled) "on" else "off"}")
    }

    fun updateAggressiveRamClear(enabled: Boolean) {
        aggressiveRamClear = enabled
        prefs.aggressiveRamClear = enabled
        RunLog.log("PREP", "aggressive RAM clear ${if (enabled) "on" else "off"}")
        if (enabled && !PrepController.canKillBackground()) {
            message = "Android 14+ blocks app-requested kills, and mass-killing causes restart heat. " +
                "Use Battery > Restricted or stop only active apps instead."
        }
    }

    /** Button action: run the real tidy steps and explain exactly what happened. */
    fun runPrep() {
        prep = performPrep(force = true)
        message = prep?.summary
        // Android reports the new figure a moment later, so refresh the real number.
        viewModelScope.launch {
            delay(1_500)
            memory = PrepController.readMemory(app)
        }
    }

    /**
     * The tidy is rate-limited on purpose. Stopping apps makes Android restart
     * their services, which costs CPU and battery and can make the phone hotter.
     * The automatic runs (app open and boost) therefore share a cooldown; the
     * explicit "Run ready check" button always runs the full tidy.
     */
    private fun performPrep(force: Boolean = false, allowAggressive: Boolean = true): PrepResult {
        val before = PrepController.readMemory(app)
        val now = System.currentTimeMillis()
        val recentlyTidied = now - prefs.lastPrepAt in 0 until PREP_COOLDOWN_MS
        val skipTidy = recentlyTidied && !force
        val aggressive = aggressiveRamClear && allowAggressive

        val freed = if (skipTidy) 0L else PrepController.clearOwnCache(app)

        // Safe mode uses the user's close list. Aggressive mode adds every other
        // launchable user app except allowed apps; protected packages are filtered
        // below. Android 14+ ignores both. Opening the app never uses aggressive
        // mode: stopping everything just to browse settings would only add churn.
        val requested = when {
            skipTidy -> emptySet()
            aggressive -> apps.asSequence()
                .filter { !it.isSystem }
                .map { it.packageName }
                .filter { it !in allowPackages }
                .toSet()
            else -> closePackages
        }
        val targets = if (requested.isEmpty()) {
            emptySet()
        } else {
            // Use the already-loaded app list for system/protected checks instead
            // of one PackageManager binder call per package on the UI thread.
            val systemPackages = apps.asSequence()
                .filter { it.isSystem }
                .map { it.packageName }
                .toSet()
            val protectedPackages = buildSet {
                addAll(protectedBase)
                add(app.packageName)
                prefs.gamePackage?.let(::add)
            }
            PackageRules.stoppableTargets(
                requested,
                protectedPackages,
                systemPackages,
                allowPackages,
                app.packageName,
                gamePackage = selectedGame?.packageName ?: prefs.gamePackage,
            )
        }
        val killed = if (PrepController.canKillBackground() && targets.isNotEmpty()) {
            CloseAppsHelper.killBackground(app, targets)
        } else {
            0
        }
        if (!skipTidy) prefs.lastPrepAt = now

        val after = PrepController.readMemory(app)
        memory = after
        dndAccess = DndController.hasAccess(app)
        val dndReady = !dndEnabled || dndAccess

        val summary = buildString {
            if (skipTidy) {
                append("Tidy skipped: it ran less than 5 minutes ago to avoid app restart churn. ")
            } else {
                append("Own cache cleared: ${PrepController.formatBytes(freed)}. ")
            }
            if (targets.isNotEmpty()) {
                if (PrepController.canKillBackground()) {
                    append("Asked Android to stop $killed of ${targets.size} close-list app(s). ")
                } else if (!skipTidy) {
                    append(
                        "Android 14+ does not allow apps to stop other apps automatically; " +
                            "stop active apps from the list or set Battery > Restricted once (no restart heat). ",
                    )
                }
            }
            append(
                when {
                    !dndEnabled -> "Do Not Disturb is off. "
                    dndReady -> "Do Not Disturb is armed. "
                    else -> "Do Not Disturb needs access. "
                },
            )
            append(
                "Free RAM now: ${after?.let { PrepController.formatBytes(it.availableBytes) } ?: "unavailable"}. " +
                    "Android reclaims memory itself; this is a real best-effort clear, not a RAM multiplier.",
            )
        }
        val result = PrepResult(before, after, freed, targets.size, killed, dndReady, summary)
        RunLog.log(
            "PREP",
            "cacheFreed=$freed candidates=${targets.size} killed=$killed skip=$skipTidy " +
                "aggressive=$aggressive before=${before?.availableBytes} " +
                "after=${after?.availableBytes} dndReady=$dndReady",
        )
        return result
    }

    fun refreshDeveloper() {
        developerOptionsEnabled = DeveloperOptionsHelper.isDeveloperOptionsEnabled(app)
        secureSettingsGranted = PrivateDnsController.hasControl(app)
        limitControlGranted = ProcessLimitController.hasLimitPermission(app)
        currentProcessLimit = ProcessLimitController.readCurrentLimit()
    }

    fun updateAutoProcessLimit(enabled: Boolean) {
        autoProcessLimit = enabled
        prefs.autoProcessLimit = enabled
        RunLog.log("PROCESS", "auto process limit ${if (enabled) "on" else "off"}")
        if (!enabled) {
            if (prefs.limitOverridden) {
                val restored = ProcessLimitController.restore(app, prefs)
                RunLog.log("PROCESS", "limit restored immediately after toggle off: ok=$restored")
            }
            SessionManager.update {
                it.copy(processLimitActive = false, processLimitLabel = null, developerOptionsSessionOn = false)
            }
            refreshDeveloper()
            message = "Auto background process limit is OFF. Any limit set by this app was restored."
            return
        }
        message = when {
            !limitControlGranted ->
                "Auto background limit is ON, but Android needs a one-time ADB grant before it " +
                    "can switch limits automatically. Open 'Background apps & battery limits' " +
                    "and tap Copy ADB command."
            !secureSettingsGranted ->
                "Auto background limit is ON (${ProcessLimitOptions.label(processLimitValue)}). " +
                    "The limit itself works; granting WRITE_SECURE_SETTINGS too also switches " +
                    "Developer options ON temporarily."
            else ->
                "Auto background limit on: Android will use " +
                    "${ProcessLimitOptions.label(processLimitValue)} while boosting, and put " +
                    "back your previous limit and Developer options setting after."
        }
    }

    fun updateCloseDevOptionsAfter(enabled: Boolean) {
        closeDevOptionsAfter = enabled
        prefs.closeDevOptionsAfter = enabled
        RunLog.log("PROCESS", "close Developer options after game ${if (enabled) "on" else "off"}")
    }

    fun updateProcessLimitValue(value: Int) {
        val clean = ProcessLimitOptions.sanitize(value)
        processLimitValue = clean
        prefs.processLimitValue = clean
        RunLog.log("PROCESS", "user chose ${ProcessLimitOptions.label(clean)} ($clean)")
        if (autoProcessLimit && prefs.limitOverridden && SessionManager.state.value.active) {
            val result = ProcessLimitController.applyForSession(app, prefs, clean)
            SessionManager.update {
                it.copy(
                    processLimitActive = result.limitApplied,
                    processLimitLabel = if (result.limitApplied) {
                        ProcessLimitOptions.label(result.activeLimit)
                    } else {
                        null
                    },
                    developerOptionsSessionOn = result.developerOptionsOn,
                )
            }
            refreshDeveloper()
            message = if (result.limitApplied) {
                "Background process limit updated now to ${ProcessLimitOptions.label(clean)} " +
                    "for the running session; restores when the boost stops."
            } else {
                "Saved ${ProcessLimitOptions.label(clean)}, but Android did not apply it right now."
            }
        }
    }

    fun copyProcessLimitAdbCommand() {
        copyToClipboard("ADB process limit grant", processLimitAdbCommand)
        message =
            "Command copied. Turn on USB debugging, run this once in your PC terminal, " +
                "then reopen Dominant Booster. Grant stays until you uninstall the app."
    }

    fun refreshDns() {
        dnsState = PrivateDnsController.read(app)
        secureSettingsGranted = dnsState.controlGranted
        dnsOverrideActive = prefs.dnsOverridden
    }

    fun openDeveloperOptions() {
        message = if (DeveloperOptionsHelper.openDeveloperOptions(app)) {
            "Manual option: open Background process limit and pick At most 1 process. " +
                "With the one-time ADB grant the app sets and restores this automatically."
        } else {
            "Could not open Developer options on this phone."
        }
    }

    fun openAppSettings() {
        if (!DeveloperOptionsHelper.openAppSettings(app)) {
            message = "Could not open App settings."
        }
    }

    fun requestBatteryExemption() {
        message = if (DeveloperOptionsHelper.requestBatteryExemption(app)) {
            "Approve the battery optimization prompt so the boost survives when the app is closed."
        } else {
            "Could not open battery optimization settings on this phone."
        }
    }

    fun selectDnsProvider(id: String) {
        val provider = PrivateDnsController.providerById(id)
        dnsProviderId = provider.id
        prefs.dnsProviderId = provider.id
        val host = when {
            provider.mode != DnsMode.HOSTNAME -> ""
            provider.host.isNotBlank() -> provider.host
            else -> ""
        }
        dnsHostname = host
        prefs.dnsHostname = host
        RunLog.log("DNS", "provider selected ${provider.id} (${provider.label})")
    }

    fun updateDnsHostname(value: String) {
        dnsHostname = value
        prefs.dnsHostname = value
    }

    fun updateDnsAutoApply(enabled: Boolean) {
        dnsAutoApply = enabled
        prefs.dnsAutoApply = enabled
        RunLog.log("DNS", "auto apply ${if (enabled) "on" else "off"}")
        message = if (enabled) {
            "Private DNS will be applied when a boost starts and restored when it stops."
        } else {
            "Private DNS will not be changed by boost sessions."
        }
    }

    fun applyDns() {
        val provider = selectedDnsProvider
        if (provider.mode == DnsMode.HOSTNAME && dnsHostname.isBlank()) {
            message = "Enter the DNS-over-TLS hostname first."
            return
        }
        if (!PrivateDnsController.hasControl(app)) {
            if (provider.mode == DnsMode.HOSTNAME) copyToClipboard("Private DNS hostname", dnsHostname.trim())
            PrivateDnsController.openSettings(app)
            message = if (provider.mode == DnsMode.HOSTNAME) {
                "Hostname copied. In Private DNS choose Hostname and paste it. A change made " +
                    "there is not tracked by the app."
            } else {
                "Opening Private DNS settings. Change it there, or use the one-time ADB grant. " +
                    "A change made there is not tracked by the app."
            }
            return
        }
        val result = PrivateDnsController.apply(app, prefs, provider, dnsHostname)
        refreshDns()
        RunLog.log("DNS", "apply ${provider.id}: ${if (result.ok) "ok" else "failed"} - ${result.message}")
        message = result.message
    }

    fun restoreDns() {
        if (!PrivateDnsController.hasControl(app)) {
            PrivateDnsController.openSettings(app)
            RunLog.log("DNS", "restore requested without WRITE_SECURE_SETTINGS")
            message = "Opening Private DNS settings so you can restore it manually."
            return
        }
        val ok = PrivateDnsController.restore(app, prefs)
        refreshDns()
        RunLog.log("DNS", "restore ${if (ok) "ok" else "nothing to restore"}")
        message = if (ok) {
            "Previous Private DNS setting restored."
        } else {
            "No Private DNS change made by this app needs restoring."
        }
    }

    fun openDnsSettings() {
        if (!PrivateDnsController.openSettings(app)) {
            message = "Could not open Private DNS settings on this phone."
        }
    }

    fun copyAdbCommand() {
        copyToClipboard("ADB grant", adbGrantCommand)
        message = "ADB command copied. Run it once with USB debugging on, then reopen the app."
    }

    fun updatePingAutoPort(enabled: Boolean) {
        pingAutoPort = enabled
        prefs.pingAutoPort = enabled
        RunLog.log("PING", "automatic port ${if (enabled) "on" else "off"}")
    }

    fun updatePingProtocol(protocol: PingProtocol) {
        pingProtocol = protocol
        prefs.pingProtocol = protocol.name
        RunLog.log("PING", "protocol ${protocol.name}")
    }

    fun updatePingAttempts(attempts: Int) {
        pingAttempts = attempts
        prefs.pingAttempts = attempts
        RunLog.log("PING", "attempts $attempts")
    }

    fun runPing() {
        val host = pingHost.trim()
        if (host.isBlank()) {
            message = "Enter a host name or IP address."
            return
        }
        val port = if (pingAutoPort) {
            null
        } else {
            val parsed = pingPort.toIntOrNull()
            if (parsed == null || parsed !in 1..65535) {
                message = "Enter a port between 1 and 65535, or turn on automatic port."
                return
            }
            parsed
        }
        if (pingBusy) return
        prefs.pingHost = host
        port?.let { prefs.pingPort = it }
        prefs.pingAutoPort = pingAutoPort
        prefs.pingProtocol = pingProtocol.name
        prefs.pingAttempts = pingAttempts
        pingBusy = true
        RunLog.log(
            "PING",
            "test host=$host port=${port?.toString() ?: "auto"} " +
                "protocol=${pingProtocol.name} attempts=$pingAttempts",
        )
        viewModelScope.launch {
            val result = PingTester.test(
                host = host,
                port = port,
                protocol = pingProtocol,
                attempts = pingAttempts,
            )
            pingResult = result
            pingBusy = false
            RunLog.log("PING", ReportBuilder.describePing(result))
        }
    }

    fun killBackgroundSelected() {
        if (Build.VERSION.SDK_INT >= 34) {
            message = "Android 14+ blocks apps from stopping other apps silently. Use App info > " +
                "Force stop on active apps, or set Battery > Restricted once."
            return
        }
        val targets = CloseAppsHelper.resolveTargets(app, prefs, closePackages)
        if (targets.isEmpty()) {
            message = "No safe apps are selected to stop."
            return
        }
        val count = CloseAppsHelper.killBackground(app, targets)
        RunLog.log("PROCESS", "legacy background kill requested for $count app(s)")
        message = "Requested a background stop for $count app(s). Apps may restart on their own."
    }

    fun openUsageAccess() {
        if (!UsageAccessReader.openUsageAccessSettings(app)) {
            message = "Could not open Usage access settings. Open Settings > Apps > Special app access > Usage access."
        } else {
            message = "Find Dominant Booster app and turn on Usage access (or Permit usage access), then come back."
        }
    }

    fun openBatteryLimit(packageName: String) {
        val label = appLabel(packageName)
        val opened = UsageAccessReader.openAppBatterySettings(app, packageName)
        RunLog.log("BATTERY", "open battery restriction screen for $packageName ok=$opened")
        message = if (opened) {
            "For $label: tap Battery / Battery usage and pick Restricted (or Restrict background " +
                "activity). Done once — stops background drain without kill-restart heat."
        } else {
            "Could not open Battery settings. Open App info for $label, then Battery > Restricted."
        }
    }

    fun openBatteryOptimizationList() {
        if (!UsageAccessReader.openBatteryOptimizationList(app)) {
            message = "Could not open battery optimization settings on this phone."
        }
    }

    /** Adds common heavy social/video/shopping apps to the close list (never removes picks). */
    fun addSuggestedHeavyApps() {
        val candidateUserApps = apps.asSequence().filter { !it.isSystem }.map { it.packageName }.toSet()
        val protectedAll = buildSet {
            addAll(protectedBase)
            selectedGame?.packageName?.let(::add)
        }
        val suggestions = PackageRules.suggestedCloseTargets(
            candidateUserApps,
            protectedAll,
            allowPackages,
            app.packageName,
        )
        if (suggestions.isEmpty()) {
            message = "No common heavy apps (TikTok, Facebook, Instagram, YouTube, shopping apps) need adding."
            return
        }
        closePackages = closePackages + suggestions
        prefs.closePackages = closePackages
        RunLog.log("PREP", "added ${suggestions.size} suggested heavy apps to close list")
        message = "Added ${suggestions.size} heavy app(s) to your close list. For lasting no-heat " +
            "blocking, also tap Battery on each and choose Restricted."
    }

    /** Adds user apps actually active in the last 30 minutes to the close list. */
    fun addActiveAppsToCloseList() {
        if (!usageAccessGranted) {
            openUsageAccess()
            return
        }
        val active = activeBackgroundApps.map { it.packageName }.toSet()
        val systemPkgs = apps.asSequence().filter { it.isSystem }.map { it.packageName }.toSet()
        val protectedAll = buildSet {
            addAll(protectedBase)
            selectedGame?.packageName?.let(::add)
        }
        val targets = PackageRules.stoppableTargets(
            active,
            protectedAll,
            systemPkgs,
            allowPackages,
            app.packageName,
            gamePackage = selectedGame?.packageName ?: prefs.gamePackage,
        )
        if (targets.isEmpty()) {
            message = "No non-protected apps were active in the last 30 minutes. Nothing needs stopping."
            return
        }
        closePackages = closePackages + targets
        prefs.closePackages = closePackages
        RunLog.log("PREP", "added ${targets.size} recently active apps to close list")
        message = "Added ${targets.size} recently active app(s) to your close list. Stop them once " +
            "before playing — repeated killing just makes apps restart and heat the phone."
    }

    fun openAppInfo(packageName: String) {
        CloseAppsHelper.openAppInfo(app, packageName)
    }

    fun updateAutoCloseOutOfGame(enabled: Boolean) {
        autoCloseOutOfGame = enabled
        prefs.autoCloseOutOfGame = enabled
        RunLog.log("SESSION", "auto close when out of game ${if (enabled) "on" else "off"}")
        when {
            !enabled -> message =
                "Auto-close when leaving the game is OFF. Boost ends only when you tap Stop, " +
                    "leave the booster or swipe it away."
            !UsageAccessReader.hasAccess(app) -> {
                usageAccessGranted = false
                openUsageAccess()
                message = "Turning this on needs 'Usage access' so Android can tell when you leave " +
                    "the game. Find Dominant Booster in the Usage access list and allow it, then come back."
            }
            else -> message =
                "Auto-close ON: after you stay outside the game for 90 seconds (screen on), boost " +
                    "stops by itself, restores your old background limit and closes Developer options."
        }
    }

    fun updateAllowExternalApps(enabled: Boolean) {
        allowExternalApps = enabled
        prefs.allowExternalApps = enabled
        RunLog.log("EXTERNAL", "allow other apps to control boost ${if (enabled) "on" else "off"}")
        message = if (enabled) {
            "Other apps can now start/stop boost via broadcasts and deep links. Turn this off " +
                "anytime to block them. Your Quick Settings tile always works."
        } else {
            "External broadcast/deep-link control is OFF. Other apps can no longer trigger boost; " +
                "the Quick Settings tile and this app still work."
        }
    }

    fun refreshOemGameMode() {
        viewModelScope.launch {
            oemGameModeApp = withContext(Dispatchers.IO) { repo.findOemGameMode() }
        }
    }

    fun openOemGameMode() {
        val entry = oemGameModeApp ?: run {
            message = "No OEM Game Space / Game Mode app was found on this phone."
            return
        }
        message = if (repo.launchApp(entry.packageName)) {
            "Opened ${entry.label}. Its game mode runs alongside Dominant Booster and is " +
                "protected from close lists and the background limit."
        } else {
            "Could not open ${entry.label}. Find it in your launcher instead."
        }
    }

    fun copyExternalSnippet(label: String, text: String, hint: String) {
        copyToClipboard(label, text)
        message = hint
    }

    fun requestDndAccess() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(intent) }
            .onFailure { message = "Could not open Do Not Disturb settings." }
    }

    fun refreshHeat() {
        heat = HeatReader.read(app)
    }

    fun appLabel(packageName: String): String =
        apps.find { it.packageName == packageName }?.label ?: packageName

    fun lastUsedLabel(packageName: String): String {
        val info = recentActivity[packageName] ?: return ""
        return BackgroundAdvisor.lastUsedLabel(info.lastTimeUsedMs, System.currentTimeMillis())
    }

    fun updateReportNote(value: String) {
        reportNote = value
    }

    fun updateReportWebUrl(value: String) {
        reportWebUrl = value.trim()
        prefs.reportWebUrl = reportWebUrl
        RunLog.log(
            "REPORT",
            if (reportWebUrl.isBlank()) "upload URL cleared" else "upload URL configured",
        )
    }

    fun updateReportAutoUpload(enabled: Boolean) {
        reportAutoUpload = enabled
        prefs.reportAutoUpload = enabled
        RunLog.log("REPORT", "auto upload ${if (enabled) "on" else "off"}")
        if (enabled && reportWebUrl.isBlank()) {
            message = "Add the Apps Script /exec URL, or automatic uploads will be skipped."
        }
    }

    fun reportFileName(): String = ReportBuilder.fileName()

    fun buildReportText(): String = ReportBuilder.render(buildReportSnapshot(reportNote))

    fun shareReport() {
        val text = buildReportText()
        val file = ReportBuilder.write(app, text, reportFileName())
        RunLog.log("REPORT", "share requested (${text.length} chars, ${file.name})")
        message = if (ReportSharer.share(app, file)) {
            "Choose Google Drive or another app to send the report."
        } else {
            "No app could share the report."
        }
    }

    fun uploadReport() {
        val url = reportWebUrl.trim()
        if (url.isBlank()) {
            message = "Paste the Apps Script /exec URL first. See the report help for setup."
            return
        }
        if (!url.startsWith("https://")) {
            message = "The upload URL must start with https://."
            return
        }
        if (uploadBusy) return
        uploadBusy = true
        uploadStatus = "Uploading…"
        val snapshot = buildReportSnapshot(reportNote)
        viewModelScope.launch {
            val text = ReportBuilder.render(snapshot)
            val file = withContext(Dispatchers.IO) { ReportBuilder.write(app, text) }
            val result = withContext(Dispatchers.IO) {
                ReportUploader.upload(url, file.name, text)
            }
            uploadBusy = false
            uploadStatus = result.message
            RunLog.log(
                "REPORT",
                if (result.ok) "manual upload ok: ${file.name}" else "manual upload failed: ${result.message}",
            )
            message = result.message
        }
    }

    fun onReportSaved(ok: Boolean) {
        if (ok) {
            RunLog.log("REPORT", "report saved through the system file picker")
            message = "Report saved. Put it in the Dominant Booster App Drive folder."
        } else {
            RunLog.log("REPORT", "report save cancelled or failed")
            message = "Report was not saved."
        }
    }

    fun openDriveFolder() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(DRIVE_FOLDER_URL))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { app.startActivity(intent) }.isFailure) {
            message = "Could not open Drive. The folder link is in the README."
        }
    }

    private fun buildReportSnapshot(note: String): ReportSnapshot {
        val base = ReportFactory.snapshot(app, prefs, note.trim())
        val state = session.value
        val picked = selectedGame
        return base.copy(
            session = base.session.copy(
                active = state.active,
                game = picked?.let { "${it.label} (${it.packageName})" } ?: base.session.game,
                startedAt = state.startedAt,
                networkFocus = state.networkFocus,
                vpnEstablished = state.vpnEstablished,
                dndActive = state.dndActive,
                notice = state.notice,
            ),
            settings = base.settings.copy(
                networkFocus = networkFocus,
                dnd = dndEnabled,
                dndAccess = dndAccess,
                dnsProvider = selectedDnsProvider.label,
                dnsHostname = dnsHostname,
                dnsAutoApply = dnsAutoApply,
                dnsSystem = dnsState.summary,
                dnsControl = dnsState.controlGranted,
                pingHost = pingHost,
                pingPort = pingPort.toIntOrNull() ?: prefs.pingPort,
                pingAutoPort = pingAutoPort,
                pingProtocol = pingProtocol.name,
                pingAttempts = pingAttempts,
                developerOptions = developerOptionsEnabled,
                secureSettings = secureSettingsGranted,
                batteryExempt = batteryExempt,
                closePackages = closePackages
                    .sortedBy { appLabel(it) }
                    .map { "${appLabel(it)} ($it)" },
                allowPackages = allowPackages
                    .sortedBy { appLabel(it) }
                    .map { "${appLabel(it)} ($it)" },
                usageAccess = usageAccessGranted,
                autoProcessLimit = autoProcessLimit,
                processLimitChoice = ProcessLimitOptions.label(processLimitValue),
                currentProcessLimit = currentProcessLimit?.let(ProcessLimitOptions::label) ?: "unreadable",
                setProcessLimitGranted = limitControlGranted,
            ),
            games = games.map { "${it.label} (${it.packageName})" },
            appCount = apps.size,
            profile = GameProfiles.byId(prefs.activeProfileId ?: "")
                ?.let { "${it.title} (local profile)" },
            memory = memory?.let {
                "${PrepController.formatBytes(it.availableBytes)} free of " +
                    "${PrepController.formatBytes(it.totalBytes)} (${it.percentAvailable}%), " +
                    "low=${it.lowMemory}"
            },
            prep = prep?.summary,
            lastPing = pingResult?.let(ReportBuilder::describePing),
            heat = heat?.let { reading ->
                "battery " +
                    (reading.batteryTempC?.let { String.format(Locale.US, "%.1f C", it) } ?: "n/a") +
                    ", thermal ${HeatReader.thermalLabel(reading.thermalStatus)}, headroom " +
                    (reading.headroom?.let { String.format(Locale.US, "%.0f%%", it * 100) } ?: "n/a")
            },
        )
    }

    private fun copyToClipboard(label: String, text: String) {
        val manager = app.getSystemService(ClipboardManager::class.java) ?: return
        manager.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    companion object {
        const val DRIVE_FOLDER_URL =
            "https://drive.google.com/drive/folders/1XQHoH2zgjzBw5XvNaVfraAxOtjn4Njox"

        /** Automatic tidies share this window so killed apps are not restarted in a loop. */
        private const val PREP_COOLDOWN_MS = 5 * 60_000L
    }
}
