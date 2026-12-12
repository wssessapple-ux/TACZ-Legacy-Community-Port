package com.tacz.legacy.common.config

import com.google.gson.GsonBuilder
import com.google.gson.annotations.SerializedName
import com.tacz.legacy.TACZLegacy
import com.tacz.legacy.api.item.gun.FireMode
import com.tacz.legacy.common.item.LegacyItems
import com.tacz.legacy.common.resource.GunDataAccessor
import com.tacz.legacy.common.resource.TACZGunPackRuntimeRegistry
import net.minecraft.init.Items
import net.minecraft.item.ItemStack
import net.minecraft.util.ResourceLocation
import net.minecraftforge.fml.common.registry.ForgeRegistries
import net.minecraft.village.MerchantRecipe
import net.minecraft.village.MerchantRecipeList
import java.io.File
import java.util.Locale

/**
 * 军需官交易清单读取器（M3）。
 *
 * 清单文件：`config/tacz/quartermaster_trades.json`；首次启动或文件损坏时回退内建默认清单，
 * 并把默认模板写回磁盘。卖出物支持普通物品 / 枪 / 弹药 / 配件；买入物 MVP 仅支持普通物品。
 * 校验不过的条目（ID 不存在、物品缺失）跳过并打 warn，不影响其余交易。
 */
internal object QuartermasterTradeRead {
    private const val FILE_NAME = "quartermaster_trades.json"
    private const val UNLIMITED_USES = 9999

    private val gson = GsonBuilder().setPrettyPrinting().create()

    private var loaded = false
    private var entries: List<TradeEntry> = emptyList()

    /** 构造交易配方列表；首次调用时懒加载清单文件。 */
    fun buildRecipes(): MerchantRecipeList {
        ensureLoaded()
        val list = MerchantRecipeList()
        entries.forEach { entry ->
            list.add(
                MerchantRecipe(entry.buy1, entry.buy2 ?: ItemStack.EMPTY, entry.sell, 0, entry.maxUses),
            )
        }
        return list
    }

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        val file = resolveFile()
        val raw = file?.takeIf { it.exists() }?.let { runCatching { it.readText() }.getOrNull() }
        val parsed = parseRaw(raw)
        entries = parsed ?: defaultEntries()
        if (file != null && parsed == null) {
            runCatching { writeDefaultTemplate(file) }
                .onFailure { TACZLegacy.logger.warn("[Quartermaster] 写入默认交易清单失败: {}", file, it) }
        }
    }

    private fun parseRaw(raw: String?): List<TradeEntry>? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val root = gson.fromJson(raw, JsonRoot::class.java) ?: return null
            root.trades.mapNotNull { mapEntry(it) }
        }.onFailure {
            TACZLegacy.logger.warn("[Quartermaster] 交易清单解析失败，回退默认清单。", it)
        }.getOrNull()
    }

    private fun mapEntry(trade: JsonTrade): TradeEntry? {
        val buy1 = trade.buy?.let { resolveStack(it, currency = true) } ?: return null
        val buy2 = trade.buySecond?.let { resolveStack(it, currency = true) }
        val sell = trade.sell?.let { resolveStack(it, currency = false) } ?: return null
        val maxUses = if (trade.maxUses <= 0) UNLIMITED_USES else trade.maxUses
        return TradeEntry(buy1, buy2, sell, maxUses)
    }

    private fun resolveStack(json: JsonStack, currency: Boolean): ItemStack? {
        val rawId = json.id?.trim().orEmpty()
        if (rawId.isEmpty()) return null
        val id = resolveId(rawId)
        val count = json.count.coerceAtLeast(1)
        val type = json.type?.lowercase(Locale.ROOT) ?: "item"
        if (currency && type != "item") {
            TACZLegacy.logger.warn("[Quartermaster] 买入物仅支持普通物品，跳过条目: id={}", rawId)
            return null
        }
        return when (type) {
            "gun" -> resolveGun(id, count)
            "ammo" -> resolveAmmo(id, count)
            "attachment" -> resolveAttachment(id, count)
            else -> resolveItem(id, count)
        }
    }

    private fun resolveItem(id: ResourceLocation, count: Int): ItemStack? {
        val item = ForgeRegistries.ITEMS.getValue(id) ?: return null
        if (item === Items.AIR) return null
        return ItemStack(item, count)
    }

    private fun resolveGun(id: ResourceLocation, count: Int): ItemStack? {
        val snapshot = TACZGunPackRuntimeRegistry.getSnapshot()
        if (snapshot.guns[id] == null) return null
        val stack = ItemStack(LegacyItems.MODERN_KINETIC_GUN, count)
        LegacyItems.MODERN_KINETIC_GUN.setGunId(stack, id)
        val firstMode = GunDataAccessor.getGunData(id)?.fireModesSet?.firstOrNull()
        LegacyItems.MODERN_KINETIC_GUN.setFireMode(stack, parseFireMode(firstMode))
        LegacyItems.MODERN_KINETIC_GUN.setCurrentAmmoCount(stack, 0)
        LegacyItems.MODERN_KINETIC_GUN.setBulletInBarrel(stack, false)
        return stack
    }

    private fun resolveAmmo(id: ResourceLocation, count: Int): ItemStack? {
        val snapshot = TACZGunPackRuntimeRegistry.getSnapshot()
        if (snapshot.ammos[id] == null) return null
        val stack = ItemStack(LegacyItems.AMMO, count)
        LegacyItems.AMMO.setAmmoId(stack, id)
        return stack
    }

    private fun resolveAttachment(id: ResourceLocation, count: Int): ItemStack? {
        val snapshot = TACZGunPackRuntimeRegistry.getSnapshot()
        if (snapshot.attachments[id] == null) return null
        val stack = ItemStack(LegacyItems.ATTACHMENT, count)
        LegacyItems.ATTACHMENT.setAttachmentId(stack, id)
        return stack
    }

    private fun resolveId(raw: String): ResourceLocation =
        if (':' in raw) ResourceLocation(raw) else ResourceLocation(TACZLegacy.MOD_ID, raw)

    private fun parseFireMode(raw: String?): FireMode =
        runCatching { FireMode.valueOf(raw!!.uppercase(Locale.ROOT)) }.getOrDefault(FireMode.UNKNOWN)

    /** 运行时回退清单（文件缺失 / 损坏时使用，直接构造栈，不再走注册表二次解析）。 */
    private fun defaultEntries(): List<TradeEntry> = listOf(
        // 基础物资档：收生存物资，换常用战术物资。
        TradeEntry(
            buy1 = ItemStack(Items.WHEAT, 16),
            buy2 = null,
            sell = ItemStack(LegacyItems.GRENADE, 2),
            maxUses = UNLIMITED_USES,
        ),
        TradeEntry(
            buy1 = ItemStack(Items.IRON_INGOT, 6),
            buy2 = ItemStack(Items.LEATHER, 3),
            sell = ItemStack(LegacyItems.BALLISTIC_VEST),
            maxUses = UNLIMITED_USES,
        ),
        TradeEntry(
            buy1 = ItemStack(Items.LEATHER, 8),
            buy2 = null,
            sell = ItemStack(LegacyItems.DRONE_CIVILIAN),
            maxUses = UNLIMITED_USES,
        ),
        // 绿宝石高阶档：收绿宝石，换高阶军需装备。
        TradeEntry(
            buy1 = ItemStack(Items.EMERALD, 6),
            buy2 = null,
            sell = ItemStack(LegacyItems.DRONE_MILITARY),
            maxUses = UNLIMITED_USES,
        ),
        TradeEntry(
            buy1 = ItemStack(Items.EMERALD, 10),
            buy2 = null,
            sell = ItemStack(LegacyItems.FPV_DRONE),
            maxUses = UNLIMITED_USES,
        ),
    )

    private fun defaultTemplate(): JsonRoot = JsonRoot(
        trades = listOf(
            JsonTrade(
                buy = JsonStack(type = "item", id = "minecraft:wheat", count = 16),
                buySecond = null,
                sell = JsonStack(type = "item", id = "tacz:grenade", count = 2),
                maxUses = UNLIMITED_USES,
            ),
            JsonTrade(
                buy = JsonStack(type = "item", id = "minecraft:iron_ingot", count = 6),
                buySecond = JsonStack(type = "item", id = "minecraft:leather", count = 3),
                sell = JsonStack(type = "item", id = "tacz:ballistic_vest", count = 1),
                maxUses = UNLIMITED_USES,
            ),
            JsonTrade(
                buy = JsonStack(type = "item", id = "minecraft:leather", count = 8),
                buySecond = null,
                sell = JsonStack(type = "item", id = "tacz:drone_civilian", count = 1),
                maxUses = UNLIMITED_USES,
            ),
            JsonTrade(
                buy = JsonStack(type = "item", id = "minecraft:emerald", count = 6),
                buySecond = null,
                sell = JsonStack(type = "item", id = "tacz:drone_military", count = 1),
                maxUses = UNLIMITED_USES,
            ),
            JsonTrade(
                buy = JsonStack(type = "item", id = "minecraft:emerald", count = 10),
                buySecond = null,
                sell = JsonStack(type = "item", id = "tacz:fpv_drone", count = 1),
                maxUses = UNLIMITED_USES,
            ),
            // 高阶枪 / 配件示例：ID 须与当前枪包匹配，匹配不上的条目会自动跳过。
            JsonTrade(
                buy = JsonStack(type = "item", id = "minecraft:emerald", count = 12),
                buySecond = null,
                sell = JsonStack(type = "attachment", id = "tacz:scope_amg_10", count = 1),
                maxUses = UNLIMITED_USES,
            ),
            JsonTrade(
                buy = JsonStack(type = "item", id = "minecraft:emerald", count = 24),
                buySecond = null,
                sell = JsonStack(type = "gun", id = "tacz:m107", count = 1),
                maxUses = UNLIMITED_USES,
            ),
        ),
    )

    private fun writeDefaultTemplate(file: File) {
        file.parentFile?.mkdirs()
        file.writeText(gson.toJson(defaultTemplate()))
    }

    private fun resolveFile(): File? {
        val dir = LegacyConfigManager.getModConfigDirectory()
            ?: LegacyConfigManager.getGameDirectory()?.let { File(it, "tacz") }
        dir?.mkdirs()
        return dir?.let { File(it, FILE_NAME) }
    }

    private data class TradeEntry(
        val buy1: ItemStack,
        val buy2: ItemStack?,
        val sell: ItemStack,
        val maxUses: Int,
    )

    private class JsonRoot(val trades: List<JsonTrade> = emptyList())

    private class JsonTrade(
        val buy: JsonStack? = null,
        @SerializedName("buy_second") val buySecond: JsonStack? = null,
        val sell: JsonStack? = null,
        @SerializedName("max_uses") val maxUses: Int = 0,
    )

    private class JsonStack(
        val type: String? = null,
        val id: String? = null,
        val count: Int = 1,
    )
}
