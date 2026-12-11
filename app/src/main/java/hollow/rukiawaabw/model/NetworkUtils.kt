package hollow.rukiawaabw.model

import java.net.Inet4Address
import java.net.NetworkInterface

/** Утилиты локальной сети (определение локального IPv4 телефона для LAN Proxy Share). */
object NetworkUtils {
    fun getLocalIpv4(): String? = runCatching {
        val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
        val candidates = mutableListOf<Pair<String, String>>()
        for (ni in ifaces) {
            if (!ni.isUp || ni.isLoopback || ni.isVirtual) continue
            val name = ni.name.lowercase()
            if (name.startsWith("tun") || name.startsWith("wg") || name.startsWith("rmnet") || name.startsWith("dummy")) continue
            for (addr in ni.inetAddresses) {
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    candidates += name to (addr.hostAddress ?: continue)
                }
            }
        }
        candidates.firstOrNull { it.first.startsWith("wlan") || it.first.startsWith("eth") }?.second
            ?: candidates.firstOrNull()?.second
    }.getOrNull()
}
