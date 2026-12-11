package com.tacz.legacy.common.entity.shooter

import com.tacz.legacy.api.entity.IGunOperator
import com.tacz.legacy.api.item.IGun
import com.tacz.legacy.common.config.LegacyConfigManager
import com.tacz.legacy.common.resource.GunDataAccessor
import com.tacz.legacy.common.resource.TACZAttachmentModifierRegistry
import com.tacz.legacy.common.resource.TACZGunPackRuntimeRegistry
import com.tacz.legacy.common.resource.TACZGunPropertyResolver
import com.tacz.legacy.common.resource.TACZMovementSpeedModifierValue
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.SharedMonsterAttributes
import net.minecraft.entity.ai.attributes.AttributeModifier
import net.minecraft.entity.ai.attributes.IAttributeInstance
import java.util.UUID

/**
 * 持枪移动速度修正（对齐上游 LivingEntitySpeedModifier）。
 *
 * 两套 AttributeModifier：
 * - 重量修正（weight_modifier → MULTIPLY_BASE(operation=1)）：枪基础重量 + 配件 weight_modifier eval
 *   → -weight × weightSpeedMultiplier（amount 为负 = 减速），对齐上游 LivingEntitySpeedModifier.java
 * - 移动速度修正（movement_speed → MULTIPLY_TOTAL(operation=2)）：枪自身 movement_speed 三档
 *   （base/aim/reload）起步，再叠配件 raw json 的 base/aim/reload 逐分量相加
 *   （对齐上游 MoveSpeed + ExtraMovementModifier.java），对齐 1.12.2 MoveSpeed 语义。
 */
internal object LivingEntitySpeedModifier {
    private val SPEED_MODIFIER_UUID = UUID.fromString("4D5696AE-A7C5-C59C-80E9-2A2DC8373C46")
    private val WEIGHT_SPEED_MODIFIER_UUID = UUID.fromString("2CB6F5AD-C6D2-9D29-4E84-0856ACD47CDB")
    private const val MODIFIER_NAME = "tacz:gun_move_speed"
    private const val WEIGHT_MODIFIER_NAME = "tacz:gun_weight_speed"

    /**
     * 每 tick 调用（客户端 + 服务端），根据持枪状态更新 MOVEMENT_SPEED 的 AttributeModifier。
     */
    fun updateSpeedModifier(shooter: EntityLivingBase) {
        if (!shooter.isEntityAlive) return
        val speedAttr: IAttributeInstance? = shooter.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED)
        if (speedAttr == null) return

        val mainHand = IGun.activeGunStack(shooter)
        if (mainHand.isEmpty || mainHand.item !is IGun) {
            speedAttr.removeModifier(SPEED_MODIFIER_UUID)
            speedAttr.removeModifier(WEIGHT_SPEED_MODIFIER_UUID)
            return
        }

        val iGun = mainHand.item as IGun
        val gunId = iGun.getGunId(mainHand)
        val snapshot = TACZGunPackRuntimeRegistry.getSnapshot()
        val attachIds = TACZGunPropertyResolver.collectAttachmentIds(mainHand, iGun)

        // ① weight_modifier：枪基础重量 + 配件 modifier → eval → -weight × weightSpeedMultiplier → MULTIPLY_BASE
        val baseWeight = snapshot.guns[gunId]?.data?.weight?.toDouble() ?: 0.0
        val weightMods = TACZGunPropertyResolver.collectGunNumericModifiers(mainHand, iGun, "weight_modifier")
        val totalWeight = TACZAttachmentModifierRegistry.evalNumeric(weightMods, baseWeight)
        val weightAmount = -totalWeight * LegacyConfigManager.server.weightSpeedMultiplier
        if (weightAmount != 0.0) {
            val currentWeight = speedAttr.getModifier(WEIGHT_SPEED_MODIFIER_UUID)
            if (currentWeight == null || currentWeight.amount != weightAmount) {
                speedAttr.removeModifier(WEIGHT_SPEED_MODIFIER_UUID)
                // 1.12.2 operation: 1 = MULTIPLY_BASE（base × amount，amount 为负 = 减速）
                speedAttr.applyModifier(AttributeModifier(WEIGHT_SPEED_MODIFIER_UUID, WEIGHT_MODIFIER_NAME, weightAmount, 1))
            }
        } else {
            speedAttr.removeModifier(WEIGHT_SPEED_MODIFIER_UUID)
        }

        // ② movement_speed：枪自身三档起步，再叠配件 typed 分量 base/aim/reload → MULTIPLY_TOTAL
        val gunData = GunDataAccessor.getGunData(gunId)
        var dBase = 0f
        var dAim = 0f
        var dReload = 0f
        val exclusiveMap = snapshot.guns[gunId]?.data?.exclusiveAttachments ?: emptyMap()
        for (id in attachIds) {
            val ms = TACZGunPropertyResolver.attachmentDataFor(snapshot, id, exclusiveMap)
                ?.modifiers
                ?.get("movement_speed")
                ?.getValue() as? TACZMovementSpeedModifierValue
                ?: continue
            dBase += ms.base
            dAim += ms.aim
            dReload += ms.reload
        }
        val operator = IGunOperator.fromLivingEntity(shooter)
        val targetSpeed = when {
            operator.getSynReloadState().isReloading() -> (gunData?.moveSpeedReload ?: 0f) + dReload
            operator.getSynIsAiming() -> (gunData?.moveSpeedAim ?: 0f) + dAim
            else -> (gunData?.moveSpeedBase ?: 0f) + dBase
        }.coerceAtLeast(0f)
        // 无修正时不添加 modifier
        if (targetSpeed == 0f) {
            speedAttr.removeModifier(SPEED_MODIFIER_UUID)
            return
        }
        val current = speedAttr.getModifier(SPEED_MODIFIER_UUID)
        if (current == null || current.amount != targetSpeed.toDouble()) {
            speedAttr.removeModifier(SPEED_MODIFIER_UUID)
            // operation 2 = MULTIPLY_TOTAL
            speedAttr.applyModifier(AttributeModifier(SPEED_MODIFIER_UUID, MODIFIER_NAME, targetSpeed.toDouble(), 2))
        }
    }
}
