package com.tacz.legacy.client.renderer.model

import net.minecraft.client.renderer.block.model.ModelResourceLocation
import net.minecraft.util.ResourceLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 展示柜连接矩阵纯函数回归（上游 multipart 16 组合的 1.12 等价）。
 * 只锁定代码常量矩阵，不依赖烘焙/资源加载。
 */
class LegacyDisplayCaseConnectionTest {

    @Test
    fun `边框与玻璃矩阵覆盖全部 16 组合`() {
        assertEquals(16, LegacyDisplayCaseConnection.FRAME_MATRIX.size)
        assertEquals(16, LegacyDisplayCaseConnection.GLASS_MATRIX.size)
    }

    @Test
    fun `全断开用四角边框，全相连无边框条`() {
        val corners = LegacyDisplayCaseConnection.framePiecesFor(false, false, false, false)
        assertEquals(4, corners.size)
        assertTrue(corners.all { it.startsWith("display_case_corner_") })
        assertTrue(LegacyDisplayCaseConnection.framePiecesFor(true, true, true, true).isEmpty())
    }

    @Test
    fun `玻璃单块与中心面板对应全断开全相连`() {
        assertEquals("display_case_glass_single", LegacyDisplayCaseConnection.glassPieceFor(false, false, false, false))
        assertEquals("display_case_glass_center", LegacyDisplayCaseConnection.glassPieceFor(true, true, true, true))
    }

    @Test
    fun `锁定才附加玻璃件，恒定件始终在位`() {
        val unlocked = LegacyDisplayCaseConnection.pieceIdsFor(false, false, false, false, locked = false)
        assertTrue(unlocked.contains("display_case_core"))
        assertTrue(unlocked.contains("display_case_back_panel"))
        assertFalse(unlocked.any { it.startsWith("display_case_glass_") })

        val locked = LegacyDisplayCaseConnection.pieceIdsFor(false, false, false, false, locked = true)
        assertTrue(locked.contains("display_case_core"))
        assertTrue(locked.contains("display_case_back_panel"))
        assertTrue(locked.any { it.startsWith("display_case_glass_") })
    }

    @Test
    fun `loader accepts only the display case root model location`() {
        val loader = LegacyDisplayCaseConnection.Loader()
        assertTrue(loader.accepts(ResourceLocation("tacz", "block/gun_display_case")))
        assertTrue(loader.accepts(ResourceLocation("tacz", "gun_display_case")))
        assertFalse(loader.accepts(ResourceLocation("tacz", "block/display_case_core")))
        // ModelResourceLocation 裸名 `gun_display_case` 属本柜根模型（第二分支），接受；其它方块名拒绝。
        assertTrue(loader.accepts(ModelResourceLocation(ResourceLocation("tacz", "gun_display_case"), "facing=north,locked=true")))
        assertFalse(loader.accepts(ModelResourceLocation(ResourceLocation("tacz", "gun_pegboard"), "facing=north")))
        // 物品 inventory 变体放行，走物品线框图标模型，不被连接组合模型接管。
        assertFalse(loader.accepts(ModelResourceLocation(ResourceLocation("tacz", "gun_display_case"), "inventory")))
    }
}
