package com.carlese.simpleproxy.app

import com.carlese.simpleproxy.app.vpn.VpnDnsPolicy
import org.junit.Assert.*
import org.junit.Test

class VpnDnsPolicyTest {

    @Test
    fun dohHostsFor_mapsKnownResolversAndLeavesCustomEmpty() {
        assertEquals("cloudflare-dns.com", VpnDnsPolicy.dohHostsFor("1.1.1.1").first())
        assertEquals("cloudflare-dns.com", VpnDnsPolicy.dohHostsFor(" 1.0.0.1 ").first())
        assertEquals("dns.google", VpnDnsPolicy.dohHostsFor("8.8.8.8").first())
        assertEquals("dns.adguard-dns.com", VpnDnsPolicy.dohHostsFor("94.140.14.14").first())
        assertEquals("dns.quad9.net", VpnDnsPolicy.dohHostsFor("9.9.9.9").first())
        assertEquals("doh.opendns.com", VpnDnsPolicy.dohHostsFor("208.67.222.222").first())
        assertTrue(VpnDnsPolicy.dohHostsFor("192.168.1.1").isEmpty())
        assertTrue(VpnDnsPolicy.dohHostsFor("").isEmpty())
    }

    @Test
    fun cloudflareFallbackFor_skipsWhenResolverIsAlreadyCloudflare() {
        assertTrue(VpnDnsPolicy.cloudflareFallbackFor("1.1.1.1").isEmpty())
        assertTrue(VpnDnsPolicy.cloudflareFallbackFor("1.0.0.1").isEmpty())
        assertEquals(listOf("cloudflare-dns.com"), VpnDnsPolicy.cloudflareFallbackFor("8.8.8.8"))
        assertEquals(listOf("cloudflare-dns.com"), VpnDnsPolicy.cloudflareFallbackFor("9.9.9.9"))
        assertEquals(listOf("cloudflare-dns.com"), VpnDnsPolicy.cloudflareFallbackFor("192.168.1.1"))
    }

    @Test
    fun normalizeQuestion_lowercasesOnlyDomainLabels() {
        val question = byteArrayOf(
            7,
            'E'.code.toByte(), 'x'.code.toByte(), 'A'.code.toByte(), 'm'.code.toByte(),
            'P'.code.toByte(), 'l'.code.toByte(), 'e'.code.toByte(),
            3,
            'C'.code.toByte(), 'o'.code.toByte(), 'M'.code.toByte(),
            0, 0x00, 0x01, 0x00, 0x01
        )
        val expected = byteArrayOf(
            7,
            'e'.code.toByte(), 'x'.code.toByte(), 'a'.code.toByte(), 'm'.code.toByte(),
            'p'.code.toByte(), 'l'.code.toByte(), 'e'.code.toByte(),
            3,
            'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0, 0x00, 0x01, 0x00, 0x01
        )
        assertArrayEquals(expected, VpnDnsPolicy.normalizeQuestion(question))
        assertEquals('E'.code.toByte(), question[1])

        // qtype/qclass bytes must not be touched even if they fall in the ASCII A-Z range.
        val qtypeHighByte = byteArrayOf(1, 'a'.code.toByte(), 0, 0x00, 0x41, 0x00, 0x01)
        val normalizedQtype = VpnDnsPolicy.normalizeQuestion(qtypeHighByte)
        assertEquals(0x41, normalizedQtype[4].toInt() and 0xFF)
    }

    @Test
    fun questionEndOffset_parsesPlainNamesAndCompressionPointers() {
        val question = byteArrayOf(
            7, 'e'.code.toByte(), 'x'.code.toByte(), 'a'.code.toByte(), 'm'.code.toByte(),
            'p'.code.toByte(), 'l'.code.toByte(), 'e'.code.toByte(),
            3, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0, 0x00, 0x01, 0x00, 0x01
        )
        val message = ByteArray(12) + question + byteArrayOf(0xC0.toByte(), 0x0C)
        assertEquals(12 + question.size, VpnDnsPolicy.questionEndOffset(message))

        assertEquals(-1, VpnDnsPolicy.questionEndOffset(byteArrayOf(1, 2, 3)))
        assertEquals(-1, VpnDnsPolicy.questionEndOffset(ByteArray(12)))
    }

    @Test
    fun dnsCachePolicy_skipsErrorResponses() {
        fun header(rcode: Int) = ByteArray(12).also {
            it[2] = 0x81.toByte()
            it[3] = (0x80 or rcode).toByte()
        }
        assertTrue(VpnDnsPolicy.isCacheableDnsResponse(header(0)))
        assertFalse(VpnDnsPolicy.isCacheableDnsResponse(header(2)))
        assertFalse(VpnDnsPolicy.isCacheableDnsResponse(header(3)))
        assertFalse(VpnDnsPolicy.isCacheableDnsResponse(ByteArray(4)))
    }

    @Test
    fun socksUdpReplyValidator_acceptsOnlyDnsResponsesWithMatchingId() {
        val dnsResponse = byteArrayOf(0x12, 0x34, 0x81.toByte(), 0x80.toByte(), 0, 1, 0, 0, 0, 0, 0, 0)
        val ipv4Header = byteArrayOf(0, 0, 0, 1, 1, 1, 1, 1, 0, 53)

        assertTrue(VpnDnsPolicy.isValidSocks5UdpDnsReply(ipv4Header + dnsResponse, 0x1234))

        val wrongId = byteArrayOf(0x12, 0x35, 0x81.toByte(), 0x80.toByte(), 0, 1, 0, 0, 0, 0, 0, 0)
        assertFalse(VpnDnsPolicy.isValidSocks5UdpDnsReply(ipv4Header + wrongId, 0x1234))

        val queryNotResponse = byteArrayOf(0x12, 0x34, 0x01, 0x00, 0, 1, 0, 0, 0, 0, 0, 0)
        assertFalse(VpnDnsPolicy.isValidSocks5UdpDnsReply(ipv4Header + queryNotResponse, 0x1234))

        val fragmented = byteArrayOf(0, 0, 1, 1, 1, 1, 1, 1, 0, 53) + dnsResponse
        assertFalse(VpnDnsPolicy.isValidSocks5UdpDnsReply(fragmented, 0x1234))

        val badAtyp = byteArrayOf(0, 0, 0, 2, 1, 1, 1, 1, 0, 53) + dnsResponse
        assertFalse(VpnDnsPolicy.isValidSocks5UdpDnsReply(badAtyp, 0x1234))

        assertFalse(VpnDnsPolicy.isValidSocks5UdpDnsReply(ipv4Header, 0x1234))
        assertFalse(VpnDnsPolicy.isValidSocks5UdpDnsReply(ByteArray(0), 0x1234))

        val domainHeader = byteArrayOf(0, 0, 0, 3, 5, 'c'.code.toByte(), 'l'.code.toByte(), 'o'.code.toByte(), 'u'.code.toByte(), 'd'.code.toByte(), 0, 53)
        assertTrue(VpnDnsPolicy.isValidSocks5UdpDnsReply(domainHeader + dnsResponse, 0x1234))

        val ipv6Header = byteArrayOf(0, 0, 0, 4) + ByteArray(16) { 0x20 } + byteArrayOf(0, 53)
        assertTrue(VpnDnsPolicy.isValidSocks5UdpDnsReply(ipv6Header + dnsResponse, 0x1234))
    }
}
