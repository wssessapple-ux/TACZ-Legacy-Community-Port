package com.tacz.legacy.common.entity

import com.tacz.legacy.common.config.QuartermasterTradeRead
import net.minecraft.entity.EntityAgeable
import net.minecraft.entity.IEntityLivingData
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.entity.SharedMonsterAttributes
import net.minecraft.entity.ai.EntityAILookIdle
import net.minecraft.entity.ai.EntityAILookAtTradePlayer
import net.minecraft.entity.ai.EntityAISwimming
import net.minecraft.entity.ai.EntityAITradePlayer
import net.minecraft.entity.ai.EntityAIWatchClosest
import net.minecraft.entity.passive.EntityVillager
import net.minecraft.init.Items
import net.minecraft.util.DamageSource
import net.minecraft.util.EnumHand
import net.minecraft.util.text.ITextComponent
import net.minecraft.util.text.TextComponentTranslation
import net.minecraft.village.MerchantRecipeList
import net.minecraft.world.DifficultyInstance
import net.minecraft.world.World

/**
 * 军需官：独立的被动人形交易商，高阶装备交易入口。
 *
 * 路线 A：继承 [EntityVillager]，复用原版村民交易界面（ContainerMerchant / GuiMerchant）、
 * 村民模型与渲染；不挂图纸解锁链路。MVP 外观为村民模型皮肤，定制人形留待后续。
 *
 * 行为约束：
 * - 成年、不可繁殖（移除繁殖 AI，[createChild] 返回 null，关闭繁殖意愿）。
 * - 站桩交易：只保留游泳与看向交易玩家的 AI，移除闲逛 / 开门 / 避怪 / 耕作 / 跟随傀儡。
 * - 只免疫枪械子弹直伤；近战、摔落、爆炸、手雷、无人机、怪物攻击等其余伤害正常结算。
 * - 交易清单由 [QuartermasterTradeRead] 从配置文件解析，不走原版职业默认交易。
 */
internal class EntityQuartermaster(world: World) : EntityVillager(world) {

    init {
        setGrowingAge(0)
        setIsWillingToMate(false)
    }

    override fun applyEntityAttributes() {
        super.applyEntityAttributes()
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(40.0)
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.15)
    }

    override fun initEntityAI() {
        tasks.addTask(0, EntityAISwimming(this))
        tasks.addTask(1, EntityAITradePlayer(this))
        tasks.addTask(1, EntityAILookAtTradePlayer(this))
        tasks.addTask(9, EntityAIWatchClosest(this, EntityPlayer::class.java, 8.0f))
        tasks.addTask(9, EntityAILookIdle(this))
    }

    override fun onInitialSpawn(difficulty: DifficultyInstance, livingdata: IEntityLivingData?): IEntityLivingData? {
        val data = super.onInitialSpawn(difficulty, livingdata)
        setGrowingAge(0)
        setIsWillingToMate(false)
        return data
    }

    /** 交易商不繁殖。 */
    override fun createChild(other: EntityAgeable): EntityVillager? = null

    /** 仅免疫枪械子弹直伤（子弹实体即伤害源）；其余伤害放行走原版结算。 */
    override fun isEntityInvulnerable(source: DamageSource): Boolean =
        source.immediateSource is EntityKineticBullet

    override fun getDisplayName(): ITextComponent =
        TextComponentTranslation("entity.tacz.quartermaster.name")

    override fun getRecipes(player: EntityPlayer): MerchantRecipeList = QuartermasterTradeRead.buildRecipes()

    override fun processInteract(player: EntityPlayer, hand: EnumHand): Boolean {
        val stack = player.getHeldItem(hand)
        if (stack.item === Items.NAME_TAG) {
            return super.processInteract(player, hand)
        }
        if (isEntityAlive && !isTrading && !isChild && !player.isSneaking) {
            if (!world.isRemote) {
                setCustomer(player)
                player.displayVillagerTradeGui(this)
            }
            return true
        }
        return super.processInteract(player, hand)
    }
}
