package com.tacz.legacy.client.renderer.entity

import com.tacz.legacy.TACZLegacy
import com.tacz.legacy.common.entity.EntityQuartermaster
import net.minecraft.client.model.ModelBiped
import net.minecraft.client.renderer.entity.RenderBiped
import net.minecraft.client.renderer.entity.RenderManager
import net.minecraft.util.ResourceLocation
import net.minecraftforge.fml.relauncher.Side
import net.minecraftforge.fml.relauncher.SideOnly

/**
 * 军需官人形渲染器。
 *
 * 用纯 [ModelBiped]（同持枪怪物链路），配专属军官制服贴图；不再套原版村民模型与皮肤。
 * 头盔 / 肩甲等定制模型造型留待后续打磨。
 */
@SideOnly(Side.CLIENT)
internal class RenderQuartermaster(renderManager: RenderManager) :
    RenderBiped<EntityQuartermaster>(renderManager, ModelBiped(0.0F, 0.0F, 64, 64), 0.5f) {

    private companion object {
        val TEXTURE = ResourceLocation(TACZLegacy.MOD_ID, "textures/entity/quartermaster.png")
    }

    override fun getEntityTexture(entity: EntityQuartermaster): ResourceLocation = TEXTURE
}
