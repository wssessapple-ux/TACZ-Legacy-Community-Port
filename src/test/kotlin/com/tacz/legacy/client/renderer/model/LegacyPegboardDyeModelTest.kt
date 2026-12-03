package com.tacz.legacy.client.renderer.model

import net.minecraft.client.renderer.block.model.ModelResourceLocation
import net.minecraft.util.ResourceLocation
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 染色模型 Loader 的位置匹配判定回归（纯函数，不依赖烘焙/资源）。
 * 只拦截 `models/block/pegboard_dye/<base>` 变体位置；正常/dyed 组件模型与方块根模型不接 Loader。
 */
class LegacyPegboardDyeModelTest {
    @Test
    fun `loader accepts only the pegboard_dye variant locations`() {
        val loader = LegacyPegboardDyeModel.Loader()
        for (base in listOf("gun_pegboard", "glow_gun_pegboard")) {
            assertFalse(loader.accepts(ModelResourceLocation(ResourceLocation("tacz", base), "facing=east,shape=straight")))
            assertFalse(loader.accepts(ResourceLocation("tacz", "models/block/$base")))
            assertFalse(loader.accepts(ResourceLocation("tacz", "models/block/${base}_dyed")))
            assertTrue(loader.accepts(ResourceLocation("tacz", "models/block/pegboard_dye/$base")))
            assertTrue(loader.accepts(ResourceLocation("tacz", "models/block/pegboard_dye/${base}_corner")))
        }
    }
}
