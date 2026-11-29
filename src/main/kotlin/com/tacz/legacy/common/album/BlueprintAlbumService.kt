package com.tacz.legacy.common.album

import com.tacz.legacy.common.item.BlueprintItem
import net.minecraft.entity.player.EntityPlayer
import net.minecraft.world.World
import java.util.UUID

/**
 * 制式档案收录服务：登记背包内图纸、读取收录集。
 * 持久化数据挂主世界 [BlueprintAlbumData]，服务端权威。
 */
internal object BlueprintAlbumService {

    /** 取（必要时新建）主世界持久化档案数据。 */
    private fun data(player: EntityPlayer): BlueprintAlbumData {
        val storageWorld: World = player.server?.getEntityWorld() ?: player.world
        val existing = storageWorld.loadData(BlueprintAlbumData::class.java, BlueprintAlbumData.NAME)
        if (existing is BlueprintAlbumData) return existing
        val fresh = BlueprintAlbumData()
        storageWorld.setData(BlueprintAlbumData.NAME, fresh)
        return fresh
    }

    /** 扫描玩家主背包，把图纸指向的枪型 / 档位登记进档案。 */
    fun recordFromInventory(player: EntityPlayer) {
        val storage = data(player)
        for (stack in player.inventory.mainInventory) {
            if (stack.isEmpty) continue
            if (stack.item !is BlueprintItem) continue
            val target = BlueprintItem.getTarget(stack) ?: continue
            storage.record(player.uniqueID, target.toString(), BlueprintItem.getTier(stack))
        }
    }

    /** 读取某玩家已收录的图纸集：目标 id → 档位。 */
    fun entriesFor(player: EntityPlayer): Map<String, String> =
        data(player).entriesFor(player.uniqueID)
}
