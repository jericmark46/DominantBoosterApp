package com.gameboost.dnd

import android.app.NotificationManager
import android.content.Context
import com.gameboost.data.Prefs

/**
 * Wraps Do Not Disturb access and, importantly, remembers the filter that was
 * active before GameBoost changed it so "Stop boost" can restore it.
 */
object DndController {

    fun hasAccess(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun enable(context: Context, prefs: Prefs): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!nm.isNotificationPolicyAccessGranted) return false
        return try {
            val current = nm.currentInterruptionFilter
            if (!prefs.dndApplied) {
                prefs.previousDndFilter = current
                prefs.dndApplied = true
            }
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun restore(context: Context, prefs: Prefs) {
        if (!prefs.dndApplied) return
        val previous = prefs.previousDndFilter
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm != null && nm.isNotificationPolicyAccessGranted && previous > 0) {
            runCatching { nm.setInterruptionFilter(previous) }
        }
        prefs.dndApplied = false
        prefs.previousDndFilter = Prefs.NO_FILTER
    }
}
