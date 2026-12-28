package com.gameboost.diag

import android.content.Context
import com.gameboost.net.PingProtocol
import com.gameboost.net.PingResult
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Everything that goes into a run report. The builder is deliberately plain
 * data so the report is reproducible and contains only real values collected by
 * the app (no invented RAM/FPS/boost numbers).
 */
data class ReportSnapshot(
    val appVersion: String,
    val appCode: Long,
    val packageName: String,
    val manufacturer: String,
    val model: String,
    val device: String,
    val product: String,
    val androidRelease: String,
    val sdkInt: Int,
    val abi: String,
    val locale: String,
    val timezone: String,
    val generatedAt: Long,
    val session: Session,
    val settings: Settings,
    val games: List<String>,
    val appCount: Int,
    val profile: String?,
    val memory: String?,
    val prep: String?,
    val lastPing: String?,
    val heat: String?,
    val note: String,
    val log: List<String>,
) {
    data class Session(
        val active: Boolean,
        val game: String?,
        val startedAt: Long,
        val networkFocus: Boolean,
        val vpnEstablished: Boolean,
        val dndActive: Boolean,
        val notice: String?,
    )

    data class Settings(
        val networkFocus: Boolean,
        val blockGoogleServices: Boolean,
        val dnd: Boolean,
        val dndAccess: Boolean,
        val dnsProvider: String,
        val dnsHostname: String,
        val dnsAutoApply: Boolean,
        val dnsSystem: String,
        val dnsControl: Boolean,
        val pingHost: String,
        val pingPort: Int,
        val pingAutoPort: Boolean,
        val pingProtocol: String,
        val pingAttempts: Int,
        val developerOptions: Boolean,
        val secureSettings: Boolean,
        val batteryExempt: Boolean,
        val closePackages: List<String>,
        val allowPackages: List<String>,
        val usageAccess: Boolean = false,
        val autoProcessLimit: Boolean = false,
        val processLimitChoice: String = "At most 1 process",
        val currentProcessLimit: String = "unknown",
        val setProcessLimitGranted: Boolean = false,
    )
}

object ReportBuilder {

    fun render(snapshot: ReportSnapshot): String = buildString {
        val settings = snapshot.settings
        val session = snapshot.session
        val generated = time(snapshot.generatedAt)

        appendLine("Dominant Booster app - run report")
        appendLine("Generated : $generated (${snapshot.timezone})")
        appendLine("App       : ${snapshot.appVersion} (${snapshot.appCode}) ${snapshot.packageName}")
        appendLine(
            "Device    : ${snapshot.manufacturer} ${snapshot.model} " +
                "(${snapshot.device}, ${snapshot.product})",
        )
        appendLine("Android   : ${snapshot.androidRelease} (SDK ${snapshot.sdkInt}), ${snapshot.abi}")
        appendLine("Locale    : ${snapshot.locale}")
        appendLine("Installed : ${snapshot.appCount} launchable apps, ${snapshot.games.size} games detected")
        snapshot.profile?.takeIf { it.isNotBlank() }?.let { appendLine("Profile   : $it") }
        appendLine()

        appendLine("== Current session ==")
        appendLine("State     : ${if (session.active) "active" else "not running"}")
        appendLine("Game      : ${session.game ?: "none selected"}")
        if (session.startedAt > 0L) {
            val running = (snapshot.generatedAt - session.startedAt).coerceAtLeast(0L)
            appendLine("Started   : ${time(session.startedAt)} (running ${duration(running)})")
        }
        appendLine(
            "Network   : requested ${onOff(session.networkFocus)}, " +
                "VPN ${if (session.vpnEstablished) "established" else "not established"}",
        )
        appendLine("DND       : ${if (session.dndActive) "active" else "not active"}")
        session.notice?.takeIf { it.isNotBlank() }?.let { appendLine("Notice    : $it") }
        appendLine()

        appendLine("== Settings ==")
        appendLine("Network focus       : ${onOff(settings.networkFocus)}")
        appendLine(
            "Block Google push   : ${onOff(settings.blockGoogleServices)} " +
                "(strict network focus)",
        )
        appendLine(
            "Do Not Disturb      : ${onOff(settings.dnd)} " +
                "(access ${if (settings.dndAccess) "granted" else "not granted"})",
        )
        appendLine("Private DNS         : ${settings.dnsProvider}")
        appendLine("DNS hostname        : ${settings.dnsHostname.ifBlank { "n/a" }}")
        appendLine("DNS auto-apply      : ${onOff(settings.dnsAutoApply)}")
        appendLine("DNS system now      : ${settings.dnsSystem}")
        appendLine("DNS control granted : ${yesNo(settings.dnsControl)}")
        appendLine(
            "Ping                : ${settings.pingHost} " +
                "${if (settings.pingAutoPort) "auto port" else "port ${settings.pingPort}"} " +
                "${settings.pingProtocol} x${settings.pingAttempts}",
        )
        appendLine("Developer options   : ${if (settings.developerOptions) "enabled" else "disabled"}")
        appendLine("Secure settings     : ${if (settings.secureSettings) "granted" else "not granted"}")
        appendLine("Battery exempt      : ${yesNo(settings.batteryExempt)}")
        appendLine("Apps to close       : ${listOrNone(settings.closePackages)}")
        appendLine("Network allow list  : ${listOrNone(settings.allowPackages)}")
        appendLine("Usage access        : ${yesNo(settings.usageAccess)}")
        appendLine(
            "Auto process limit  : ${onOff(settings.autoProcessLimit)} " +
                "(choice: ${settings.processLimitChoice})",
        )
        appendLine("Process limit now   : ${settings.currentProcessLimit}")
        appendLine("Set process limit   : ${if (settings.setProcessLimitGranted) "granted" else "not granted"} (SET_PROCESS_LIMIT)")
        appendLine()

        appendLine("== Device state ==")
        appendLine("Memory    : ${snapshot.memory ?: "unavailable"}")
        appendLine("Prep      : ${snapshot.prep ?: "not run"}")
        appendLine()

        appendLine("== Games detected ==")
        if (snapshot.games.isEmpty()) {
            appendLine("none")
        } else {
            snapshot.games.sorted().forEach { appendLine("- $it") }
        }
        appendLine()

        appendLine("== Last ping ==")
        appendLine(snapshot.lastPing ?: "no ping run in this session")
        appendLine()

        appendLine("== Heat / sensors ==")
        appendLine(snapshot.heat ?: "no reading yet")
        appendLine()

        appendLine("== User note ==")
        appendLine(snapshot.note.ifBlank { "(none)" })
        appendLine()

        appendLine("== Local run log (last ${snapshot.log.size} lines) ==")
        if (snapshot.log.isEmpty()) {
            appendLine("(empty)")
        } else {
            snapshot.log.forEach { appendLine(it) }
        }
        appendLine()
        appendLine(
            "Generated locally on the phone. It is uploaded only when you use Upload/Share/Save " +
                "or enable automatic session upload.",
        )
    }

    fun describePing(result: PingResult): String {
        result.error?.let { error ->
            val target = if (result.protocol == PingProtocol.ICMP) {
                "${result.host} (ICMP)"
            } else {
                "${result.host}:${result.port}"
            }
            return "$target -> $error"
        }
        val target = if (result.protocol == PingProtocol.ICMP) {
            "${result.host} (ICMP)"
        } else {
            "${result.host}:${result.port}${if (result.autoPort) " (auto)" else ""}"
        }
        val loss = if (result.sent == 0) {
            0
        } else {
            ((result.sent - result.received) * 100) / result.sent
        }
        return "$target resolved=${result.resolvedIp ?: "n/a"} " +
            "avg=${millis(result.avgMs)} min=${millis(result.minMs)} max=${millis(result.maxMs)} " +
            "jitter=${millis(result.jitterMs)} loss=$loss% (${result.received}/${result.sent})"
    }

    fun fileName(now: Long = System.currentTimeMillis()): String =
        "dominant-booster-" +
            SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now)) +
            ".txt"

    /** Writes the report to files/reports and keeps the newest 30 files. */
    fun write(context: Context, text: String, name: String = fileName()): File {
        val dir = File(context.filesDir, "reports")
        runCatching { dir.mkdirs() }
        val file = File(dir, name)
        file.writeText(text, Charsets.UTF_8)
        runCatching {
            dir.listFiles { candidate -> candidate.isFile }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(30)
                ?.forEach { it.delete() }
        }
        return file
    }

    fun duration(millis: Long): String {
        val totalSeconds = millis / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return when {
            hours > 0 -> "${hours}h ${minutes}m ${seconds}s"
            minutes > 0 -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }

    private fun millis(value: Double?): String =
        value?.let { String.format(Locale.US, "%.1fms", it) } ?: "n/a"

    private fun time(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(millis))

    private fun onOff(value: Boolean): String = if (value) "on" else "off"

    private fun yesNo(value: Boolean): String = if (value) "yes" else "no"

    private fun listOrNone(values: List<String>): String =
        if (values.isEmpty()) "none" else values.joinToString(", ")
}
