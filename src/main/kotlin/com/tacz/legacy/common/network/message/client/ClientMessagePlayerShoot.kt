package com.tacz.legacy.common.network.message.client

import com.tacz.legacy.TACZLegacy
import com.tacz.legacy.api.entity.IGunOperator
import com.tacz.legacy.api.item.IGun
import com.tacz.legacy.common.foundation.FocusedSmokeRuntime
import com.tacz.legacy.common.network.TACZNetworkHandler
import com.tacz.legacy.common.network.message.event.ServerMessageShootState
import io.netty.buffer.ByteBuf
import net.minecraft.entity.player.EntityPlayerMP
import net.minecraftforge.fml.common.network.simpleimpl.IMessage
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext
import java.util.function.Supplier

/**
 * C2S: 射击请求。
 */
public class ClientMessagePlayerShoot() : IMessage, IMessageHandler<ClientMessagePlayerShoot, IMessage?> {
    private var pitch: Float = 0f
    private var yaw: Float = 0f
    private var timestamp: Long = 0L

    public constructor(pitch: Float, yaw: Float, timestamp: Long) : this() {
        this.pitch = pitch
        this.yaw = yaw
        this.timestamp = timestamp
    }

    override fun fromBytes(buf: ByteBuf) {
        pitch = buf.readFloat()
        yaw = buf.readFloat()
        timestamp = buf.readLong()
    }

    override fun toBytes(buf: ByteBuf) {
        buf.writeFloat(pitch)
        buf.writeFloat(yaw)
        buf.writeLong(timestamp)
    }

    override fun onMessage(message: ClientMessagePlayerShoot, ctx: MessageContext): IMessage? {
        val player: EntityPlayerMP = ctx.serverHandler.player
        ctx.serverHandler.player.serverWorld.addScheduledTask {
            // FPV 遥控期间锁定宿主本体，拒绝开火请求。
            if (com.tacz.legacy.common.entity.EntityFpvDrone.isPiloting(player.uniqueID)) return@addScheduledTask
            val activeStack = IGun.activeGunStack(player)
            val operator = IGunOperator.fromLivingEntity(player)
            val heldGunId = (activeStack.item as? IGun)?.getGunId(activeStack)
            val result = operator.shoot(Supplier { message.pitch }, Supplier { message.yaw }, message.timestamp)
            if (FocusedSmokeRuntime.enabled) {
                TACZLegacy.logger.info(
                    "[FocusedSmoke] SERVER_SHOOT_RESULT gun={} result={} timestamp={} baseTimestamp={} currentGunPresent={}",
                    heldGunId,
                    result,
                    message.timestamp,
                    operator.getBaseTimestamp(),
                    operator.getCurrentGunItem() != null,
                )
            }
            if (result != com.tacz.legacy.api.entity.ShootResult.SUCCESS) {
                // If shoot fails on server but client thought it succeeded (e.g. NETWORK_FAIL), 
                // we must force sync the mainhand item to revert the client's local ammo deduction.
                player.sendAllContents(player.openContainer, player.openContainer.inventory)
            }
            // 回传服务端权威结果与最新枪械状态（弹药/发热/锁枪），修复高射速空枪：
            // 客户端据此对齐本地状态、在拒绝时停止连发，避免"开了枪但没子弹实体"。
            val iGunAfter = activeStack.item as? IGun
            val ammoAfter = iGunAfter?.getCurrentAmmoCount(activeStack) ?: 0
            val heatAfter = iGunAfter?.getHeatAmount(activeStack) ?: 0f
            val lockedAfter = iGunAfter?.isOverheatLocked(activeStack) ?: false
            val gunIdAfter = iGunAfter?.getGunId(activeStack)?.toString()
            val barrelAfter = iGunAfter?.hasBulletInBarrel(activeStack) ?: false
            val useInvAmmoAfter = iGunAfter?.useInventoryAmmo(activeStack) ?: false
            TACZLegacy.logger.debug(
                "[AmmoSync] SERVER_SHOOT_DONE result={} gunId={} serverAmmoCount={} barrel={} useInvAmmo={} heat={} locked={}",
                result, gunIdAfter, ammoAfter, barrelAfter, useInvAmmoAfter, heatAfter, lockedAfter,
            )
            TACZNetworkHandler.sendToPlayer(
                ServerMessageShootState(result, gunIdAfter, ammoAfter, heatAfter, lockedAfter),
                player,
            )
        }
        return null
    }
}
