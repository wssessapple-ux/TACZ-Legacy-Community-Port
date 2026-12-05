package com.tacz.legacy.common.network.message.client

import com.tacz.legacy.api.item.IGun
import com.tacz.legacy.api.item.attachment.AttachmentType
import com.tacz.legacy.common.advancement.GunRefitTrigger
import com.tacz.legacy.common.application.refit.LegacyGunRefitRuntime
import com.tacz.legacy.common.network.TACZNetworkHandler
import com.tacz.legacy.common.network.message.event.ServerMessageRefreshRefitScreen
import io.netty.buffer.ByteBuf
import net.minecraft.entity.player.EntityPlayerMP
import net.minecraftforge.fml.common.network.simpleimpl.IMessage
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext
import net.minecraftforge.items.ItemHandlerHelper

public class ClientMessageRefitGun() : IMessage, IMessageHandler<ClientMessageRefitGun, IMessage?> {
    private var attachmentSlotIndex: Int = -1
    private var gunSlotIndex: Int = -1
    private var attachmentType: AttachmentType = AttachmentType.NONE

    public constructor(attachmentSlotIndex: Int, gunSlotIndex: Int, attachmentType: AttachmentType) : this() {
        this.attachmentSlotIndex = attachmentSlotIndex
        this.gunSlotIndex = gunSlotIndex
        this.attachmentType = attachmentType
    }

    override fun fromBytes(buf: ByteBuf) {
        attachmentSlotIndex = buf.readInt()
        gunSlotIndex = buf.readInt()
        attachmentType = AttachmentType.values().getOrElse(buf.readInt()) { AttachmentType.NONE }
    }

    override fun toBytes(buf: ByteBuf) {
        buf.writeInt(attachmentSlotIndex)
        buf.writeInt(gunSlotIndex)
        buf.writeInt(attachmentType.ordinal)
    }

    override fun onMessage(message: ClientMessageRefitGun, ctx: MessageContext): IMessage? {
        val player: EntityPlayerMP = ctx.serverHandler.player
        player.serverWorld.addScheduledTask {
            if (message.attachmentSlotIndex !in 0 until player.inventory.sizeInventory) {
                return@addScheduledTask
            }
            if (message.gunSlotIndex !in 0 until player.inventory.sizeInventory) {
                return@addScheduledTask
            }
            // 枪槽与配件槽不能是同一格；枪槽必须确为枪械。
            if (message.gunSlotIndex == message.attachmentSlotIndex) {
                return@addScheduledTask
            }
            val gunStack = player.inventory.getStackInSlot(message.gunSlotIndex)
            if (IGun.getIGunOrNull(gunStack) == null) {
                return@addScheduledTask
            }
            val attachmentStack = player.inventory.getStackInSlot(message.attachmentSlotIndex)
            val swapResult = LegacyGunRefitRuntime.swapAttachment(gunStack, attachmentStack, message.attachmentType) ?: return@addScheduledTask
            player.inventory.setInventorySlotContents(message.attachmentSlotIndex, swapResult.previousAttachment)
            if (swapResult.requiresAmmoRefund) {
                LegacyGunRefitRuntime.refundLoadedAmmo(gunStack, player.capabilities.isCreativeMode).refundStacks.forEach { stack ->
                    ItemHandlerHelper.giveItemToPlayer(player, stack)
                }
            }
            player.inventory.markDirty()
            player.inventoryContainer.detectAndSendChanges()
            // S7（§9.3）：进度 tacz:gun_refit——完成一次配件改装（保存成功）时触发。
            GunRefitTrigger.get().trigger(player)
            TACZNetworkHandler.sendToPlayer(ServerMessageRefreshRefitScreen(), player)
        }
        return null
    }
}
