package com.gameboost.net

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.gameboost.data.Prefs

enum class DnsMode { AUTOMATIC, OFF, HOSTNAME }

data class DnsProvider(
    val id: String,
    val label: String,
    val mode: DnsMode,
    val host: String = "",
    val note: String = "",
)

data class PrivateDnsState(
    val mode: String,
    val specifier: String,
    val supported: Boolean,
    val controlGranted: Boolean,
) {
    val summary: String
        get() = when {
            !supported -> "Private DNS is unavailable on this Android version."
            mode == PrivateDnsController.MODE_OFF -> "Off (plain DNS, Private DNS bypassed)"
            mode == PrivateDnsController.MODE_AUTOMATIC -> "Automatic (system decides)"
            mode == PrivateDnsController.MODE_HOSTNAME ->
                if (specifier.isBlank()) "Hostname (not set)" else "Hostname: $specifier"
            else -> mode.ifBlank { "Unknown" }
        }
}

data class DnsApplyResult(val ok: Boolean, val message: String)

/**
 * Reads and (when granted WRITE_SECURE_SETTINGS through a one-time ADB command)
 * writes the system Private DNS setting. Android does not expose a normal runtime
 * permission for this, so the app always falls back to opening the system screen.
 *
 * Every write made by this app is temporary: the previous mode/specifier is
 * stored once, and [restore] puts it back when the app/session ends. "Apply now"
 * therefore overrides the device-wide setting only while the app is in use.
 */
object PrivateDnsController {

    const val MODE_OFF = "off"
    const val MODE_AUTOMATIC = "opportunistic"
    const val MODE_HOSTNAME = "hostname"

    private const val KEY_MODE = "private_dns_mode"
    private const val KEY_SPECIFIER = "private_dns_specifier"

    private val HOSTNAME = Regex(
        """^[a-zA-Z0-9]([a-zA-Z0-9-]{0,62})(\.[a-zA-Z0-9]([a-zA-Z0-9-]{0,62}))+$""",
    )

    /**
     * A built-in list of well-known DNS-over-TLS providers. WARP is not in the
     * list because it is a VPN app, not a Private DNS hostname.
     */
    val providers: List<DnsProvider> = listOf(
        DnsProvider("auto", "Automatic (system default)", DnsMode.AUTOMATIC),
        DnsProvider("off", "Off - bypass Private DNS", DnsMode.OFF),
        DnsProvider("cloudflare", "Cloudflare", DnsMode.HOSTNAME, "one.one.one.one", "1.1.1.1 / 1.0.0.1"),
        DnsProvider(
            "cloudflare_family",
            "Cloudflare Family",
            DnsMode.HOSTNAME,
            "family.cloudflare-dns.com",
            "1.1.1.3 / 1.0.0.3, blocks malware and adult content",
        ),
        DnsProvider("google", "Google Public DNS", DnsMode.HOSTNAME, "dns.google", "8.8.8.8 / 8.8.4.4"),
        DnsProvider("quad9", "Quad9", DnsMode.HOSTNAME, "dns.quad9.net", "9.9.9.9, blocks malicious domains"),
        DnsProvider(
            "quad9_unsecured",
            "Quad9 Unsecured",
            DnsMode.HOSTNAME,
            "dns10.quad9.net",
            "9.9.9.10, no filtering",
        ),
        DnsProvider(
            "adguard",
            "AdGuard DNS",
            DnsMode.HOSTNAME,
            "dns.adguard-dns.com",
            "Ad and tracker blocking",
        ),
        DnsProvider(
            "adguard_family",
            "AdGuard Family",
            DnsMode.HOSTNAME,
            "family.adguard-dns.com",
            "Ads, trackers and adult content",
        ),
        DnsProvider(
            "cleanbrowsing_family",
            "CleanBrowsing Family",
            DnsMode.HOSTNAME,
            "family-filter-dns.cleanbrowsing.org",
            "Family filter",
        ),
        DnsProvider(
            "cleanbrowsing_security",
            "CleanBrowsing Security",
            DnsMode.HOSTNAME,
            "security-filter-dns.cleanbrowsing.org",
            "Malware and phishing filter",
        ),
        DnsProvider("dns_sb", "DNS.SB", DnsMode.HOSTNAME, "dot.sb", "No logging"),
        DnsProvider("libredns", "LibreDNS", DnsMode.HOSTNAME, "dot.libredns.gr", "No logging"),
        DnsProvider(
            "cira_private",
            "CIRA Canadian Shield Private",
            DnsMode.HOSTNAME,
            "private.canadianshield.cira.ca",
            "Canadian privacy DNS",
        ),
        DnsProvider(
            "cira_protected",
            "CIRA Canadian Shield Protected",
            DnsMode.HOSTNAME,
            "protected.canadianshield.cira.ca",
            "Malware and phishing filter",
        ),
        DnsProvider("blahdns", "BlahDNS (Germany)", DnsMode.HOSTNAME, "dot-de.blahdns.com", "No logging"),
        DnsProvider("tiarap", "Tiarap", DnsMode.HOSTNAME, "dot.tiar.app", "No logging"),
        DnsProvider(
            "nextdns",
            "NextDNS (custom ID)",
            DnsMode.HOSTNAME,
            "",
            "Paste your NextDNS DNS-over-TLS hostname from nextdns.io",
        ),
        DnsProvider(
            "custom",
            "Custom hostname",
            DnsMode.HOSTNAME,
            "",
            "Any DNS-over-TLS hostname, for example dns.example.com",
        ),
    )

    fun providerById(id: String): DnsProvider =
        providers.find { it.id == id } ?: providers.first { it.id == "auto" }

    fun read(context: Context): PrivateDnsState {
        val supported = Build.VERSION.SDK_INT >= 28
        if (!supported) {
            return PrivateDnsState("", "", supported = false, controlGranted = hasControl(context))
        }
        val resolver = context.contentResolver
        val mode = runCatching { Settings.Global.getString(resolver, KEY_MODE) }
            .getOrNull()
            ?: MODE_AUTOMATIC
        val specifier = runCatching { Settings.Global.getString(resolver, KEY_SPECIFIER) }
            .getOrNull()
            .orEmpty()
        return PrivateDnsState(
            mode = mode,
            specifier = specifier,
            supported = true,
            controlGranted = hasControl(context),
        )
    }

    fun hasControl(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    fun apply(context: Context, prefs: Prefs, provider: DnsProvider, hostname: String): DnsApplyResult {
        if (Build.VERSION.SDK_INT < 28) {
            return DnsApplyResult(false, "Private DNS needs Android 9 or newer.")
        }
        if (!hasControl(context)) {
            return DnsApplyResult(
                false,
                "WRITE_SECURE_SETTINGS is not granted. Use the one-time ADB command first.",
            )
        }
        val host = hostname.trim()
        if (provider.mode == DnsMode.HOSTNAME && !isValidHostname(host)) {
            return DnsApplyResult(false, "Enter a valid DNS-over-TLS hostname, for example dns.google.")
        }
        val mode = when (provider.mode) {
            DnsMode.OFF -> MODE_OFF
            DnsMode.AUTOMATIC -> MODE_AUTOMATIC
            DnsMode.HOSTNAME -> MODE_HOSTNAME
        }
        val previous = read(context)
        if (!prefs.dnsOverridden) {
            prefs.previousDnsMode = previous.mode.ifBlank { MODE_AUTOMATIC }
            prefs.previousDnsSpecifier = previous.specifier
        }
        val ok = write(context, mode, host, prefs)
        if (ok) prefs.dnsSessionApplied = true
        return if (ok) {
            DnsApplyResult(
                true,
                "Private DNS temporarily set to ${provider.label}. Closing the app restores " +
                    "the previous setting.",
            )
        } else {
            DnsApplyResult(false, "Android rejected the Private DNS change.")
        }
    }

    /**
     * Used by the foreground service when "Apply when boost starts" is enabled.
     * The previous setting is restored by [restore] when the session stops.
     */    fun applyFromPrefs(context: Context, prefs: Prefs): Boolean {
        if (Build.VERSION.SDK_INT < 28 || !hasControl(context)) return false
        val provider = providerById(prefs.dnsProviderId)
        val host = prefs.dnsHostname.trim()
        if (provider.mode == DnsMode.HOSTNAME && !isValidHostname(host)) return false
        val mode = when (provider.mode) {
            DnsMode.OFF -> MODE_OFF
            DnsMode.AUTOMATIC -> MODE_AUTOMATIC
            DnsMode.HOSTNAME -> MODE_HOSTNAME
        }
        val previous = read(context)
        if (!prefs.dnsOverridden) {
            prefs.previousDnsMode = previous.mode.ifBlank { MODE_AUTOMATIC }
            prefs.previousDnsSpecifier = previous.specifier
        }
        val ok = write(context, mode, host, prefs)
        if (ok) prefs.dnsSessionApplied = true
        return ok
    }

    fun restore(context: Context, prefs: Prefs): Boolean {
        if (!prefs.dnsOverridden) return false
        if (Build.VERSION.SDK_INT < 28 || !hasControl(context)) return false
        val ok = runCatching {
            val resolver = context.contentResolver
            Settings.Global.putString(
                resolver,
                KEY_MODE,
                prefs.previousDnsMode.ifBlank { MODE_AUTOMATIC },
            )
            Settings.Global.putString(resolver, KEY_SPECIFIER, prefs.previousDnsSpecifier)
        }.isSuccess
        if (ok) {
            prefs.dnsOverridden = false
            prefs.dnsSessionApplied = false
        }
        return ok
    }

    fun openSettings(context: Context): Boolean {
        val action = if (Build.VERSION.SDK_INT >= 28) {
            "android.settings.PRIVATE_DNS_SETTINGS"
        } else {
            Settings.ACTION_WIRELESS_SETTINGS
        }
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val opened = runCatching { context.startActivity(intent) }.isSuccess
        if (opened) return true
        val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(fallback) }.isSuccess
    }

    fun adbGrantCommand(packageName: String): String =
        "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"

    fun isValidHostname(hostname: String): Boolean =
        hostname.length in 3..253 && HOSTNAME.matches(hostname)

    private fun write(context: Context, mode: String, hostname: String, prefs: Prefs): Boolean {
        val ok = runCatching {
            val resolver = context.contentResolver
            Settings.Global.putString(resolver, KEY_MODE, mode)
            Settings.Global.putString(
                resolver,
                KEY_SPECIFIER,
                if (mode == MODE_HOSTNAME) hostname else "",
            )
        }.isSuccess
        if (ok) prefs.dnsOverridden = true
        return ok
    }
}
