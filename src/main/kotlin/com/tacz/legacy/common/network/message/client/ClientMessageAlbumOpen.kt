package com.tacz.legacy.common.network.message.client

import com.tacz.legacy.common.album.BlueprintAlbumService
import com.tacz.legacy.common.network.TACZNetworkHandler
import com.tacz.legacy.common.network.message.event.ServerMessageAlbumSync
import io.netty.buffer.ByteBuf
import net.minecraft.entity.player.EntityPlayerMP
import net.minecraftforge.fml.common.network.simpleimpl.IMessage
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext

/**
 * C2S: 请求打开制式档案图鉴。
 *
 * 服务端先扫描背包登记现有图纸，再把该玩家收录集经 [ServerMessageAlbumSync] 回送客户端开屏。
 */
public class ClientMessageAlbumOpen : IMessage, IMessageHandler<ClientMessageAlbumOpen, IMessage?> {

    override fun fromBytes(buf: ByteBuf): Unit = Unit

    override fun toBytes(buf: ByteBuf): Unit = Unit

    override fun onMessage(message: ClientMessageAlbumOpen, ctx: MessageContext): IMessage? {
        val player: EntityPlayerMP = ctx.serverHandler.player
        player.serverWorld.addScheduledTask {
            BlueprintAlbumService.recordFromInventory(player)
            val entries = BlueprintAlbumService.entriesFor(player)
            TACZNetworkHandler.sendToPlayer(ServerMessageAlbumSync(entries), player)
        }
        return null
    }
}
