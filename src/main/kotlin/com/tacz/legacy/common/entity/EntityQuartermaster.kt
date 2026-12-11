package com.tacz.legacy.common.entity

import com.tacz.legacy.common.item.LegacyItems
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
import net.minecraft.item.ItemStack
import net.minecraft.util.DamageSource
import net.minecraft.util.EnumHand
import net.minecraft.util.text.ITextComponent
import net.minecraft.util.text.TextComponentTranslation
import net.minecraft.village.MerchantRecipe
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
 * - 免疫一切伤害（含枪击），交易商不会被打死。
 * - 交易清单由 [getRecipes] 每次重建，不走原版职业默认交易。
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

    /** 免疫枪击与一切伤害，交易商不会被打死。 */
    override fun isEntityInvulnerable(source: DamageSource): Boolean = true

    override fun getDisplayName(): ITextComponent =
        TextComponentTranslation("entity.tacz.quartermaster.name")

    override fun getRecipes(player: EntityPlayer): MerchantRecipeList = buildRecipes()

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

    /**
     * MVP 占位交易清单。基础档收生存物资，高阶档收绿宝石；不限购。
     * 枪 / 模组弹药 / 配件待清单数据化后接入运行时注册表，避免空卖出物穿帮。
     */
    private fun buildRecipes(): MerchantRecipeList {
        val list = MerchantRecipeList()
        // 基础档：32 小麦 → 16 箭
        list.add(
            MerchantRecipe(
                ItemStack(Items.WHEAT, 32),
                ItemStack.EMPTY,
                ItemStack(Items.ARROW, 16),
                0,
                MAX_TRADE_USES,
            ),
        )
        // 基础档：8 铁锭 + 4 皮革 → 防弹背心
        list.add(
            MerchantRecipe(
                ItemStack(Items.IRON_INGOT, 8),
                ItemStack(Items.LEATHER, 4),
                ItemStack(LegacyItems.BALLISTIC_VEST),
                0,
                MAX_TRADE_USES,
            ),
        )
        // 高阶档：6 绿宝石 → 破片手雷
        list.add(
            MerchantRecipe(
                ItemStack(Items.EMERALD, 6),
                ItemStack.EMPTY,
                ItemStack(LegacyItems.GRENADE),
                0,
                MAX_TRADE_USES,
            ),
        )
        // 高阶档：12 绿宝石 → 防弹背心
        list.add(
            MerchantRecipe(
                ItemStack(Items.EMERALD, 12),
                ItemStack.EMPTY,
                ItemStack(LegacyItems.BALLISTIC_VEST),
                0,
                MAX_TRADE_USES,
            ),
        )
        return list
    }

    private companion object {
        /** 交易商不限购：足够大的使用上限，避免配方过早售罄。 */
        const val MAX_TRADE_USES: Int = 9999
    }
}
