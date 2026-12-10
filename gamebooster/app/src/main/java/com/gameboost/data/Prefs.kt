package com.gameboost.data

import android.content.Context

/**
 * Small SharedPreferences wrapper. Session state is persisted so a restarted
 * process can restore or clean up a boost session.
 */
class Prefs(context: Context) {

    private val sp = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    var gamePackage: String?
        get() = sp.getString(KEY_GAME, null)
        set(value) = sp.edit().putString(KEY_GAME, value).apply()

    var networkFocus: Boolean
        get() = sp.getBoolean(KEY_NETWORK_FOCUS, false)
        set(value) = sp.edit().putBoolean(KEY_NETWORK_FOCUS, value).apply()

    var dnd: Boolean
        get() = sp.getBoolean(KEY_DND, false)
        set(value) = sp.edit().putBoolean(KEY_DND, value).apply()

    var closePackages: Set<String>
        get() = sp.getStringSet(KEY_CLOSE_PACKAGES, emptySet())?.toSet() ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY_CLOSE_PACKAGES, value).apply()

    var allowPackages: Set<String>
        get() = sp.getStringSet(KEY_ALLOW_PACKAGES, emptySet())?.toSet() ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY_ALLOW_PACKAGES, value).apply()

    var sessionActive: Boolean
        get() = sp.getBoolean(KEY_SESSION_ACTIVE, false)
        set(value) = sp.edit().putBoolean(KEY_SESSION_ACTIVE, value).apply()

    /** Interruption filter that was active before GameBoost changed DND. */
    var previousDndFilter: Int
        get() = sp.getInt(KEY_PREV_DND, NO_FILTER)
        set(value) = sp.edit().putInt(KEY_PREV_DND, value).apply()

    /** True only while GameBoost itself is responsible for the DND state. */
    var dndApplied: Boolean
        get() = sp.getBoolean(KEY_DND_APPLIED, false)
        set(value) = sp.edit().putBoolean(KEY_DND_APPLIED, value).apply()

    var pingHost: String
        get() = sp.getString(KEY_PING_HOST, DEFAULT_HOST) ?: DEFAULT_HOST
        set(value) = sp.edit().putString(KEY_PING_HOST, value).apply()

    var pingPort: Int
        get() = sp.getInt(KEY_PING_PORT, DEFAULT_PORT)
        set(value) = sp.edit().putInt(KEY_PING_PORT, value).apply()

    var pingAutoPort: Boolean
        get() = sp.getBoolean(KEY_PING_AUTO_PORT, true)
        set(value) = sp.edit().putBoolean(KEY_PING_AUTO_PORT, value).apply()

    var pingProtocol: String
        get() = sp.getString(KEY_PING_PROTOCOL, PROTOCOL_TCP) ?: PROTOCOL_TCP
        set(value) = sp.edit().putString(KEY_PING_PROTOCOL, value).apply()

    var pingAttempts: Int
        get() = sp.getInt(KEY_PING_ATTEMPTS, DEFAULT_ATTEMPTS)
        set(value) = sp.edit().putInt(KEY_PING_ATTEMPTS, value).apply()

    /** Selected Private DNS entry id, or "auto"/"off". */
    var dnsProviderId: String
        get() = sp.getString(KEY_DNS_PROVIDER, DNS_AUTO) ?: DNS_AUTO
        set(value) = sp.edit().putString(KEY_DNS_PROVIDER, value).apply()

    /** Hostname shown in the Private DNS card (provider default or custom). */
    var dnsHostname: String
        get() = sp.getString(KEY_DNS_HOSTNAME, "") ?: ""
        set(value) = sp.edit().putString(KEY_DNS_HOSTNAME, value).apply()

    /** Apply the selected Private DNS entry when a boost session starts. */
    var dnsAutoApply: Boolean
        get() = sp.getBoolean(KEY_DNS_AUTO_APPLY, false)
        set(value) = sp.edit().putBoolean(KEY_DNS_AUTO_APPLY, value).apply()

    /**
     * Strict network focus: also drop Google Play services traffic. Off by
     * default because it stops Google push and can break game sign-in.
     */
    var blockGoogleServices: Boolean
        get() = sp.getBoolean(KEY_BLOCK_GOOGLE, false)
        set(value) = sp.edit().putBoolean(KEY_BLOCK_GOOGLE, value).apply()

    /** True while the app has replaced the system Private DNS setting. */
    var dnsOverridden: Boolean
        get() = sp.getBoolean(KEY_DNS_OVERRIDDEN, false)
        set(value) = sp.edit().putBoolean(KEY_DNS_OVERRIDDEN, value).apply()

    /**
     * True when an app-made DNS override must be auto-restored: either "Apply now"
     * (temporary until the app closes) or the boost's "Apply when boost starts".
     */
    var dnsSessionApplied: Boolean
        get() = sp.getBoolean(KEY_DNS_SESSION_APPLIED, false)
        set(value) = sp.edit().putBoolean(KEY_DNS_SESSION_APPLIED, value).apply()

    /** Game profile last applied from the dashboard, for example "mlbb". */
    var activeProfileId: String?
        get() = sp.getString(KEY_ACTIVE_PROFILE, null)
        set(value) = sp.edit().putString(KEY_ACTIVE_PROFILE, value).apply()

    /** Google Apps Script /exec URL used for report uploads (empty = not set up). */
    var reportWebUrl: String
        get() = sp.getString(KEY_REPORT_WEB_URL, "") ?: ""
        set(value) = sp.edit().putString(KEY_REPORT_WEB_URL, value).apply()

    /** Upload a report automatically when a boost session ends. */
    var reportAutoUpload: Boolean
        get() = sp.getBoolean(KEY_REPORT_AUTO_UPLOAD, false)
        set(value) = sp.edit().putBoolean(KEY_REPORT_AUTO_UPLOAD, value).apply()

    /** Run the best-effort memory tidy when the app opens. */
    var prepOnOpen: Boolean
        get() = sp.getBoolean(KEY_PREP_ON_OPEN, true)
        set(value) = sp.edit().putBoolean(KEY_PREP_ON_OPEN, value).apply()

    /** Also ask Android to stop other user apps, not only the close list. */
    var aggressiveRamClear: Boolean
        get() = sp.getBoolean(KEY_AGGRESSIVE_RAM_CLEAR, false)
        set(value) = sp.edit().putBoolean(KEY_AGGRESSIVE_RAM_CLEAR, value).apply()

    /** Last time the background-app stop ran, so it is not repeated in a loop. */
    var lastPrepAt: Long
        get() = sp.getLong(KEY_LAST_PREP_AT, 0L)
        set(value) = sp.edit().putLong(KEY_LAST_PREP_AT, value).apply()

    var previousDnsMode: String
        get() = sp.getString(KEY_PREV_DNS_MODE, MODE_AUTOMATIC) ?: MODE_AUTOMATIC
        set(value) = sp.edit().putString(KEY_PREV_DNS_MODE, value).apply()

    var previousDnsSpecifier: String
        get() = sp.getString(KEY_PREV_DNS_SPECIFIER, "") ?: ""
        set(value) = sp.edit().putString(KEY_PREV_DNS_SPECIFIER, value).apply()

    fun clearSession() {
        sp.edit()
            .putBoolean(KEY_SESSION_ACTIVE, false)
            .apply()
    }

    companion object {
        private const val NAME = "gameboost"
        private const val KEY_GAME = "game_package"
        private const val KEY_NETWORK_FOCUS = "network_focus"
        private const val KEY_DND = "dnd"
        private const val KEY_CLOSE_PACKAGES = "close_packages"
        private const val KEY_ALLOW_PACKAGES = "allow_packages"
        private const val KEY_SESSION_ACTIVE = "session_active"
        private const val KEY_PREV_DND = "prev_dnd_filter"
        private const val KEY_DND_APPLIED = "dnd_applied"
        private const val KEY_PING_HOST = "ping_host"
        private const val KEY_PING_PORT = "ping_port"
        private const val KEY_PING_AUTO_PORT = "ping_auto_port"
        private const val KEY_PING_PROTOCOL = "ping_protocol"
        private const val KEY_PING_ATTEMPTS = "ping_attempts"
        private const val KEY_DNS_PROVIDER = "dns_provider"
        private const val KEY_DNS_HOSTNAME = "dns_hostname"
        private const val KEY_DNS_AUTO_APPLY = "dns_auto_apply"
        private const val KEY_BLOCK_GOOGLE = "block_google_services"
        private const val KEY_DNS_OVERRIDDEN = "dns_overridden"
        private const val KEY_DNS_SESSION_APPLIED = "dns_session_applied"
        private const val KEY_PREV_DNS_MODE = "prev_dns_mode"
        private const val KEY_PREV_DNS_SPECIFIER = "prev_dns_specifier"
        private const val KEY_ACTIVE_PROFILE = "active_profile"
        private const val KEY_REPORT_WEB_URL = "report_web_url"
        private const val KEY_REPORT_AUTO_UPLOAD = "report_auto_upload"
        private const val KEY_PREP_ON_OPEN = "prep_on_open"
        private const val KEY_AGGRESSIVE_RAM_CLEAR = "aggressive_ram_clear"
        private const val KEY_LAST_PREP_AT = "last_prep_at"

        const val NO_FILTER = -1
        const val DEFAULT_HOST = "1.1.1.1"
        const val DEFAULT_PORT = 443
        const val DEFAULT_ATTEMPTS = 5
        const val PROTOCOL_TCP = "TCP"
        const val PROTOCOL_ICMP = "ICMP"
        const val DNS_AUTO = "auto"
        const val MODE_AUTOMATIC = "opportunistic"
    }
}
