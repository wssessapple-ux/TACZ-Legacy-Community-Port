package com.tacz.legacy.common.network.message.event

import com.tacz.legacy.client.gui.GunRefitScreen
import io.netty.buffer.ByteBuf
import net.minecraft.client.Minecraft
import net.minecraftforge.fml.common.network.simpleimpl.IMessage
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext
import net.minecraftforge.fml.relauncher.Side

/**
 * 服务端 → 客户端：改装界面该重算了（**载荷不含数据**，客户端用本地快照重算）。
 *
 * 兼容层 ③：顺带带回一个失败原因码。改装失败原本在服务端静默 return，玩家体验是
 * "拖上去没反应"；原因码供后续 UI 轮区分"操作不对"和"数据没同步到"。
 * 本轮地基：字段与链路就位，客户端 Handler 暂不消费提示文案。
 */
public class ServerMessageRefreshRefitScreen() : IMessage {

    public var reason: Int = REASON_NONE

    override fun fromBytes(buf: ByteBuf) {
        // 旧格式（空包）保持可读：没有剩余字节时按"成功"处理
        reason = if (buf.readableBytes() >= Int.SIZE_BYTES) buf.readInt() else REASON_NONE
    }

    override fun toBytes(buf: ByteBuf) {
        buf.writeInt(reason)
    }

    public class Handler : IMessageHandler<ServerMessageRefreshRefitScreen, IMessage?> {
        override fun onMessage(message: ServerMessageRefreshRefitScreen, ctx: MessageContext): IMessage? {
            if (ctx.side != Side.CLIENT) return null
            val mc = Minecraft.getMinecraft()
            mc.addScheduledTask {
                (mc.currentScreen as? GunRefitScreen)?.refreshFromServer()
            }
            return null
        }
    }

    public companion object {
        public const val REASON_NONE: Int = 0

        /** 槽位下标非法/两槽相同。 */
        public const val REASON_SLOT: Int = 1

        /** 枪或配件在槽位里查不到。 */
        public const val REASON_NOT_FOUND: Int = 2

        /** 类型不匹配：枪的允许清单不允许该配件/适配器不兼容当前附件。 */
        public const val REASON_INCOMPATIBLE: Int = 3

        /** 该枪的配件槽被锁定（hasAttachmentLock），服务端拒绝改装。 */
        public const val REASON_LOCKED: Int = 4
    }
}
