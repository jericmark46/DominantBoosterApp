package com.gameboost.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

enum class PingProtocol { TCP, ICMP }

data class PingResult(
    val host: String,
    val port: Int,
    val protocol: PingProtocol,
    val resolvedIp: String?,
    val autoPort: Boolean,
    val sent: Int,
    val received: Int,
    val avgMs: Double?,
    val minMs: Double?,
    val maxMs: Double?,
    val jitterMs: Double?,
    val error: String? = null,
)

/**
 * A plain ping test. TCP mode measures a real TCP handshake; ICMP mode uses the
 * best-effort InetAddress.isReachable() call, which some networks block. This
 * measures the connection between this device and the host the user typed; it
 * does not and cannot reroute game traffic.
 */
object PingTester {

    /**
     * Tried in order when the port is set to automatic. 443 and 53 cover most
     * public resolvers, 853 is DNS-over-TLS, 80 is a common web fallback.
     */
    private val AUTO_PORTS = intArrayOf(443, 80, 53, 853, 22, 8080)

    suspend fun test(
        host: String,
        port: Int?,
        protocol: PingProtocol,
        attempts: Int = 5,
        timeoutMs: Int = 3000,
    ): PingResult = withContext(Dispatchers.IO) {
        val target = host.trim()
        val address = runCatching { InetAddress.getByName(target) }.getOrNull()
        if (address == null) {
            return@withContext PingResult(
                host = target,
                port = port ?: 0,
                protocol = protocol,
                resolvedIp = null,
                autoPort = port == null,
                sent = attempts,
                received = 0,
                avgMs = null,
                minMs = null,
                maxMs = null,
                jitterMs = null,
                error = "Could not resolve $target. Check the host name and your connection.",
            )
        }

        if (protocol == PingProtocol.ICMP) {
            return@withContext testIcmp(target, address, attempts, timeoutMs)
        }

        val resolvedPort = port ?: detectPort(address, timeoutMs)
        val times = ArrayList<Long>(attempts)
        repeat(attempts) {
            connectOnce(address, resolvedPort, timeoutMs)?.let(times::add)
        }

        if (times.isEmpty()) {
            return@withContext PingResult(
                host = target,
                port = resolvedPort,
                protocol = protocol,
                resolvedIp = address.hostAddress,
                autoPort = port == null,
                sent = attempts,
                received = 0,
                avgMs = null,
                minMs = null,
                maxMs = null,
                jitterMs = null,
                error = "Could not connect to $target:$resolvedPort. Check the address, port and connection.",
            )
        }

        val jitter = if (times.size >= 2) {
            times.zipWithNext { a, b -> kotlin.math.abs(b - a) }.average()
        } else {
            null
        }

        PingResult(
            host = target,
            port = resolvedPort,
            protocol = protocol,
            resolvedIp = address.hostAddress,
            autoPort = port == null,
            sent = attempts,
            received = times.size,
            avgMs = times.average(),
            minMs = times.minOrNull()?.toDouble(),
            maxMs = times.maxOrNull()?.toDouble(),
            jitterMs = jitter,
        )
    }

    private fun testIcmp(
        host: String,
        address: InetAddress,
        attempts: Int,
        timeoutMs: Int,
    ): PingResult {
        val times = ArrayList<Long>(attempts)
        repeat(attempts) {
            val start = System.nanoTime()
            val ok = runCatching { address.isReachable(timeoutMs) }.getOrDefault(false)
            if (ok) times += (System.nanoTime() - start) / 1_000_000
        }

        if (times.isEmpty()) {
            return PingResult(
                host = host,
                port = 0,
                protocol = PingProtocol.ICMP,
                resolvedIp = address.hostAddress,
                autoPort = false,
                sent = attempts,
                received = 0,
                avgMs = null,
                minMs = null,
                maxMs = null,
                jitterMs = null,
                error = "ICMP did not answer. Many networks and phones block it; try TCP instead.",
            )
        }

        val jitter = if (times.size >= 2) {
            times.zipWithNext { a, b -> kotlin.math.abs(b - a) }.average()
        } else {
            null
        }
        return PingResult(
            host = host,
            port = 0,
            protocol = PingProtocol.ICMP,
            resolvedIp = address.hostAddress,
            autoPort = false,
            sent = attempts,
            received = times.size,
            avgMs = times.average(),
            minMs = times.minOrNull()?.toDouble(),
            maxMs = times.maxOrNull()?.toDouble(),
            jitterMs = jitter,
        )
    }

    private fun detectPort(address: InetAddress, timeoutMs: Int): Int {
        val probeTimeout = minOf(timeoutMs, 1500)
        return AUTO_PORTS.firstOrNull { connectOnce(address, it, probeTimeout) != null } ?: 443
    }

    private fun connectOnce(address: InetAddress, port: Int, timeoutMs: Int): Long? {
        val start = System.nanoTime()
        val ok = runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(address, port), timeoutMs)
            }
        }.isSuccess
        return if (ok) (System.nanoTime() - start) / 1_000_000 else null
    }
}
