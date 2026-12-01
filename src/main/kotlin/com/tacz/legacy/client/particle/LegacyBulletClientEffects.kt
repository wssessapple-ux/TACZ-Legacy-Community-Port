package com.tacz.legacy.client.particle

import net.minecraft.block.Block
import net.minecraft.client.Minecraft
import net.minecraft.util.EnumFacing
import net.minecraft.util.EnumParticleTypes
import net.minecraft.util.SoundCategory
import net.minecraft.util.math.BlockPos
import net.minecraft.util.math.Vec3d
import net.minecraft.world.World
import net.minecraftforge.fml.relauncher.Side
import net.minecraftforge.fml.relauncher.SideOnly

/**
 * 子弹命中方块的纯客户端表现：命中音效 + 弹孔 + 方块碎屑。
 *
 * 由服务端 [com.tacz.legacy.common.network.message.event.ServerMessageBulletHitBlock] 广播触发，
 * 仅在客户端主线程执行。display 配置粒子（hit_surface_particles）与三级弹孔门禁属后续批次，
 * 本轮走固定表现：弹孔始终生成，碎屑固定 3 粒，燃烧弹用 LAVA 碎屑。
 */
@SideOnly(Side.CLIENT)
internal object LegacyBulletClientEffects {
    private const val DEBRIS_COUNT: Int = 3
    private const val SURFACE_OFFSET: Double = 0.03
    private const val RANDOM_OFFSET: Double = 0.01
    private const val NORMAL_SPEED: Double = 0.14
    private const val RANDOM_SPEED: Double = 0.015

    internal fun onBulletHitBlock(
        blockPos: BlockPos,
        face: EnumFacing,
        hitX: Double,
        hitY: Double,
        hitZ: Double,
        incendiary: Boolean,
    ) {
        val minecraft = Minecraft.getMinecraft()
        val world: World = minecraft.world ?: return
        val state = world.getBlockState(blockPos)
        if (state.material.isLiquid || world.isAirBlock(blockPos)) {
            return
        }

        spawnDebris(world, blockPos, face, hitX, hitY, hitZ, incendiary)

        // 弹孔：固定点位，工厂不消费面/状态参数。
        minecraft.effectRenderer.spawnEffectParticle(
            LegacyParticleFactoryRegistry.BULLET_HOLE_ID,
            hitX, hitY, hitZ,
            0.0, 0.0, 0.0,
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

    private fun spawnDebris(
        world: World,
        blockPos: BlockPos,
        face: EnumFacing,
        hitX: Double,
        hitY: Double,
        hitZ: Double,
        incendiary: Boolean,
    ) {
        val stateId = Block.getStateId(world.getBlockState(blockPos))
        val random = world.rand
        val particleType = if (incendiary) EnumParticleTypes.LAVA else EnumParticleTypes.BLOCK_CRACK
        for (i in 0 until DEBRIS_COUNT) {
            val pos = randomPosition(random, hitX, hitY, hitZ, face)
            val velocity = randomVelocity(random, face)
            world.spawnParticle(particleType, pos.x, pos.y, pos.z, velocity.x, velocity.y, velocity.z, stateId)
        }
    }

    /** 命中点沿法向偏移 + 高斯随机偏移。 */
    private fun randomPosition(
        random: java.util.Random,
        hitX: Double,
        hitY: Double,
        hitZ: Double,
        face: EnumFacing,
    ): Vec3d = Vec3d(
        hitX + face.xOffset * SURFACE_OFFSET + nextGaussian(random) * RANDOM_OFFSET,
        hitY + face.yOffset * SURFACE_OFFSET + nextGaussian(random) * RANDOM_OFFSET,
        hitZ + face.zOffset * SURFACE_OFFSET + nextGaussian(random) * RANDOM_OFFSET,
    )

    /** 法向慢速 + 高斯随机速度。 */
    private fun randomVelocity(random: java.util.Random, face: EnumFacing): Vec3d {
        val normal = Vec3d(face.xOffset.toDouble(), face.yOffset.toDouble(), face.zOffset.toDouble())
        val base = normal.scale(NORMAL_SPEED)
        return Vec3d(
            base.x + nextGaussian(random) * RANDOM_SPEED,
            base.y + nextGaussian(random) * RANDOM_SPEED,
            base.z + nextGaussian(random) * RANDOM_SPEED,
        )
    }

    private fun nextGaussian(random: java.util.Random): Double = random.nextGaussian()
}
