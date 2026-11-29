package com.tacz.legacy.common.entity.ai

import com.tacz.legacy.api.entity.IGunOperator
import com.tacz.legacy.api.entity.ShootResult
import com.tacz.legacy.common.entity.EntityGunMob
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.ai.EntityAIBase
import java.util.function.Supplier
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * 持枪怪物的远程射击 AI。
 *
 * 范式对照原版 [net.minecraft.entity.ai.EntityAIAttackRanged] / 骷髅射箭 goal：
 * - 必须有存活攻击目标且主手有枪；
 * - 连续可见达到 [VISIBLE_TICKS] 才停下开火，避免穿墙/闪现乱打；
 * - 超射程导航靠近，进入射程停步；贴身（小于 [MIN_RANGE]）不开枪；
 * - 开火间隔按距离在 [MIN_INTERVAL_TICKS] ~ [MAX_INTERVAL_TICKS] 之间插值，
 *   对照骷髅普通 2 秒、困难 1 秒的节奏，避免连发碾压或长时间哑火；
 * - 瞄准点取目标身体上 1/3 处，角度叠一层随距离放大的高斯抖动，模拟瞄准误差。
 *
 * 本 goal 只负责决策与调用 [IGunOperator.shoot]，冷却/换弹/拉栓/弹药等由枪械子系统自己拦截。
 */
internal class GoalGunAttack(private val mob: EntityGunMob) : EntityAIBase() {

    private var target: EntityLivingBase? = null
    /** 仇恨记忆窗口内保留的最后目标。 */
    private var lastTarget: EntityLivingBase? = null
    /** 连续可见 tick 计数。 */
    private var seeTime = 0
    /** 距下次可开火的剩余 tick。 */
    private var cooldown = 0
    /** 首次发现目标后的反应延迟 tick。 */
    private var reactionTicks = 0
    /** 仇恨记忆剩余 tick：目标脱离仇恨后继续朝最后位置追击搜索。 */
    private var memoryTicks = 0
    /** 作战储备已耗尽：不再开火，保留仇恨追击（后续可接近战）。 */
    private var outOfAmmo = false

    companion object {
        /** 最大开火射程（格），对照骷髅 15 格弓射程。 */
        private const val MAX_RANGE: Double = 15.0
        /** 贴身距离（格）以内不开枪，留出近战/走位空间。 */
        private const val MIN_RANGE: Double = 3.0
        /** 需要连续可见多少 tick 才允许开火（20 tick = 1 秒）。 */
        private const val VISIBLE_TICKS: Int = 10
        /** 开火间隔下限（tick），近距离节奏（对照骷髅固定 20 tick）。 */
        private const val MIN_INTERVAL_TICKS: Int = 20
        /** 开火间隔上限（tick），远距离节奏（1.5 秒；枪单发伤害高于箭，间隔略放宽）。 */
        private const val MAX_INTERVAL_TICKS: Int = 30
        /** 首次接敌后的反应延迟（tick），避免一刷出就秒玩家。 */
        private const val REACTION_DELAY_TICKS: Int = 6
        /** 导航追击速度。 */
        private const val MOVE_SPEED: Double = 1.0
        /** 基础瞄准抖动（角度，度），随距离放大。 */
        private const val BASE_INACCURACY_DEG: Double = 1.0
        /** 精英头目瞄准收窄系数：比普通哨兵略准，但仍保留脱靶误差。 */
        private const val ELITE_ACCURACY_FACTOR: Double = 0.75
        /** 仇恨记忆窗口长度（tick，100 tick = 5 秒）。 */
        private const val MEMORY_TICKS: Int = 100
        /** 短暂遮挡时可见计数每 tick 的衰减量，避免一被挡住就清零开火资格。 */
        private const val SIGHT_FADE: Int = 2
    }

    init {
        // 1 = 移动互斥位，2 = 转头互斥位。
        setMutexBits(3)
    }

    override fun shouldExecute(): Boolean {
        val t = mob.attackTarget ?: return false
        if (!t.isEntityAlive) return false
        if (mob.equippedGunStack() == null) return false
        return mob.getDistanceSq(t.posX, t.entityBoundingBox.minY, t.posZ) <= MAX_RANGE * MAX_RANGE
    }

    override fun shouldContinueExecuting(): Boolean {
        return shouldExecute() || !mob.navigator.noPath()
    }

    override fun resetTask() {
        target = null
        lastTarget = null
        seeTime = 0
        cooldown = 0
        reactionTicks = 0
        memoryTicks = 0
        outOfAmmo = false
    }

    override fun updateTask() {
        val t = mob.attackTarget
        if (t != null && t.isEntityAlive) {
            // 刷新仇恨记忆；新接敌（含目标切换）先吃一段反应延迟，避免刷出瞬间秒玩家。
            lastTarget = t
            memoryTicks = MEMORY_TICKS
            if (target == null) reactionTicks = REACTION_DELAY_TICKS
            target = t
        } else if (memoryTicks > 0 && lastTarget != null && lastTarget!!.isEntityAlive) {
            // 记忆窗口内：目标暂时脱离仇恨，继续朝最后位置追击搜索，超时才脱战。
            memoryTicks--
        } else {
            resetTask()
            return
        }

        val current = target ?: lastTarget ?: return
        val canSee = mob.entitySenses.canSee(current)
        // 短暂遮挡只衰减可见计数，不清零；连续重新可见后快速回到开火资格。
        seeTime = if (canSee) seeTime + 1 else (seeTime - SIGHT_FADE).coerceAtLeast(0)
        mob.lookHelper.setLookPositionWithEntity(current, 30.0f, 30.0f)

        val distSq = mob.getDistanceSq(current.posX, current.entityBoundingBox.minY, current.posZ)
        if (distSq > MAX_RANGE * MAX_RANGE) {
            mob.navigator.tryMoveToEntityLiving(current, MOVE_SPEED)
        } else {
            mob.navigator.clearPath()
        }

        if (cooldown > 0) cooldown--
        if (reactionTicks > 0) {
            reactionTicks--
            return
        }
        if (!canSee || seeTime < VISIBLE_TICKS) return
        if (distSq < MIN_RANGE * MIN_RANGE) return

        if (!outOfAmmo && cooldown <= 0) {
            val result = fireAt(current)
            if (result == ShootResult.NO_AMMO) {
                // reload 没真正进入换弹态 = 作战储备耗尽，标记空仓，不再反复哑火扣扳机。
                val operator = IGunOperator.fromLivingEntity(mob)
                if (!operator.getSynReloadState().isReloading()) {
                    outOfAmmo = true
                }
            }
            // 只有真正打出弹、或进入缺弹/拉栓换弹流程才结算间隔；未取出、换弹中、
            // 冷却中等拦截态不重置，下一 tick 重试，避免首拍哑火吃满一整段间隔。
            if (result == ShootResult.SUCCESS || result == ShootResult.NO_AMMO || result == ShootResult.NEED_BOLT) {
                cooldown = nextInterval(distSq)
            }
        }
    }

    private fun fireAt(t: EntityLivingBase): ShootResult {
        val operator = IGunOperator.fromLivingEntity(mob)
        val (pitch, yaw) = aimAngles(t)
        // 怪物跳过网络时间戳校验；传相对基准戳的当前毫秒即可。
        val timestamp = System.currentTimeMillis() - operator.getBaseTimestamp()
        val result = operator.shoot(Supplier { pitch }, Supplier { yaw }, timestamp)
        // 缺弹 / 需要拉栓：交给子系统走换弹流程，goal 不直接塞弹药。
        if (result == ShootResult.NO_AMMO || result == ShootResult.NEED_BOLT) {
            operator.reload()
        }
        return result
    }

    /**
     * 计算指向目标身体上 1/3 处的俯仰/偏航角，并叠加随距离放大的高斯抖动。
     * 返回 Pair(pitch, yaw)，角度单位与实体 rotationPitch / rotationYaw 一致。
     */
    private fun aimAngles(t: EntityLivingBase): Pair<Float, Float> {
        val aimY = t.entityBoundingBox.minY + t.height / 3.0
        val dx = t.posX - mob.posX
        val dy = aimY - (mob.posY + mob.eyeHeight)
        val dz = t.posZ - mob.posZ
        val horizontal = sqrt(dx * dx + dz * dz)
        val distance = sqrt(dx * dx + dy * dy + dz * dz)

        val baseYaw = Math.toDegrees(atan2(-dx, dz)).toFloat()
        val basePitch = -Math.toDegrees(atan2(dy, horizontal)).toFloat()

        // 距离越远抖动越大；近距离打得准一些，远距离容错更高。精英收窄抖动。
        val accuracyFactor = if (mob.isElite) ELITE_ACCURACY_FACTOR else 1.0
        val spreadDeg = BASE_INACCURACY_DEG * (0.6 + 0.6 * distance / MAX_RANGE) * accuracyFactor
        val yawJitter = mob.rng.nextGaussian().toFloat() * spreadDeg.toFloat()
        val pitchJitter = mob.rng.nextGaussian().toFloat() * spreadDeg.toFloat()

        return (basePitch + pitchJitter) to (baseYaw + yawJitter)
    }

    /** 参照原版：距离越近间隔越短、越远间隔越长，在上下限之间插值。 */
    private fun nextInterval(distSq: Double): Int {
        val distanceFactor = (sqrt(distSq) / MAX_RANGE).coerceIn(0.1, 1.0)
        return floor(distanceFactor * (MAX_INTERVAL_TICKS - MIN_INTERVAL_TICKS) + MIN_INTERVAL_TICKS).toInt()
    }
}
