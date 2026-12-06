package com.tacz.legacy.client.particle

import net.minecraft.client.Minecraft
import net.minecraft.util.EnumFacing
import net.minecraft.util.ResourceLocation
import net.minecraft.util.SoundCategory
import net.minecraft.util.math.BlockPos
import net.minecraftforge.fml.relauncher.Side
import net.minecraftforge.fml.relauncher.SideOnly

/**
 * 子弹命中方块的纯客户端表现：命中音效 + 粒子（弹孔 / 方块碎屑 / display 配置粒子）。
 *
 * 粒子生成与三级门禁、碎屑数量配置化、命中表面配置粒子统一在
 * {@link LegacyHitSurfaceParticles} 实现；本对象只做前置液体/空气过滤并保留击中音效。
 */
@SideOnly(Side.CLIENT)
internal object LegacyBulletClientEffects {

    internal fun onBulletHitBlock(
        blockPos: BlockPos,
        face: EnumFacing,
        hitX: Double,
        hitY: Double,
        hitZ: Double,
        ammoId: ResourceLocation?,
        gunDisplayId: ResourceLocation?,
        incendiary: Boolean,
    ) {
        val minecraft = Minecraft.getMinecraft()
        val world = minecraft.world ?: return
        val state = world.getBlockState(blockPos)
        if (state.material.isLiquid || world.isAirBlock(blockPos)) {
            return
        }

        // 弹孔门禁 / 方块碎屑 / display 配置粒子（S4.5 配置化，含开关与距离门）
        LegacyHitSurfaceParticles.onBulletHitBlock(
            world, blockPos, face, hitX, hitY, hitZ, ammoId, gunDisplayId, incendiary,
        )

        // 命中音效：使用方块自身的击中声音。
        val random = world.rand
        val soundType = state.block.getSoundType(state, world, blockPos, null)
        world.playSound(
            hitX, hitY, hitZ,
            soundType.hitSound,
            SoundCategory.BLOCKS,
            (soundType.getVolume() + 1.0f) * 0.5f,
            soundType.getPitch() * (0.9f + random.nextFloat() * 0.2f),
            false,
        )
    }
}
