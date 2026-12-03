package com.tacz.legacy.client.event;

import com.tacz.legacy.api.event.GunFireEvent;
import com.tacz.legacy.client.model.functional.MuzzleFlashRender;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * 客户端侧 GunFireEvent（本机玩家 + 服务端广播的远端玩家）→
 * 按实体记录开火时间戳，使附着在枪口骨骼上的火光对任意射手可见。
 *
 * <p>渲染端通过 {@link MuzzleFlashRender#findRecentShotEntity} 用
 * "渲染中的栈实例 === 实体主手栈实例"引用匹配定位射手。</p>
 * 事件订阅走 ClientProxy 手动 register。
 */
@SideOnly(Side.CLIENT)
public final class LegacyClientFireFxHandler {

    public LegacyClientFireFxHandler() {
    }

    @SubscribeEvent
    public static void onGunFire(GunFireEvent event) {
        if (event.getLogicalSide() != Side.CLIENT) {
            return;
        }
        if (event.isCanceled()) {
            return;
        }
        if (event.getShooter() instanceof EntityLivingBase) {
            MuzzleFlashRender.onEntityShoot((EntityLivingBase) event.getShooter());
        }
    }
}
