package com.jondude.partforgecamera

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream

class LinkTest {
    @Test fun framesRoundTrip() {
        val bytes = ByteArrayOutputStream()
        val out = DataOutputStream(bytes)
        val jpeg = ByteArray(1000) { (it * 7).toByte() }
        Link.write(out, """{"t":"photo","step":"TOP"}""", jpeg)
        Link.write(out, """{"t":"bye"}""")
        val inp = DataInputStream(ByteArrayInputStream(bytes.toByteArray()))
        val a = Link.read(inp)
        assertEquals("""{"t":"photo","step":"TOP"}""", a.header)
        assertArrayEquals(jpeg, a.payload)
        val b = Link.read(inp)
        assertEquals("""{"t":"bye"}""", b.header)
        assertEquals(0, b.payload.size)
    }

    @Test fun refusesAHugeHeader() {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).apply { writeInt(64 * 1024 + 1) }
        val inp = DataInputStream(ByteArrayInputStream(bytes.toByteArray()))
        val failed = runCatching { Link.read(inp) }.isFailure
        assertTrue(failed)
    }
}
