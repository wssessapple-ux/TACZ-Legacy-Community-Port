package com.tacz.legacy.client.renderer.block

import com.tacz.legacy.client.model.LegacyBuiltinBedrockModel
import com.tacz.legacy.common.block.LegacyTargetBlock
import com.tacz.legacy.common.block.entity.TargetTileEntity
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer
import net.minecraftforge.fml.relauncher.Side
import net.minecraftforge.fml.relauncher.SideOnly

/**
 * 靶子 TESR（上游 TargetRenderer 的 1.12.2 版）。
 *
 * 模型原点平移 (0.5, 0.225, 0.5)，按 FACING 旋转后绕 Z 翻 180°，再平移到模型原点。
 * 本轮静态站姿：骨骼倒下动画与命名头颅依赖服务端 TE 的角度/归属字段，属后续批次。
 */
@SideOnly(Side.CLIENT)
internal class TargetTileEntityRenderer : TileEntitySpecialRenderer<TargetTileEntity>() {

    override fun render(
        te: TargetTileEntity,
        x: Double,
        y: Double,
        z: Double,
        partialTicks: Float,
        destroyStage: Int,
        alpha: Float,
    ) {
        val world = Minecraft.getMinecraft().world ?: return
        val state = world.getBlockState(te.getPos())
        val block = state.block as? LegacyTargetBlock ?: return
        val model = LegacyBuiltinBedrockModel.get(LegacyBuiltinBedrockModel.TARGET) ?: return
        val facing = state.getValue(LegacyTargetBlock.FACING)
        // 命名头颅骨骼仅在有归属玩家时由上游渲染；本地无归属字段，默认隐藏避免悬空头颅板。
        model.getNode("head")?.visible = false

        GlStateManager.pushMatrix()
        GlStateManager.translate(x.toFloat() + 0.5f, y.toFloat() + 0.225f, z.toFloat() + 0.5f)
        GlStateManager.rotate(facing.horizontalIndex * 90f, 0f, 1f, 0f)
        GlStateManager.rotate(180f, 0f, 0f, 1f)
        GlStateManager.translate(0.0, -1.275, 0.0125)

        Minecraft.getMinecraft().textureManager.bindTexture(LegacyBuiltinBedrockModel.TARGET_TEXTURE)
        GlStateManager.enableLighting()
        GlStateManager.enableRescaleNormal()
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        model.render()

        GlStateManager.disableRescaleNormal()
        GlStateManager.popMatrix()
    }

    override fun isGlobalRenderer(te: TargetTileEntity): Boolean = true
}
