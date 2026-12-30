package com.tacz.legacy.common.network.message.event

import com.tacz.legacy.client.particle.LegacyBulletClientEffects
import io.netty.buffer.ByteBuf
import net.minecraft.client.Minecraft
import net.minecraft.util.EnumFacing
import net.minecraft.util.ResourceLocation
import net.minecraft.util.math.BlockPos
import net.minecraftforge.fml.common.network.simpleimpl.IMessage
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext
import net.minecraftforge.fml.relauncher.Side

/**
 * 子弹击中方块时由服务端广播，客户端据此生成弹孔、方块碎屑粒子与击中音效。
 *
 * 追加段：ammoId / gunDisplayId（absent 标志位 + UTF8 字符串）与 incendiary，
 * 驱动命中表面特效配置化（hit_surface_particles / hit_block_particle_count / enable_bullet_hole）。
 * 同版本两端同布局；旧格式（无尾字节）在解码端兜底 null / false，不断连。
 */
public class ServerMessageBulletHitBlock() : IMessage {
    private var blockPos: BlockPos = BlockPos.ORIGIN
    private var sideIndex: Int = 0
    private var hitX: Double = 0.0
    private var hitY: Double = 0.0
    private var hitZ: Double = 0.0
    private var ammoId: String? = null
    private var gunDisplayId: String? = null
    private var incendiary: Boolean = false

    public constructor(
        blockPos: BlockPos,
        side: EnumFacing,
        hitX: Double,
        hitY: Double,
        hitZ: Double,
        ammoId: ResourceLocation?,
        gunDisplayId: ResourceLocation?,
        incendiary: Boolean,
    ) : this() {
        this.blockPos = blockPos
        this.sideIndex = side.index
        this.hitX = hitX
        this.hitY = hitY
        this.hitZ = hitZ
        this.ammoId = ammoId?.toString()
        this.gunDisplayId = gunDisplayId?.toString()
        this.incendiary = incendiary
    }

    override fun fromBytes(buf: ByteBuf) {
        // 基础消息体固定 33 字节：long(8) + byte(1) + double(8)*3。解码前校验长度，拒绝畸形消息。
        require(buf.readableBytes() >= 33) { "ServerMessageBulletHitBlock 消息体长度不足: ${buf.readableBytes()}" }
        blockPos = BlockPos.fromLong(buf.readLong())
        sideIndex = buf.readByte().toInt()
        require(sideIndex in 0..5) { "ServerMessageBulletHitBlock 非法面索引: $sideIndex" }
        hitX = buf.readDouble()
        hitY = buf.readDouble()
        hitZ = buf.readDouble()
        require(hitX.isFinite() && hitY.isFinite() && hitZ.isFinite()) { "命中坐标非有限值" }
        // 追加段：absent 标志位 + UTF8 字符串 + incendiary。
        // 旧格式（pre-追加段服务端）只有 33 字节基础体，FML 解码不查尾字节——
        // 无守卫时新客户端读旧包会在 readBoolean 越界断连；缺尾字节时兜底 null / false。
        if (buf.isReadable) {
            ammoId = if (buf.readBoolean()) net.minecraftforge.fml.common.network.ByteBufUtils.readUTF8String(buf) else null
            gunDisplayId = if (buf.readBoolean()) net.minecraftforge.fml.common.network.ByteBufUtils.readUTF8String(buf) else null
            incendiary = buf.readBoolean()
        }
    }

    override fun toBytes(buf: ByteBuf) {
        buf.writeLong(blockPos.toLong())
        buf.writeByte(sideIndex)
        buf.writeDouble(hitX)
        buf.writeDouble(hitY)
        buf.writeDouble(hitZ)
        val ammo = ammoId
        buf.writeBoolean(ammo != null)
        if (ammo != null) net.minecraftforge.fml.common.network.ByteBufUtils.writeUTF8String(buf, ammo)
        val display = gunDisplayId
        buf.writeBoolean(display != null)
        if (display != null) net.minecraftforge.fml.common.network.ByteBufUtils.writeUTF8String(buf, display)
        buf.writeBoolean(incendiary)
    }

    private fun parseId(text: String?): ResourceLocation? {
        if (text.isNullOrEmpty()) return null
        return try {
            ResourceLocation(text)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    public class Handler : IMessageHandler<ServerMessageBulletHitBlock, IMessage?> {
        override fun onMessage(message: ServerMessageBulletHitBlock, ctx: MessageContext): IMessage? {
            if (ctx.side != Side.CLIENT) return null
            Minecraft.getMinecraft().addScheduledTask {
                LegacyBulletClientEffects.onBulletHitBlock(
                    message.blockPos,
                    EnumFacing.byIndex(message.sideIndex),
                    message.hitX,
                    message.hitY,
                    message.hitZ,
                    message.parseId(message.ammoId),
                    message.parseId(message.gunDisplayId),
                    message.incendiary,
                )
            }
            return null
        }
    }
}
