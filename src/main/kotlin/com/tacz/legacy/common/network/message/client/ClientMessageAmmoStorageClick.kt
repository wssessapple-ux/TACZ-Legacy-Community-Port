package com.tacz.legacy.common.network.message.client

import com.tacz.legacy.common.inventory.AmmoStorageContainer
import com.tacz.legacy.common.inventory.LegacyAmmoStorageAction
import io.netty.buffer.ByteBuf
import net.minecraft.entity.player.EntityPlayerMP
import net.minecraft.network.PacketBuffer
import net.minecraftforge.fml.common.network.simpleimpl.IMessage
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext

/**
 * 弹药库虚拟条目点击上行（上游 ClientMessageAmmoStorageClick 的 1.12.2 等价）。
 * 这是虚拟条目交互，不是原版库存槽点击。
 */
public class ClientMessageAmmoStorageClick(
    private var containerId: Int,
    private var entryId: Int,
    private var action: LegacyAmmoStorageAction,
) : IMessage, IMessageHandler<ClientMessageAmmoStorageClick, IMessage?> {

    public constructor() : this(0, -1, LegacyAmmoStorageAction.PICKUP)

    override fun toBytes(buf: ByteBuf) {
        val packet = PacketBuffer(buf)
        packet.writeVarInt(containerId)
        packet.writeVarInt(entryId)
        packet.writeByte(action.ordinal)
    }

    override fun fromBytes(buf: ByteBuf) {
        val packet = PacketBuffer(buf)
        containerId = packet.readVarInt()
        entryId = packet.readVarInt()
        action = LegacyAmmoStorageAction.byIndex(packet.readByte().toInt()) ?: return
    }

    override fun onMessage(
        message: ClientMessageAmmoStorageClick,
        ctx: MessageContext,
    ): IMessage? {
        val player: EntityPlayerMP = ctx.serverHandler.player
        player.serverWorld.addScheduledTask {
            val open = player.openContainer
            if (open is AmmoStorageContainer && open.windowId == message.containerId) {
                open.handleInteraction(player, message.entryId, message.action)
            }
        }
        return null
    }
}
