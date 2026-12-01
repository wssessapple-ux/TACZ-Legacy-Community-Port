package com.tacz.legacy.common.network.message.client

import com.tacz.legacy.TACZLegacy
import com.tacz.legacy.common.network.TACZNetworkHandler
import io.netty.buffer.ByteBuf
import net.minecraft.util.text.TextComponentString
import net.minecraftforge.fml.common.network.ByteBufUtils
import net.minecraftforge.fml.common.network.simpleimpl.IMessage
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext

/**
 * C2S：网络协议版本协商的客户端回执。由 [ServerMessageProtocolVersion] 客户端匹配后回发，
 * 服务端反向校验：不匹配踢出并提示。
 */
public class ClientMessageProtocolVersion() : IMessage, IMessageHandler<ClientMessageProtocolVersion, IMessage?> {

    public var version: String = TACZNetworkHandler.PROTOCOL_VERSION

    public override fun fromBytes(buf: ByteBuf) {
        version = ByteBufUtils.readUTF8String(buf)
    }

    public override fun toBytes(buf: ByteBuf) {
        ByteBufUtils.writeUTF8String(buf, version)
    }

    public override fun onMessage(message: ClientMessageProtocolVersion, ctx: MessageContext): IMessage? {
        val player = ctx.serverHandler.player
        val expected = TACZNetworkHandler.PROTOCOL_VERSION
        if (message.version != expected) {
            TACZLegacy.logger.warn(
                "[Network] Client protocol version mismatch: client={}, server={}; kicking {}.",
                message.version, expected, player.name,
            )
            player.connection.disconnect(
                TextComponentString(
                    "[TaCZ-Legacy] 枪包同步协议不匹配：客户端 " + message.version +
                        "，服务器 " + expected + "。请安装相同版本的 TaCZ-Legacy。",
                ),
            )
        }
        return null
    }
}
