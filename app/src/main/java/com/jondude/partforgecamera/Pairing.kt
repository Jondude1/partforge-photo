package com.jondude.partforgecamera

import org.json.JSONObject
import java.net.InetAddress

/** What the tablet's QR code says: where to reach it on the home Wi-Fi, and the one-time key. */
class Pairing(val hosts: List<String>, val port: Int, val key: String) {
    companion object {
        private val IPV4 = Regex("""(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})""")

        /**
         * Reads a QR code's text. Anything that isn't PartForge's own code is ignored, and only
         * addresses on a home or office network are accepted, so a stray code can't send the
         * photos anywhere else.
         */
        fun parse(text: String): Pairing? {
            val j = try { JSONObject(text) } catch (e: Exception) { return null }
            if (j.optInt("pfscan", 0) != Link.VERSION) return null
            val port = j.optInt("port", 0)
            if (port !in 1024..65535) return null
            val key = j.optString("key")
            if (!key.matches(Regex("[0-9a-f]{16,64}"))) return null
            val arr = j.optJSONArray("hosts") ?: return null
            val hosts = (0 until arr.length()).map { arr.optString(it) }.filter { isPrivate(it) }.take(4)
            if (hosts.isEmpty()) return null
            return Pairing(hosts, port, key)
        }

        fun isPrivate(host: String): Boolean {
            val m = IPV4.matchEntire(host) ?: return false
            val b = m.groupValues.drop(1).map { it.toInt() }
            if (b.any { it > 255 }) return false
            return b[0] == 10 || (b[0] == 172 && b[1] in 16..31) || (b[0] == 192 && b[1] == 168)
        }

        fun address(host: String): InetAddress {
            val b = host.split('.').map { it.toInt().toByte() }.toByteArray()
            return InetAddress.getByAddress(b)
        }
    }
}
