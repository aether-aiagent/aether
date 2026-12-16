package com.aether.app.sharing

import java.net.Inet4Address
import java.net.InetAddress
import org.junit.Assert.*
import org.junit.Test

class SharedPublicAddressTest {
    @Test fun canonicalAddressMakesAPasswordFreeUrl() {
        val value = requireNotNull(SharedPublicAddress.parse(" 8.8.4.4 "))
        assertEquals("8.8.4.4:6779", value.authority)
        assertEquals("https://8.8.4.4:6779/", value.url)
    }

    @Test fun rejectsSpecialRangesAndAmbiguousLiterals() {
        listOf("", "8.8.8", "008.8.8.8", "8.8.8.256", "::ffff:8.8.8.8", "8.8.8.8:6779",
            "https://8.8.8.8", "8.8.8.8@localhost", "localhost", "0.0.0.0", "127.0.0.1",
            "10.1.1.1", "192.168.0.99", "169.254.1.2", "172.16.0.1", "100.127.0.1",
            "192.0.2.1", "198.18.0.10", "198.51.100.1", "203.0.113.1", "224.1.1.1",
            "255.255.255.255").forEach { assertNull(it, SharedPublicAddress.parse(it)) }
        assertNotNull(SharedPublicAddress.parse("100.128.0.1"))
        assertNotNull(SharedPublicAddress.parse("172.32.0.1"))
    }

    @Test fun defaultPeerPolicyIsBasedOnTheTransportAddress() {
        fun accepted(ip: String) = SharedPublicAddress.privatePeer(InetAddress.getByName(ip) as Inet4Address)
        assertTrue(accepted("192.168.1.20"))
        assertTrue(accepted("100.100.1.2"))
        assertTrue(accepted("127.0.0.1"))
        assertFalse(accepted("8.8.4.4"))
        assertFalse(accepted("100.128.0.1"))
    }
}
