package com.aether.app.sharing

import java.net.Inet4Address

/** A numeric, globally scoped IPv4 candidate, not an external reachability test. */
internal class SharedPublicAddress private constructor(val ip: String) {
    val authority: String get() = "$ip:6779"
    val url: String get() = "https://$authority/"

    companion object {
        fun parse(input: String): SharedPublicAddress? {
            val ip = input.trim()
            val parts = ip.split('.')
            if (parts.size != 4) return null
            val octets = parts.map {
                if (it.length !in 1..3 || it.any { c -> c !in '0'..'9' } ||
                    (it.length > 1 && it[0] == '0')) return null
                it.toInt().takeIf { n -> n in 0..255 } ?: return null
            }
            val (a, b, c) = octets
            if (a == 0 || a == 10 || a == 127 || a >= 224 ||
                (a == 100 && b in 64..127) || (a == 169 && b == 254) ||
                (a == 172 && b in 16..31) ||
                (a == 192 && ((b == 0 && c in listOf(0, 2)) ||
                    (b == 88 && c == 99) || b == 168)) ||
                (a == 198 && (b in 18..19 || (b == 51 && c == 100))) ||
                (a == 203 && b == 0 && c == 113)) return null
            return SharedPublicAddress(ip)
        }

        fun privatePeer(address: Inet4Address): Boolean {
            val bytes = address.address
            return address.isSiteLocalAddress || address.isLoopbackAddress ||
                (bytes[0].toInt() == 100 && bytes[1].toInt() in 64..127)
        }
    }
}
