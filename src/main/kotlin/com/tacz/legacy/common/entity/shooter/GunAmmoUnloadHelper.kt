package com.tacz.legacy.common.entity.shooter

import com.tacz.legacy.api.item.IAmmo
import com.tacz.legacy.api.item.IAmmoBox
import com.tacz.legacy.api.item.IGun
import com.tacz.legacy.common.config.LegacyConfigManager
import com.tacz.legacy.common.item.LegacyItems
import com.tacz.legacy.common.resource.BoltType
import com.tacz.legacy.common.resource.GunCombatData
import com.tacz.legacy.common.resource.TACZGunPackRuntimeRegistry
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.item.ItemStack
import net.minecraftforge.items.ItemHandlerHelper

/**
 * 枪械手动卸弹结算。对齐上游 TACZ GunAmmoUnloadHelper：弹匣 + 膛内一发先扣枪内，
 * 普通弹药先回填弹药箱，剩余返还背包（背包满掉落）；虚拟弹药加回虚拟量。
 *
 * 脚本 `unload_ammo` 钩子本机暂未注册，本轮只走默认结算路径。
 */
internal object GunAmmoUnloadHelper {

    fun unloadAmmo(
        shooter: EntityLivingBase,
        stack: ItemStack,
        iGun: IGun,
        gunData: GunCombatData,
    ): Int {
        if (shooter.world.isRemote) return 0
        if (iGun.useInventoryAmmo(stack)) return 0

        val currentAmmo = maxOf(0, iGun.getCurrentAmmoCount(stack))
        val chambered = gunData.boltType != BoltType.OPEN_BOLT && iGun.hasBulletInBarrel(stack)
        val unloaded = currentAmmo + if (chambered) 1 else 0
        if (unloaded == 0) return 0

        val dummy = iGun.useDummyAmmo(stack)
        val ammoId = gunData.ammoId
        val ammoDef = ammoId?.let { TACZGunPackRuntimeRegistry.getSnapshot().ammos[it] }
        // 普通弹药缺定义时不卸，避免清空枪内后无法生成返还物品。
        if (!dummy && ammoId != null && ammoDef == null) return 0

        if (currentAmmo > 0) {
            iGun.setCurrentAmmoCount(stack, 0)
        }
        if (chambered) {
            iGun.setBulletInBarrel(stack, false)
        }

        if (dummy) {
            iGun.addDummyAmmoAmount(stack, unloaded)
            return unloaded
        }

        val stackSize = (ammoDef?.stackSize ?: 1).coerceAtLeast(1)
        var remaining = unloaded
        if (shooter is EntityPlayer) {
            remaining = returnToAmmoBoxes(shooter, ammoId, stackSize, remaining)
            while (remaining > 0) {
                val count = minOf(remaining, stackSize)
                val ammoStack = ItemStack(LegacyItems.AMMO, count)
                (ammoStack.item as IAmmo).setAmmoId(ammoStack, ammoId)
                ItemHandlerHelper.giveItemToPlayer(shooter, ammoStack)
                remaining -= count
            }
        } else {
            // 非玩家实体：背包不做回填，直接在所在位置逐叠掉落。
            while (remaining > 0) {
                val count = minOf(remaining, stackSize)
                val ammoStack = ItemStack(LegacyItems.AMMO, count)
                (ammoStack.item as IAmmo).setAmmoId(ammoStack, ammoId)
                shooter.entityDropItem(ammoStack, 0.0f)
                remaining -= count
            }
        }
        return unloaded
    }

    /** 把弹药优先回填到同 ID 的普通（非创造）弹药箱，返回未能回填的剩余数量。 */
    private fun returnToAmmoBoxes(
        player: EntityPlayer,
        ammoId: net.minecraft.util.ResourceLocation?,
        stackSize: Int,
        amount: Int,
    ): Int {
        var remaining = amount
        val inventory = player.inventory
        for (slot in 0 until inventory.sizeInventory) {
            if (remaining <= 0) break
            val boxStack = inventory.getStackInSlot(slot)
            val box = boxStack.item as? IAmmoBox ?: continue
            if (box.isCreative(boxStack) || box.isAllTypeCreative(boxStack)) continue
            if (ammoId == null || box.getAmmoId(boxStack) != ammoId) continue
            val current = box.getAmmoCount(boxStack)
            if (current < 0) continue
            val level = box.getAmmoLevel(boxStack).coerceAtLeast(0)
            val capacity = (stackSize * LegacyConfigManager.server.ammoBoxStackSize * (level + 1)).coerceAtLeast(1)
            val space = (capacity - current).coerceAtLeast(0)
            val accepted = minOf(space, remaining)
            if (accepted > 0) {
                box.setAmmoCount(boxStack, current + accepted)
                remaining -= accepted
            }
        }
        return remaining
    }
}
