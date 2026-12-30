package com.tacz.legacy.common.network.message.event

import com.tacz.legacy.TACZLegacy
import com.tacz.legacy.common.network.TACZNetworkHandler
import com.tacz.legacy.common.network.message.client.ClientMessageProtocolVersion
import io.netty.buffer.ByteBuf
import net.minecraft.client.Minecraft
import net.minecraft.util.text.TextComponentString
import net.minecraftforge.fml.common.network.ByteBufUtils
import net.minecraftforge.fml.common.network.simpleimpl.IMessage
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext
import net.minecraftforge.fml.relauncher.Side

/**
 * S2C：网络协议版本协商。1.12.2 SimpleNetworkWrapper 无内建通道协商，用登录期双向校验等价：
 * 服务端登录、一切数据同步之前下发；客户端不匹配主动断开，匹配则回发回执让服务端反向校验。
 */
public class ServerMessageProtocolVersion() : IMessage {

    public var version: String = TACZNetworkHandler.PROTOCOL_VERSION

    public override fun fromBytes(buf: ByteBuf) {
        version = ByteBufUtils.readUTF8String(buf)
    }

    public override fun toBytes(buf: ByteBuf) {
        ByteBufUtils.writeUTF8String(buf, version)
    }

    public class Handler : IMessageHandler<ServerMessageProtocolVersion, IMessage?> {
        public override fun onMessage(message: ServerMessageProtocolVersion, ctx: MessageContext): IMessage? {
            if (ctx.side != Side.CLIENT) return null
            // 纯字符串比较，不能调度到客户端主线程再 closeChannel（会与 netty 队列锁 AB 死锁）。
            val expected = TACZNetworkHandler.PROTOCOL_VERSION
            if (message.version != expected) {
                TACZLegacy.logger.warn(
                    "[Network] Server protocol version mismatch: server={}, client={}; disconnecting.",
                    message.version, expected,
                )
                Minecraft.getMinecraft().connection?.networkManager?.closeChannel(
                    TextComponentString(
                        "[TaCZ-Legacy] 枪包同步协议不匹配：服务器 " + message.version +
                            "，本机 " + expected + "。请安装相同版本的 TaCZ-Legacy。",
                    ),
                )
                return null
            }
            TACZNetworkHandler.sendToServer(ClientMessageProtocolVersion())
            return null
        }
    }
}
