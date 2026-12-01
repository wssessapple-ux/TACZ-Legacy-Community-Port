package com.tacz.legacy.common.entity

import com.tacz.legacy.api.entity.GunMobBrainRegistry
import com.tacz.legacy.api.entity.IGunMobBrain
import com.tacz.legacy.api.entity.IGunMobBrainHolder
import com.tacz.legacy.api.item.IGun
import com.tacz.legacy.api.item.gun.FireMode
import com.tacz.legacy.common.config.LegacyConfigManager
import com.tacz.legacy.common.entity.ai.DefaultGunMobBrain
import com.tacz.legacy.common.entity.ai.GoalGunAttack
import com.tacz.legacy.common.item.BlueprintItem
import com.tacz.legacy.common.item.LegacyItems
import com.tacz.legacy.common.resource.BoltType
import com.tacz.legacy.common.resource.GunDataAccessor
import com.tacz.legacy.common.resource.TACZGunPackRuntimeRegistry
import net.minecraft.entity.EntityLivingBase
import net.minecraft.entity.IEntityLivingData
import net.minecraft.entity.SharedMonsterAttributes
import net.minecraft.entity.ai.EntityAIHurtByTarget
import net.minecraft.entity.ai.EntityAILookIdle
import net.minecraft.entity.ai.EntityAINearestAttackableTarget
import net.minecraft.entity.ai.EntityAISwimming
import net.minecraft.entity.ai.EntityAIWanderAvoidWater
import net.minecraft.entity.ai.EntityAIWatchClosest
import net.minecraft.entity.monster.EntityMob
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.inventory.EntityEquipmentSlot
import net.minecraft.item.ItemStack
import net.minecraft.nbt.NBTTagCompound
import net.minecraft.util.ResourceLocation
import net.minecraft.util.text.ITextComponent
import net.minecraft.util.text.TextComponentTranslation
import net.minecraft.world.DifficultyInstance
import net.minecraft.world.World

/**
 * 持枪敌对生物实体（专门实体路线）。
 *
 * 继承 [EntityMob] 以复用原版导航、仇恨、受伤反击与属性系统；枪械子系统由
 * `LivingEntityMixin` 按 [EntityLivingBase] 注入，主手持枪后即自动 draw / tick。
 * 射击决策由 [GoalGunAttack] 驱动，弹药走枪 stack 上的 dummy 假弹标记，不挂物品栏 capability。
 *
 * 生命周期：刷怪/刷怪蛋生成时在 [onInitialSpawn] 装配预置枪；主手枪 stack 随原版装备槽持久化，
 * [gunId] 额外写入 NBT 便于后续配置指定枪型。
 */
internal class EntityGunMob : EntityMob, IGunMobBrainHolder {

    /** 配置/生成时指定的枪型 ID；为空时回退默认枪。 */
    internal var gunId: ResourceLocation? = null
        private set

    /** 是否为精英（头目）前代军伍：属性更高，死亡额外掉落高阶制式图纸。 */
    internal var isElite: Boolean = false
        private set

    /** 当前决策层 brain；出生时优先取注册表工厂，缺省回退内置战术实现。 */
    internal var brain: IGunMobBrain = GunMobBrainRegistry.create() ?: DefaultGunMobBrain()

    override fun getGunMobBrain(): IGunMobBrain = brain

    override fun setGunMobBrain(brain: IGunMobBrain): Unit {
        this.brain = brain
    }

    /** 由刷怪蛋/生成流程在 [onInitialSpawn] 之前标记为精英。 */
    internal fun markElite() {
        isElite = true
    }

    private companion object {
        /** 怪物作战储备折合的弹匣数（有限、不回充，打空即进入空仓）。 */
        private const val RESERVE_MAGAZINE_COUNT = 8

        private const val ELITE_ATTACK_DAMAGE = 4.0
        private const val ELITE_MOVE_SPEED = 0.28
        private const val ELITE_FOLLOW_RANGE = 18.0

        /** 普通哨兵可用枪种：手枪 / 冲锋枪 / 突击步枪。 */
        private val SENTRY_GUN_TYPES = setOf("pistol", "smg", "rifle")
        /** 精英头目重火力池：火箭筒 / 狙击枪 / 重机枪。 */
        private val ELITE_GUN_TYPES = setOf("rpg", "sniper", "mg")

        /** 普通哨兵缴获枪掉落概率；精英头目必掉。 */
        private const val SENTRY_DROP_GUN_CHANCE = 0.30
    }

    constructor(world: World) : super(world)

    constructor(world: World, gunId: ResourceLocation?) : super(world) {
        this.gunId = gunId
    }

    override fun applyEntityAttributes() {
        super.applyEntityAttributes()
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(16.0)
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25)
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(16.0)
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(2.0)
    }

    override fun initEntityAI() {
        tasks.addTask(1, EntityAISwimming(this))
        tasks.addTask(4, GoalGunAttack(this))
        tasks.addTask(5, EntityAIWanderAvoidWater(this, 1.0))
        tasks.addTask(6, EntityAIWatchClosest(this, EntityPlayer::class.java, 8.0f))
        tasks.addTask(6, EntityAILookIdle(this))

        targetTasks.addTask(1, EntityAIHurtByTarget(this, false, *emptyArray<Class<*>>()))
        targetTasks.addTask(2, EntityAINearestAttackableTarget(this, EntityPlayer::class.java, true))
    }

    override fun onInitialSpawn(difficulty: DifficultyInstance, livingdata: IEntityLivingData?): IEntityLivingData? {
        val data = super.onInitialSpawn(difficulty, livingdata)
        if (isElite) {
            applyEliteAttributes()
            setAlwaysRenderNameTag(true)
        }
        equipDefaultGun()
        return data
    }

    /** 精英头顶称号走翻译键，经 [TextComponentTranslation] 在客户端按当前语言解析。 */
    override fun getDisplayName(): ITextComponent =
        if (isElite) TextComponentTranslation("entity.tacz.gun_mob_elite.name")
        else super.getDisplayName()

    /** 精英（头目）属性覆盖：更高血量、伤害、移速与追击范围，另配护甲缓冲。 */
    private fun applyEliteAttributes() {
        val serverConfig = LegacyConfigManager.server
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).baseValue = serverConfig.eliteMaxHealth.toDouble()
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).baseValue = ELITE_ATTACK_DAMAGE
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).baseValue = ELITE_MOVE_SPEED
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).baseValue = ELITE_FOLLOW_RANGE
        getEntityAttribute(SharedMonsterAttributes.ARMOR).baseValue = serverConfig.eliteArmor.toDouble()
        getEntityAttribute(SharedMonsterAttributes.ARMOR_TOUGHNESS).baseValue = serverConfig.eliteArmorToughness.toDouble()
        health = maxHealth
    }

    /** 当前主手的枪 stack；非枪或空手返回 null。供射击 goal 判断能否开火。 */
    internal fun equippedGunStack(): ItemStack? {
        val mainHand = heldItemMainhand
        return if (!mainHand.isEmpty && mainHand.item is IGun) mainHand else null
    }

    private fun equipDefaultGun() {
        if (!heldItemMainhand.isEmpty) return
        val id = resolveGunId() ?: return
        val stack = createEquippedGunStack(id)
        if (!stack.isEmpty) {
            setItemStackToSlot(EntityEquipmentSlot.MAINHAND, stack)
        }
    }

    /**
     * 死亡掉落：不丢手上这把带 dummy 作战储备的 stack（那是怪物运行时弹药，不能外泄给玩家），
     * 改为按手上同一枪型新建一把干净缴获枪：标准弹匣、无 dummy 储备、无过热/作战状态。
     * 普通哨兵按概率掉落，精英头目必掉；概率与弹匣初始量后续接入配置。
     */
    override fun dropEquipment(wasRecentlyHit: Boolean, lootingModifier: Int) {
        val held = equippedGunStack()
        val id = held?.let { (it.item as IGun).getGunId(it) } ?: resolveGunId() ?: return
        // 精英头目必掉缴获枪；普通哨兵按概率掉落，避免打死就刷一把枪、跳过枪包获取节奏。
        if (isElite || rand.nextFloat() <= SENTRY_DROP_GUN_CHANCE) {
            val clean = createCleanGunStack(id)
            if (!clean.isEmpty) {
                entityDropItem(clean, 0.0F)
            }
        }
        // 精英（头目）额外掉落一张指向自身枪型的高阶制式图纸。
        if (isElite) {
            entityDropItem(BlueprintItem.create(id, BlueprintItem.TIER_ELITE), 0.0F)
        }
    }

    /**
     * 解析实体使用的枪型：优先显式指定的 [gunId]；否则按身份在对应枪种池里随机挑一把。
     * 普通哨兵出手枪/冲锋枪/突击步枪，精英头目出火箭筒/狙击/重机枪；目标池为空时退回全池随机，
     * 全池也为空则空手出生，避免引用枪包里不存在的占位 ID。
     */
    private fun resolveGunId(): ResourceLocation? {
        gunId?.let { return it }
        val snapshot = TACZGunPackRuntimeRegistry.getSnapshot()
        if (snapshot.guns.isEmpty()) return null
        val pool = snapshot.guns.values.filter { it.index.type in targetGunTypes() }
        val source = pool.ifEmpty { snapshot.guns.values.toList() }
        return source[rand.nextInt(source.size)].id
    }

    /** 按身份取允许的枪种池。 */
    private fun targetGunTypes(): Set<String> =
        if (isElite) ELITE_GUN_TYPES else SENTRY_GUN_TYPES

    /** 出生装备用枪：弹匣满，另写一份有限 dummy 作战储备（不回充，打空即进入空仓）。 */
    private fun createEquippedGunStack(id: ResourceLocation): ItemStack {
        val gunData = GunDataAccessor.getGunData(id) ?: return ItemStack.EMPTY
        val ammoAmount = gunData.ammoAmount.coerceAtLeast(1)
        val stack = baseGunStack(id, gunData.ammoAmount)
        (stack.item as IGun).setDummyAmmoAmount(stack, (ammoAmount * RESERVE_MAGAZINE_COUNT).coerceAtLeast(96))
        return stack
    }

    /** 死亡缴获用枪：只写标准弹匣，不带 dummy 储备 / 过热等作战数据，玩家拿到后正常补给。 */
    private fun createCleanGunStack(id: ResourceLocation): ItemStack {
        val gunData = GunDataAccessor.getGunData(id) ?: return ItemStack.EMPTY
        return baseGunStack(id, gunData.ammoAmount.coerceAtLeast(1))
    }

    private fun baseGunStack(id: ResourceLocation, ammoAmount: Int): ItemStack {
        val gunData = GunDataAccessor.getGunData(id) ?: return ItemStack.EMPTY
        val stack = ItemStack(LegacyItems.MODERN_KINETIC_GUN)
        val iGun = stack.item as IGun
        iGun.setGunId(stack, id)
        iGun.setCurrentAmmoCount(stack, ammoAmount)
        val fireMode = gunData.fireModesSet.firstOrNull()?.let(::parseFireMode) ?: FireMode.UNKNOWN
        iGun.setFireMode(stack, fireMode)
        if (gunData.boltType != BoltType.OPEN_BOLT) {
            iGun.setBulletInBarrel(stack, true)
        }
        return stack
    }

    private fun parseFireMode(name: String): FireMode =
        runCatching { FireMode.valueOf(name.uppercase()) }.getOrDefault(FireMode.UNKNOWN)

    override fun writeEntityToNBT(compound: NBTTagCompound) {
        super.writeEntityToNBT(compound)
        gunId?.let { compound.setString("GunId", it.toString()) }
        compound.setBoolean("Elite", isElite)
    }

    override fun readEntityFromNBT(compound: NBTTagCompound) {
        super.readEntityFromNBT(compound)
        if (compound.hasKey("GunId")) {
            gunId = ResourceLocation(compound.getString("GunId"))
        }
        isElite = compound.getBoolean("Elite")
        if (isElite) {
            applyEliteAttributes()
        }
    }
}
