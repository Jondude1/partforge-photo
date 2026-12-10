package com.jondude.partforgecamera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingTest {
    private val key = "0123456789abcdef01234567"

    @Test fun readsTheTabletsCode() {
        val p = Pairing.parse("""{"pfscan":1,"hosts":["192.168.1.20","10.0.0.5"],"port":40123,"key":"$key"}""")
        assertNotNull(p)
        assertEquals(listOf("192.168.1.20", "10.0.0.5"), p!!.hosts)
        assertEquals(40123, p.port)
        assertEquals(key, p.key)
    }

    @Test fun ignoresOtherCodes() {
        assertNull(Pairing.parse("https://example.com"))
        assertNull(Pairing.parse("""{"pfscan":2,"hosts":["192.168.1.20"],"port":40123,"key":"$key"}"""))
        assertNull(Pairing.parse("""{"pfscan":1,"hosts":["192.168.1.20"],"port":80,"key":"$key"}"""))
        assertNull(Pairing.parse("""{"pfscan":1,"hosts":["192.168.1.20"],"port":40123,"key":"short"}"""))
    }

    @Test fun onlySendsPhotosOnTheLocalNetwork() {
        assertNull(Pairing.parse("""{"pfscan":1,"hosts":["8.8.8.8","example.com"],"port":40123,"key":"$key"}"""))
        val p = Pairing.parse("""{"pfscan":1,"hosts":["8.8.8.8","172.20.1.2"],"port":40123,"key":"$key"}""")
        assertEquals(listOf("172.20.1.2"), p!!.hosts)
        assertTrue(Pairing.isPrivate("10.1.2.3"))
        assertTrue(Pairing.isPrivate("172.31.0.1"))
        assertFalse(Pairing.isPrivate("172.32.0.1"))
        assertFalse(Pairing.isPrivate("192.169.0.1"))
        assertFalse(Pairing.isPrivate("192.168.0.300"))
    }
}
