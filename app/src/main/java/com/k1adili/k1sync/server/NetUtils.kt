package com.k1adili.k1sync.server

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.NetworkInterface

object NetUtils {

    private val IP_LITERAL = Regex("^[0-9a-fA-F:.]+$")

    /** معادل _is_local_address در نسخهٔ پایتون: فقط loopback، link-local و شبکه‌های خصوصی. */
    fun isLocalAddress(address: String): Boolean {
        val clean = address.substringBefore('%')
        if (!IP_LITERAL.matches(clean)) return false
        val ip = try {
            InetAddress.getByName(clean)
        } catch (_: Exception) {
            return false
        }
        if (ip.isLoopbackAddress || ip.isLinkLocalAddress) return true
        return when (ip) {
            is Inet4Address -> ip.isSiteLocalAddress // 10/8, 172.16/12, 192.168/16
            is Inet6Address -> (ip.address[0].toInt() and 0xFE) == 0xFC // fc00::/7
            else -> false
        }
    }

    /** آدرس IPv4 محلی (Wi-Fi، هات‌اسپات یا کابل)؛ دیتای موبایل عمداً نادیده گرفته می‌شود. */
    fun localIpv4(): String? {
        val candidates = mutableListOf<Pair<Int, String>>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            for (nif in interfaces) {
                if (!nif.isUp || nif.isLoopback) continue
                val name = nif.name.lowercase()
                val rank = when {
                    name.startsWith("wlan") || name.startsWith("swlan") || name.startsWith("ap") -> 0
                    name.startsWith("eth") || name.startsWith("rndis") || name.startsWith("usb") -> 1
                    else -> continue
                }
                for (addr in nif.inetAddresses.toList()) {
                    if (addr is Inet4Address && addr.isSiteLocalAddress) {
                        candidates += rank to (addr.hostAddress ?: continue)
                    }
                }
            }
        } catch (_: Exception) {
            return null
        }
        return candidates.minByOrNull { it.first }?.second
    }
}
