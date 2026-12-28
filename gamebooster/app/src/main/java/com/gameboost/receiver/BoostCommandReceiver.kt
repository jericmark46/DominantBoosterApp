package com.gameboost.receiver

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.gameboost.MainActivity
import com.gameboost.R
import com.gameboost.data.Prefs
import com.gameboost.diag.RunLog
import com.gameboost.session.ExternalCommand
import com.gameboost.session.ExternalCommandSpec
import com.gameboost.session.SessionConnector

/**
 * Public bridge so other apps on the phone can start/stop a boost session:
 * - Tasker / MacroDroid / Automate "Send Intent" actions
 * - OEM game launchers and custom launchers with shortcut intents
 * - `adb shell am broadcast` commands
 *
 * Respects the user's "Allow other apps to control boost" switch (on by default,
 * toggleable in Settings). Never accepts arbitrary shell commands — only START,
 * STOP and TOGGLE plus an optional launchable package / preset id.
 */
class BoostCommandReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = Prefs(context)
        RunLog.init(context)
        if (!prefs.allowExternalApps) {
            RunLog.log("EXTERNAL", "external command ignored (allowExternalApps is off)")
            return
        }

        val cmd = ExternalCommandSpec.parse(
            action = intent?.action,
            packageExtra = intent?.getStringExtra(ExternalCommandSpec.EXTRA_PACKAGE),
            profileExtra = intent?.getStringExtra(ExternalCommandSpec.EXTRA_PROFILE),
        ) ?: return

        RunLog.log("EXTERNAL", "command ${cmd.type} pkg=${cmd.packageName} profile=${cmd.profileId}")
        when (cmd.type) {
            ExternalCommand.Type.STOP -> SessionConnector.stopStandalone(context)
            ExternalCommand.Type.TOGGLE -> {
                if (SessionConnector.isSessionActive(context)) {
                    SessionConnector.stopStandalone(context)
                } else {
                    handleStart(context, cmd)
                }
            }
            ExternalCommand.Type.START -> {
                if (SessionConnector.isSessionActive(context) && cmd.packageName == null && cmd.profileId == null) {
                    return
                }
                handleStart(context, cmd)
            }
        }
    }

    private fun handleStart(context: Context, cmd: ExternalCommand) {
        val outcome = SessionConnector.startStandalone(
            context = context,
            packageName = cmd.packageName,
            profileId = cmd.profileId,
            launchGame = true,
        )
        if (outcome.started) return

        // Android 12+ blocks background foreground-service starts unless the app
        // is battery-unrestricted. Offer a one-tap notification fallback that
        // brings MainActivity to the front and runs the normal foreground flow.
        RunLog.log("EXTERNAL", "start fallback notification: ${outcome.message}")
        notifyTapToStart(context, outcome.message)
    }

    private fun notifyTapToStart(context: Context, text: String) {
        val nm = context.getSystemService(android.app.NotificationManager::class.java) ?: return
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                android.app.NotificationChannel(
                    CHANNEL_EXTERNAL,
                    "Connected app triggers",
                    android.app.NotificationManager.IMPORTANCE_DEFAULT,
                ),
            )
        }
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val tap = Intent(context, MainActivity::class.java).apply {
            action = ExternalCommandSpec.ACTION_BOOST_NOW
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pi = android.app.PendingIntent.getActivity(
            context,
            77,
            tap,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_EXTERNAL)
            .setSmallIcon(R.drawable.ic_stat_boost)
            .setContentTitle("Tap to start boost")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID, notification) }
    }

    companion object {
        private const val CHANNEL_EXTERNAL = "external_triggers"
        private const val NOTIF_ID = 1004
    }
}
