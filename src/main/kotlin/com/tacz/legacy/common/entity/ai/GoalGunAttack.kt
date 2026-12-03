package com.tacz.legacy.common.entity.ai

import com.tacz.legacy.api.entity.GunMobAction
import com.tacz.legacy.api.entity.GunMobSituation
import com.tacz.legacy.api.entity.IGunOperator
import com.tacz.legacy.api.entity.ShootResult
import com.tacz.legacy.api.entity.StrafeSide
import com.tacz.legacy.api.item.IGun
import com.tacz.legacy.api.item.gun.FireMode
import com.tacz.legacy.common.entity.EntityGunMob
import com.tacz.legacy.common.resource.GunDataAccessor
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.ai.EntityAIBase
import java.util.function.Supplier
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * 持枪怪物的战斗执行 Goal。
 *
 * 本 Goal 只负责：目标有效性、构造感知快照、调用决策 brain 产出意图，并把意图落地为
 * 导航 / 瞄准 / 开火 / 近战。射击冷却、换弹、拉栓、弹药等由枪械子系统自己拦截；
 * 走位与开火节奏由 [com.tacz.legacy.api.entity.IGunMobBrain] 决策。
 *
 * 范式对照原版 [net.minecraft.entity.ai.EntityAIAttackRanged] / 骷髅射箭 goal：
 * - 必须有存活攻击目标且主手有枪；
 * - 超射程导航靠近，进入交战区间横移，贴身后撤，空仓近战逼近；
 * - 瞄准点取目标身体上 1/3 处，角度叠一层随距离放大的高斯抖动。
 */
internal class GoalGunAttack(private val mob: EntityGunMob) : EntityAIBase() {

    private var target: EntityLivingBase? = null
    /** 仇恨记忆窗口内保留的最后目标。 */
    private var lastTarget: EntityLivingBase? = null
    /** 仇恨记忆剩余 tick：目标脱离仇恨后继续朝最后位置追击搜索。 */
    private var memoryTicks = 0

    private val brain get() = mob.brain

    companion object {
        /** 最大开火射程（格），对照骷髅 15 格弓射程。 */
        private const val MAX_RANGE: Double = 15.0
        /** 近战逼近触发距离（格）。 */
        private const val MELEE_RANGE: Double = 3.0
        /** 仇恨记忆窗口长度（tick，100 tick = 5 秒）。 */
        private const val MEMORY_TICKS: Int = 100
        /** 导航追击速度。 */
        private const val MOVE_SPEED: Double = 1.0
        /** 基础瞄准抖动（角度，度），随距离放大。 */
        private const val BASE_INACCURACY_DEG: Double = 1.0
        /** 精英瞄准收窄系数。 */
        private const val ELITE_ACCURACY_FACTOR: Double = 0.75
        /** 走位落点到自身的水平偏移（格）。 */
        private const val STRAFE_OFFSET: Double = 3.0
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
        memoryTicks = 0
        brain.reset()
    }

    override fun updateTask() {
        val t = mob.attackTarget
        if (t != null && t.isEntityAlive) {
            // 刷新仇恨记忆；目标脱战后在记忆窗口内继续朝最后位置搜索。
            lastTarget = t
            memoryTicks = MEMORY_TICKS
            target = t
        } else if (memoryTicks > 0 && lastTarget != null && lastTarget!!.isEntityAlive) {
            memoryTicks--
        } else {
            resetTask()
            return
        }

        val current = target ?: lastTarget ?: return
        val canSee = mob.entitySenses.canSee(current)
        val distSq = mob.getDistanceSq(current.posX, current.entityBoundingBox.minY, current.posZ)

        val situation = buildSituation(current, canSee, distSq)
        val action = brain.decide(situation)

        mob.lookHelper.setLookPositionWithEntity(current, 30.0f, 30.0f)

        when (action) {
            is GunMobAction.Idle -> mob.navigator.clearPath()
            is GunMobAction.Advance -> mob.navigator.tryMoveToEntityLiving(current, MOVE_SPEED)
            is GunMobAction.Retreat -> retreat(current, action.speed)
            is GunMobAction.Strafe -> strafe(current, action.side, action.speed)
            is GunMobAction.Fire -> {
                mob.navigator.clearPath()
                fireAt(current, distSq)
            }
            is GunMobAction.Melee -> melee(current)
        }
    }

    private fun buildSituation(
        current: EntityLivingBase,
        canSee: Boolean,
        distSq: Double,
    ): GunMobSituation {
        val operator = IGunOperator.fromLivingEntity(mob)
        val stack = mob.equippedGunStack()
        val gun = stack?.item as? IGun
        val ammo = if (stack != null && gun != null) gun.getCurrentAmmoCount(stack) else 0
        val reserve = if (stack != null && gun != null) gun.getDummyAmmoAmount(stack) else 0
        val fireMode = if (stack != null && gun != null) gun.getFireMode(stack) else FireMode.UNKNOWN
        val shootIntervalMs = if (stack != null && gun != null) {
            GunDataAccessor.getGunData(gun.getGunId(stack))?.getShootIntervalMs(fireMode) ?: 0L
        } else 0L
        return GunMobSituation(
            target = current,
            targetAlive = current.isEntityAlive,
            canSee = canSee,
            distanceSq = distSq,
            currentAmmo = ammo,
            reserveAmmo = reserve,
            reloading = operator.getSynReloadState().isReloading(),
            bolting = operator.getSynIsBolting(),
            shootCooldownMs = operator.getSynShootCoolDown(),
            meleeCooldownMs = operator.getSynMeleeCoolDown(),
            health = mob.health,
            maxHealth = mob.maxHealth,
            fireMode = fireMode,
            shootIntervalMs = shootIntervalMs,
            isElite = mob.isElite,
        )
    }

    private fun fireAt(t: EntityLivingBase, distSq: Double) {
        val operator = IGunOperator.fromLivingEntity(mob)
        val (pitch, yaw) = aimAngles(t)
        // 怪物跳过网络时间戳校验；传相对基准戳的当前毫秒即可。
        val timestamp = System.currentTimeMillis() - operator.getBaseTimestamp()
        val result = operator.shoot(Supplier { pitch }, Supplier { yaw }, timestamp)
        // 缺弹 / 需要拉栓：交给子系统走换弹流程，goal 不直接塞弹药。
        if (result == ShootResult.NO_AMMO || result == ShootResult.NEED_BOLT) {
            operator.reload()
        }
        brain.onShot(result, distSq)
    }

    /** 近战逼近：贴身且近战冷却结束才挥击，否则继续逼近。 */
    private fun melee(target: EntityLivingBase) {
        val operator = IGunOperator.fromLivingEntity(mob)
        val distSq = mob.getDistanceSq(target.posX, target.entityBoundingBox.minY, target.posZ)
        if (distSq > MELEE_RANGE * MELEE_RANGE) {
            mob.navigator.tryMoveToEntityLiving(target, MOVE_SPEED)
        } else {
            mob.navigator.clearPath()
            if (operator.getSynMeleeCoolDown() <= 0) {
                operator.melee()
            }
        }
    }

    /** 后撤：沿远离目标的方向走一个短落点，拉开贴身距离。 */
    private fun retreat(target: EntityLivingBase, speed: Double) {
        val dx = mob.posX - target.posX
        val dz = mob.posZ - target.posZ
        val len = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1)
        val destX = mob.posX + dx / len * STRAFE_OFFSET
        val destZ = mob.posZ + dz / len * STRAFE_OFFSET
        mob.navigator.tryMoveToXYZ(destX, mob.posY, destZ, speed)
    }

    /** 横移：沿垂直于目标视线的方向侧移，避免直线站桩。 */
    private fun strafe(target: EntityLivingBase, side: StrafeSide, speed: Double) {
        val dx = target.posX - mob.posX
        val dz = target.posZ - mob.posZ
        val len = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1)
        val dir = if (side == StrafeSide.LEFT) 1.0 else -1.0
        val perpX = -dz / len * dir
        val perpZ = dx / len * dir
        mob.navigator.tryMoveToXYZ(mob.posX + perpX * STRAFE_OFFSET, mob.posY, mob.posZ + perpZ * STRAFE_OFFSET, speed)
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
}
