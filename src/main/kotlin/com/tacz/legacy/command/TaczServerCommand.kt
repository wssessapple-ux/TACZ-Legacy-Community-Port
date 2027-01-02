package com.tacz.legacy.command

import com.tacz.legacy.TACZLegacy
import com.tacz.legacy.common.config.LegacyConfigManager
import com.tacz.legacy.common.config.ServerToggleKey
import com.tacz.legacy.common.foundation.TaczDebugState
import com.tacz.legacy.common.item.GunTooltipPart
import com.tacz.legacy.common.resource.DefaultGunPackExporter
import com.tacz.legacy.common.resource.TACZGunPackRuntimeRegistry
import com.tacz.legacy.common.resource.TACZRemotePackStore
import com.tacz.legacy.common.resource.packKeyOf
import net.minecraft.command.CommandBase
import net.minecraft.command.CommandException
import net.minecraft.command.ICommandSender
import net.minecraft.entity.player.EntityPlayerMP
import net.minecraft.item.ItemStack
import net.minecraft.server.MinecraftServer
import net.minecraft.util.ResourceLocation
import net.minecraft.util.math.BlockPos
import net.minecraft.util.text.TextComponentString
import net.minecraft.util.text.TextComponentTranslation
import java.io.File
import java.util.Locale

internal object TaczServerCommand : CommandBase() {
    private val toggleNameMap: Map<String, ServerToggleKey> = mapOf(
        "default_table_limit" to ServerToggleKey.DEFAULT_TABLE_LIMIT,
        "server_shoot_network_check" to ServerToggleKey.SERVER_SHOOT_NETWORK_CHECK,
        "server_shoot_cooldown_check" to ServerToggleKey.SERVER_SHOOT_COOLDOWN_CHECK,
    )

    override fun getName(): String = "tacz"

    override fun getUsage(sender: ICommandSender): String =
        "/tacz reload | overwrite <true|false> | config <default_table_limit|server_shoot_network_check|server_shoot_cooldown_check> <true|false> | debug <true|false> | attachment_lock [player] <true|false> | dummy [player] <amount> | hide_tooltip_part [player] <mask> | pack <list|disable <name>|enable <name>|reload|issues>"

    override fun getRequiredPermissionLevel(): Int = 2

    private val helpKeys = listOf(
        "commands.tacz.help.help",
        "commands.tacz.help.reload",
        "commands.tacz.help.overwrite",
        "commands.tacz.help.config",
        "commands.tacz.help.debug",
        "commands.tacz.help.attachment_lock",
        "commands.tacz.help.dummy",
        "commands.tacz.help.hide_tooltip_part",
        "commands.tacz.help.pack",
    )

    private fun sendHelp(sender: ICommandSender) {
        sender.sendMessage(TextComponentTranslation("commands.tacz.help.title"))
        helpKeys.forEach { sender.sendMessage(TextComponentTranslation(it)) }
    }

    override fun execute(server: MinecraftServer, sender: ICommandSender, args: Array<String>) {
        val sub = args.getOrElse(0) { "" }.lowercase(Locale.ROOT)
        if (args.isEmpty() || sub == "help") {
            sendHelp(sender)
            return
        }

        when (sub) {
            "reload" -> handleReload(sender)
            "overwrite" -> handleOverwrite(sender, args)
            "config" -> handleConfig(sender, args)
            "debug" -> handleDebug(sender, args)
            "attachment_lock" -> handleAttachmentLock(server, sender, args)
            "dummy" -> handleDummyAmmo(server, sender, args)
            "hide_tooltip_part" -> handleHideTooltipPart(server, sender, args)
            "pack" -> handlePack(server, sender, args)
            else -> sendHelp(sender)
        }
    }

    override fun getTabCompletions(
        server: MinecraftServer,
        sender: ICommandSender,
        args: Array<String>,
        targetPos: BlockPos?
    ): MutableList<String> {
        if (args.isEmpty()) {
            return mutableListOf()
        }
        if (args.size == 1) {
            return getListOfStringsMatchingLastWord(
                args,
                listOf("help", "reload", "overwrite", "config", "debug", "attachment_lock", "dummy", "hide_tooltip_part", "pack")
            )
        }
        if (args.size == 2 && args[0].equals("pack", true)) {
            return getListOfStringsMatchingLastWord(args, listOf("list", "disable", "enable", "reload", "issues"))
        }
        if (args.size == 3 && args[0].equals("pack", true) &&
            (args[1].equals("disable", true) || args[1].equals("enable", true))
        ) {
            return getListOfStringsMatchingLastWord(args, collectPackKeys())
        }
        if (args.size == 2 && (args[0].equals("overwrite", true) || args[0].equals("debug", true))) {
            return getListOfStringsMatchingLastWord(args, listOf("true", "false"))
        }
        if (args.size == 2 && args[0].equals("config", true)) {
            return getListOfStringsMatchingLastWord(args, toggleNameMap.keys)
        }
        if (args.size == 3 && args[0].equals("config", true)) {
            return getListOfStringsMatchingLastWord(args, listOf("true", "false"))
        }
        if (args.size == 2 && (args[0].equals("attachment_lock", true) || args[0].equals("dummy", true) || args[0].equals("hide_tooltip_part", true))) {
            return getListOfStringsMatchingLastWord(args, server.onlinePlayerNames.toList())
        }
        if (args.size == 3 && args[0].equals("attachment_lock", true)) {
            return getListOfStringsMatchingLastWord(args, listOf("true", "false"))
        }
        return mutableListOf()
    }

    private fun handleReload(sender: ICommandSender): Unit {
        val startedAt = System.nanoTime()
        LegacyConfigManager.reloadAll()
        // reload 只在默认包缺失/残缺时才重装；已存在则刷新注册资源与快照，
        // 避免每次 reload 都整包解包并留一份全量备份（对齐 ensureInstalled 语义）。
        val exportResult = LegacyConfigManager.getGameDirectory()?.let(DefaultGunPackExporter::ensureInstalled)
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000.0
        sender.sendMessage(TextComponentTranslation("commands.tacz.reload.success", String.format(Locale.ROOT, "%.3f", elapsedMs)))
        if (exportResult?.skipped == true) {
            sender.sendMessage(TextComponentTranslation("commands.tacz.reload.overwrite_off"))
        }
        val snapshot = TACZGunPackRuntimeRegistry.getSnapshot()
        sender.sendMessage(
            TextComponentTranslation(
                "commands.tacz.pack.reload.summary", snapshot.packs.size, snapshot.issues.size,
            ),
        )
    }

    private fun handleOverwrite(sender: ICommandSender, args: Array<String>): Unit {
        if (args.size < 2) {
            sender.sendMessage(TextComponentString(getUsage(sender)))
            return
        }
        val enabled = parseBoolean(args[1])
        LegacyConfigManager.setOverwriteEnabled(enabled)
        sender.sendMessage(
            TextComponentTranslation(
                if (enabled) "commands.tacz.reload.overwrite_on" else "commands.tacz.reload.overwrite_off"
            )
        )
    }

    private fun handleConfig(sender: ICommandSender, args: Array<String>): Unit {
        if (args.size < 3) {
            sender.sendMessage(TextComponentString(getUsage(sender)))
            return
        }
        val key = toggleNameMap[args[1].lowercase(Locale.ROOT)]
        if (key == null) {
            sender.sendMessage(TextComponentString(getUsage(sender)))
            return
        }
        val enabled = parseBoolean(args[2])
        LegacyConfigManager.applyServerToggle(key, enabled)
        sender.sendMessage(TextComponentTranslation("${key.translationKey}.${if (enabled) "enabled" else "disabled"}"))
    }

    private fun handleDebug(sender: ICommandSender, args: Array<String>): Unit {
        if (args.size < 2) {
            sender.sendMessage(TextComponentString(getUsage(sender)))
            return
        }
        TaczDebugState.enabled = parseBoolean(args[1])
        sender.sendMessage(TextComponentString("[TACZ] debug ${if (TaczDebugState.enabled) "enabled" else "disabled"}."))
    }

    private fun handleAttachmentLock(server: MinecraftServer, sender: ICommandSender, args: Array<String>): Unit {
        val (player, valueIndex) = resolvePlayer(server, sender, args, defaultValueIndex = 1)
        if (args.size <= valueIndex) {
            sender.sendMessage(TextComponentString(getUsage(sender)))
            return
        }
        val locked = parseBoolean(args[valueIndex])
        withHeldGun(player, sender) { gunStack, gun ->
            gun.setAttachmentLock(gunStack, locked)
            sender.sendMessage(TextComponentString("[TACZ] set attachment lock=${locked} for ${player.name}."))
        }
    }

    private fun handleDummyAmmo(server: MinecraftServer, sender: ICommandSender, args: Array<String>): Unit {
        val (player, valueIndex) = resolvePlayer(server, sender, args, defaultValueIndex = 1)
        if (args.size <= valueIndex) {
            sender.sendMessage(TextComponentString(getUsage(sender)))
            return
        }
        val amount = parseInt(args[valueIndex], 0)
        withHeldGun(player, sender) { gunStack, gun ->
            gun.setDummyAmmoAmount(gunStack, amount)
            sender.sendMessage(TextComponentString("[TACZ] set dummy ammo=${amount} for ${player.name}."))
        }
    }

    private fun handleHideTooltipPart(server: MinecraftServer, sender: ICommandSender, args: Array<String>): Unit {
        val (player, valueIndex) = resolvePlayer(server, sender, args, defaultValueIndex = 1)
        if (args.size <= valueIndex) {
            sender.sendMessage(TextComponentString(getUsage(sender)))
            return
        }
        val mask = parseInt(args[valueIndex], 0)
        withHeldGun(player, sender) { gunStack, _ ->
            GunTooltipPart.setHideFlags(gunStack, mask)
            sender.sendMessage(TextComponentString("[TACZ] set tooltip mask=${mask} for ${player.name}."))
        }
    }

    private fun handlePack(server: MinecraftServer, sender: ICommandSender, args: Array<String>) {
        val sub = args.getOrElse(1) { "" }.lowercase(Locale.ROOT)
        when (sub) {
            "list" -> handlePackList(sender)
            "disable" -> handlePackSet(sender, args, true)
            "enable" -> handlePackSet(sender, args, false)
            "reload" -> handleReload(sender)
            "issues" -> handlePackIssues(sender)
            else -> sender.sendMessage(TextComponentString(getUsage(sender)))
        }
    }

    private fun collectPackKeys(): List<String> {
        val gameDir = LegacyConfigManager.getGameDirectory() ?: return emptyList()
        val packsRoot = File(gameDir, TACZLegacy.MOD_ID)
        val disk = packsRoot.listFiles()
            ?.filter { it.isDirectory || (it.isFile && it.name.lowercase(Locale.ROOT).endsWith(".zip")) }
            ?.map { packKeyOf(it.name) }
            .orEmpty()
        val loaded = TACZGunPackRuntimeRegistry.getSnapshot().packs.values.map { packKeyOf(it.sourceFile.name) }
        return (disk + loaded).distinct().sorted()
    }

    /** 单包内容计数（按 namespace 归组）。 */
    private data class PackCounts(
        val guns: Int,
        val attachments: Int,
        val ammos: Int,
        val ugc: Int,
    ) {
        companion object {
            val ZERO = PackCounts(0, 0, 0, 0)
        }
    }

    /** 把快照里的枪 / 配件 / 弹药 / UGC 按 ResourceLocation.namespace 归集计数。 */
    private fun countByNamespace(snapshot: com.tacz.legacy.common.resource.TACZRuntimeSnapshot): Map<String, PackCounts> {
        fun tally(vararg maps: Map<ResourceLocation, *>): MutableMap<String, Int> {
            val acc = mutableMapOf<String, Int>()
            maps.forEach { map -> map.keys.forEach { acc.merge(it.namespace, 1, Int::plus) } }
            return acc
        }

        val guns = tally(snapshot.guns)
        val attachments = tally(snapshot.attachments)
        val ammos = tally(snapshot.ammos)
        val ugc = tally(snapshot.melee, snapshot.throwables, snapshot.consumables)
        val namespaces = (guns.keys + attachments.keys + ammos.keys + ugc.keys).distinct()
        return namespaces.associateWith { ns ->
            PackCounts(guns[ns] ?: 0, attachments[ns] ?: 0, ammos[ns] ?: 0, ugc[ns] ?: 0)
        }
    }

    private fun handlePackList(sender: ICommandSender) {
        val gameDir = LegacyConfigManager.getGameDirectory() ?: run {
            sender.sendMessage(TextComponentTranslation("commands.tacz.pack.no_dir"))
            return
        }
        val packsRoot = File(gameDir, TACZLegacy.MOD_ID)
        val diskEntries = packsRoot.listFiles()
            ?.filter { it.isDirectory || (it.isFile && it.name.lowercase(Locale.ROOT).endsWith(".zip")) }
            .orEmpty()
        val diskByKey = diskEntries.groupBy { packKeyOf(it.name) }
        val snapshot = TACZGunPackRuntimeRegistry.getSnapshot()
        val loadedByKey = snapshot.packs.entries.associate { (name, pack) -> packKeyOf(name) to pack }
        val remoteKeys = TACZRemotePackStore.snapshot().keys.map { packKeyOf(it) }.toSet()
        val disabled = LegacyConfigManager.disabledPackKeys()
        val countsByNs = countByNamespace(snapshot)

        val allKeys = (diskByKey.keys + loadedByKey.keys + remoteKeys).distinct().sorted()
        val localCount = allKeys.count { it !in remoteKeys }
        val remoteCount = allKeys.size - localCount
        sender.sendMessage(
            TextComponentTranslation(
                "commands.tacz.pack.list.summary", allKeys.size, localCount, remoteCount, snapshot.issues.size,
            ),
        )

        for (key in allKeys) {
            val pack = loadedByKey[key]
            val diskNames = diskByKey[key]?.map { it.name }.orEmpty()
            val isRemote = key in remoteKeys && key !in diskByKey
            val info = pack?.infoByNamespace?.values?.firstOrNull()
            val display = info?.name ?: diskNames.firstOrNull() ?: key
            val version = info?.version ?: "-"
            val authors = info?.authors?.joinToString(", ")?.ifEmpty { "-" } ?: "-"
            val sourceText = if (isRemote) "remote" else "local"
            val stateText = when {
                key in disabled -> "§cdisabled"
                pack != null -> "§aenabled"
                else -> "§7unknown"
            }
            val counts = pack?.meta?.name?.let { countsByNs[it] } ?: PackCounts.ZERO
            val conflict = conflictTag(diskByKey[key], key in remoteKeys)
            val countText = String.format(
                Locale.ROOT, "guns:%d att:%d ammo:%d ugc:%d",
                counts.guns, counts.attachments, counts.ammos, counts.ugc,
            )
            val line = "§7- §f$key §7| $display §7| v$version §7| $authors §7| $sourceText §7| $stateText §7| $countText" +
                (conflict?.let { " §7| §e$it" } ?: "")
            sender.sendMessage(TextComponentString(line))
        }

        if (snapshot.issues.isNotEmpty()) {
            sender.sendMessage(TextComponentTranslation("commands.tacz.pack.issues.header", snapshot.issues.size))
            snapshot.issues.forEach { sender.sendMessage(TextComponentString("§7- §f$it")) }
        }
    }

    /** 重复目录/zip、本地被远程同名覆盖等冲突标签；无冲突返回 null。 */
    private fun conflictTag(diskEntries: List<File>?, remoteOverride: Boolean): String? {
        val tags = mutableListOf<String>()
        if (diskEntries != null && diskEntries.size > 1) tags += "duplicate"
        if (remoteOverride && !diskEntries.isNullOrEmpty()) tags += "remote-override"
        return if (tags.isEmpty()) null else tags.joinToString(", ")
    }

    private fun handlePackIssues(sender: ICommandSender) {
        val snapshot = TACZGunPackRuntimeRegistry.getSnapshot()
        if (snapshot.issues.isEmpty()) {
            sender.sendMessage(TextComponentTranslation("commands.tacz.pack.issues.empty"))
            return
        }
        sender.sendMessage(TextComponentTranslation("commands.tacz.pack.issues.header", snapshot.issues.size))
        snapshot.issues.forEach { sender.sendMessage(TextComponentString("§7- §f$it")) }
    }

    private fun handlePackSet(sender: ICommandSender, args: Array<String>, disabled: Boolean) {
        if (args.size < 3) {
            sender.sendMessage(TextComponentString(getUsage(sender)))
            return
        }
        val raw = args[2]
        val key = packKeyOf(raw)
        if (key !in collectPackKeys()) {
            sender.sendMessage(TextComponentTranslation("commands.tacz.pack.not_found", raw))
            return
        }
        LegacyConfigManager.setPackDisabled(raw, disabled)
        handleReload(sender)
        val feedback = if (disabled) "commands.tacz.pack.disabled" else "commands.tacz.pack.enabled"
        sender.sendMessage(TextComponentTranslation(feedback, key))
    }

    private fun resolvePlayer(
        server: MinecraftServer,
        sender: ICommandSender,
        args: Array<String>,
        defaultValueIndex: Int,
    ): Pair<EntityPlayerMP, Int> {
        if (args.size >= defaultValueIndex + 2) {
            return getPlayer(server, sender, args[1]) to (defaultValueIndex + 1)
        }
        val commandPlayer = sender.commandSenderEntity as? EntityPlayerMP
            ?: throw CommandException("commands.generic.player.unspecified")
        return commandPlayer to defaultValueIndex
    }

    private fun withHeldGun(
        player: EntityPlayerMP,
        sender: ICommandSender,
        operation: (ItemStack, com.tacz.legacy.api.item.IGun) -> Unit,
    ): Unit {
        val stack = player.heldItemMainhand
        val gun = com.tacz.legacy.api.item.IGun.getIGunOrNull(stack)
        if (stack.isEmpty || gun == null) {
            sender.sendMessage(TextComponentString("[TACZ] ${player.name} is not holding a TACZ gun."))
            return
        }
        operation(stack, gun)
    }
}
