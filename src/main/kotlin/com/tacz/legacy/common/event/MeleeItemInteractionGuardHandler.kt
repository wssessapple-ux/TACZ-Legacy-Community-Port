package com.tacz.legacy.common.event

import com.tacz.legacy.common.item.equipment.MeleeItem
import net.minecraft.entity.player.EntityPlayer
import net.minecraftforge.event.entity.player.AttackEntityEvent
import net.minecraftforge.event.entity.player.PlayerInteractEvent
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent

/**
 * UGC 近战武器的原版交互兜底拦截。
 *
 * 手持 [MeleeItem] 时，原版的破坏方块 / 攻击实体 / 使用物品 / 右键方块 / 右键实体一律取消，
 * 避免近战挥砍被原版空手攻击、挖方块或物品使用流程重复触发；真正的挥砍由 C2S 报文走服务端权威链路。
 */
internal object MeleeItemInteractionGuardHandler {

    private fun isMelee(player: EntityPlayer?): Boolean =
        player != null && player.heldItemMainhand.item is MeleeItem

    @SubscribeEvent
    fun onLeftClickBlock(event: PlayerInteractEvent.LeftClickBlock) {
        if (isMelee(event.entityPlayer)) event.isCanceled = true
    }

    @SubscribeEvent
    fun onAttackEntity(event: AttackEntityEvent) {
        if (isMelee(event.entityPlayer)) event.isCanceled = true
    }

    @SubscribeEvent
    fun onRightClickItem(event: PlayerInteractEvent.RightClickItem) {
        if (isMelee(event.entityPlayer)) event.isCanceled = true
    }

    @SubscribeEvent
    fun onRightClickBlock(event: PlayerInteractEvent.RightClickBlock) {
        if (isMelee(event.entityPlayer)) event.isCanceled = true
    }

    @SubscribeEvent
    fun onEntityInteract(event: PlayerInteractEvent.EntityInteract) {
        if (isMelee(event.entityPlayer)) event.isCanceled = true
    }
}
