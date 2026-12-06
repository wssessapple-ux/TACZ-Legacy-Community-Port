package com.tacz.legacy.util

import org.junit.Assert.*
import org.junit.Test

class ColorHexTest {

    @Test
    fun `valid hex color parsed`() {
        assertEquals(0xFF0000, ColorHex.colorTextToRgbInt("#FF0000"))
        assertEquals(0x00FF00, ColorHex.colorTextToRgbInt("#00FF00"))
        assertEquals(0x0000FF, ColorHex.colorTextToRgbInt("#0000FF"))
        assertEquals(0xFFFFFF, ColorHex.colorTextToRgbInt("#FFFFFF"))
        assertEquals(0x000000, ColorHex.colorTextToRgbInt("#000000"))
    }

    @Test
    fun `case insensitive parsing`() {
        assertEquals(0xABCDEF, ColorHex.colorTextToRgbInt("#abcdef"))
        assertEquals(0xABCDEF, ColorHex.colorTextToRgbInt("#ABCDEF"))
        assertEquals(0xABCDEF, ColorHex.colorTextToRgbInt("#AbCdEf"))
    }

    @Test
    fun `invalid color returns fallback`() {
        assertEquals(0xFFFFFF, ColorHex.colorTextToRgbInt(""))
        assertEquals(0xFFFFFF, ColorHex.colorTextToRgbInt("FF0000"))
        assertEquals(0xFFFFFF, ColorHex.colorTextToRgbInt("#GG0000"))
        assertEquals(0xFFFFFF, ColorHex.colorTextToRgbInt("#FF00"))
        assertEquals(0xFFFFFF, ColorHex.colorTextToRgbInt("#FF000000"))
    }

    @Test
    fun `rgb float array parses valid hex and null on invalid`() {
        val red = ColorHex.colorTextToRgbFloatArray("#FF0000")
        assertNotNull(red)
        assertEquals(1.0f, red!![0], 1e-6f)
        assertEquals(0.0f, red[1], 1e-6f)
        assertEquals(0.0f, red[2], 1e-6f)
        assertNull(ColorHex.colorTextToRgbFloatArray("#GG0000"))
        assertNull(ColorHex.colorTextToRgbFloatArray(""))
    }

    @Test
    fun `lens tint interpolates from white by strength`() {
        // strength=0 保持原色（白），strength=1 为完整 tint。
        assertArrayEquals(floatArrayOf(1f, 1f, 1f), ColorHex.lensTint("#FF0000", 0f), 1e-6f)
        assertArrayEquals(floatArrayOf(1f, 0f, 0f), ColorHex.lensTint("#FF0000", 1f), 1e-6f)
        assertArrayEquals(floatArrayOf(1f, 0.5f, 0.5f), ColorHex.lensTint("#FF0000", 0.5f), 1e-6f)
        // 非法 hex 视为白色（无染色）。
        assertArrayEquals(floatArrayOf(1f, 1f, 1f), ColorHex.lensTint("bad", 1f), 1e-6f)
    }
}
