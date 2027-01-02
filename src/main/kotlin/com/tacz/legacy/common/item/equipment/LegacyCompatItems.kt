package com.tacz.legacy.common.item.equipment

import net.minecraft.creativetab.CreativeTabs
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.nbt.NBTTagCompound
import net.minecraft.util.NonNullList
import net.minecraft.util.ResourceLocation
import net.minecraftforge.registries.IForgeRegistry

/**
 * 旧 LesRaisins（命名空间 `lrtactical`）枪包占位 ID 桥接替身。
 *
 * 背景：LesRaisins 本体不兼容 1.12.2，本端内部移植了其 UGC 类型层骨架，
 * 占位物品注册在本端命名空间（`tacz:ugc_*`）。但旧包的配方材料、成品与存档堆栈
 * 仍直接引用 LRT 原始占位 ID（`lrtactical:melee / throwable / consumable / detonator`）。
 * 这里在注册表登记同名替身，分别继承对应骨架类，使这些外部 ID 能被配方解析、
 * 成品构造与堆栈识别命中。替身不进创造栏，模型与行为沿用父类既有链路。
 *
 * 边界：仅桥接物品位；LRT 专属实体 / 附魔 / 效果 / 粒子 / 自定义类型未移植，行为缺口仍在。
 * `lrtactical:flash_shield` 本端无对应骨架，本轮不注册（取不到时配方按既有降级逻辑禁用）。
 */
internal object LegacyCompatItems {
    internal const val LRT_NAMESPACE: String = "lrtactical"

    internal val COMPAT_MELEE: CompatMeleeItem = CompatMeleeItem()
    internal val COMPAT_THROWABLE: CompatThrowableItem = CompatThrowableItem()
    internal val COMPAT_CONSUMABLE: CompatConsumableItem = CompatConsumableItem()
    internal val COMPAT_DETONATOR: CompatDetonatorItem = CompatDetonatorItem()

    internal val compatItems: List<Item> = listOf(
        COMPAT_MELEE,
        COMPAT_THROWABLE,
        COMPAT_CONSUMABLE,
        COMPAT_DETONATOR,
    )

    internal fun registerAll(registry: IForgeRegistry<Item>): Unit =
        compatItems.forEach(registry::register)
}

/** 近战替身：兼容 LRT 旧包写入的 `MeleeWeaponId` 标签，读回统一归一到 `MeleeId`。 */
internal class CompatMeleeItem : MeleeItem() {

    init {
        registryName = ResourceLocation(LegacyCompatItems.LRT_NAMESPACE, "melee")
        setTranslationKey("item.lrtactical.melee")
    }

    override fun getSubItems(tab: CreativeTabs, items: NonNullList<ItemStack>) {
        // 桥接替身不进创造栏 / 物品列表。
    }

    override fun getMeleeId(stack: ItemStack): ResourceLocation? {
        val tag = stack.tagCompound ?: return null
        val primary = tag.getString(TAG_MELEE_ID).orEmpty()
        if (primary.isNotBlank()) return ResourceLocation(primary)
        // LRT 旧包近战条目写 MeleeWeaponId，回退兼容读取。
        val legacy = tag.getString(TAG_LRT_MELEE_ID).orEmpty()
        return legacy.takeIf(String::isNotBlank)?.let(::ResourceLocation)
    }

    override fun setMeleeId(stack: ItemStack, id: ResourceLocation?) {
        val compound = stack.tagCompound
        if (id == null) {
            compound?.removeTag(TAG_MELEE_ID)
            compound?.removeTag(TAG_LRT_MELEE_ID)
            return
        }
        ensureTag(stack).setString(TAG_MELEE_ID, id.toString())
    }

    private fun ensureTag(stack: ItemStack): NBTTagCompound {
        val existing = stack.tagCompound
        if (existing != null) return existing
        val created = NBTTagCompound()
        stack.tagCompound = created
        return created
    }

    private companion object {
        const val TAG_MELEE_ID: String = "MeleeId"
        const val TAG_LRT_MELEE_ID: String = "MeleeWeaponId"
    }
}

/** 投掷替身：标签名与本端一致（`ThrowableId`），仅占位 ID 对齐到 LRT 命名空间。 */
internal class CompatThrowableItem : ThrowableItem() {

    init {
        registryName = ResourceLocation(LegacyCompatItems.LRT_NAMESPACE, "throwable")
        setTranslationKey("item.lrtactical.throwable")
    }

    override fun getSubItems(tab: CreativeTabs, items: NonNullList<ItemStack>) {
        // 桥接替身不进创造栏 / 物品列表。
    }
}

/** 消耗品替身：标签名与本端一致（`ConsumableId`），仅占位 ID 对齐到 LRT 命名空间。 */
internal class CompatConsumableItem : ConsumableItem() {

    init {
        registryName = ResourceLocation(LegacyCompatItems.LRT_NAMESPACE, "consumable")
        setTranslationKey("item.lrtactical.consumable")
    }

    override fun getSubItems(tab: CreativeTabs, items: NonNullList<ItemStack>) {
        // 桥接替身不进创造栏 / 物品列表。
    }
}

/** 起爆器替身：标签名与本端一致（`linked_entity`），仅占位 ID 对齐到 LRT 命名空间。 */
internal class CompatDetonatorItem : DetonatorItem() {

    init {
        registryName = ResourceLocation(LegacyCompatItems.LRT_NAMESPACE, "detonator")
        setTranslationKey("item.lrtactical.detonator")
    }
}
