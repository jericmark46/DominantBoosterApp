package com.gameboost.session

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.gameboost.MainActivity
import com.gameboost.R

/**
 * Quick Settings tile: standalone one-tap start/stop from the notification
 * shade without opening Dominant Booster at all. Starts with the last chosen
 * game (or installed MLBB) and stops/restores on the next tap.
 */
class BoostTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) {
            unlockAndRun { handleToggle() }
        } else {
            handleToggle()
        }
    }

    private fun handleToggle() {
        if (SessionConnector.isSessionActive(applicationContext)) {
            SessionConnector.stopStandalone(applicationContext)
        } else {
            val outcome = SessionConnector.startStandalone(
                context = applicationContext,
                packageName = null,
                profileId = null,
                launchGame = true,
            )
            if (!outcome.started) {
                openAppForBoost()
            }
        }
        refreshTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun openAppForBoost() {
        val intent = Intent(this, MainActivity::class.java).apply {
            action = ExternalCommandSpec.ACTION_BOOST_NOW
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(
                    this,
                    78,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        } else {
            // API 24-33 only has the Intent overload (throws on 34+; guarded above).
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val active = SessionConnector.isSessionActive(applicationContext)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = if (active) {
                "On · tap to stop"
            } else {
                "Tap to boost"
            }
        }
        tile.icon = android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_stat_boost)
        tile.updateTile()
    }
}
