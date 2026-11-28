package com.example.ssap

import android.content.Context
import android.net.wifi.WifiManager
import com.example.model.DiscoveredTv
import com.example.model.DiscoverySource
import com.example.model.LocalSubnetInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap

/**
 * Triple-method local LG webOS TV discovery engineered for both Home Wi-Fi and
 * offline Android Mobile Hotspot (where SSDP multicast packets are often dropped):
 * 1. SSDP M-SEARCH (239.255.255.250:1900) with WifiManager.MulticastLock.
 * 2. Active /24 Subnet & Hotspot TCP Scanner on LG webOS SSAP ports 3001 & 3000 (250ms timeout).
 * 3. Direct Manual IP validation helper.
 */
class TvDiscoveryManager(private val context: Context) {

    companion object {
        private const val SSDP_MULTICAST_IP = "239.255.255.250"
        private const val SSDP_PORT = 1900
        private const val SSDP_LG_ST = "urn:lge-com:service:webos-second-screen:1"
        private const val PORT_WSS = 3001
        private const val PORT_WS = 3000
        private const val TCP_TIMEOUT_MS = 250
        private const val MAX_CONCURRENT_PROBES = 48
    }

    fun getActivePrivateSubnets(): List<LocalSubnetInfo> {
        val subnets = ArrayList<LocalSubnetInfo>()
        val seenPrefixes = HashSet<String>()
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull() ?: return emptyList()

        while (interfaces.hasMoreElements()) {
            val nif = interfaces.nextElement()
            val isUp = runCatching { nif.isUp && !nif.isLoopback }.getOrDefault(false)
            if (!isUp) continue
            val name = nif.name.orEmpty()
            // Ignore cellular / tunnel interfaces
            if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("tun") || name.startsWith("dummy")) {
                continue
            }

            val addresses = nif.inetAddresses
            while (addresses.hasMoreElements()) {
                val addr = addresses.nextElement()
                if (addr is Inet4Address) {
                    val ip = addr.hostAddress.orEmpty()
                    if (LanNetworkPolicy.isPrivateLanIpv4(ip)) {
                        val parts = ip.split('.')
                        if (parts.size == 4) {
                            val prefix = "${parts[0]}.${parts[1]}.${parts[2]}"
                            if (seenPrefixes.add(prefix)) {
                                val likelyHotspot = isHotspotInterface(name, ip)
                                subnets.add(
                                    LocalSubnetInfo(
                                        interfaceName = name,
                                        localIp = ip,
                                        prefix24 = prefix,
                                        isLikelyHotspot = likelyHotspot
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
        return subnets.sortedByDescending { it.isLikelyHotspot }
    }

    suspend fun discoverTvs(
        onProgress: (String) -> Unit
    ): Pair<List<LocalSubnetInfo>, List<DiscoveredTv>> = withContext(Dispatchers.IO) {
        val subnets = getActivePrivateSubnets()
        val found = ConcurrentHashMap<String, DiscoveredTv>()

        onProgress(
            if (subnets.isEmpty()) {
                "Running SSDP M-SEARCH (enable Wi-Fi or Hotspot for subnet scan)…"
            } else {
                "Scanning SSDP + ${subnets.joinToString { "${it.prefix24}.0/24" }}…"
            }
        )

        coroutineScope {
            val ssdpJob = async { runSsdpDiscovery(found) }
            val subnetJob = async { runSubnetPortScan(subnets, found) }
            ssdpJob.await()
            subnetJob.await()
        }

        val sorted = found.values.sortedWith(
            compareByDescending<DiscoveredTv> { it.source == DiscoverySource.SSDP }
                .thenByDescending { it.supportsWss3001 }
                .thenBy { it.ip }
        )
        subnets to sorted
    }

    private fun runSsdpDiscovery(found: ConcurrentHashMap<String, DiscoveredTv>) {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = wifiManager?.createMulticastLock("lg_remote_pro_ssdp_lock")?.apply {
            setReferenceCounted(false)
        }

        try {
            runCatching { multicastLock?.acquire() }

            val searchRequest = buildString {
                append("M-SEARCH * HTTP/1.1\r\n")
                append("HOST: $SSDP_MULTICAST_IP:$SSDP_PORT\r\n")
                append("MAN: \"ssdp:discover\"\r\n")
                append("MX: 2\r\n")
                append("ST: $SSDP_LG_ST\r\n")
                append("\r\n")
            }.toByteArray(Charsets.UTF_8)

            DatagramSocket().use { socket ->
                socket.soTimeout = 700
                socket.broadcast = true
                val group = InetAddress.getByName(SSDP_MULTICAST_IP)
                val packet = DatagramPacket(searchRequest, searchRequest.size, group, SSDP_PORT)

                // Send twice to reduce UDP packet loss on congested Wi-Fi
                runCatching { socket.send(packet) }
                runCatching { socket.send(packet) }

                val deadline = System.currentTimeMillis() + 2200L
                val buffer = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    val responsePacket = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(responsePacket)
                        val senderIp = responsePacket.address?.hostAddress.orEmpty()
                        if (!LanNetworkPolicy.isPrivateLanIpv4(senderIp)) continue

                        val body = String(responsePacket.data, 0, responsePacket.length, Charsets.UTF_8)
                        val isLgWebOs = body.contains("webos", ignoreCase = true) ||
                            body.contains("lge-com", ignoreCase = true) ||
                            body.contains("LG", ignoreCase = false)

                        if (isLgWebOs) {
                            val friendlyName = parseSsdpDeviceName(body) ?: "LG webOS TV ($senderIp)"
                            found.compute(senderIp) { _, existing ->
                                DiscoveredTv(
                                    ip = senderIp,
                                    name = friendlyName,
                                    supportsWss3001 = existing?.supportsWss3001 ?: true,
                                    supportsWs3000 = existing?.supportsWs3000 ?: true,
                                    source = DiscoverySource.SSDP,
                                    interfaceName = existing?.interfaceName ?: "SSDP"
                                )
                            }
                        }
                    } catch (_: SocketTimeoutException) {
                        // Continue waiting until deadline
                    }
                }
            }
        } catch (_: Exception) {
            // Mobile Hotspot often blocks multicast — subnet scanner handles discovery seamlessly
        } finally {
            runCatching {
                if (multicastLock?.isHeld == true) {
                    multicastLock.release()
                }
            }
        }
    }

    private suspend fun runSubnetPortScan(
        subnets: List<LocalSubnetInfo>,
        found: ConcurrentHashMap<String, DiscoveredTv>
    ) = coroutineScope {
        if (subnets.isEmpty()) return@coroutineScope
        val semaphore = Semaphore(MAX_CONCURRENT_PROBES)

        val jobs = ArrayList<kotlinx.coroutines.Deferred<Unit>>()
        for (subnet in subnets) {
            for (host in 1..254) {
                val candidateIp = "${subnet.prefix24}.$host"
                if (candidateIp == subnet.localIp) continue
                jobs.add(
                    async(Dispatchers.IO) {
                        semaphore.withPermit {
                            val has3001 = isTcpPortOpen(candidateIp, PORT_WSS, TCP_TIMEOUT_MS)
                            val has3000 = if (has3001) {
                                false
                            } else {
                                isTcpPortOpen(candidateIp, PORT_WS, TCP_TIMEOUT_MS)
                            }
                            if (has3001 || has3000) {
                                val source = if (subnet.isLikelyHotspot) {
                                    DiscoverySource.HOTSPOT_SCAN
                                } else {
                                    DiscoverySource.LAN_SCAN
                                }
                                found.compute(candidateIp) { _, existing ->
                                    if (existing != null && existing.source == DiscoverySource.SSDP) {
                                        existing.copy(
                                            supportsWss3001 = existing.supportsWss3001 || has3001,
                                            supportsWs3000 = existing.supportsWs3000 || has3000,
                                            interfaceName = subnet.interfaceName
                                        )
                                    } else {
                                        DiscoveredTv(
                                            ip = candidateIp,
                                            name = existing?.name ?: "LG webOS TV",
                                            supportsWss3001 = has3001,
                                            supportsWs3000 = has3000,
                                            source = source,
                                            interfaceName = subnet.interfaceName
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
            }
        }
        jobs.awaitAll()
    }

    private fun isTcpPortOpen(ip: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun isHotspotInterface(name: String, ip: String): Boolean {
        val lower = name.lowercase()
        return lower.startsWith("ap") ||
            lower.startsWith("swlan") ||
            lower.startsWith("wlan1") ||
            lower.startsWith("rndis") ||
            lower.startsWith("softap") ||
            ip.startsWith("192.168.43.") ||
            ip.startsWith("192.168.137.")
    }

    private fun parseSsdpDeviceName(ssdpResponse: String): String? {
        val lines = ssdpResponse.lines()
        val serverLine = lines.firstOrNull { it.startsWith("SERVER:", ignoreCase = true) }
            ?.substringAfter(':', "")
            ?.trim()
        return when {
            serverLine.isNullOrBlank() -> null
            serverLine.contains("WebOS", ignoreCase = true) -> "LG webOS TV"
            else -> null
        }
    }
}
