package com.tacz.legacy.client.event

import com.tacz.legacy.common.item.equipment.MeleeItem
import com.tacz.legacy.common.network.TACZNetworkHandler
import com.tacz.legacy.common.network.message.client.ClientMessageMeleeSwing
import net.minecraft.client.Minecraft
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent
import net.minecraftforge.fml.common.gameevent.TickEvent

/**
 * UGC 近战武器的客户端输入触发。
 *
 * 手持 [MeleeItem] 时，鼠标左键触发左段挥砍（attack_left，attackSide=0），
 * 鼠标右键触发右段挥砍（attack_right，attackSide=1）。按键沿触发，避免按住连发 spam；
 * 真正的索敌 / 出伤 / 冷却判定在服务端权威链路完成。
 */
internal object LegacyMeleeInputHandler {

    private var attackDown = false
    private var useDown = false

    @SubscribeEvent
    fun onClientTick(event: TickEvent.ClientTickEvent) {
        if (event.phase != TickEvent.Phase.END) return
        val mc = Minecraft.getMinecraft()
        val player = mc.player
        if (player == null || mc.world == null) {
            reset()
            return
        }

        val melee = player.heldItemMainhand.item is MeleeItem
        if (!melee || mc.currentScreen != null || player.isSpectator) {
            reset()
            return
        }

        val attack = mc.gameSettings.keyBindAttack.isKeyDown
        val use = mc.gameSettings.keyBindUseItem.isKeyDown
        if (attack && !attackDown) send(0)
        if (use && !useDown) send(1)
        attackDown = attack
        useDown = use
    }

    private fun reset() {
        attackDown = false
        useDown = false
    }

    private fun send(attackSide: Int) {
        TACZNetworkHandler.sendToServer(ClientMessageMeleeSwing(attackSide.toByte()))
    }
}
