package com.tacz.legacy.common.entity

import com.tacz.legacy.common.config.LegacyConfigManager
import net.minecraft.entity.Entity
import kotlin.comparisons.minOf

/**
 * 持枪怪物的身板档位。
 *
 * [PLAIN] 为非持枪怪（玩家、其他原版生物等），不享受任何层级缓冲；
 * [SENTRY] 普通前代军伍，维持原版受击口径；
 * [ELITE] 精英头目，按 server 配置套层级减伤、爆头封顶与爆炸抗性。
 */
internal enum class GunMobTier {
    PLAIN,
    SENTRY,
    ELITE,
}

/**
 * 枪手怪身板缓冲的统一解析入口。
 *
 * 直射与爆炸两条伤害结算路径都从这里取系数，避免减伤口径分散在两处：
 * - [damageReduction] 自研层级减伤主层，对直射 / 爆头 / 爆炸统一打折；
 * - [explosionResistance] 爆炸伤害单独再乘一层抗性；
 * - [effectiveHeadShotMultiplier] 精英爆头倍率封顶。
 *
 * 非持枪怪一律返回不削的默认值，不影响玩家与其他生物。
 */
internal object GunMobCombatProfile {

    internal fun tierOf(entity: Entity?): GunMobTier {
        if (entity !is EntityGunMob) return GunMobTier.PLAIN
        return if (entity.isElite) GunMobTier.ELITE else GunMobTier.SENTRY
    }

    /** 最终受击伤害乘数：1.0 = 不削，越小越硬。仅精英生效。 */
    internal fun damageReduction(entity: Entity?): Double = when (tierOf(entity)) {
        GunMobTier.ELITE -> LegacyConfigManager.server.eliteDamageReduction.coerceIn(0.05, 1.0)
        GunMobTier.SENTRY -> 1.0
        GunMobTier.PLAIN -> 1.0
    }

    /** 爆炸伤害乘数：1.0 = 全额爆炸伤害。仅精英生效。 */
    internal fun explosionResistance(entity: Entity?): Double = when (tierOf(entity)) {
        GunMobTier.ELITE -> LegacyConfigManager.server.eliteExplosionResistance.coerceIn(0.0, 1.0)
        GunMobTier.SENTRY -> 1.0
        GunMobTier.PLAIN -> 1.0
    }

    /**
     * 精英爆头倍率封顶：枪包/全局倍率超过 [LegacyConfigManager.eliteHeadShotCap] 时压到上限；
     * 非精英原样返回。
     */
    internal fun effectiveHeadShotMultiplier(entity: Entity?, base: Float): Float {
        if (tierOf(entity) != GunMobTier.ELITE) return base
        val cap = LegacyConfigManager.server.eliteHeadShotCap.toFloat()
        return minOf(base, cap)
    }
}
