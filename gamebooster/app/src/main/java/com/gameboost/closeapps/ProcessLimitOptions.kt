package com.gameboost.closeapps

/**
 * Pure mapping for Android's "Background process limit" values. These are the
 * exact values used by AOSP Settings (`app_process_limit_values`) and enforced by
 * `ActivityManagerService.setProcessLimit(int)` -> `mOverrideMaxCachedProcesses`:
 *
 *   -1 = Standard limit (system decides)
 *    0 = No background processes
 *    1..4 = At most N cached processes
 *
 * Android only applies this cap to CACHED background processes (apps sitting idle
 * in RAM). Foreground apps, the game, running services and perceptible apps (active
 * call, music, etc.) are not cached and are not killed by this cap.
 */
object ProcessLimitOptions {

    const val STANDARD = -1
    const val NO_BACKGROUND = 0
    const val DEFAULT_CHOICE = 1

    /** Choices offered in the UI, ordered from recommended to strictest. */
    val CHOICES: List<Int> = listOf(1, 2, 3, 4, NO_BACKGROUND)

    fun isValid(value: Int): Boolean = value in STANDARD..4

    fun sanitize(value: Int): Int = if (isValid(value)) value else DEFAULT_CHOICE

    /** Android Settings' own wording. */
    fun label(value: Int): String = when (value) {
        STANDARD -> "Standard limit"
        NO_BACKGROUND -> "No background processes"
        1 -> "At most 1 process"
        2 -> "At most 2 processes"
        3 -> "At most 3 processes"
        4 -> "At most 4 processes"
        else -> "$value processes"
    }

    fun shortLabel(value: Int): String = when (value) {
        STANDARD -> "Standard"
        NO_BACKGROUND -> "None (0)"
        in 1..4 -> "Max $value"
        else -> "Max $value"
    }

    /** Short honest explanation of what the selected value does during a game. */
    fun choiceNote(value: Int): String = when (value) {
        NO_BACKGROUND ->
            "Strictest: Android keeps no cached background apps. Chat, voice or overlay apps " +
                "get trimmed as soon as you leave them, so their notifications can be delayed " +
                "until you reopen them while the limit is active."
        1 ->
            "Recommended for MLBB: Android trims idle cached apps and keeps at most 1 cached " +
                "background app while you play. Your game and active system apps are not cached " +
                "so they keep running. Chat notifications from idle apps may be delayed."
        2 ->
            "Gentler cap: keeps at most 2 cached background apps so a chat or music app is less " +
                "likely to be trimmed than with Max 1, while still freeing idle RAM."
        3, 4 ->
            "Light cap: keeps at most $value cached background apps. Frees less RAM than Max 1 " +
                "or Max 2, with less impact on background chat alerts."
        else -> "Uses Android's standard background process limit (no extra cap)."
    }
}
