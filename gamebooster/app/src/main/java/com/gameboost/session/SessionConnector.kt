package com.gameboost.session

import android.content.Context
import android.content.Intent
import com.gameboost.closeapps.ProcessLimitController
import com.gameboost.closeapps.ProcessLimitOptions
import com.gameboost.data.GameProfile
import com.gameboost.data.GameProfiles
import com.gameboost.data.PackageRules
import com.gameboost.data.Prefs
import com.gameboost.diag.RunLog
import com.gameboost.dnd.DndController
import com.gameboost.net.PrivateDnsController

/**
 * Starts and stops boost sessions WITHOUT needing MainActivity or MainViewModel
 * to be alive. Used by the external command receiver (Tasker, MacroDroid, other
 * launchers), Quick Settings tile, and widget/deep-link fallbacks.
 *
 * Standalone rules:
 * - Only targets launchable apps installed on this phone (never ourselves).
 * - Applies the chosen heat-safe preset into Prefs before starting.
 * - Pre-applies DND and the temporary background process limit BEFORE launch.
 * - Any restore path is synchronous and idempotent, and stops BoostService via
 *   both ACTION_STOP and stopService() so Android 12+ background-start limits
 *   cannot leave Developer options or the process limit stuck.
 */
object SessionConnector {

    data class StartOutcome(
        val started: Boolean,
        val message: String,
        val targetPackage: String? = null,
    )

    fun isLaunchableApp(context: Context, packageName: String): Boolean {
        if (packageName == context.packageName) return false
        if (!PackageRules.isValidPackageName(packageName)) return false
        return runCatching {
            context.packageManager.getLaunchIntentForPackage(packageName) != null
        }.getOrDefault(false)
    }

    fun findInstalledGameForProfile(context: Context, profileId: String): Pair<GameProfile, String>? {
        val profile = GameProfiles.byId(profileId) ?: return null
        val pkg = profile.packages.firstOrNull { isLaunchableApp(context, it) } ?: return null
        return Pair(profile, pkg)
    }

    /**
     * Applies a preset's local switches directly into [Prefs] (for headless
     * starts where no Compose ViewModel exists). Mirrors MainViewModel.applyGameProfile.
     */
    fun applyProfileSwitchesToPrefs(context: Context, prefs: Prefs, profileId: String) {
        val profile = GameProfiles.byId(profileId) ?: return
        prefs.networkFocus = profile.enableNetworkFocus
        prefs.blockGoogleServices = false
        prefs.dnd = profile.enableDnd
        prefs.dnsProviderId = profile.dnsProviderId
        prefs.dnsAutoApply = profile.applyDnsWhenGranted && PrivateDnsController.hasControl(context)
        prefs.autoProcessLimit = profile.enableAutoProcessLimit
        prefs.activeProfileId = profile.id
    }

    fun startStandalone(
        context: Context,
        packageName: String?,
        profileId: String?,
        launchGame: Boolean,
    ): StartOutcome {
        RunLog.init(context)
        val prefs = Prefs(context)
        val cleanProfileId = ExternalCommandSpec.sanitizeProfileId(profileId)
        val cleanPackage = ExternalCommandSpec.sanitizePackage(packageName)

        var target: String? = null
        if (cleanProfileId != null) {
            val found = findInstalledGameForProfile(context, cleanProfileId)
            if (found == null) {
                val title = GameProfiles.byId(cleanProfileId)?.shortName ?: cleanProfileId
                return StartOutcome(false, "$title profile is not installed on this phone.")
            }
            target = if (cleanPackage != null && found.first.packages.contains(cleanPackage) && isLaunchableApp(context, cleanPackage)) {
                cleanPackage
            } else {
                found.second
            }
            applyProfileSwitchesToPrefs(context, prefs, found.first.id)
        } else {
            target = when {
                cleanPackage != null && isLaunchableApp(context, cleanPackage) -> cleanPackage
                cleanPackage != null -> return StartOutcome(
                    false,
                    "Requested package is not a launchable app on this phone: $cleanPackage",
                )
                prefs.gamePackage != null && isLaunchableApp(context, prefs.gamePackage!!) ->
                    prefs.gamePackage
                else -> GameProfiles.mobileLegends.packages.firstOrNull { isLaunchableApp(context, it) }
            }
            if (target != null) {
                val activeProfile = GameProfiles.byId(prefs.activeProfileId ?: "")
                if (activeProfile != null && GameProfiles.forPackage(target)?.id != activeProfile.id) {
                    prefs.activeProfileId = null
                }
            }
        }

        val game = target ?: run {
            return StartOutcome(false, "No game chosen yet. Open Dominant Booster and pick a game first.")
        }

        // Keep the boosted app out of close and network-block lists.
        prefs.closePackages = prefs.closePackages - game
        prefs.allowPackages = prefs.allowPackages - game
        prefs.gamePackage = game

        if (prefs.dnd) {
            val dndOn = DndController.enable(context, prefs)
            RunLog.log("DND", if (dndOn) "pre-applied (standalone)" else "pre-apply skipped (no DND access)")
        }

        val limitResult = if (prefs.autoProcessLimit) {
            ProcessLimitController.applyForSession(context, prefs, prefs.processLimitValue).also { r ->
                RunLog.log(
                    "PROCESS",
                    "standalone pre-apply limitOk=${r.limitApplied} " +
                        "target=${ProcessLimitOptions.label(prefs.processLimitValue)} " +
                        "devOptions=${r.developerOptionsOn}",
                )
            }
        } else {
            null
        }

        prefs.sessionActive = true
        SessionManager.update {
            it.copy(
                active = true,
                gamePackage = game,
                networkFocus = prefs.networkFocus,
                startedAt = if (it.startedAt > 0L) it.startedAt else System.currentTimeMillis(),
                processLimitActive = limitResult?.limitApplied ?: false,
                processLimitLabel = if (limitResult?.limitApplied == true) {
                    ProcessLimitOptions.label(limitResult.activeLimit)
                } else {
                    null
                },
                developerOptionsSessionOn = limitResult?.developerOptionsOn ?: false,
            )
        }

        val serviceStarted = runCatching {
            BoostService.start(context)
            true
        }.getOrElse { t ->
            RunLog.log("SESSION", "standalone FGS start blocked: ${t.javaClass.simpleName}: ${t.message}")
            false
        }

        if (!serviceStarted) {
            // Never leave a half-started limit/DND override behind.
            DndController.restore(context, prefs)
            if (prefs.limitOverridden) ProcessLimitController.restore(context, prefs)
            if (prefs.dnsOverridden) PrivateDnsController.restore(context, prefs)
            prefs.sessionActive = false
            SessionManager.reset()
            return StartOutcome(
                false,
                "Android blocked background boost start. Allow battery unrestricted for Dominant " +
                    "Booster (or tap the notification to start in the app).",
                game,
            )
        }

        if (launchGame) {
            val launch = runCatching { context.packageManager.getLaunchIntentForPackage(game) }.getOrNull()
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(launch) }
            }
        }

        RunLog.log("SESSION", "standalone boost started game=$game profile=${prefs.activeProfileId}")
        return StartOutcome(true, "Boost active for $game.", game)
    }

    fun isSessionActive(context: Context): Boolean =
        SessionManager.state.value.active || Prefs(context).sessionActive

    fun stopStandalone(context: Context) {
        RunLog.init(context)
        val prefs = Prefs(context)
        RunLog.log("SESSION", "standalone stop requested")

        // Synchronous restore first on the calling thread so limit and Developer
        // options are already back even before the service processes ACTION_STOP.
        DndController.restore(context, prefs)
        if (prefs.limitOverridden) {
            val ok = ProcessLimitController.restore(context, prefs)
            RunLog.log("PROCESS", "standalone stop limit/dev-options restore ok=$ok")
        }
        if (prefs.dnsOverridden) PrivateDnsController.restore(context, prefs)

        prefs.clearSession()
        SessionManager.reset()
        BoostService.stop(context)
        runCatching { context.stopService(Intent(context, BoostService::class.java)) }
    }
}
