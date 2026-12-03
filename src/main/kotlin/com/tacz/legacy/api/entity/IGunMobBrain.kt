package com.tacz.legacy.api.entity

import com.tacz.legacy.api.item.gun.FireMode
import net.minecraft.entity.EntityLivingBase

/**
 * 怪物战术动作意图。决策层只产出意图，由执行 Goal 落地为导航 / 开火 / 近战。
 */
public sealed class GunMobAction {

    /** 本 tick 不主动动作：站定观察、等待反应延迟或射击冷却。 */
    public object Idle : GunMobAction()

    /** 朝目标推进（距离过远，拉进交战区间）。 */
    public object Advance : GunMobAction()

    /** 沿垂直于目标视线的方向横移规避。 */
    public class Strafe(
        public val side: StrafeSide,
        public val speed: Double,
    ) : GunMobAction()

    /** 与目标拉开距离后撤（贴身过近）。 */
    public class Retreat(
        public val speed: Double,
    ) : GunMobAction()

    /** 进入开火姿态：由执行层计算瞄准角并射击。 */
    public object Fire : GunMobAction()

    /** 近战逼近并挥击（空仓 / 贴身生存）。 */
    public object Melee : GunMobAction()
}

/** 横移方向。 */
public enum class StrafeSide {
    LEFT,
    RIGHT,
}

/**
 * 怪物决策感知快照：服务端每 tick 构造的只读视图。
 *
 * brain 只读取快照做判断，不直接操作实体；导航、瞄准、开火、近战仍由执行 Goal
 * 走 [IGunOperator] 落地，保持服务端权威。
 */
public class GunMobSituation(
    public val target: EntityLivingBase?,
    public val targetAlive: Boolean,
    public val canSee: Boolean,
    public val distanceSq: Double,
    public val currentAmmo: Int,
    public val reserveAmmo: Int,
    public val reloading: Boolean,
    public val bolting: Boolean,
    public val shootCooldownMs: Long,
    public val meleeCooldownMs: Long,
    public val health: Float,
    public val maxHealth: Float,
    /** 当前枪开火模式；未知时由 brain 按身份兜底。 */
    public val fireMode: FireMode = FireMode.UNKNOWN,
    /** 当前枪射速间隔（毫秒）；<=0 表示取不到射速数据。 */
    public val shootIntervalMs: Long = 0L,
    /** 是否精英（特种兵）；模式未知时决定兜底节奏。 */
    public val isElite: Boolean = false,
)

/**
 * 持枪怪物决策层 SPI。
 *
 * 默认实现为内置战术 brain；附属 mod 可在实体生成后替换或叠加决策层。
 * 决策只产出 [GunMobAction] 意图，执行权留在 Goal 与 [IGunOperator]。
 */
public interface IGunMobBrain {

    /** 基于当前感知快照产出本 tick 的战术意图。 */
    public fun decide(situation: GunMobSituation): GunMobAction

    /**
     * 执行层一次射击后的反馈：结算开火间隔、空仓标记等决策状态。
     */
    public fun onShot(result: ShootResult, distanceSq: Double): Unit

    /** 目标切换 / 脱战 / Goal 重置时清空内部状态。 */
    public fun reset(): Unit
}
