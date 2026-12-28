package com.gameboost

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gameboost.data.Prefs
import com.gameboost.diag.RunLog
import com.gameboost.dnd.DndController
import com.gameboost.session.BoostService
import com.gameboost.session.ExternalCommand
import com.gameboost.session.ExternalCommandSpec
import com.gameboost.session.SessionManager
import com.gameboost.ui.DominantBoosterScreen
import com.gameboost.ui.theme.GameBoostTheme

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    /** External/deep-link command waiting for the ViewModel's app list to load. */
    private var pendingExternalCommand by mutableStateOf<ExternalCommand?>(null)

    private val vpnConsentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            RunLog.log("VPN", "user granted VPN consent")
            vm.startSession()
        } else {
            RunLog.log("VPN", "user denied VPN consent")
            vm.message = "Boost cancelled: network focus needs VPN permission."
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        maybeRequestNotifications()
        restoreSessionIfNeeded()
        handleIncomingIntent(intent)
        setContent {
            GameBoostTheme {
                val pending = pendingExternalCommand
                if (pending != null) {
                    LaunchedEffect(pending, vm.appsLoaded) {
                        if (vm.appsLoaded && pendingExternalCommand === pending) {
                            pendingExternalCommand = null
                            executeExternalCommand(pending)
                        }
                    }
                }
                DominantBoosterScreen(
                    vm = vm,
                    onBoost = ::requestBoost,
                    onStop = vm::stopSession,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        vm.refreshEnvironment()
    }

    override fun onStop() {
        super.onStop()
        // Opening the game or pressing Home only stops the activity; a running
        // session keeps DND. Without a session, release any leftover filter.
        vm.releaseDndIfNoSession()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Back button or swipe away: the app is really exiting. Stop the
        // session and restore the previous DND filter.
        if (isFinishing && !isChangingConfigurations) {
            vm.onAppExit()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val deepLink = intent.data?.takeIf { it.scheme == ExternalCommandSpec.DEEP_LINK_SCHEME }
        val packageExtra = intent.getStringExtra(ExternalCommandSpec.EXTRA_PACKAGE)
            ?: deepLink?.getQueryParameter("package")
        val profileExtra = intent.getStringExtra(ExternalCommandSpec.EXTRA_PROFILE)
            ?: deepLink?.getQueryParameter("profile")

        val cmd = ExternalCommandSpec.parse(
            action = intent.action,
            packageExtra = packageExtra,
            profileExtra = profileExtra,
            deepLinkHost = deepLink?.host,
        ) ?: return

        // Broadcast-style external control honors the user's opt-out switch.
        // BOOST_NOW (from our own tile or notification tap) and deep links open
        // the app visibly in the foreground, so they still run.
        val isBroadcastAction = intent.action == ExternalCommandSpec.ACTION_EXTERNAL_START ||
            intent.action == ExternalCommandSpec.ACTION_EXTERNAL_STOP ||
            intent.action == ExternalCommandSpec.ACTION_EXTERNAL_TOGGLE
        if (isBroadcastAction && !Prefs(this).allowExternalApps) {
            RunLog.log("EXTERNAL", "activity external intent ignored (allowExternalApps off)")
            return
        }

        RunLog.log("EXTERNAL", "activity received ${cmd.type} pkg=${cmd.packageName} profile=${cmd.profileId}")
        pendingExternalCommand = cmd
    }

    private fun executeExternalCommand(cmd: ExternalCommand) {
        RunLog.log("EXTERNAL", "executing ${cmd.type} pkg=${cmd.packageName} profile=${cmd.profileId}")
        when (cmd.type) {
            ExternalCommand.Type.STOP -> {
                vm.stopSession()
                vm.message = "Boost stopped. Previous background limit restored and Developer options closed."
            }
            ExternalCommand.Type.TOGGLE -> {
                if (SessionManager.state.value.active || Prefs(this).sessionActive) {
                    vm.stopSession()
                    vm.message = "Boost stopped."
                } else {
                    prepareStartForCommand(cmd)
                }
            }
            ExternalCommand.Type.START -> prepareStartForCommand(cmd)
        }
    }

    private fun prepareStartForCommand(cmd: ExternalCommand) {
        if (cmd.profileId != null) {
            val ok = vm.applyGameProfile(cmd.profileId)
            if (!ok) return
        } else if (cmd.packageName != null) {
            val installed = vm.apps.any { it.packageName == cmd.packageName }
            if (!installed) {
                vm.message = "App ${cmd.packageName} was not found on this phone."
                return
            }
            vm.selectGameByPackage(cmd.packageName)
        }
        requestBoost()
    }

    private fun requestBoost() {
        if (vm.selectedGame == null) {
            vm.message = "Choose a game first."
            return
        }
        if (vm.dndEnabled && !DndController.hasAccess(this)) {
            vm.message = "Grant Do Not Disturb access, then tap Boost again."
            runCatching { startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
            return
        }

        vm.persistConfig()
        val prepareIntent = VpnService.prepare(this)
        if (vm.networkFocus && prepareIntent != null) {
            vpnConsentLauncher.launch(prepareIntent)
        } else {
            vm.startSession()
        }
    }

    private fun maybeRequestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun restoreSessionIfNeeded() {
        if (Prefs(this).sessionActive && !SessionManager.state.value.active) {
            runCatching { BoostService.start(this) }
        }
    }
}
