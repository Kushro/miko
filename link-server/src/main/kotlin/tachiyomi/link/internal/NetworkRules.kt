// MIKO --> Link: which peers, Host headers and Origins the server accepts (api.md "Host / Origin").
package tachiyomi.link.internal

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

internal object NetworkRules {

    /**
     * True when [remoteAddress] (an IP literal as the engine reports it, or `localhost` in tests) is
     * loopback, RFC 1918, IPv4/IPv6 link-local or IPv6 ULA. Never resolves names: anything that is
     * not an IP literal is refused.
     */
    fun isPrivatePeer(remoteAddress: String?): Boolean {
        val address = parseIpLiteral(remoteAddress) ?: return remoteAddress?.trim() == "localhost"
        if (address.isLoopbackAddress || address.isLinkLocalAddress || address.isSiteLocalAddress) {
            return true
        }
        return when (address) {
            is Inet4Address -> false
            is Inet6Address -> (address.address[0].toInt() and 0xFE) == 0xFC // fc00::/7
            else -> false
        }
    }

    /** Parses an IPv4/IPv6 literal without DNS; strips `/`, brackets and a zone id. */
    fun parseIpLiteral(raw: String?): InetAddress? {
        var value = raw?.trim()?.removePrefix("/") ?: return null
        if (value.startsWith("[") && value.endsWith("]")) value = value.substring(1, value.length - 1)
        value = value.substringBefore('%')
        if (value.isEmpty()) return null
        val looksV4 = value.all { it.isDigit() || it == '.' } && value.count { it == '.' } == 3
        val looksV6 = value.contains(':') && value.all { it == ':' || it == '.' || it.isHexDigit() }
        if (!looksV4 && !looksV6) return null
        return try {
            InetAddress.getByName(value)
        } catch (e: Exception) {
            null
        }
    }

    /** `host[:port]` → (lower-case host without brackets, port); a missing port is 80. */
    fun parseHostHeader(raw: String?): Pair<String, Int>? {
        val value = raw?.trim()?.lowercase() ?: return null
        if (value.isEmpty()) return null
        if (value.startsWith("[")) {
            val end = value.indexOf(']')
            if (end < 0) return null
            val host = value.substring(1, end)
            val rest = value.substring(end + 1)
            val port = when {
                rest.isEmpty() -> 80
                rest.startsWith(":") -> rest.substring(1).toIntOrNull() ?: return null
                else -> return null
            }
            return host to port
        }
        val colon = value.lastIndexOf(':')
        if (colon < 0) return value to 80
        if (value.indexOf(':') != colon) return null // bare IPv6 without brackets is not a valid Host
        val port = value.substring(colon + 1).toIntOrNull() ?: return null
        return value.substring(0, colon) to port
    }

    fun sameHost(a: Pair<String, Int>, b: Pair<String, Int>): Boolean =
        a.second == b.second && normalizeHost(a.first) == normalizeHost(b.first)

    /** `http://host[:port]` → (host, port), or null for any other scheme or shape. */
    fun parseOrigin(raw: String?): Pair<String, Int>? {
        val value = raw?.trim() ?: return null
        if (!value.startsWith("http://", ignoreCase = true)) return null
        val authority = value.substring("http://".length).trimEnd('/')
        if (authority.isEmpty() || authority.contains('/') || authority.contains('@')) return null
        return parseHostHeader(authority)
    }

    private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

    private fun normalizeHost(host: String): String {
        val ip = parseIpLiteral(host) ?: return host.lowercase()
        return ip.hostAddress.lowercase()
    }
}
// MIKO <--
