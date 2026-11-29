package com.tacz.legacy.common.album

import net.minecraft.nbt.NBTTagCompound
import net.minecraft.nbt.NBTTagList
import net.minecraft.world.storage.WorldSavedData
import java.util.UUID

/**
 * 制式档案收录进度（服务端权威，跨会话持久化）。
 *
 * 按玩家 UUID 记录已收录的图纸：目标资源 id → 档位（基础 / 高阶）。
 * 挂在主世界 [WorldSavedData] 上，跨维度、重进存档均保留。
 */
internal class BlueprintAlbumData : WorldSavedData(NAME) {

    /** 玩家 UUID → (图纸目标 id → 档位) */
    private val entries: MutableMap<UUID, MutableMap<String, String>> = mutableMapOf()

    /** 登记一张图纸；同一目标已收录时以新档位覆盖。 */
    fun record(playerId: UUID, target: String, tier: String) {
        val byTarget = entries.getOrPut(playerId) { mutableMapOf() }
        byTarget[target] = tier
        markDirty()
    }

    /** 读取某玩家已收录的全部图纸（只读副本）。 */
    fun entriesFor(playerId: UUID): Map<String, String> =
        entries[playerId]?.toMap().orEmpty()

    override fun readFromNBT(nbt: NBTTagCompound) {
        entries.clear()
        val players = nbt.getTagList(KEY_PLAYERS, NBT_TYPE_COMPOUND)
        for (i in 0 until players.tagCount()) {
            val playerTag = players.getCompoundTagAt(i)
            val uuid = runCatching { UUID.fromString(playerTag.getString(KEY_UUID)) }.getOrNull() ?: continue
            val targets = playerTag.getCompoundTag(KEY_TARGETS)
            val map = mutableMapOf<String, String>()
            targets.keySet.forEach { key -> map[key] = targets.getString(key) }
            entries[uuid] = map
        }
    }

    override fun writeToNBT(compound: NBTTagCompound): NBTTagCompound {
        val list = NBTTagList()
        for ((uuid, targets) in entries) {
            val playerTag = NBTTagCompound()
            playerTag.setString(KEY_UUID, uuid.toString())
            val targetTag = NBTTagCompound()
            targets.forEach { (target, tier) -> targetTag.setString(target, tier) }
            playerTag.setTag(KEY_TARGETS, targetTag)
            list.appendTag(playerTag)
        }
        compound.setTag(KEY_PLAYERS, list)
        return compound
    }

    companion object {
        const val NAME: String = "tacz_blueprint_album"
        private const val KEY_PLAYERS = "Players"
        private const val KEY_UUID = "UUID"
        private const val KEY_TARGETS = "Targets"
        private const val NBT_TYPE_COMPOUND = 10
    }
}
