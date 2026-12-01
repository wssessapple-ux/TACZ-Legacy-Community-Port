package com.tacz.legacy.common.network

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.Random
import java.util.UUID
import java.util.zip.GZIPOutputStream

class GunPackSyncTest {

    private fun uncompressedPayload(size: Int): ByteArray {
        val payload = ByteArray(size)
        Random(42).nextBytes(payload)
        return payload
    }

    @Test
    fun `small payload round trips through single part`() {
        val payload = "hello tacz gunpack sync".toByteArray(Charsets.UTF_8)
        val parts = GunPackSync.compressAndSplit(payload)
        assertEquals(1, parts.size)

        val receiver = GunPackSync.Receiver()
        var result: ByteArray? = null
        for (part in parts) {
            result = receiver.accept(part)
        }
        assertArrayEquals(payload, result)
    }

    @Test
    fun `large payload spans multiple parts and reassembles`() {
        val payload = uncompressedPayload(GunPackSync.CHUNK_SIZE * 2 + 512)
        val parts = GunPackSync.compressAndSplit(payload)
        assertTrue("expected multiple parts, got ${parts.size}", parts.size > 1)

        val receiver = GunPackSync.Receiver()
        var result: ByteArray? = null
        for (part in parts) {
            result = receiver.accept(part)
        }
        assertArrayEquals(payload, result)
    }

    @Test
    fun `receiver returns null until last part arrives`() {
        val payload = uncompressedPayload(GunPackSync.CHUNK_SIZE * 2 + 512)
        val parts = GunPackSync.compressAndSplit(payload)

        val receiver = GunPackSync.Receiver()
        for (index in 0 until parts.size - 1) {
            assertNull(receiver.accept(parts[index]))
        }
        val result = receiver.accept(parts.last())
        assertArrayEquals(payload, result)
    }

    @Test
    fun `inconsistent transfer id is rejected`() {
        val payload = uncompressedPayload(GunPackSync.CHUNK_SIZE * 2 + 512)
        val parts = GunPackSync.compressAndSplit(payload)

        val receiver = GunPackSync.Receiver()
        receiver.accept(parts.first())

        val tampered = GunPackSync.Part(
            UUID.randomUUID(),
            parts[1].index,
            parts[1].compressedSize,
            parts[1].uncompressedSize,
            parts[1].data,
        )
        assertThrows(IllegalArgumentException::class.java) { receiver.accept(tampered) }
    }

    @Test
    fun `empty payload is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            GunPackSync.compressAndSplit(ByteArray(0))
        }
    }

    @Test
    fun `decompress rejects size mismatch`() {
        val payload = "size mismatch".toByteArray(Charsets.UTF_8)
        val compressed = java.io.ByteArrayOutputStream().use { out ->
            GZIPOutputStream(out).use { it.write(payload) }
            out.toByteArray()
        }
        assertThrows(IOException::class.java) {
            GunPackSync.decompress(compressed, payload.size + 1)
        }
    }
}
