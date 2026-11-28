package com.example.ssap

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * Standard Wake-on-LAN (WoL) UDP Magic Packet builder and broadcaster for powering on LG webOS TVs.
 */
object WakeOnLanSender {

    const val MAGIC_PACKET_LENGTH = 102
    private val WOL_PORTS = intArrayOf(9, 7)

    fun parseMacBytes(macAddress: String): ByteArray? {
        val hex = macAddress.trim()
            .replace(":", "")
            .replace("-", "")
            .replace(" ", "")
        if (hex.length != 12) return null
        val bytes = ByteArray(6)
        for (i in 0 until 6) {
            val byteVal = hex.substring(i * 2, i * 2 + 2).toIntOrNull(16) ?: return null
            bytes[i] = byteVal.toByte()
        }
        return bytes
    }

    fun normalizeMacAddress(macAddress: String): String? {
        val bytes = parseMacBytes(macAddress) ?: return null
        return bytes.joinToString(":") { "%02X".format(it.toInt() and 0xFF) }
    }

    /**
     * Builds the standard 102-byte Wake-on-LAN Magic Packet:
     * 6 bytes of 0xFF followed by 16 repetitions of the 6-byte target MAC address.
     */
    fun buildMagicPacket(macAddress: String): ByteArray {
        val macBytes = parseMacBytes(macAddress)
            ?: throw IllegalArgumentException("Invalid MAC address format. Expected XX:XX:XX:XX:XX:XX")
        val packet = ByteArray(MAGIC_PACKET_LENGTH)
        for (i in 0 until 6) {
            packet[i] = 0xFF.toByte()
        }
        for (rep in 0 until 16) {
            val offset = 6 + rep * 6
            System.arraycopy(macBytes, 0, packet, offset, 6)
        }
        return packet
    }

    /**
     * Broadcasts the Wake-on-LAN Magic Packet to 255.255.255.255 and all active private LAN
     * subnet broadcast addresses (plus derived /24 broadcast for [targetIp]) on UDP ports 9 and 7.
     */
    suspend fun sendMagicPacket(
        macAddress: String,
        targetIp: String? = null
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildMagicPacket(macAddress)
            val targets = LinkedHashSet<String>()
            targets.add("255.255.255.255")

            // Add broadcast addresses from all active IPv4 interfaces (Wi-Fi + Hotspot AP)
            val interfaces = NetworkInterface.getNetworkInterfaces()
            if (interfaces != null) {
                while (interfaces.hasMoreElements()) {
                    val nif = interfaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    for (ifaceAddr in nif.interfaceAddresses) {
                        val addr = ifaceAddr.address
                        val bcast = ifaceAddr.broadcast
                        if (addr is Inet4Address && LanNetworkPolicy.isPrivateLanIpv4(addr.hostAddress.orEmpty())) {
                            bcast?.hostAddress?.takeIf { it.isNotBlank() }?.let { targets.add(it) }
                        }
                    }
                }
            }

            // Also include derived /24 broadcast if targetIp is a valid private LAN address
            if (!targetIp.isNullOrBlank() && LanNetworkPolicy.isPrivateLanIpv4(targetIp)) {
                val parts = targetIp.trim().split('.')
                if (parts.size == 4) {
                    targets.add("${parts[0]}.${parts[1]}.${parts[2]}.255")
                }
            }

            var sentCount = 0
            DatagramSocket().use { socket ->
                socket.broadcast = true
                for (ip in targets) {
                    val inetAddr = InetAddress.getByName(ip)
                    for (port in WOL_PORTS) {
                        val datagram = DatagramPacket(payload, payload.size, inetAddr, port)
                        socket.send(datagram)
                        sentCount++
                    }
                }
            }
            sentCount
        }
    }
}
