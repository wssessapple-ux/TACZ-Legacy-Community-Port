package com.tacz.legacy.common.network.message.event

import com.tacz.legacy.client.album.AlbumClientState
import com.tacz.legacy.client.gui.BlueprintAlbumScreen
import io.netty.buffer.ByteBuf
import net.minecraft.client.Minecraft
import net.minecraftforge.fml.common.network.ByteBufUtils
import net.minecraftforge.fml.common.network.simpleimpl.IMessage
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext

/**
 * S2C: 回送玩家已收录图纸集（目标 id → 档位），客户端据此打开制式档案图鉴。
 */
public class ServerMessageAlbumSync : IMessage {

    private val entries: MutableMap<String, String> = mutableMapOf()

    public constructor()

    public constructor(entries: Map<String, String>) {
        this.entries.putAll(entries)
    }

    override fun fromBytes(buf: ByteBuf): Unit {
        entries.clear()
        val count = buf.readInt()
        repeat(count) {
            val target = ByteBufUtils.readUTF8String(buf)
            val tier = ByteBufUtils.readUTF8String(buf)
            entries[target] = tier
        }
    }

    override fun toBytes(buf: ByteBuf): Unit {
        buf.writeInt(entries.size)
        entries.forEach { (target, tier) ->
            ByteBufUtils.writeUTF8String(buf, target)
            ByteBufUtils.writeUTF8String(buf, tier)
        }
    }

    public fun recordedEntries(): Map<String, String> = entries.toMap()

    public class Handler : IMessageHandler<ServerMessageAlbumSync, IMessage?> {
        override fun onMessage(message: ServerMessageAlbumSync, ctx: MessageContext): IMessage? {
            val mc = Minecraft.getMinecraft()
            mc.addScheduledTask {
                AlbumClientState.entries = message.recordedEntries()
                mc.displayGuiScreen(BlueprintAlbumScreen())
            }
            return null
        }
    }
}
