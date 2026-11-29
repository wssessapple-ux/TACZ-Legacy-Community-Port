package com.tacz.legacy.client.renderer.entity

import com.tacz.legacy.TACZLegacy
import com.tacz.legacy.common.entity.EntityGunMob
import net.minecraft.client.model.ModelBiped
import net.minecraft.client.renderer.entity.RenderBiped
import net.minecraft.client.renderer.entity.RenderManager
import net.minecraft.util.ResourceLocation
import net.minecraftforge.fml.relauncher.Side
import net.minecraftforge.fml.relauncher.SideOnly

/**
 * 持枪怪物的人形渲染器。
 *
 * 用纯 [ModelBiped] 而不是 ModelZombie：后者在 `super.setRotationAngles` 之后会无条件
 * 把双臂重算成僵尸举臂姿势，把姿势层（持枪 / 后坐 / 换弹摆角）写好的角度整段盖掉。
 * 皮肤为内置士兵作战服皮肤（橄榄绿上衣 / 深战术裤 / 黑靴）；头部仍是基础发型，
 * 头盔造型与定制模型留待后续打磨。
 */
@SideOnly(Side.CLIENT)
internal class RenderGunMob(renderManager: RenderManager) :
    RenderBiped<EntityGunMob>(renderManager, ModelBiped(0.0F, 0.0F, 64, 64), 0.5f) {

    private companion object {
        val TEXTURE = ResourceLocation(TACZLegacy.MOD_ID, "textures/entity/gun_mob.png")
    }

    override fun getEntityTexture(entity: EntityGunMob): ResourceLocation = TEXTURE
}
