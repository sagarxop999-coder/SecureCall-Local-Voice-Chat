package com.example.network

import android.content.Context
import android.net.wifi.WifiManager
import java.net.Inet4Address
import java.net.NetworkInterface

object LocalIpUtils {

    data class LocalNetworkInfo(
        val ipAddress: String,
        val interfaceName: String,
        val isHotspotOrP2p: Boolean,
        val wifiSsidHint: String
    )

    fun detectLocalNetworkInfo(context: Context): LocalNetworkInfo? {
        val candidates = mutableListOf<Triple<Int, String, String>>() // priority, ip, iface
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name.lowercase()
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        val priority = scoreInterface(name, ip)
                        if (priority > 0) {
                            candidates.add(Triple(priority, ip, name))
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        val best = candidates.maxByOrNull { it.first } ?: return null
        val isHotspot = best.second.startsWith("192.168.43.") ||
            best.second.startsWith("192.168.137.") ||
            best.second.startsWith("192.168.49.") ||
            best.third.contains("ap") ||
            best.third.contains("p2p")

        val ssidHint = readWifiSsidHint(context)
        return LocalNetworkInfo(
            ipAddress = best.second,
            interfaceName = best.third,
            isHotspotOrP2p = isHotspot,
            wifiSsidHint = ssidHint
        )
    }

    private fun scoreInterface(name: String, ip: String): Int {
        if (ip.startsWith("127.") || ip.startsWith("169.254.")) return 0
        return when {
            ip.startsWith("192.168.43.") || ip.startsWith("192.168.137.") -> 100 // Android Hotspot AP
            ip.startsWith("192.168.49.") -> 95 // Wi-Fi Direct Group Owner
            name.contains("ap") || name.contains("swlan") -> 90
            name.contains("p2p") -> 85
            name.startsWith("wlan") && ip.startsWith("192.168.") -> 80
            name.startsWith("wlan") -> 70
            ip.startsWith("192.168.") || ip.startsWith("10.") || isPrivate172(ip) -> 50
            else -> 10
        }
    }

    private fun isPrivate172(ip: String): Boolean {
        if (!ip.startsWith("172.")) return false
        val second = ip.split(".").getOrNull(1)?.toIntOrNull() ?: return false
        return second in 16..31
    }

    @Suppress("DEPRECATION")
    private fun readWifiSsidHint(context: Context): String = try {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val raw = wm?.connectionInfo?.ssid ?: ""
        val clean = raw.trim('"')
        if (clean == "<unknown ssid>" || clean == "0x" || clean.isBlank()) "" else clean
    } catch (_: Exception) {
        ""
    }
}
