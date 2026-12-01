package com.tacz.legacy.common.network.message.event

import com.tacz.legacy.client.particle.LegacyBulletClientEffects
import io.netty.buffer.ByteBuf
import net.minecraft.client.Minecraft
import net.minecraft.util.EnumFacing
import net.minecraft.util.math.BlockPos
import net.minecraftforge.fml.common.network.simpleimpl.IMessage
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext

/**
 * 子弹击中方块时由服务端广播，客户端据此生成弹孔、方块碎屑与击中音效。
 *
 * 同版本两端同布局：long 坐标 + byte 面索引 + 三个 double 命中点 + boolean 燃烧弹。
 * 非法面索引与畸形长度在解码端拒绝。
 */
public class ServerMessageBulletHitBlock() : IMessage {
    private var blockPos: BlockPos = BlockPos.ORIGIN
    private var sideIndex: Int = 0
    private var hitX: Double = 0.0
    private var hitY: Double = 0.0
    private var hitZ: Double = 0.0
    private var incendiary: Boolean = false

    public constructor(
        blockPos: BlockPos,
        side: EnumFacing,
        hitX: Double,
        hitY: Double,
        hitZ: Double,
        incendiary: Boolean,
    ) : this() {
        this.blockPos = blockPos
        this.sideIndex = side.index
        this.hitX = hitX
        this.hitY = hitY
        this.hitZ = hitZ
        this.incendiary = incendiary
    }

    override fun fromBytes(buf: ByteBuf) {
        require(buf.readableBytes() >= 28) { "ServerMessageBulletHitBlock 消息体长度不足: ${buf.readableBytes()}" }
        blockPos = BlockPos.fromLong(buf.readLong())
        sideIndex = buf.readByte().toInt()
        require(sideIndex in 0..5) { "ServerMessageBulletHitBlock 非法面索引: $sideIndex" }
        hitX = buf.readDouble()
        hitY = buf.readDouble()
        hitZ = buf.readDouble()
        require(hitX.isFinite() && hitY.isFinite() && hitZ.isFinite()) { "命中坐标非有限值" }
        incendiary = buf.readBoolean()
    }

    override fun toBytes(buf: ByteBuf) {
        buf.writeLong(blockPos.toLong())
        buf.writeByte(sideIndex)
        buf.writeDouble(hitX)
        buf.writeDouble(hitY)
        buf.writeDouble(hitZ)
        buf.writeBoolean(incendiary)
    }

    public class Handler : IMessageHandler<ServerMessageBulletHitBlock, IMessage?> {
        override fun onMessage(message: ServerMessageBulletHitBlock, ctx: MessageContext): IMessage? {
            Minecraft.getMinecraft().addScheduledTask {
                LegacyBulletClientEffects.onBulletHitBlock(
                    message.blockPos,
                    EnumFacing.byIndex(message.sideIndex),
                    message.hitX,
                    message.hitY,
                    message.hitZ,
                    message.incendiary,
                )
            }
            return null
        }
    }
}
