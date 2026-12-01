package com.tacz.legacy.client.renderer.block

import com.tacz.legacy.client.model.LegacyBuiltinBedrockModel
import com.tacz.legacy.common.block.LegacyStatueBlock
import com.tacz.legacy.common.block.entity.StatueTileEntity
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.OpenGlHelper
import net.minecraft.client.renderer.block.model.ItemCameraTransforms
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer
import net.minecraft.item.ItemStack
import net.minecraftforge.fml.relauncher.Side
import net.minecraftforge.fml.relauncher.SideOnly
import kotlin.math.sin

/**
 * 石像 TESR（上游 StatueRenderer 的 1.12.2 版）。
 *
 * 渲染内置 statue bedrock 模型，按方块 FACING 旋转；模型前方以 FIXED 变换渲染存储的枪械，
 * 并做 500ms 周期的上下浮动。
 */
@SideOnly(Side.CLIENT)
internal class StatueTileEntityRenderer : TileEntitySpecialRenderer<StatueTileEntity>() {

    override fun render(
        te: StatueTileEntity,
        x: Double,
        y: Double,
        z: Double,
        partialTicks: Float,
        destroyStage: Int,
        alpha: Float,
    ) {
        val world = Minecraft.getMinecraft().world ?: return
        val state = world.getBlockState(te.getPos())
        val block = state.block as? LegacyStatueBlock ?: return
        val model = LegacyBuiltinBedrockModel.get(LegacyBuiltinBedrockModel.STATUE) ?: return
        val facing = state.getValue(LegacyStatueBlock.FACING)

        GlStateManager.pushMatrix()
        GlStateManager.translate(x.toFloat() + 0.5f, y.toFloat() + 1.5f, z.toFloat() + 0.5f)
        GlStateManager.rotate(((facing.horizontalIndex + 2) % 4) * 90f, 0f, 1f, 0f)
        GlStateManager.rotate(180f, 0f, 0f, 1f)

        Minecraft.getMinecraft().textureManager.bindTexture(LegacyBuiltinBedrockModel.STATUE_TEXTURE)
        GlStateManager.enableLighting()
        GlStateManager.enableRescaleNormal()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(
            GlStateManager.SourceFactor.SRC_ALPHA,
            GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
            GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ZERO,
        )
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
        model.render()
        GlStateManager.disableBlend()

        val stack: ItemStack = te.storedItem
        if (!stack.isEmpty) {
            GlStateManager.pushMatrix()
            GlStateManager.scale(0.5f, 0.5f, 0.5f)
            GlStateManager.translate(0.0, -0.875, -1.2)
            GlStateManager.rotate(180f, 0f, 1f, 0f)
            GlStateManager.translate(0.0, sin(System.currentTimeMillis() / 500.0) * 0.1, 0.0)

            val previousBrightnessX = OpenGlHelper.lastBrightnessX
            val previousBrightnessY = OpenGlHelper.lastBrightnessY
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0f, 240.0f)
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            Minecraft.getMinecraft().renderItem.renderItem(
                stack,
                ItemCameraTransforms.TransformType.FIXED,
            )
            OpenGlHelper.setLightmapTextureCoords(
                OpenGlHelper.lightmapTexUnit,
                previousBrightnessX,
                previousBrightnessY,
            )
            GlStateManager.popMatrix()
        }

        GlStateManager.disableRescaleNormal()
        GlStateManager.popMatrix()
    }

    override fun isGlobalRenderer(te: StatueTileEntity): Boolean = true
}
