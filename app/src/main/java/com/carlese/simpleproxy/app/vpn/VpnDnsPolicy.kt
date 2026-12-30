package com.carlese.simpleproxy.app.vpn

/**
 * Pure helpers used by the VPN DNS handling and the SOCKS5 UDP probe.
 * No Android dependencies so they can be covered by JVM unit tests.
 */
internal object VpnDnsPolicy {

    const val CLOUDFLARE_DOH_HOST = "cloudflare-dns.com"
    const val PROBE_DNS_TRANSACTION_ID = 0x1234

    // Maps the IP of a DNS provider to its DoH endpoints. The IP itself is kept
    // as a fallback because some providers serve a certificate valid for the IP.
    private val DOH_HOSTS_BY_IP: Map<String, List<String>> = mapOf(
        "1.1.1.1" to listOf(CLOUDFLARE_DOH_HOST, "1.1.1.1"),
        "1.0.0.1" to listOf(CLOUDFLARE_DOH_HOST, "1.0.0.1"),
        "8.8.8.8" to listOf("dns.google", "8.8.8.8"),
        "8.8.4.4" to listOf("dns.google", "8.8.4.4"),
        "94.140.14.14" to listOf("dns.adguard-dns.com", "94.140.14.14"),
        "94.140.15.15" to listOf("dns.adguard-dns.com", "94.140.15.15"),
        "9.9.9.9" to listOf("dns.quad9.net", "9.9.9.9"),
        "149.112.112.112" to listOf("dns.quad9.net", "149.112.112.112"),
        "208.67.222.222" to listOf("doh.opendns.com", "208.67.222.222"),
        "208.67.220.220" to listOf("doh.opendns.com", "208.67.220.220")
    )

    /** DoH endpoints for a DNS server IP; empty for custom/unknown servers. */
    fun dohHostsFor(dnsServerIp: String): List<String> =
        DOH_HOSTS_BY_IP[dnsServerIp.trim()] ?: emptyList()

    /**
     * Last-resort DoH endpoint when the selected resolver fails. Skipped when the
     * selected resolver is already Cloudflare (its DoH hosts were already tried).
     */
    fun cloudflareFallbackFor(dnsServerIp: String): List<String> =
        if (dohHostsFor(dnsServerIp).contains(CLOUDFLARE_DOH_HOST)) emptyList() else listOf(CLOUDFLARE_DOH_HOST)

    /**
     * Lowercases only the ASCII letters of the domain name inside a DNS question
     * (labels + qtype + qclass). DNS names are case-insensitive but clients often
     * randomize case (0x20 encoding), which would defeat the cache.
     */
    fun normalizeQuestion(question: ByteArray): ByteArray {
        if (question.isEmpty()) return question
        val out = question.copyOf()
        var offset = 0
        while (offset < out.size) {
            val len = out[offset].toInt() and 0xFF
            if (len == 0 || (len and 0xC0) != 0) break
            val end = minOf(offset + 1 + len, out.size)
            for (i in (offset + 1) until end) {
                val b = out[i].toInt() and 0xFF
                if (b in 0x41..0x5A) out[i] = (b + 0x20).toByte()
            }
            offset += 1 + len
        }
        return out
    }

    /**
     * End offset (exclusive) of the question section of a DNS message, or -1 when
     * the message is malformed. Used to keep the case of the question in sync
     * with the current query when serving a cached response (0x20-capable clients
     * verify that the response question matches their randomized case).
     */
    fun questionEndOffset(message: ByteArray, start: Int = 12): Int {
        var offset = start
        while (offset < message.size) {
            val len = message[offset].toInt() and 0xFF
            if (len == 0) {
                offset++
                val end = offset + 4
                return if (end <= message.size) end else -1
            }
            if ((len and 0xC0) != 0) {
                offset += 2
                val end = offset + 4
                return if (end <= message.size) end else -1
            }
            offset += 1 + len
        }
        return -1
    }

    /**
     * Only successful DNS answers (RCODE = 0) should be cached. Caching a
     * transient SERVFAIL/NXDOMAIN for the whole cache window would keep failing
     * resolutions even after the upstream recovers.
     */
    fun isCacheableDnsResponse(response: ByteArray): Boolean {
        if (response.size < 12) return false
        return (response[3].toInt() and 0x0F) == 0
    }

    /**
     * Validates a SOCKS5 UDP datagram delivered as an answer to the DNS probe:
     * RSV/FRAG must be zero, ATYP valid, and the payload must be a DNS response
     * carrying the probe transaction ID. Prevents false positives when a proxy
     * echoes the packet or returns unrelated UDP data.
     */
    fun isValidSocks5UdpDnsReply(packet: ByteArray, expectedTransactionId: Int): Boolean {
        if (packet.size < 10 + 12) return false
        if (packet[0].toInt() != 0 || packet[1].toInt() != 0) return false
        if ((packet[2].toInt() and 0xFF) != 0) return false
        val payloadOffset = when (packet[3].toInt() and 0xFF) {
            0x01 -> 4 + 4 + 2
            0x04 -> 4 + 16 + 2
            0x03 -> {
                if (packet.size < 5) return false
                val len = packet[4].toInt() and 0xFF
                if (len <= 0) return false
                4 + 1 + len + 2
            }
            else -> return false
        }
        if (packet.size < payloadOffset + 12) return false
        val id = ((packet[payloadOffset].toInt() and 0xFF) shl 8) or
            (packet[payloadOffset + 1].toInt() and 0xFF)
        if (id != expectedTransactionId) return false
        return (packet[payloadOffset + 2].toInt() and 0x80) != 0
    }
}
