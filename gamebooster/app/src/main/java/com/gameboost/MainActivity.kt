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
import com.gameboost.data.Prefs
import com.gameboost.diag.RunLog
import com.gameboost.dnd.DndController
import com.gameboost.session.BoostService
import com.gameboost.session.SessionManager
import com.gameboost.ui.DominantBoosterScreen
import com.gameboost.ui.theme.GameBoostTheme

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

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
        setContent {
            GameBoostTheme {
                DominantBoosterScreen(
                    vm = vm,
                    onBoost = ::requestBoost,
                    onStop = vm::stopSession,
                )
            }
        }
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
