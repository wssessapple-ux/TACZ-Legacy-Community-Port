package com.tacz.legacy.common.entity.ai

import com.tacz.legacy.api.entity.GunMobAction
import com.tacz.legacy.api.entity.GunMobSituation
import com.tacz.legacy.api.entity.IGunMobBrain
import com.tacz.legacy.api.entity.ShootResult
import com.tacz.legacy.api.entity.StrafeSide
import com.tacz.legacy.api.item.gun.FireMode
import com.tacz.legacy.common.config.LegacyConfigManager
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * 内置战术 brain：承接原 [GoalGunAttack] 的射击决策，并叠加第 1 档走位与生存行为。
 *
 * 决策口径：
 * - 新接敌先吃一段反应延迟，避免刷出瞬间秒玩家；
 * - 连续可见达到 [VISIBLE_TICKS] 才具备开火资格，短暂遮挡只衰减可见计数；
 * - 距离分层：过远推进、贴身后撤、交战区间内横移规避；
 * - 弹匣与储备同时耗尽且未在换弹 → 切近战逼近；
 * - 开火间隔：半自动按距离在 [MIN_INTERVAL_TICKS] ~ [MAX_INTERVAL_TICKS] 之间插值；
 *   全自动按枪射速换算 tick 再乘 `mobAutoFireRate` 倍率，下限 [MIN_AUTO_TICKS]。
 *
 * 本类只维护决策状态并产出意图，不触碰导航、瞄准与枪械子系统。
 */
internal class DefaultGunMobBrain : IGunMobBrain {

    /** 连续可见 tick 计数。 */
    private var seeTime = 0

    /** 距下次可开火的剩余 tick。 */
    private var cooldown = 0

    /** 首次接敌的反应延迟 tick。 */
    private var reactionTicks = REACTION_DELAY_TICKS

    /** 当前横移方向。 */
    private var strafeSide = StrafeSide.LEFT

    /** 横移相位剩余 tick，到期换向。 */
    private var strafeTicks = 0

    /** 上一决策帧解析出的开火模式（含未知模式的身份兜底）。 */
    private var resolvedMode: FireMode = FireMode.SEMI

    /** 上一决策帧算出的全自动间隔 tick；仅供 onShot 结算冷却。 */
    private var autoIntervalTicks: Int = DEFAULT_AUTO_TICKS

    override fun decide(situation: GunMobSituation): GunMobAction {
        val target = situation.target
        if (target == null || !situation.targetAlive) {
            return GunMobAction.Idle
        }

        // 反应延迟期间站定观察。
        if (reactionTicks > 0) {
            reactionTicks--
            return GunMobAction.Idle
        }

        // 短暂遮挡只衰减可见计数，不清零。
        seeTime = if (situation.canSee) seeTime + 1 else (seeTime - SIGHT_FADE).coerceAtLeast(0)

        if (cooldown > 0) cooldown--

        // 缓存本帧解析出的模式与全自动间隔，供 onShot 结算冷却。
        resolvedMode = resolveMode(situation)
        autoIntervalTicks = autoIntervalTicks(situation)

        val minRange = LegacyConfigManager.server.mobKiteMinRange
        val minSq = minRange * minRange
        val distSq = situation.distanceSq

        // 空仓生存：弹匣与储备都空、未在换弹 → 近战逼近，不再扣扳机。
        val depleted = situation.currentAmmo <= 0 && situation.reserveAmmo <= 0 && !situation.reloading
        if (depleted) {
            return GunMobAction.Melee
        }

        // 开火资格：可见、够距离、冷却结束、非换弹 / 拉栓。
        val canFire = situation.canSee &&
            seeTime >= VISIBLE_TICKS &&
            distSq >= minSq &&
            cooldown <= 0 &&
            !situation.reloading &&
            !situation.bolting

        if (canFire) {
            return GunMobAction.Fire
        }

        // 走位分层。
        val kiteMaxRange = LegacyConfigManager.server.mobKiteMaxRange
        val kiteMaxSq = kiteMaxRange * kiteMaxRange
        return when {
            distSq > kiteMaxSq -> GunMobAction.Advance
            distSq < minSq -> GunMobAction.Retreat(LegacyConfigManager.server.mobRetreatSpeed)
            else -> GunMobAction.Strafe(nextStrafeSide(), LegacyConfigManager.server.mobStrafeSpeed)
        }
    }

    override fun onShot(result: ShootResult, distanceSq: Double): Unit {
        // 只有真正打出弹、或进入缺弹 / 拉栓换弹流程才结算间隔；未取出、换弹中、
        // 冷却中等拦截态不重置，下一 tick 重试，避免首拍哑火吃满一整段间隔。
        if (result == ShootResult.SUCCESS || result == ShootResult.NO_AMMO || result == ShootResult.NEED_BOLT) {
            cooldown = if (resolvedMode == FireMode.AUTO) autoIntervalTicks else nextInterval(distanceSq)
        }
    }

    override fun reset(): Unit {
        seeTime = 0
        cooldown = 0
        reactionTicks = REACTION_DELAY_TICKS
        strafeSide = StrafeSide.LEFT
        strafeTicks = 0
        resolvedMode = FireMode.SEMI
        autoIntervalTicks = DEFAULT_AUTO_TICKS
    }

    private fun nextStrafeSide(): StrafeSide {
        if (strafeTicks > 0) {
            strafeTicks--
        } else {
            strafeTicks = LegacyConfigManager.server.mobStrafeSwitchTicks
            strafeSide = if (strafeSide == StrafeSide.LEFT) StrafeSide.RIGHT else StrafeSide.LEFT
        }
        return strafeSide
    }

    /** 参照原版：距离越近间隔越短、越远间隔越长，在上下限之间插值。 */
    private fun nextInterval(distSq: Double): Int {
        val distanceFactor = (sqrt(distSq) / MAX_RANGE).coerceIn(0.1, 1.0)
        return floor(distanceFactor * (MAX_INTERVAL_TICKS - MIN_INTERVAL_TICKS) + MIN_INTERVAL_TICKS).toInt()
    }

    /** 模式未知时按身份兜底：特种兵走全自动，军人走半自动。 */
    private fun resolveMode(s: GunMobSituation): FireMode =
        if (s.fireMode != FireMode.UNKNOWN) s.fireMode
        else if (s.isElite) FireMode.AUTO else FireMode.SEMI

    /** 全自动间隔：枪射速换算 tick，再乘射速倍率（rate<1 拉长间隔放慢），下限保底。 */
    private fun autoIntervalTicks(s: GunMobSituation): Int {
        if (s.shootIntervalMs <= 0) return DEFAULT_AUTO_TICKS
        val baseTicks = ceil(s.shootIntervalMs / MS_PER_TICK).toInt().coerceAtLeast(1)
        val rate = LegacyConfigManager.server.mobAutoFireRate.coerceIn(0.1, 1.5)
        return ceil(baseTicks / rate).toInt().coerceAtLeast(MIN_AUTO_TICKS)
    }

    private companion object {
        /** 最大开火射程（格），对照骷髅 15 格弓射程；间隔插值上限参照。 */
        private const val MAX_RANGE: Double = 15.0
        /** 需要连续可见多少 tick 才允许开火（20 tick = 1 秒）。 */
        private const val VISIBLE_TICKS: Int = 10
        /** 半自动开火间隔下限（tick），近距离节奏。 */
        private const val MIN_INTERVAL_TICKS: Int = 20
        /** 半自动开火间隔上限（tick），远距离节奏（1.5 秒）。 */
        private const val MAX_INTERVAL_TICKS: Int = 30
        /** 全自动间隔下限（tick），避免每 tick 刷弹。 */
        private const val MIN_AUTO_TICKS: Int = 2
        /** 取不到射速数据时的全自动兜底间隔（tick）。 */
        private const val DEFAULT_AUTO_TICKS: Int = 4
        /** 每 tick 毫秒数。 */
        private const val MS_PER_TICK: Double = 50.0
        /** 首次接敌后的反应延迟（tick）。 */
        private const val REACTION_DELAY_TICKS: Int = 6
        /** 短暂遮挡时可见计数每 tick 的衰减量。 */
        private const val SIGHT_FADE: Int = 2
    }
}
