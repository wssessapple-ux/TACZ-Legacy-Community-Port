package com.tacz.legacy.common.entity.shooter

import com.tacz.legacy.TACZLegacy
import com.tacz.legacy.api.item.IGun
import com.tacz.legacy.common.resource.BoltType
import com.tacz.legacy.common.resource.GunCombatData
import com.tacz.legacy.common.resource.GunDataAccessor
import net.minecraft.entity.EntityLivingBase

/**
 * 服务端手动卸弹逻辑。对齐上游 TACZ LivingEntityUnload：
 * 动作守卫 + 可卸弹判定通过后，交给 [GunAmmoUnloadHelper] 退弹结算。
 *
 * 脚本 `unload_ammo` 钩子本机暂未注册，本轮只走默认判定路径（TODO）。
 */
public class LivingEntityUnload(
    private val shooter: EntityLivingBase,
    private val data: ShooterDataHolder,
    private val draw: LivingEntityDrawGun,
) {

    /** 发起卸弹。服务端守卫全部通过后才退弹；失败静默丢弃报文。 */
    public fun unload() {
        if (shooter.world.isRemote) return
        val supplier = data.currentGunItem ?: return
        val stack = supplier.get()
        val iGun = stack.item as? IGun ?: return
        val gunId = iGun.getGunId(stack)
        val gunData = GunDataAccessor.getGunData(gunId) ?: return

        // 动作守卫：换弹 / 拉栓 / 瞄准 / 近战准备 / 切枪 / 冲刺中均不允许卸弹。
        if (data.reloadStateType.isReloading()) return
        if (data.isBolting) return
        if (data.isAiming) return
        if (data.meleePrepTickCount > 0) return
        if (draw.getDrawCoolDown() != 0L) return
        if (shooter.isSprinting) return

        if (!canUnloadAmmo(gunData, iGun, stack)) {
            TACZLegacy.logger.info("[UnloadDebug] abort gun={} unsupported", gunId)
            return
        }

        val chambered = gunData.boltType != BoltType.OPEN_BOLT && iGun.hasBulletInBarrel(stack)
        if (iGun.getCurrentAmmoCount(stack) <= 0 && !chambered) {
            TACZLegacy.logger.info("[UnloadDebug] abort gun={} no ammo", gunId)
            return
        }

        GunAmmoUnloadHelper.unloadAmmo(shooter, stack, iGun, gunData)
    }

    /**
     * 该枪是否允许手动卸弹。对齐上游 CommonGunIndex.canUnloadAmmo：
     * 非无限供弹、非 FUEL / INVENTORY 类型、非库存供弹，且枪包开关 `allow_ammo_unload` 打开。
     */
    public fun canUnloadAmmo(gunData: GunCombatData, iGun: IGun, stack: net.minecraft.item.ItemStack): Boolean {
        if (gunData.isReloadInfinite) return false
        if (gunData.reloadType.equals("fuel", ignoreCase = true)) return false
        if (gunData.reloadType.equals("inventory", ignoreCase = true)) return false
        if (iGun.useInventoryAmmo(stack)) return false
        return gunData.allowAmmoUnload
    }
}
