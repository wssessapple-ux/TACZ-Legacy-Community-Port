package com.tacz.legacy.common.resource

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonSerializer
import com.google.gson.JsonSyntaxException
import com.google.gson.annotations.SerializedName
import com.google.gson.stream.JsonReader
import com.tacz.legacy.TACZLegacy
import com.tacz.legacy.api.modifier.JsonProperty
import com.tacz.legacy.api.modifier.Modifier
import com.tacz.legacy.api.modifier.ModifierEvaluator
import com.tacz.legacy.api.modifier.ParameterizedCachePair
import net.minecraft.util.ResourceLocation
import net.minecraftforge.fml.common.Loader
import net.minecraftforge.fml.common.ModContainer
import net.minecraftforge.fml.common.versioning.ArtifactVersion
import net.minecraftforge.fml.common.versioning.VersionParser
import java.io.File
import java.io.StringReader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Locale
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern
import java.util.zip.ZipFile

internal data class TACZPackMeta(
    @SerializedName("namespace")
    val name: String = "",
    @SerializedName("dependencies")
    val dependencies: LinkedHashMap<String, String> = LinkedHashMap(),
)

internal data class TACZPackInfo(
    @SerializedName("version")
    val version: String = "1.0.0",
    @SerializedName("name")
    val name: String = "custom.tacz.error.no_name",
    @SerializedName("desc")
    val description: String = "",
    @SerializedName("license")
    val license: String = "All Rights Reserved",
    @SerializedName("authors")
    val authors: List<String> = emptyList(),
    @SerializedName("date")
    val date: String = "1919-08-10",
    @SerializedName("url")
    val url: String? = null,
)

internal data class TACZGunIndexDefinition(
    @SerializedName("name")
    val name: String = "",
    @SerializedName("tooltip")
    val tooltip: String? = null,
    @SerializedName("display")
    val display: ResourceLocation? = null,
    @SerializedName("data")
    val data: ResourceLocation? = null,
    @SerializedName("type")
    val type: String = "",
    @SerializedName("item_type")
    val itemType: String = "modern_kinetic",
    @SerializedName("sort")
    val sort: Int = 0,
)

internal data class TACZAttachmentIndexDefinition(
    @SerializedName("name")
    val name: String = "",
    @SerializedName("tooltip")
    val tooltip: String? = null,
    @SerializedName("display")
    val display: ResourceLocation? = null,
    @SerializedName("data")
    val data: ResourceLocation? = null,
    @SerializedName("type")
    val type: String = "",
    @SerializedName("sort")
    val sort: Int = 0,
    @SerializedName("hidden")
    val hidden: Boolean = false,
)

internal data class TACZAmmoIndexDefinition(
    @SerializedName("name")
    val name: String = "",
    @SerializedName("display")
    val display: ResourceLocation? = null,
    @SerializedName("stack_size")
    val stackSize: Int = 1,
    @SerializedName("tooltip")
    val tooltip: String? = null,
)

internal data class TACZBlockIndexDefinition(
    @SerializedName("name")
    val name: String = "",
    @SerializedName("display")
    val display: ResourceLocation? = null,
    @SerializedName("data")
    val data: ResourceLocation? = null,
    @SerializedName("id")
    val id: ResourceLocation = ResourceLocation(TACZLegacy.MOD_ID, "gun_smith_table"),
    @SerializedName("tooltip")
    val tooltip: String? = null,
    @SerializedName("sort")
    val sort: Int = 0,
)

internal data class TACZRecipeFilterDefinition(
    @SerializedName("whitelist")
    val whitelist: List<String> = emptyList(),
    @SerializedName("blacklist")
    val blacklist: List<String> = emptyList(),
) {
    fun allows(recipeId: ResourceLocation): Boolean {
        val value = recipeId.toString()
        val allowed = whitelist.isEmpty() || whitelist.any { pattern -> matchesRecipe(pattern, value) }
        if (!allowed) {
            return false
        }
        return blacklist.none { pattern -> matchesRecipe(pattern, value) }
    }

    private fun matchesRecipe(pattern: String, recipeId: String): Boolean {
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) {
            return false
        }
        if (trimmed.startsWith("^") || trimmed.endsWith("$")) {
            return runCatching { Pattern.matches(trimmed, recipeId) }.getOrDefault(false)
        }
        return trimmed.equals(recipeId, ignoreCase = true)
    }
}

internal data class TACZWorkbenchTabIconDefinition(
    @SerializedName("item")
    val itemId: ResourceLocation? = null,
    @SerializedName("nbt")
    val nbt: JsonObject? = null,
)

internal data class TACZWorkbenchTabDefinition(
    @SerializedName("id")
    val id: ResourceLocation = ResourceLocation(TACZLegacy.MOD_ID, "misc"),
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("icon")
    val icon: TACZWorkbenchTabIconDefinition? = null,
)

internal data class TACZGunDataDefinition(
    val raw: JsonObject,
    val ammoId: ResourceLocation?,
    val ammoAmount: Int,
    val extendedMagAmmoAmount: IntArray?,
    val roundsPerMinute: Int,
    val weight: Float,
    val aimTime: Float,
    val allowAttachmentTypes: List<String>,
)

internal data class TACZAttachmentDataDefinition(
    val raw: JsonObject,
    val weight: Float,
    val extendedMagLevel: Int,
    val modifiers: Map<String, JsonProperty<*>>,
)

internal data class TACZBlockDataDefinition(
    val raw: JsonObject,
    val filter: ResourceLocation,
    val tabs: List<TACZWorkbenchTabDefinition>,
)

internal data class TACZDisplayDefinition(
    val id: ResourceLocation,
    val raw: JsonObject,
)

internal data class TACZRecipeDefinition(
    val id: ResourceLocation,
    val raw: JsonObject,
)

internal data class TACZRecoilModifierValue(
    val pitch: Modifier = Modifier(),
    val yaw: Modifier = Modifier(),
)

internal data class TACZIgniteValue(
    @SerializedName("entity")
    val igniteEntity: Boolean = false,
    @SerializedName("block")
    val igniteBlock: Boolean = false,
)

/** silence 的 typed 值：距离 modifier + 是否使用消音音效。 */
internal data class TACZSilenceModifierValue(
    val distance: Modifier = Modifier(),
    val useSilenceSound: Boolean = false,
)

/** movement_speed 的 typed 值：base/aim/reload 三档移速修正分量。 */
internal data class TACZMovementSpeedModifierValue(
    val base: Float = 0f,
    val aim: Float = 0f,
    val reload: Float = 0f,
)

internal data class TACZLoadedPack(
    val meta: TACZPackMeta,
    val sourceFile: File,
    val infoByNamespace: Map<String, TACZPackInfo>,
)

internal data class TACZLoadedGun(
    val id: ResourceLocation,
    val index: TACZGunIndexDefinition,
    val data: TACZGunDataDefinition,
)

internal data class TACZLoadedAttachment(
    val id: ResourceLocation,
    val index: TACZAttachmentIndexDefinition,
    val data: TACZAttachmentDataDefinition,
)

internal data class TACZLoadedBlock(
    val id: ResourceLocation,
    val index: TACZBlockIndexDefinition,
    val data: TACZBlockDataDefinition,
)

/**
 * 兼容层 ③ C13：`tacz_loot_injectors/<id>.json`。
 *
 * 对齐上游 `LootTableInjection`：`{ "loot_table"|"loot_tables": [...], "pools": [...] }`。
 * 1.12.2 侧在 `LootTableLoadEvent` 里把 pools 追加到目标战利品表。
 */
internal data class TACZLootInjectionDefinition(
    val id: ResourceLocation,
    val lootTables: List<ResourceLocation>,
    val pools: JsonArray,
)

/**
 * B5 遗留 / B4：`tacz_loot_injectors/<id>.json` 的归一化结果。
 *
 * [lootTables] 只包含能解析的表名；[pools] 为 null 表示注入器在归一化阶段被拒绝。
 * [issues] 由调用方并入全局 issue 列表，纯函数可直接单测而不需要 Minecraft 世界。
 */
internal data class TACZLootInjectionNormalization(
    val lootTables: List<ResourceLocation>,
    val pools: JsonArray?,
    val issues: List<String>,
)

/**
 * B5 遗留 / B4：把 loot 注入文件归一化成「目标表 + pools + 诊断」。
 *
 * `loot_tables` 数组优先于 `loot_table` 单值；省略命名空间时使用 `minecraft`。
 * 1.12.2 无法在生成战利品时对整个注入器求值，非空外层条件会拒绝整个注入器。
 * 纯函数：只读入参，不访问 Minecraft 世界/注册表，便于单测。
 */
internal fun normalizeLootInjection(
    id: ResourceLocation,
    jsonObject: JsonObject,
): TACZLootInjectionNormalization {
    val conditions = jsonObject.get("conditions")
    if (conditions != null && (!conditions.isJsonArray || conditions.asJsonArray.size() != 0)) {
        val reason = if (conditions.isJsonArray) {
            "non-empty top-level 'conditions' are unsupported on Forge 1.12.2"
        } else {
            "top-level 'conditions' must be a JSON array"
        }
        return TACZLootInjectionNormalization(
            lootTables = emptyList(),
            pools = null,
            issues = listOf("Loot injection $id: $reason; skipped."),
        )
    }

    val issues = mutableListOf<String>()
    val poolsElement = jsonObject.get("pools")
    val pools = poolsElement?.takeIf { it.isJsonArray }?.asJsonArray
    if (poolsElement == null || poolsElement.isJsonNull) {
        issues += "Loot injection $id must define 'pools' as a JSON array; skipped."
    } else if (pools == null) {
        issues += "Loot injection $id: 'pools'=$poolsElement is not a JSON array; skipped."
    }

    // DATA-14：上游用 List.copyOf 保留重复项，这里也保留（同表重复注入 = pools 追加多次）。
    val tables = ArrayList<ResourceLocation>()
    fun addTable(raw: String?, field: String) {
        if (raw.isNullOrBlank()) {
            issues += "Loot injection $id: '$field' contains a blank loot table id; ignored."
            return
        }
        // 1.20 ResourceLocation(String) 对省略命名空间的写法补 minecraft；":foo" 这类空命名空间仍非法。
        val normalized = if (raw.contains(':')) raw else "minecraft:$raw"
        val namespace = normalized.substringBefore(':', "")
        if (namespace.isBlank()) {
            issues += "Loot injection $id: '$field' loot table '$raw' has an empty namespace; ignored."
            return
        }
        if (normalized.substringAfter(':', "").isBlank()) {
            issues += "Loot injection $id: '$field' has invalid loot table '$raw' (empty path); ignored."
            return
        }
        val parsed = runCatching { ResourceLocation(normalized) }.getOrNull()
        if (parsed == null) {
            issues += "Loot injection $id: '$field' has invalid loot table '$raw'; ignored."
        } else {
            tables += parsed
        }
    }

    val tablesElement = jsonObject.get("loot_tables")
    val singleElement = jsonObject.get("loot_table")
    when {
        tablesElement != null && !tablesElement.isJsonNull -> when {
            // DATA-14：对齐上游 GsonHelper.getAsJsonArray——loot_tables 必须是数组，单字符串不兼容。
            tablesElement.isJsonArray -> tablesElement.asJsonArray.forEachIndexed { index, element ->
                if (element.isJsonPrimitive && element.asJsonPrimitive.isString) {
                    addTable(element.asString, "loot_tables[$index]")
                } else {
                    issues += "Loot injection $id: 'loot_tables[$index]'=$element is not a string; ignored."
                }
            }
            else -> issues += "Loot injection $id: 'loot_tables'=$tablesElement must be a JSON array; ignored."
        }
        // else-if：只要写了 loot_tables（哪怕内容非法），就完全忽略 loot_table
        singleElement != null && !singleElement.isJsonNull -> {
            if (singleElement.isJsonPrimitive && singleElement.asJsonPrimitive.isString) {
                addTable(singleElement.asString, "loot_table")
            } else {
                issues += "Loot injection $id: 'loot_table'=$singleElement is not a string; ignored."
            }
        }
    }
    if (tables.isEmpty()) {
        issues += "Loot injection $id must define 'loot_table' or 'loot_tables'; skipped."
    }
    return TACZLootInjectionNormalization(lootTables = tables.toList(), pools = pools, issues = issues.toList())
}

/**
 * 配件变体索引定义（上游 AttachmentVariantIndexPOJO）。
 * index/attachment_variants 域：变体 = 同一附件的可选外观/配置形态。
 */
internal data class TACZAttachmentVariantIndexDefinition(
    @SerializedName("name")
    val name: String = "",
    @SerializedName("tooltip")
    val tooltip: String? = null,
    @SerializedName("display")
    val display: ResourceLocation? = null,
    @SerializedName("data")
    val data: ResourceLocation? = null,
    /** 明确目标附件 id 列表 */
    @SerializedName("targets")
    val targets: List<ResourceLocation> = emptyList(),
    /** 目标 tacz_tags 文件 id 列表（展开到标签内全部附件） */
    @SerializedName("target_tags")
    val targetTags: List<ResourceLocation> = emptyList(),
    @SerializedName("sort")
    val sort: Int = 0,
)

/**
 * 槽位适配器索引定义（上游 SlotAdapterIndexPOJO）。
 * index/slot_adapters 域：独立增高座等"附件上的附件"挂载形态。
 */
internal data class TACZSlotAdapterIndexDefinition(
    @SerializedName("name")
    val name: String = "",
    @SerializedName("tooltip")
    val tooltip: String? = null,
    @SerializedName("display")
    val display: ResourceLocation? = null,
    @SerializedName("data")
    val data: ResourceLocation? = null,
    /** 适配的附件槽位类型 */
    @SerializedName("slot")
    val slot: String = "",
    /** 允许安装到该适配器上的附件 id（通配 * = 全部） */
    @SerializedName("allowed_attachments")
    val allowedAttachments: List<String> = emptyList(),
    @SerializedName("sort")
    val sort: Int = 0,
)

internal data class TACZRuntimeSnapshot(
    val packs: Map<String, TACZLoadedPack>,
    val packInfos: Map<String, TACZPackInfo>,
    val guns: Map<ResourceLocation, TACZLoadedGun>,
    val attachments: Map<ResourceLocation, TACZLoadedAttachment>,
    val ammos: Map<ResourceLocation, TACZAmmoIndexDefinition>,
    val blocks: Map<ResourceLocation, TACZLoadedBlock>,
    val recipes: Map<ResourceLocation, TACZRecipeDefinition>,
    val recipeFilters: Map<ResourceLocation, TACZRecipeFilterDefinition>,
    val attachmentTags: Map<ResourceLocation, Set<String>>,
    val allowAttachmentTags: Map<ResourceLocation, Set<String>>,
    val gunDisplays: Map<ResourceLocation, TACZDisplayDefinition>,
    val ammoDisplays: Map<ResourceLocation, TACZDisplayDefinition>,
    val attachmentDisplays: Map<ResourceLocation, TACZDisplayDefinition>,
    val blockDisplays: Map<ResourceLocation, TACZDisplayDefinition>,
    val translations: Map<String, Map<String, String>>,
    val dataScripts: Map<ResourceLocation, String>,
    /** 兼容层 ③ C13：枪包战利品注入（在 LootTableLoadEvent 里按目标表追加 pools）。 */
    val lootInjections: List<TACZLootInjectionDefinition> = emptyList(),
    /** 兼容层 ③：配件变体索引（同一附件的可选外观/配置形态的适用关系）。 */
    val attachmentVariantIndices: Map<ResourceLocation, TACZAttachmentVariantIndexDefinition> = emptyMap(),
    /** 兼容层 ③：槽位适配器索引（附件上的附件挂载形态的槽位与允许清单）。 */
    val slotAdapterIndices: Map<ResourceLocation, TACZSlotAdapterIndexDefinition> = emptyMap(),
    /** 变体 display 定义：assets 下 display/attachment_variants 目录的 json。 */
    val attachmentVariantDisplays: Map<ResourceLocation, TACZDisplayDefinition> = emptyMap(),
    /** 槽位适配器 display 定义：assets 下 display/slot_adapters 目录的 json。 */
    val slotAdapterDisplays: Map<ResourceLocation, TACZDisplayDefinition> = emptyMap(),
    /** ADS 曲线预设：assets 下 ads_presets 目录的 json，被 gun display 的 ads_preset 引用。 */
    val adsPresets: Map<ResourceLocation, TACZDisplayDefinition> = emptyMap(),
    /**
     * 1.20 原版粒子表达式定义（particle_definitions 目录）的 identifier 登记。
     * 1.12.2 无对应表达式引擎，仅登记 + 计数告警，不解析、不渲染。
     */
    val particleDefinitions: List<ResourceLocation> = emptyList(),
    val issues: List<String>,
) {
    private val gunIdsByItemType: Map<String, List<ResourceLocation>> by lazy {
        guns.values
            .sortedWith(compareBy<TACZLoadedGun> { it.index.sort.coerceIn(0, 65536) }.thenBy { it.id.toString() })
            .groupBy { it.index.itemType }
            .mapValues { (_, values) -> values.map(TACZLoadedGun::id) }
    }

    fun resolveDefaultGunId(itemType: String): ResourceLocation? = gunIdsByItemType[itemType]?.firstOrNull()

    fun gunItemTypes(): Set<String> = gunIdsByItemType.keys

    companion object {
        val EMPTY: TACZRuntimeSnapshot = TACZRuntimeSnapshot(
            packs = emptyMap(),
            packInfos = emptyMap(),
            guns = emptyMap(),
            attachments = emptyMap(),
            ammos = emptyMap(),
            blocks = emptyMap(),
            recipes = emptyMap(),
            recipeFilters = emptyMap(),
            attachmentTags = emptyMap(),
            allowAttachmentTags = emptyMap(),
            gunDisplays = emptyMap(),
            ammoDisplays = emptyMap(),
            attachmentDisplays = emptyMap(),
            blockDisplays = emptyMap(),
            translations = emptyMap(),
            dataScripts = emptyMap(),
            adsPresets = emptyMap(),
            particleDefinitions = emptyList(),
            issues = emptyList(),
        )
    }
}

internal object TACZGunPackRuntimeRegistry {
    @Volatile
    private var snapshot: TACZRuntimeSnapshot = TACZRuntimeSnapshot.EMPTY

    internal fun reload(gameDirectory: File): TACZRuntimeSnapshot {
        val packsRoot = File(gameDirectory, TACZLegacy.MOD_ID).apply { mkdirs() }
        TACZDataScriptManager.reload()
        val previousSnapshot = snapshot
        val loaded = try {
            TACZGunPackScanner.scan(packsRoot)
        } catch (throwable: Throwable) {
            val issue = "Gun pack reload failed; keeping previous runtime snapshot (${throwable.message ?: throwable.javaClass.simpleName})."
            TACZLegacy.logger.error("[GunPackRuntime] {}", issue, throwable)
            val fallbackSnapshot = previousSnapshot.copy(issues = previousSnapshot.issues + issue)
            snapshot = fallbackSnapshot
            logSnapshotSummary(fallbackSnapshot)
            return fallbackSnapshot
        }
        snapshot = loaded
        logSnapshotSummary(loaded)
        return loaded
    }

    private fun logSnapshotSummary(loaded: TACZRuntimeSnapshot): Unit {
        TACZLegacy.logger.info(
            "[GunPackRuntime] Loaded {} pack(s), {} gun(s), {} attachment(s), {} ammo index(es), {} block index(es).",
            loaded.packs.size,
            loaded.guns.size,
            loaded.attachments.size,
            loaded.ammos.size,
            loaded.blocks.size,
        )
        if (loaded.issues.isNotEmpty()) {
            loaded.issues.forEach { issue -> TACZLegacy.logger.warn("[GunPackRuntime] {}", issue) }
        }
        if (loaded.particleDefinitions.isNotEmpty()) {
            TACZLegacy.logger.warn(
                "[GunPackRuntime] Skipped {} unsupported 1.20 particle definition(s) (expression engine not ported): {}",
                loaded.particleDefinitions.size,
                loaded.particleDefinitions.joinToString(", ") { it.toString() },
            )
        }
        // modifier 接入守门：注册的 modifier 必须有审计条目，未生效项在此如实可见
        TACZModifierAudit.logAudit()
    }

    internal fun getSnapshot(): TACZRuntimeSnapshot = snapshot

    @JvmStatic
    fun currentSnapshotForJava(): TACZRuntimeSnapshot = snapshot

    internal fun clearForTests(): Unit {
        snapshot = TACZRuntimeSnapshot.EMPTY
    }
}

internal object TACZGunPackScanner {
    private val GUNPACK_INFO_PATTERN: Pattern = Pattern.compile("^assets/([a-z0-9_.-]+)/gunpack_info\\.json$", Pattern.CASE_INSENSITIVE)
    private val GUN_INDEX_PATTERN: Pattern = Pattern.compile("^data/([a-z0-9_.-]+)/index/guns/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val GUN_DATA_PATTERN: Pattern = Pattern.compile("^data/([a-z0-9_.-]+)/data/guns/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val ATTACHMENT_INDEX_PATTERN: Pattern = Pattern.compile("^data/([a-z0-9_.-]+)/index/attachments/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val ATTACHMENT_DATA_PATTERN: Pattern = Pattern.compile("^data/([a-z0-9_.-]+)/data/attachments/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val AMMO_INDEX_PATTERN: Pattern = Pattern.compile("^data/([a-z0-9_.-]+)/index/ammo/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val BLOCK_INDEX_PATTERN: Pattern = Pattern.compile("^data/([a-z0-9_.-]+)/index/blocks/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val BLOCK_DATA_PATTERN: Pattern = Pattern.compile("^data/([a-z0-9_.-]+)/data/blocks/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val RECIPE_PATTERN: Pattern = Pattern.compile("^data/([a-z0-9_.-]+)/recipes/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val RECIPE_FILTER_PATTERN: Pattern = Pattern.compile("^data/([a-z0-9_.-]+)/recipe_filters/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val ATTACHMENT_TAG_PATTERN: Pattern = Pattern.compile("^data/([a-z0-9_.-]+)/tacz_tags/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val GUN_DISPLAY_PATTERN: Pattern = Pattern.compile("^assets/([a-z0-9_.-]+)/display/guns/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val AMMO_DISPLAY_PATTERN: Pattern = Pattern.compile("^assets/([a-z0-9_.-]+)/display/ammo/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val ATTACHMENT_DISPLAY_PATTERN: Pattern = Pattern.compile("^assets/([a-z0-9_.-]+)/display/attachments/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val BLOCK_DISPLAY_PATTERN: Pattern = Pattern.compile("^assets/([a-z0-9_.-]+)/display/blocks/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val LANG_PATTERN: Pattern = Pattern.compile("^assets/([a-z0-9_.-]+)/lang/([\\w-]+)\\.(json|lang)$", Pattern.CASE_INSENSITIVE)
    private val DATA_SCRIPT_PATTERN: Pattern = Pattern.compile("^data/([a-z0-9_.-]+)/scripts/([\\w/.-]+)\\.lua$", Pattern.CASE_INSENSITIVE)
    // 兼容层 ③ C13：1.20 枪包的战利品注入目录（上游 FileToIdConverter.json("tacz_loot_injectors")）
    private val LOOT_INJECTOR_PATTERN: Pattern =
        Pattern.compile("^data/([a-z0-9_.-]+)/tacz_loot_injectors/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    // 兼容层 ③：配件变体 / 槽位适配器索引目录（data 与 display 域本轮暂不解析，留待展示轮）
    private val ATTACHMENT_VARIANT_INDEX_PATTERN: Pattern =
        Pattern.compile("^data/([a-z0-9_.-]+)/index/attachment_variants/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val SLOT_ADAPTER_INDEX_PATTERN: Pattern =
        Pattern.compile("^data/([a-z0-9_.-]+)/index/slot_adapters/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    // 变体 / 槽位适配器 display 域（assets/<ns>/display/...）；data 数值/配置域仍留后。
    private val ATTACHMENT_VARIANT_DISPLAY_PATTERN: Pattern =
        Pattern.compile("^assets/([a-z0-9_.-]+)/display/attachment_variants/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    private val SLOT_ADAPTER_DISPLAY_PATTERN: Pattern =
        Pattern.compile("^assets/([a-z0-9_.-]+)/display/slot_adapters/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    /** ADS 曲线预设：assets/<ns>/ads_presets/<name>.json，被 gun display 的 ads_preset 引用。 */
    private val ADS_PRESET_PATTERN: Pattern =
        Pattern.compile("^assets/([a-z0-9_.-]+)/ads_presets/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)
    /** 1.20 粒子表达式定义：assets/<ns>/particle_definitions/<name>.particle.json，仅登记不渲染。 */
    private val PARTICLE_DEFINITION_PATTERN: Pattern =
        Pattern.compile("^assets/([a-z0-9_.-]+)/particle_definitions/([\\w/.-]+)\\.json$", Pattern.CASE_INSENSITIVE)

    internal fun scan(packsRoot: File): TACZRuntimeSnapshot {
        if (!packsRoot.exists()) {
            packsRoot.mkdirs()
        }
        val rawPacks = LinkedHashMap<String, TACZLoadedPack>()
        val rawPackInfos = LinkedHashMap<String, TACZPackInfo>()
        val rawGunIndices = LinkedHashMap<ResourceLocation, TACZGunIndexDefinition>()
        val rawGunData = LinkedHashMap<ResourceLocation, TACZGunDataDefinition>()
        val rawAttachmentIndices = LinkedHashMap<ResourceLocation, TACZAttachmentIndexDefinition>()
        val rawAttachmentData = LinkedHashMap<ResourceLocation, TACZAttachmentDataDefinition>()
        val rawAmmoIndices = LinkedHashMap<ResourceLocation, TACZAmmoIndexDefinition>()
        val rawBlockIndices = LinkedHashMap<ResourceLocation, TACZBlockIndexDefinition>()
        val rawBlockData = LinkedHashMap<ResourceLocation, TACZBlockDataDefinition>()
        val rawRecipes = LinkedHashMap<ResourceLocation, TACZRecipeDefinition>()
        val rawRecipeFilters = LinkedHashMap<ResourceLocation, TACZRecipeFilterDefinition>()
        val rawAttachmentTags = LinkedHashMap<ResourceLocation, LinkedHashSet<String>>()
        val rawAllowAttachmentTags = LinkedHashMap<ResourceLocation, LinkedHashSet<String>>()
        val rawGunDisplays = LinkedHashMap<ResourceLocation, TACZDisplayDefinition>()
        val rawAmmoDisplays = LinkedHashMap<ResourceLocation, TACZDisplayDefinition>()
        val rawAttachmentDisplays = LinkedHashMap<ResourceLocation, TACZDisplayDefinition>()
        val rawBlockDisplays = LinkedHashMap<ResourceLocation, TACZDisplayDefinition>()
        val rawTranslations = LinkedHashMap<String, LinkedHashMap<String, String>>()
        val rawDataScripts = LinkedHashMap<ResourceLocation, String>()
        val rawLootInjections = ArrayList<TACZLootInjectionDefinition>()
        val rawAttachmentVariantIndices = LinkedHashMap<ResourceLocation, TACZAttachmentVariantIndexDefinition>()
        val rawSlotAdapterIndices = LinkedHashMap<ResourceLocation, TACZSlotAdapterIndexDefinition>()
        val rawAttachmentVariantDisplays = LinkedHashMap<ResourceLocation, TACZDisplayDefinition>()
        val rawSlotAdapterDisplays = LinkedHashMap<ResourceLocation, TACZDisplayDefinition>()
        val rawAdsPresets = LinkedHashMap<ResourceLocation, TACZDisplayDefinition>()
        val rawParticleDefinitions = ArrayList<ResourceLocation>()
        val issues = mutableListOf<String>()

        val entries = packsRoot.listFiles()?.sortedBy { it.name.lowercase(Locale.ROOT) }.orEmpty()
        entries.forEach { candidate ->
            scanCandidate(
                candidate = candidate,
                rawPacks = rawPacks,
                rawPackInfos = rawPackInfos,
                rawGunIndices = rawGunIndices,
                rawGunData = rawGunData,
                rawAttachmentIndices = rawAttachmentIndices,
                rawAttachmentData = rawAttachmentData,
                rawAmmoIndices = rawAmmoIndices,
                rawBlockIndices = rawBlockIndices,
                rawBlockData = rawBlockData,
                rawRecipes = rawRecipes,
                rawRecipeFilters = rawRecipeFilters,
                rawAttachmentTags = rawAttachmentTags,
                rawAllowAttachmentTags = rawAllowAttachmentTags,
                rawGunDisplays = rawGunDisplays,
                rawAmmoDisplays = rawAmmoDisplays,
                rawAttachmentDisplays = rawAttachmentDisplays,
                rawBlockDisplays = rawBlockDisplays,
                rawTranslations = rawTranslations,
                rawDataScripts = rawDataScripts,
                rawLootInjections = rawLootInjections,
                rawAttachmentVariantIndices = rawAttachmentVariantIndices,
                rawSlotAdapterIndices = rawSlotAdapterIndices,
                rawAttachmentVariantDisplays = rawAttachmentVariantDisplays,
                rawSlotAdapterDisplays = rawSlotAdapterDisplays,
                rawAdsPresets = rawAdsPresets,
                rawParticleDefinitions = rawParticleDefinitions,
                issues = issues,
            )
        }

        val guns = LinkedHashMap<ResourceLocation, TACZLoadedGun>()
        rawGunIndices.entries
            .sortedWith(compareBy<Map.Entry<ResourceLocation, TACZGunIndexDefinition>> { it.value.sort.coerceIn(0, 65536) }.thenBy { it.key.toString() })
            .forEach { (id, index) ->
                val dataId = index.data
                val data = dataId?.let(rawGunData::get)
                if (data == null) {
                    issues += "Gun index $id references missing data ${dataId ?: "<null>"}."
                    return@forEach
                }
                if (index.type.isBlank()) {
                    issues += "Gun index $id is missing type field."
                    return@forEach
                }
                guns[id] = TACZLoadedGun(id = id, index = index.copy(sort = index.sort.coerceIn(0, 65536)), data = data)
            }

        val attachments = LinkedHashMap<ResourceLocation, TACZLoadedAttachment>()
        rawAttachmentIndices.entries
            .sortedWith(compareBy<Map.Entry<ResourceLocation, TACZAttachmentIndexDefinition>> { it.value.sort.coerceIn(0, 65536) }.thenBy { it.key.toString() })
            .forEach { (id, index) ->
                val dataId = index.data
                val data = dataId?.let(rawAttachmentData::get)
                if (data == null) {
                    issues += "Attachment index $id references missing data ${dataId ?: "<null>"}."
                    return@forEach
                }
                if (index.type.isBlank()) {
                    issues += "Attachment index $id is missing type field."
                    return@forEach
                }
                attachments[id] = TACZLoadedAttachment(id = id, index = index.copy(sort = index.sort.coerceIn(0, 65536)), data = data)
            }

        val blocks = LinkedHashMap<ResourceLocation, TACZLoadedBlock>()
        rawBlockIndices.entries
            .sortedWith(compareBy<Map.Entry<ResourceLocation, TACZBlockIndexDefinition>> { it.value.sort.coerceIn(0, 65536) }.thenBy { it.key.toString() })
            .forEach { (id, index) ->
                val dataId = index.data
                val data = dataId?.let(rawBlockData::get)
                if (data == null) {
                    issues += "Block index $id references missing data ${dataId ?: "<null>"}."
                    return@forEach
                }
                blocks[id] = TACZLoadedBlock(id = id, index = index.copy(sort = index.sort.coerceIn(0, 65536)), data = data)
            }

        return TACZRuntimeSnapshot(
            packs = rawPacks.toMap(),
            packInfos = rawPackInfos.toMap(),
            guns = guns.toMap(),
            attachments = attachments.toMap(),
            ammos = rawAmmoIndices.toMap(),
            blocks = blocks.toMap(),
            recipes = rawRecipes.toMap(),
            recipeFilters = rawRecipeFilters.toMap(),
            attachmentTags = rawAttachmentTags.mapValues { (_, values) -> values.toSet() },
            allowAttachmentTags = rawAllowAttachmentTags.mapValues { (_, values) -> values.toSet() },
            gunDisplays = rawGunDisplays.toMap(),
            ammoDisplays = rawAmmoDisplays.toMap(),
            attachmentDisplays = rawAttachmentDisplays.toMap(),
            blockDisplays = rawBlockDisplays.toMap(),
            dataScripts = rawDataScripts.toMap(),
            lootInjections = rawLootInjections.toList(),
            attachmentVariantIndices = rawAttachmentVariantIndices.toMap(),
            slotAdapterIndices = rawSlotAdapterIndices.toMap(),
            attachmentVariantDisplays = rawAttachmentVariantDisplays.toMap(),
            slotAdapterDisplays = rawSlotAdapterDisplays.toMap(),
            adsPresets = rawAdsPresets.toMap(),
            particleDefinitions = rawParticleDefinitions.toList(),
            translations = rawTranslations.mapValues { (_, values) -> values.toMap() },
            issues = issues.toList(),
        )
    }

    private fun scanCandidate(
        candidate: File,
        rawPacks: MutableMap<String, TACZLoadedPack>,
        rawPackInfos: MutableMap<String, TACZPackInfo>,
        rawGunIndices: MutableMap<ResourceLocation, TACZGunIndexDefinition>,
        rawGunData: MutableMap<ResourceLocation, TACZGunDataDefinition>,
        rawAttachmentIndices: MutableMap<ResourceLocation, TACZAttachmentIndexDefinition>,
        rawAttachmentData: MutableMap<ResourceLocation, TACZAttachmentDataDefinition>,
        rawAmmoIndices: MutableMap<ResourceLocation, TACZAmmoIndexDefinition>,
        rawBlockIndices: MutableMap<ResourceLocation, TACZBlockIndexDefinition>,
        rawBlockData: MutableMap<ResourceLocation, TACZBlockDataDefinition>,
        rawRecipes: MutableMap<ResourceLocation, TACZRecipeDefinition>,
        rawRecipeFilters: MutableMap<ResourceLocation, TACZRecipeFilterDefinition>,
        rawAttachmentTags: MutableMap<ResourceLocation, LinkedHashSet<String>>,
        rawAllowAttachmentTags: MutableMap<ResourceLocation, LinkedHashSet<String>>,
        rawGunDisplays: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawAmmoDisplays: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawAttachmentDisplays: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawBlockDisplays: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawTranslations: MutableMap<String, LinkedHashMap<String, String>>,
        rawDataScripts: MutableMap<ResourceLocation, String>,
        rawLootInjections: MutableList<TACZLootInjectionDefinition>,
        rawAttachmentVariantIndices: MutableMap<ResourceLocation, TACZAttachmentVariantIndexDefinition>,
        rawSlotAdapterIndices: MutableMap<ResourceLocation, TACZSlotAdapterIndexDefinition>,
        rawAttachmentVariantDisplays: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawSlotAdapterDisplays: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawAdsPresets: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawParticleDefinitions: MutableList<ResourceLocation>,
        issues: MutableList<String>,
    ): Unit {
        if (!candidate.isDirectory && !(candidate.isFile && candidate.name.lowercase(Locale.ROOT).endsWith(".zip"))) {
            return
        }
        runCatching {
            when {
                candidate.isDirectory -> TACZDirectoryPackSource(candidate).use { source ->
                    loadPack(
                        source = source,
                        candidate = candidate,
                        rawPacks = rawPacks,
                        rawPackInfos = rawPackInfos,
                        rawGunIndices = rawGunIndices,
                        rawGunData = rawGunData,
                        rawAttachmentIndices = rawAttachmentIndices,
                        rawAttachmentData = rawAttachmentData,
                        rawAmmoIndices = rawAmmoIndices,
                        rawBlockIndices = rawBlockIndices,
                        rawBlockData = rawBlockData,
                        rawRecipes = rawRecipes,
                        rawRecipeFilters = rawRecipeFilters,
                        rawAttachmentTags = rawAttachmentTags,
                        rawAllowAttachmentTags = rawAllowAttachmentTags,
                        rawGunDisplays = rawGunDisplays,
                        rawAmmoDisplays = rawAmmoDisplays,
                        rawAttachmentDisplays = rawAttachmentDisplays,
                        rawBlockDisplays = rawBlockDisplays,
                        rawTranslations = rawTranslations,
                        rawDataScripts = rawDataScripts,
                        rawLootInjections = rawLootInjections,
                        rawAttachmentVariantIndices = rawAttachmentVariantIndices,
                        rawSlotAdapterIndices = rawSlotAdapterIndices,
                        rawAttachmentVariantDisplays = rawAttachmentVariantDisplays,
                        rawSlotAdapterDisplays = rawSlotAdapterDisplays,
                        rawAdsPresets = rawAdsPresets,
                        rawParticleDefinitions = rawParticleDefinitions,
                        issues = issues,
                    )
                }
                else -> ZipFile(candidate).use { zipFile ->
                    TACZZipPackSource(candidate, zipFile).use { source ->
                        loadPack(
                            source = source,
                            candidate = candidate,
                            rawPacks = rawPacks,
                            rawPackInfos = rawPackInfos,
                            rawGunIndices = rawGunIndices,
                            rawGunData = rawGunData,
                            rawAttachmentIndices = rawAttachmentIndices,
                            rawAttachmentData = rawAttachmentData,
                            rawAmmoIndices = rawAmmoIndices,
                            rawBlockIndices = rawBlockIndices,
                            rawBlockData = rawBlockData,
                            rawRecipes = rawRecipes,
                            rawRecipeFilters = rawRecipeFilters,
                            rawAttachmentTags = rawAttachmentTags,
                            rawAllowAttachmentTags = rawAllowAttachmentTags,
                            rawGunDisplays = rawGunDisplays,
                            rawAmmoDisplays = rawAmmoDisplays,
                            rawAttachmentDisplays = rawAttachmentDisplays,
                            rawBlockDisplays = rawBlockDisplays,
                            rawTranslations = rawTranslations,
                            rawDataScripts = rawDataScripts,
                            rawLootInjections = rawLootInjections,
                            rawAttachmentVariantIndices = rawAttachmentVariantIndices,
                            rawSlotAdapterIndices = rawSlotAdapterIndices,
                            rawAttachmentVariantDisplays = rawAttachmentVariantDisplays,
                            rawSlotAdapterDisplays = rawSlotAdapterDisplays,
                            rawAdsPresets = rawAdsPresets,
                            rawParticleDefinitions = rawParticleDefinitions,
                            issues = issues,
                        )
                    }
                }
            }
        }.onFailure { throwable ->
            TACZLegacy.logger.warn("[GunPackRuntime] Skipping pack {} due to load failure.", candidate.name, throwable)
            issues += "Pack ${candidate.name} skipped because it could not be read safely (${throwable.message ?: throwable.javaClass.simpleName})."
        }
    }

    private fun loadPack(
        source: TACZPackSource,
        candidate: File,
        rawPacks: MutableMap<String, TACZLoadedPack>,
        rawPackInfos: MutableMap<String, TACZPackInfo>,
        rawGunIndices: MutableMap<ResourceLocation, TACZGunIndexDefinition>,
        rawGunData: MutableMap<ResourceLocation, TACZGunDataDefinition>,
        rawAttachmentIndices: MutableMap<ResourceLocation, TACZAttachmentIndexDefinition>,
        rawAttachmentData: MutableMap<ResourceLocation, TACZAttachmentDataDefinition>,
        rawAmmoIndices: MutableMap<ResourceLocation, TACZAmmoIndexDefinition>,
        rawBlockIndices: MutableMap<ResourceLocation, TACZBlockIndexDefinition>,
        rawBlockData: MutableMap<ResourceLocation, TACZBlockDataDefinition>,
        rawRecipes: MutableMap<ResourceLocation, TACZRecipeDefinition>,
        rawRecipeFilters: MutableMap<ResourceLocation, TACZRecipeFilterDefinition>,
        rawAttachmentTags: MutableMap<ResourceLocation, LinkedHashSet<String>>,
        rawAllowAttachmentTags: MutableMap<ResourceLocation, LinkedHashSet<String>>,
        rawGunDisplays: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawAmmoDisplays: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawAttachmentDisplays: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawBlockDisplays: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawTranslations: MutableMap<String, LinkedHashMap<String, String>>,
        rawDataScripts: MutableMap<ResourceLocation, String>,
        rawLootInjections: MutableList<TACZLootInjectionDefinition>,
        rawAttachmentVariantIndices: MutableMap<ResourceLocation, TACZAttachmentVariantIndexDefinition>,
        rawSlotAdapterIndices: MutableMap<ResourceLocation, TACZSlotAdapterIndexDefinition>,
        rawAttachmentVariantDisplays: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawSlotAdapterDisplays: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawAdsPresets: MutableMap<ResourceLocation, TACZDisplayDefinition>,
        rawParticleDefinitions: MutableList<ResourceLocation>,
        issues: MutableList<String>,
    ): Unit {
        val packMetaText = source.readText("gunpack.meta.json") ?: return
        val meta = runCatching { TACZJson.fromJson(packMetaText, TACZPackMeta::class.java) }.getOrElse { throwable ->
            issues += "Failed to read gunpack meta from ${candidate.name}: ${throwable.message}"
            return
        }
        if (meta.name.isBlank()) {
            issues += "Pack ${candidate.name} has empty namespace in gunpack.meta.json."
            return
        }
        if (!TACZPackDependencyChecker.allMatch(meta.dependencies)) {
            issues += "Pack ${candidate.name} skipped because dependency version check failed."
            return
        }

        val packInfoByNamespace = LinkedHashMap<String, TACZPackInfo>()
        source.listEntries().forEach { entryName ->
            try {
                when {
                    entryName == "gunpack.meta.json" -> Unit
                    GUNPACK_INFO_PATTERN.matcher(entryName).matches() -> {
                        val matcher = GUNPACK_INFO_PATTERN.matcher(entryName)
                        matcher.find()
                        val namespace = matcher.group(1)
                        val info = TACZJson.fromJson(requireNotNull(source.readText(entryName)), TACZPackInfo::class.java)
                        packInfoByNamespace[namespace] = info
                        rawPackInfos[namespace] = info
                    }
                    GUN_INDEX_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, GUN_INDEX_PATTERN)
                        val index = TACZJson.fromJson(requireNotNull(source.readText(entryName)), TACZGunIndexDefinition::class.java)
                        rawGunIndices[id] = index
                    }
                    GUN_DATA_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, GUN_DATA_PATTERN)
                        val jsonObject = TACZJson.parseObject(requireNotNull(source.readText(entryName)))
                        rawGunData[id] = parseGunData(jsonObject)
                    }
                    ATTACHMENT_INDEX_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, ATTACHMENT_INDEX_PATTERN)
                        val index = TACZJson.fromJson(requireNotNull(source.readText(entryName)), TACZAttachmentIndexDefinition::class.java)
                        rawAttachmentIndices[id] = index
                    }
                    ATTACHMENT_DATA_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, ATTACHMENT_DATA_PATTERN)
                        val rawText = requireNotNull(source.readText(entryName))
                        val jsonObject = TACZJson.parseObject(rawText)
                        rawAttachmentData[id] = TACZAttachmentDataDefinition(
                            raw = jsonObject,
                            weight = jsonObject.floatValue("weight"),
                            extendedMagLevel = jsonObject.intValue("extended_mag_level"),
                            modifiers = TACZAttachmentModifierRegistry.readModifiers(rawText, jsonObject),
                        )
                    }
                    AMMO_INDEX_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, AMMO_INDEX_PATTERN)
                        val index = TACZJson.fromJson(requireNotNull(source.readText(entryName)), TACZAmmoIndexDefinition::class.java)
                        rawAmmoIndices[id] = index.copy(stackSize = index.stackSize.coerceAtLeast(1))
                    }
                    BLOCK_INDEX_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, BLOCK_INDEX_PATTERN)
                        val index = TACZJson.fromJson(requireNotNull(source.readText(entryName)), TACZBlockIndexDefinition::class.java)
                        rawBlockIndices[id] = index
                    }
                    BLOCK_DATA_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, BLOCK_DATA_PATTERN)
                        rawBlockData[id] = parseBlockData(TACZJson.parseObject(requireNotNull(source.readText(entryName))))
                    }
                    RECIPE_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, RECIPE_PATTERN)
                        rawRecipes[id] = TACZRecipeDefinition(id, TACZJson.parseObject(requireNotNull(source.readText(entryName))))
                    }
                    RECIPE_FILTER_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, RECIPE_FILTER_PATTERN)
                        rawRecipeFilters[id] = TACZJson.fromJson(requireNotNull(source.readText(entryName)), TACZRecipeFilterDefinition::class.java)
                    }
                    ATTACHMENT_TAG_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, ATTACHMENT_TAG_PATTERN)
                        val values = parseTagEntries(requireNotNull(source.readText(entryName)))
                        val normalizedPath = id.path.removePrefix(ATTACHMENT_TAG_ROOT_PREFIX)
                        if (normalizedPath.startsWith(ALLOW_ATTACHMENT_PREFIX) && normalizedPath.length > ALLOW_ATTACHMENT_PREFIX.length) {
                            val gunId = ResourceLocation(id.namespace, normalizedPath.substring(ALLOW_ATTACHMENT_PREFIX.length))
                            mergeTagEntries(rawAllowAttachmentTags, gunId, values)
                        } else {
                            mergeTagEntries(rawAttachmentTags, ResourceLocation(id.namespace, normalizedPath), values)
                        }
                    }
                    GUN_DISPLAY_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, GUN_DISPLAY_PATTERN)
                        rawGunDisplays[id] = TACZDisplayDefinition(id, TACZJson.parseObject(requireNotNull(source.readText(entryName))))
                    }
                    AMMO_DISPLAY_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, AMMO_DISPLAY_PATTERN)
                        rawAmmoDisplays[id] = TACZDisplayDefinition(id, TACZJson.parseObject(requireNotNull(source.readText(entryName))))
                    }
                    ATTACHMENT_DISPLAY_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, ATTACHMENT_DISPLAY_PATTERN)
                        rawAttachmentDisplays[id] = TACZDisplayDefinition(id, TACZJson.parseObject(requireNotNull(source.readText(entryName))))
                    }
                    BLOCK_DISPLAY_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, BLOCK_DISPLAY_PATTERN)
                        rawBlockDisplays[id] = TACZDisplayDefinition(id, TACZJson.parseObject(requireNotNull(source.readText(entryName))))
                    }
                    LANG_PATTERN.matcher(entryName).matches() -> {
                        val matcher = LANG_PATTERN.matcher(entryName)
                        matcher.find()
                        val locale = normalizeLocaleName(matcher.group(2))
                        val extension = matcher.group(3)
                        val translations = parseTranslations(requireNotNull(source.readText(entryName)), extension)
                        if (translations.isNotEmpty()) {
                            rawTranslations.computeIfAbsent(locale) { LinkedHashMap() }.putAll(translations)
                        }
                    }
                    DATA_SCRIPT_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, DATA_SCRIPT_PATTERN)
                        val scriptSource = source.readText(entryName)
                        if (scriptSource != null) {
                            rawDataScripts[id] = scriptSource
                        }
                    }
                    LOOT_INJECTOR_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, LOOT_INJECTOR_PATTERN)
                        val parsed = parseLootInjection(
                            id,
                            TACZJson.parseObject(requireNotNull(source.readText(entryName))),
                            issues,
                        )
                        if (parsed != null) {
                            rawLootInjections += parsed
                        }
                    }
                    ATTACHMENT_VARIANT_INDEX_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, ATTACHMENT_VARIANT_INDEX_PATTERN)
                        val index = TACZJson.fromJson(requireNotNull(source.readText(entryName)), TACZAttachmentVariantIndexDefinition::class.java)
                        rawAttachmentVariantIndices[id] = index
                    }
                    SLOT_ADAPTER_INDEX_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, SLOT_ADAPTER_INDEX_PATTERN)
                        val index = TACZJson.fromJson(requireNotNull(source.readText(entryName)), TACZSlotAdapterIndexDefinition::class.java)
                        rawSlotAdapterIndices[id] = index
                    }
                    ATTACHMENT_VARIANT_DISPLAY_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, ATTACHMENT_VARIANT_DISPLAY_PATTERN)
                        rawAttachmentVariantDisplays[id] = TACZDisplayDefinition(id, TACZJson.parseObject(requireNotNull(source.readText(entryName))))
                    }
                    SLOT_ADAPTER_DISPLAY_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, SLOT_ADAPTER_DISPLAY_PATTERN)
                        rawSlotAdapterDisplays[id] = TACZDisplayDefinition(id, TACZJson.parseObject(requireNotNull(source.readText(entryName))))
                    }
                    ADS_PRESET_PATTERN.matcher(entryName).matches() -> {
                        val id = resourceIdFrom(entryName, ADS_PRESET_PATTERN)
                        rawAdsPresets[id] = TACZDisplayDefinition(id, TACZJson.parseObject(requireNotNull(source.readText(entryName))))
                    }
                    PARTICLE_DEFINITION_PATTERN.matcher(entryName).matches() -> {
                        val fileId = resourceIdFrom(entryName, PARTICLE_DEFINITION_PATTERN)
                        val root = TACZJson.parseObject(requireNotNull(source.readText(entryName)))
                        val identifier = root.getAsJsonObject("particle_effect")
                            ?.getAsJsonObject("description")
                            ?.get("identifier")?.takeIf { !it.isJsonNull }?.asString
                            ?.takeIf { it.isNotBlank() }
                        val particleId = identifier
                            ?.let { runCatching { ResourceLocation(it) }.getOrNull() } ?: fileId
                        rawParticleDefinitions += particleId
                    }
                }
            } catch (throwable: Throwable) {
                issues += "Failed to parse ${candidate.name}:$entryName (${throwable.message})"
            }
        }

        rawPacks[candidate.name] = TACZLoadedPack(meta = meta, sourceFile = candidate, infoByNamespace = packInfoByNamespace)
    }

    /**
     * 兼容层 ③ C13：解析 `tacz_loot_injectors/<id>.json`。
     *
     * 上游结构（`LootTableInjection`）：必须提供 `loot_table` 或 `loot_tables`，以及 `pools`。
     * 这里只做结构校验与索引；`LootPool` 的反序列化放到 [com.tacz.legacy.common.event.LootInjectionHandler]，
     * 因为需要 `LootTableManager` 的 Gson 上下文（含 LootEntry/LootFunction 的 type 适配器）。
     */
    private fun parseLootInjection(
        id: ResourceLocation,
        jsonObject: JsonObject,
        issues: MutableList<String>,
    ): TACZLootInjectionDefinition? {
        // 归一化逻辑抽到顶层纯函数 normalizeLootInjection，便于直接单测；
        // 这里只负责把结果转成快照条目并合并 issue。
        val normalized = normalizeLootInjection(id, jsonObject)
        issues += normalized.issues
        val pools = normalized.pools ?: return null
        if (normalized.lootTables.isEmpty()) {
            return null
        }
        return TACZLootInjectionDefinition(id = id, lootTables = normalized.lootTables, pools = pools)
    }

    private fun parseGunData(jsonObject: JsonObject): TACZGunDataDefinition = TACZGunDataDefinition(
        raw = jsonObject,
        ammoId = jsonObject.resourceLocation("ammo"),
        ammoAmount = jsonObject.intValue("ammo_amount"),
        extendedMagAmmoAmount = jsonObject.intArray("extended_mag_ammo_amount"),
        roundsPerMinute = jsonObject.intValue("rpm"),
        weight = jsonObject.floatValue("weight"),
        aimTime = jsonObject.floatValue("aim_time"),
        allowAttachmentTypes = jsonObject.stringArray("allow_attachment_types"),
    )

    private fun parseBlockData(jsonObject: JsonObject): TACZBlockDataDefinition {
        val tabs = jsonObject.getAsJsonArray("tabs")
            ?.mapNotNull { element -> runCatching { TACZJson.GSON.fromJson(element, TACZWorkbenchTabDefinition::class.java) }.getOrNull() }
            ?: emptyList()
        return TACZBlockDataDefinition(
            raw = jsonObject,
            filter = jsonObject.resourceLocation("filter") ?: ResourceLocation(TACZLegacy.MOD_ID, "default"),
            tabs = tabs,
        )
    }

    private fun parseTagEntries(json: String): List<String> {
        val element = TACZJson.parseElement(json)
        if (!element.isJsonArray) {
            return emptyList()
        }
        return element.asJsonArray.mapNotNull { entry ->
            runCatching { entry.asString.trim() }.getOrNull()?.takeIf(String::isNotBlank)
        }
    }

    private fun parseTranslations(json: String, extension: String): Map<String, String> {
        return if (extension.equals("json", ignoreCase = true)) {
            val objectNode = TACZJson.parseObject(json)
            val result = LinkedHashMap<String, String>()
            objectNode.entrySet().forEach { entry ->
                runCatching { entry.value.asString }.getOrNull()?.let { translated ->
                    result[entry.key] = translated
                }
            }
            result
        } else {
            parseLangFile(json)
        }
    }

    private fun parseLangFile(content: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        content.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                return@forEach
            }
            val separator = trimmed.indexOf('=')
            if (separator <= 0) {
                return@forEach
            }
            val key = trimmed.substring(0, separator).trim()
            val value = trimmed.substring(separator + 1).trim()
            if (key.isNotEmpty()) {
                result[key] = value
            }
        }
        return result
    }

    private fun mergeTagEntries(target: MutableMap<ResourceLocation, LinkedHashSet<String>>, id: ResourceLocation, values: List<String>): Unit {
        if (values.isEmpty()) {
            return
        }
        target.computeIfAbsent(id) { linkedSetOf() }.addAll(values)
    }

    private fun resourceIdFrom(entryName: String, pattern: Pattern): ResourceLocation {
        val matcher = pattern.matcher(entryName)
        require(matcher.find()) { "Path did not match expected pattern: $entryName" }
        return ResourceLocation(matcher.group(1), matcher.group(2))
    }

    private fun normalizeLocaleName(value: String): String = value.lowercase(Locale.ROOT).replace('-', '_')
}

internal object TACZAttachmentModifierRegistry {
    private val readers: LinkedHashMap<String, TACZModifierReader<*>> = linkedMapOf(
        "ads" to TACZNumericModifierReader(id = "ads", optionalField = "ads_addend"),
        "ammo_speed" to TACZNumericModifierReader(id = "ammo_speed"),
        "armor_ignore" to TACZNumericModifierReader(id = "armor_ignore"),
        "damage" to TACZNumericModifierReader(id = "damage"),
        "effective_range" to TACZNumericModifierReader(id = "effective_range"),
        "explosion" to TACZExplosionModifierReader,
        "head_shot" to TACZNumericModifierReader(id = "head_shot"),
        "ignite" to TACZIgniteModifierReader,
        "inaccuracy" to TACZInaccuracyModifierReader,
        "knockback" to TACZNumericModifierReader(id = "knockback"),
        "pierce" to TACZNumericModifierReader(id = "pierce"),
        "recoil" to TACZRecoilModifierReader,
        "recoil_push" to TACZRecoilPushModifierReader,
        "rpm" to TACZNumericModifierReader(id = "rpm"),
        "silence" to TACZSilenceModifierReader,
        "weight_modifier" to TACZNumericModifierReader(id = "weight_modifier", optionalField = "weight"),
        "movement_speed" to TACZMovementSpeedModifierReader,
    )

    internal fun readModifiers(rawJson: String, jsonObject: JsonObject): Map<String, JsonProperty<*>> {
        val result = LinkedHashMap<String, JsonProperty<*>>()
        readers.forEach { (id, reader) ->
            val property = reader.read(rawJson, jsonObject) ?: return@forEach
            property.initComponents()
            result[id] = property
        }
        return result
    }

    internal fun evalNumeric(modifiers: List<Modifier>, defaultValue: Double): Double = ModifierEvaluator.eval(modifiers, defaultValue)

    internal fun evalRecoil(
        modifiers: List<TACZRecoilModifierValue>,
        defaultPitch: Float,
        defaultYaw: Float,
    ): ParameterizedCachePair<Float, Float> {
        val pitch = modifiers.map(TACZRecoilModifierValue::pitch)
        val yaw = modifiers.map(TACZRecoilModifierValue::yaw)
        return ParameterizedCachePair.of(pitch, yaw, defaultPitch, defaultYaw)
    }

    internal fun evalIgnite(modifiers: List<TACZIgniteValue>, defaultValue: TACZIgniteValue): TACZIgniteValue {
        val igniteEntity = ModifierEvaluator.eval(listOf(defaultValue.igniteEntity) + modifiers.map(TACZIgniteValue::igniteEntity), false)
        val igniteBlock = ModifierEvaluator.eval(listOf(defaultValue.igniteBlock) + modifiers.map(TACZIgniteValue::igniteBlock), false)
        return TACZIgniteValue(igniteEntity = igniteEntity, igniteBlock = igniteBlock)
    }

    internal fun evalInaccuracy(
        modifiers: List<Map<String, Modifier>>,
        defaults: Map<String, Float>,
    ): Map<String, Float> {
        val result = LinkedHashMap<String, Float>()
        defaults.forEach { (key, defaultValue) ->
            val values = modifiers.mapNotNull { modifierMap -> modifierMap[key] ?: modifierMap["default"] }
            result[key] = ModifierEvaluator.eval(values, defaultValue.toDouble()).toFloat()
        }
        return result
    }

    internal fun registeredModifierIds(): Set<String> = readers.keys.toSet()
}

/**
 * 配件 modifier 接入守门审计。
 *
 * 仿 Next 分支"注册了就一定有人消费"的守门思路：
 * - 每个注册的 modifier key 必须在 [audit] 表中登记其消费状态，否则视为可能空转；
 * - 启动/重载时把 APPLIED / GUI_ONLY / UNCONSUMED 三档如实打到日志，
 *   让"注册了没人读"从人肉 grep 变成启动可见的告警，杜绝空转层悄悄蔓延。
 */
internal object TACZModifierAudit {
    internal enum class ConsumerStatus { APPLIED, GUI_ONLY, UNCONSUMED }

    internal data class AuditEntry(
        val status: ConsumerStatus,
        val consumer: String,
        val note: String,
    )

    private val audit: Map<String, AuditEntry> = linkedMapOf(
        "ads" to AuditEntry(ConsumerStatus.APPLIED, "LivingEntityAim.tick", "配件 ads eval 修正开镜时长"),
        "ammo_speed" to AuditEntry(ConsumerStatus.APPLIED, "LivingEntityShoot.performSingleFire", "配件 eval 覆盖基础弹速"),
        "armor_ignore" to AuditEntry(ConsumerStatus.APPLIED, "LegacyEntities.applyAttachmentModifiers", "配件 eval 覆盖穿甲比例"),
        "damage" to AuditEntry(ConsumerStatus.APPLIED, "LegacyEntities.applyAttachmentDamageModifier", "配件逐距离段 eval 伤害"),
        "effective_range" to AuditEntry(ConsumerStatus.APPLIED, "LegacyEntities.applyAttachmentEffectiveRange", "修正距离衰减曲线首段距离"),
        "explosion" to AuditEntry(ConsumerStatus.APPLIED, "LegacyEntities.applyAttachmentExplosion", "配件爆炸属性聚合"),
        "head_shot" to AuditEntry(ConsumerStatus.APPLIED, "LegacyEntities.applyAttachmentModifiers", "配件 eval 覆盖爆头倍率"),
        "ignite" to AuditEntry(ConsumerStatus.APPLIED, "LivingEntityShoot.performSingleFire", "配件点燃覆盖子弹 igniteEntity/igniteBlock"),
        "inaccuracy" to AuditEntry(ConsumerStatus.APPLIED, "TACZGunPropertyResolver.resolveInaccuracyProfile", "战斗精度"),
        "knockback" to AuditEntry(ConsumerStatus.UNCONSUMED, "-", "豁免：命中击退已整体移除（applyImpactKnockback 已删），无消费点"),
        "pierce" to AuditEntry(ConsumerStatus.APPLIED, "LegacyEntities.applyAttachmentModifiers", "配件 eval 覆盖穿透次数"),
        "movement_speed" to AuditEntry(ConsumerStatus.APPLIED, "LivingEntitySpeedModifier.updateSpeedModifier", "typed 三分量 base/aim/reload 叠加（MULTIPLY_TOTAL）"),
        "recoil" to AuditEntry(ConsumerStatus.APPLIED, "TACZGunPropertyResolver.resolveCameraRecoil", "后坐力"),
        "recoil_push" to AuditEntry(ConsumerStatus.APPLIED, "TACZRecoilPush.apply", "射击后坐力物理推进，四态强度按弹丸数叠加"),
        "rpm" to AuditEntry(ConsumerStatus.APPLIED, "LivingEntityShoot/TACZGunScriptAPI/LegacyClientShootCoordinator", "射速间隔 eval 配件 rpm modifier"),
        "silence" to AuditEntry(ConsumerStatus.APPLIED, "TACZGunSoundRouting.resolveNearbyFireSoundProfile", "typed 距离 Modifier + 消音音效开关"),
        "weight_modifier" to AuditEntry(ConsumerStatus.APPLIED, "LivingEntitySpeedModifier.updateSpeedModifier", "重量惩罚 eval（MULTIPLY_BASE）"),
    )

    internal fun logAudit() {
        val issues = mutableListOf<String>()
        val unconsumed = mutableListOf<String>()
        val guiOnly = mutableListOf<String>()
        TACZAttachmentModifierRegistry.registeredModifierIds().forEach { key ->
            val entry = audit[key]
            if (entry == null) {
                issues += "Modifier '$key' is registered but has NO audit entry (possibly unconsumed)."
            } else {
                when (entry.status) {
                    ConsumerStatus.UNCONSUMED -> unconsumed += key
                    ConsumerStatus.GUI_ONLY -> guiOnly += key
                    ConsumerStatus.APPLIED -> Unit
                }
            }
        }
        if (issues.isNotEmpty()) {
            TACZLegacy.logger.error("[ModifierAudit] Registered modifiers without audit entries: {}", issues)
        }
        if (unconsumed.isNotEmpty()) {
            TACZLegacy.logger.warn("[ModifierAudit] UNCONSUMED (registered but no consumer): {}", unconsumed)
        }
        if (guiOnly.isNotEmpty()) {
            TACZLegacy.logger.warn("[ModifierAudit] GUI_ONLY (preview only, not in combat): {}", guiOnly)
        }
        val applied = audit.values.count { it.status == ConsumerStatus.APPLIED }
        TACZLegacy.logger.info(
            "[ModifierAudit] {} modifier(s) APPLIED, {} GUI_ONLY, {} UNCONSUMED",
            applied, guiOnly.size, unconsumed.size,
        )
    }
}

private interface TACZModifierReader<T> {
    val id: String
    fun read(rawJson: String, jsonObject: JsonObject): JsonProperty<T>?
}

private class TACZNumericModifierReader(
    override val id: String,
    private val optionalField: String? = null,
) : TACZModifierReader<Modifier> {
    override fun read(rawJson: String, jsonObject: JsonObject): JsonProperty<Modifier>? {
        val modifier = when {
            jsonObject.has(id) -> TACZJson.GSON.fromJson(jsonObject.get(id), Modifier::class.java)
            !optionalField.isNullOrBlank() && jsonObject.has(optionalField) -> Modifier(addend = jsonObject.get(optionalField).asDouble)
            else -> null
        }
        return modifier?.let(::TACZSimpleJsonProperty)
    }
}

private object TACZRecoilModifierReader : TACZModifierReader<TACZRecoilModifierValue> {
    override val id: String = "recoil"

    override fun read(rawJson: String, jsonObject: JsonObject): JsonProperty<TACZRecoilModifierValue>? {
        val newValue = jsonObject.getAsJsonObject("recoil")?.let { recoilObject ->
            TACZRecoilModifierValue(
                pitch = recoilObject.get("pitch")?.let { TACZJson.GSON.fromJson(it, Modifier::class.java) } ?: Modifier(),
                yaw = recoilObject.get("yaw")?.let { TACZJson.GSON.fromJson(it, Modifier::class.java) } ?: Modifier(),
            )
        }
        if (newValue != null) {
            return TACZSimpleJsonProperty(newValue)
        }
        val oldValue = jsonObject.getAsJsonObject("recoil_modifier")?.let { recoilObject ->
            TACZRecoilModifierValue(
                pitch = Modifier(percent = recoilObject.floatValue("pitch").toDouble()),
                yaw = Modifier(percent = recoilObject.floatValue("yaw").toDouble()),
            )
        }
        return oldValue?.let(::TACZSimpleJsonProperty)
    }
}

private object TACZIgniteModifierReader : TACZModifierReader<TACZIgniteValue> {
    override val id: String = "ignite"

    override fun read(rawJson: String, jsonObject: JsonObject): JsonProperty<TACZIgniteValue>? {
        val element = jsonObject.get(id) ?: return null
        val value = when {
            element.isJsonPrimitive && element.asJsonPrimitive.isBoolean -> TACZIgniteValue(
                igniteEntity = element.asBoolean,
                igniteBlock = element.asBoolean,
            )
            else -> TACZJson.GSON.fromJson(element, TACZIgniteValue::class.java)
        }
        return TACZSimpleJsonProperty(value)
    }
}

/**
 * 兼容层 ③ C2-exp：配件 explosion 的 typed 值。
 *
 * radius / damage / delay 是 Modifier 四元组，缺省即中性值（等价上游的 `new Modifier()`）；
 * explode / knockback / destroy_block 是布尔，上游语义里它们**不以 explode 为条件**参与聚合。
 */
internal data class TACZExplosionModifierValue(
    val explode: Boolean = false,
    val radius: Modifier = Modifier(),
    val damage: Modifier = Modifier(),
    val knockback: Boolean = false,
    val destroyBlock: Boolean = false,
    val delay: Modifier = Modifier(),
)

private object TACZExplosionModifierReader : TACZModifierReader<TACZExplosionModifierValue> {
    override val id: String = "explosion"

    /**
     * 审计全局-1：explosion 过去用 [TACZRawJsonModifierReader] 把 JsonObject 原样带到结算侧，
     * 每发子弹对每个配件、每个 key 重新 `GSON.fromJson`（TypeAdapter 查找 + 反射 + 装箱），
     * 是射击热路径上唯一的反射点。这里与 recoil / ignite 同构，改成解析期一次成型。
     *
     * 审计 B1-8：格式错误（`radius` 写成裸数字、整个 `explosion` 写成数组）过去被结算侧的
     * `takeIf { isJsonObject }` 静默吞掉，不记 issue。上游靠反射适配器抛 JsonSyntaxException
     * 让该 modifier 可见地失败，所以这里也**直接抛出**，由 readModifiers 的 reader 级隔离记 issue。
     */
    override fun read(rawJson: String, jsonObject: JsonObject): JsonProperty<TACZExplosionModifierValue>? {
        val element = jsonObject.get(id) ?: return null
        val explosionObject = element.takeIf(JsonElement::isJsonObject)?.asJsonObject
            ?: throw JsonSyntaxException("'explosion' must be a JSON object, but is $element")

        fun modifier(key: String): Modifier {
            val value = explosionObject.get(key) ?: return Modifier()
            if (value.isJsonNull) return Modifier()
            return TACZJson.GSON.fromJson(value, Modifier::class.java) ?: Modifier()
        }

        fun boolean(key: String): Boolean =
            explosionObject.get(key)?.takeIf { !it.isJsonNull }?.asBoolean ?: false

        return TACZSimpleJsonProperty(
            TACZExplosionModifierValue(
                explode = boolean("explode"),
                radius = modifier("radius"),
                damage = modifier("damage"),
                knockback = boolean("knockback"),
                destroyBlock = boolean("destroy_block"),
                delay = modifier("delay"),
            ),
        )
    }
}

private object TACZInaccuracyModifierReader : TACZModifierReader<Map<String, Modifier>> {
    override val id: String = "inaccuracy"

    override fun read(rawJson: String, jsonObject: JsonObject): JsonProperty<Map<String, Modifier>>? {
        val defaultModifier = when {
            jsonObject.has("inaccuracy") -> TACZJson.GSON.fromJson(jsonObject.get("inaccuracy"), Modifier::class.java)
            jsonObject.has("inaccuracy_addend") -> Modifier(addend = jsonObject.get("inaccuracy_addend").asDouble)
            else -> null
        }
        val map = LinkedHashMap<String, Modifier>()
        if (defaultModifier != null) {
            map["default"] = defaultModifier
        }
        jsonObject.get("aim_inaccuracy")?.let { map["aim"] = TACZJson.GSON.fromJson(it, Modifier::class.java) }
        jsonObject.get("sneak_inaccuracy")?.let { map["sneak"] = TACZJson.GSON.fromJson(it, Modifier::class.java) }
        jsonObject.get("lie_inaccuracy")?.let { map["lie"] = TACZJson.GSON.fromJson(it, Modifier::class.java) }
        return if (map.isEmpty()) null else TACZSimpleJsonProperty(map)
    }
}

private object TACZRecoilPushModifierReader : TACZModifierReader<GunRecoilPushData> {
    override val id: String = "recoil_push"

    override fun read(rawJson: String, jsonObject: JsonObject): JsonProperty<GunRecoilPushData>? =
        jsonObject.getAsJsonObject(id)?.let { TACZSimpleJsonProperty(GunRecoilPushData.fromJson(it)) }
}

private object TACZSilenceModifierReader : TACZModifierReader<TACZSilenceModifierValue> {
    override val id: String = "silence"

    override fun read(rawJson: String, jsonObject: JsonObject): JsonProperty<TACZSilenceModifierValue>? {
        val silence = jsonObject.getAsJsonObject(id) ?: return null
        val distance = silence.get("distance")?.takeIf { !it.isJsonNull }
            ?.let { TACZJson.GSON.fromJson(it, Modifier::class.java) }
            ?: Modifier(addend = silence.get("distance_addend")?.takeIf { !it.isJsonNull }?.asDouble ?: 0.0)
        val useSilenceSound = silence.get("use_silence_sound")?.takeIf { !it.isJsonNull }?.asBoolean ?: false
        return TACZSimpleJsonProperty(TACZSilenceModifierValue(distance = distance, useSilenceSound = useSilenceSound))
    }
}

private object TACZMovementSpeedModifierReader : TACZModifierReader<TACZMovementSpeedModifierValue> {
    override val id: String = "movement_speed"

    override fun read(rawJson: String, jsonObject: JsonObject): JsonProperty<TACZMovementSpeedModifierValue>? {
        val speed = jsonObject.getAsJsonObject(id) ?: return null
        fun component(key: String): Float =
            speed.get(key)?.takeIf { it.isJsonPrimitive }?.asFloat ?: 0f
        return TACZSimpleJsonProperty(
            TACZMovementSpeedModifierValue(
                base = component("base"),
                aim = component("aim"),
                reload = component("reload"),
            ),
        )
    }
}

private class TACZSimpleJsonProperty<T>(value: T) : JsonProperty<T>(value) {
    override fun initComponents(): Unit = Unit
}

private object TACZPackDependencyChecker {
    private val versionCache: MutableMap<String, ModContainer?> = ConcurrentHashMap()

    fun allMatch(dependencies: Map<String, String>): Boolean {
        if (dependencies.isEmpty()) {
            return true
        }
        return dependencies.entries.all { (modId, versionRange) -> versionMatch(modId, versionRange) }
    }

    private fun versionMatch(modId: String, version: String): Boolean {
        val container = runCatching {
            versionCache.computeIfAbsent(modId) { Loader.instance().indexedModList[modId] }
        }.getOrNull() ?: return false
        val currentVersion = container.processedVersion
        return runCatching {
            val expected = VersionParser.parseVersionReference("$modId@$version")
            VersionParser.satisfies(expected, currentVersion)
        }.getOrDefault(false)
    }
}

private interface TACZPackSource : AutoCloseable {
    fun listEntries(): Sequence<String>
    fun readText(path: String): String?
    override fun close(): Unit = Unit
}

private class TACZDirectoryPackSource(private val root: File) : TACZPackSource {
    override fun listEntries(): Sequence<String> {
        if (!root.isDirectory) {
            return emptySequence()
        }
        val rootPath = root.toPath()
        val entries = mutableListOf<String>()
        Files.walk(rootPath).use { stream ->
            stream
                .filter(Files::isRegularFile)
                .forEach { path ->
                    entries += rootPath.relativize(path).toString().replace(File.separatorChar, '/')
                }
        }
        entries.sort()
        return entries.asSequence()
    }

    override fun readText(path: String): String? {
        val file = root.toPath().resolve(path)
        if (!Files.isRegularFile(file)) {
            return null
        }
        return Files.newBufferedReader(file, StandardCharsets.UTF_8).use { it.readText() }
    }
}

private class TACZZipPackSource(
    private val file: File,
    private val zipFile: ZipFile,
) : TACZPackSource {
    override fun listEntries(): Sequence<String> = try {
        Collections.list(zipFile.entries()).map { it.name }.sorted().asSequence()
    } catch (exception: IllegalArgumentException) {
        throw IllegalStateException("Failed to enumerate zip entries for ${file.name}", exception)
    }

    override fun readText(path: String): String? {
        try {
            val entry = zipFile.getEntry(path) ?: return null
            return zipFile.getInputStream(entry).bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        } catch (exception: IllegalArgumentException) {
            throw IllegalStateException("Failed to read zip entry $path from ${file.name}", exception)
        }
    }
}

internal object TACZJson {
    private val resourceLocationSerializer: JsonSerializer<ResourceLocation> = JsonSerializer { src, _, _ ->
        com.google.gson.JsonPrimitive(src.toString())
    }
    private val resourceLocationDeserializer: JsonDeserializer<ResourceLocation> = JsonDeserializer { json, _, _ ->
        ResourceLocation(json.asString)
    }

    val GSON: Gson = GsonBuilder()
        .registerTypeAdapter(ResourceLocation::class.java, resourceLocationSerializer)
        .registerTypeAdapter(ResourceLocation::class.java, resourceLocationDeserializer)
        .create()

    fun parseObject(json: String): JsonObject = parseElement(json).asJsonObject

    fun parseElement(json: String): JsonElement {
        val reader = JsonReader(StringReader(json))
        reader.isLenient = true
        return JsonParser().parse(reader)
    }

    fun <T> fromJson(json: String, clazz: Class<T>): T {
        val reader = JsonReader(StringReader(json))
        reader.isLenient = true
        return GSON.fromJson(reader, clazz)
    }
}

private fun JsonObject.resourceLocation(key: String): ResourceLocation? =
    get(key)?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }?.let(::ResourceLocation)

private fun JsonObject.intValue(key: String): Int = get(key)?.takeIf { !it.isJsonNull }?.asInt ?: 0

private fun JsonObject.floatValue(key: String): Float = get(key)?.takeIf { !it.isJsonNull }?.asFloat ?: 0.0f

private fun JsonObject.intArray(key: String): IntArray? =
    getAsJsonArray(key)?.map { it.asInt }?.toIntArray()

private fun JsonObject.stringArray(key: String): List<String> =
    getAsJsonArray(key)?.map { it.asString } ?: emptyList()

private fun JsonObject.getAsJsonObject(key: String): JsonObject? =
    get(key)?.takeIf { it.isJsonObject }?.asJsonObject

private const val ALLOW_ATTACHMENT_PREFIX: String = "allow_attachments/"
private const val ATTACHMENT_TAG_ROOT_PREFIX: String = "attachments/"
