package com.tacz.legacy.common.network.message.event

import io.netty.buffer.ByteBuf
import net.minecraft.client.Minecraft
import net.minecraft.entity.EntityLivingBase
import net.minecraft.util.EnumHand
import net.minecraftforge.fml.common.network.ByteBufUtils
import net.minecraftforge.fml.common.network.simpleimpl.IMessage
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext
import net.minecraftforge.fml.relauncher.Side

/**
 * S2C: 广播 UGC 投掷物使用状态，供其他客户端回放捏雷/抛出动作。
 *
 * [state]：0 = 进入使用（捏雷），1 = 松手抛出，2 = 中断（切换/死亡）。
 * [indexId] 投掷物快照索引资源 id。
 */
public class ServerMessageThrowableState() : IMessage {

    private var playerId: Int = 0
    private var indexId: String = ""
    private var state: Byte = 0

    public constructor(playerId: Int, indexId: String, state: Byte) : this() {
        this.playerId = playerId
        this.indexId = indexId
        this.state = state
    }

    override fun fromBytes(buf: ByteBuf) {
        playerId = buf.readInt()
        indexId = ByteBufUtils.readUTF8String(buf)
        state = buf.readByte()
    }

    override fun toBytes(buf: ByteBuf) {
        buf.writeInt(playerId)
        ByteBufUtils.writeUTF8String(buf, indexId)
        buf.writeByte(state.toInt())
    }

    public class Handler : IMessageHandler<ServerMessageThrowableState, IMessage?> {
        override fun onMessage(message: ServerMessageThrowableState, ctx: MessageContext): IMessage? {
            if (ctx.side != Side.CLIENT) return null
            val mc = Minecraft.getMinecraft()
            mc.addScheduledTask {
                val world = mc.world ?: return@addScheduledTask
                val entity = world.getEntityByID(message.playerId)
                if (entity is EntityLivingBase) {
                    // state=1 松手抛出：回放原版主手挥臂姿态；捏雷(0)/中断(2)无对应原版姿态。
                    // 包内分段动作 / 音效由枪包自带资源提供，本端不内置补全。
                    if (message.state == 1.toByte()) {
                        entity.swingArm(EnumHand.MAIN_HAND)
                    }
                }
            }
            return null
        }
    }
}
