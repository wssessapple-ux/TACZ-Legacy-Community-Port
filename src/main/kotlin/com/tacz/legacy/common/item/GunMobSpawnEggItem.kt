package com.tacz.legacy.common.item

import com.tacz.legacy.common.entity.EntityGunMob
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.util.EnumActionResult
import net.minecraft.util.EnumFacing
import net.minecraft.util.EnumHand
import net.minecraft.util.math.BlockPos
import net.minecraft.world.World

/**
 * 持枪怪物刷怪蛋。
 *
 * 不继承原版 `ItemMonsterPlacer`：后者生成前会查 `EntityList.ENTITY_EGGS`（需 builder egg 登记），
 * 且创造栏 subItems 会遍历原版全部蛋。这里直接构造 [EntityGunMob]，召唤目标固定、不串其他实体。
 */
internal class GunMobSpawnEggItem(private val elite: Boolean = false) : Item() {

    init {
        maxStackSize = 16
    }

    override fun onItemUse(
        player: EntityPlayer,
        worldIn: World,
        pos: BlockPos,
        hand: EnumHand,
        facing: EnumFacing,
        hitX: Float,
        hitY: Float,
        hitZ: Float,
    ): EnumActionResult {
        val stack = player.getHeldItem(hand)
        if (worldIn.isRemote) {
            return EnumActionResult.SUCCESS
        }
        if (!player.canPlayerEdit(pos.offset(facing), facing, stack)) {
            return EnumActionResult.FAIL
        }

        val spawnPos = pos.offset(facing)
        val mob = EntityGunMob(worldIn)
        if (elite) mob.markElite()
        mob.setLocationAndAngles(
            spawnPos.x + 0.5, spawnPos.y.toDouble(), spawnPos.z + 0.5,
            worldIn.rand.nextFloat() * 360.0F, 0.0F,
        )
        mob.rotationYawHead = mob.rotationYaw
        mob.renderYawOffset = mob.rotationYaw
        // 走标准出生流程：内部装配预置枪。
        mob.onInitialSpawn(worldIn.getDifficultyForLocation(spawnPos), null)
        worldIn.spawnEntity(mob)

        if (!player.capabilities.isCreativeMode) {
            stack.shrink(1)
        }
        return EnumActionResult.SUCCESS
    }
}
