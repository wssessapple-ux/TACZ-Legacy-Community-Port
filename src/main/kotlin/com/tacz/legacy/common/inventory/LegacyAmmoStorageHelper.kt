package com.tacz.legacy.common.inventory

import com.tacz.legacy.api.item.IAmmo
import com.tacz.legacy.common.item.LegacyItems
import com.tacz.legacy.common.resource.TACZGunPackRuntimeRegistry
import net.minecraft.item.ItemStack
import net.minecraft.util.ResourceLocation
import javax.annotation.Nullable

/** 弹药库判定的纯函数集合（上游 AmmoStorageHelper 的 1.12.2 等价）。 */
internal object LegacyAmmoStorageHelper {

    fun isValidAmmo(stack: ItemStack): Boolean {
        if (stack.isEmpty || stack.item !is IAmmo) {
            return false
        }
        val ammoId = (stack.item as IAmmo).getAmmoId(stack) ?: return false
        return TACZGunPackRuntimeRegistry.getSnapshot().ammos.containsKey(ammoId)
    }

    @Nullable
    fun getAmmoId(stack: ItemStack): ResourceLocation? {
        val item = stack.item
        return if (item is IAmmo) item.getAmmoId(stack) else null
    }

    fun getStackSize(stack: ItemStack): Int {
        val id = getAmmoId(stack) ?: return stack.maxStackSize
        return TACZGunPackRuntimeRegistry.getSnapshot().ammos[id]?.stackSize ?: stack.maxStackSize
    }

    /** 本地弹药索引未带 sort 字段，排序回退 0（按 id/NBT 二级比较）。 */
    fun getSort(stack: ItemStack): Int = 0

    fun createAmmoStack(ammoId: ResourceLocation, count: Int): ItemStack {
        val stack = ItemStack(LegacyItems.AMMO)
        LegacyItems.AMMO.setAmmoId(stack, ammoId)
        stack.count = count
        return stack
    }
}
