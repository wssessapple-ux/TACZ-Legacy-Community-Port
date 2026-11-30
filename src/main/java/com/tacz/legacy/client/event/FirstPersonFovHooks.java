package com.tacz.legacy.client.event;

import com.tacz.legacy.api.client.other.KeepingItemRenderer;
import com.tacz.legacy.api.entity.IGunOperator;
import com.tacz.legacy.api.item.IAttachment;
import com.tacz.legacy.api.item.IGun;
import com.tacz.legacy.api.item.attachment.AttachmentType;
import com.tacz.legacy.client.resource.GunDisplayInstance;
import com.tacz.legacy.client.resource.TACZClientAssetManager;
import com.tacz.legacy.client.resource.index.ClientAttachmentIndex;
import com.tacz.legacy.client.resource.pojo.display.gun.AdsCurve;
import com.tacz.legacy.common.resource.TACZGunPackPresentation;
import com.tacz.legacy.common.resource.TACZGunPackRuntimeRegistry;
import com.tacz.legacy.util.math.Easing;
import com.tacz.legacy.util.math.MathUtil;
import com.tacz.legacy.util.math.SecondOrderDynamics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;

import javax.annotation.Nullable;

public final class FirstPersonFovHooks {
    private static final SecondOrderDynamics WORLD_FOV_DYNAMICS = new SecondOrderDynamics(0.5f, 1.2f, 0.5f, 0f);
    private static final SecondOrderDynamics ITEM_MODEL_FOV_DYNAMICS = new SecondOrderDynamics(0.5f, 1.2f, 0.5f, 0f);

    @Nullable
    private static Float lastWorldFov;
    @Nullable
    private static Float lastItemModelFov;

    private FirstPersonFovHooks() {
    }

    public static float applyFovModifier(float originalFov, float partialTicks, boolean useFOVSetting) {
        float resolved = useFOVSetting
                ? applyScopeMagnification(originalFov)
                : applyGunModelFovModifying(originalFov);
        if (useFOVSetting) {
            lastWorldFov = resolved;
        } else {
            lastItemModelFov = resolved;
        }
        return resolved;
    }

    @Nullable
    public static Float getLastWorldFov() {
        return lastWorldFov;
    }

    @Nullable
    public static Float getLastItemModelFov() {
        return lastItemModelFov;
    }

    public static float computeMagnifiedWorldFov(float originalFov, float zoom, float aimingProgress, @Nullable AdsCurve worldCurve) {
        float clampedZoom = Math.max(1.0f, zoom);
        float clampedProgress = MathHelper.clamp(aimingProgress, 0.0f, 1.0f);
        float fovProgress = resolveFovProgress(clampedProgress, worldCurve);
        return (float) MathUtil.magnificationToFov(1.0f + (clampedZoom - 1.0f) * fovProgress, originalFov);
    }

    public static float blendItemModelFov(float modelFov, float modifiedFov, float aimingProgress, @Nullable AdsCurve modelCurve) {
        float clampedProgress = MathHelper.clamp(aimingProgress, 0.0f, 1.0f);
        float fovProgress = resolveFovProgress(clampedProgress, modelCurve);
        return modelFov + (modifiedFov - modelFov) * fovProgress;
    }

    /**
     * 无曲线时上游默认 easeInExpo（fov 进度快速前冲，放大镜先到）；有曲线按曲线窗口求值。
     */
    private static float resolveFovProgress(float clampedProgress, @Nullable AdsCurve curve) {
        if (curve == null) {
            return (float) Easing.easeInExpo(clampedProgress);
        }
        return curve.evaluate(clampedProgress);
    }

    /**
     * 摄像机动画轨随开镜按 1 - progress + progress/√zoom 缩小——高倍镜完全 ADS 时约 0.5，
     * 避免放大画面里摄像机晃动幅度不变造成的过强体感。
     */
    public static float cameraAnimationMultiplier(float aimingProgress, float zoom) {
        float progress = Float.isFinite(aimingProgress) ? MathHelper.clamp(aimingProgress, 0.0f, 1.0f) : 0.0f;
        float safeZoom = Float.isFinite(zoom) ? Math.max(1.0f, zoom) : 1.0f;
        return 1.0f - progress + progress / (float) Math.sqrt(safeZoom);
    }

    public static float resolveItemModelFovTarget(@Nullable float[] viewsFov, int zoomNumber, @Nullable Float zoomModelFov, float originalFov) {
        if (viewsFov != null && viewsFov.length > 0) {
            return viewsFov[Math.floorMod(zoomNumber, viewsFov.length)];
        }
        if (zoomModelFov != null && zoomModelFov > 0.0f) {
            return zoomModelFov;
        }
        return originalFov;
    }

    private static float applyScopeMagnification(float originalFov) {
        EntityLivingBase living = getRenderViewLivingEntity();
        if (living == null) {
            return WORLD_FOV_DYNAMICS.update(originalFov);
        }
        ItemStack stack = getRenderedMainItem(living);
        IGun iGun = IGun.getIGunOrNull(stack);
        if (iGun == null) {
            return WORLD_FOV_DYNAMICS.update(originalFov);
        }
        float zoom = iGun.getAimingZoom(stack);
        float aimingProgress = resolveAimingProgress(living);
        GunDisplayInstance displayInstance = resolveGunDisplayInstance(iGun, stack);
        AdsCurve worldCurve = displayInstance == null || displayInstance.getAdsFov() == null
                ? null : displayInstance.getAdsFov().getWorld();
        float targetFov = computeMagnifiedWorldFov(originalFov, zoom, aimingProgress, worldCurve);
        // curve==null（无配置）沿用平滑器；curve.isSmooth()=false 时用原始目标值。
        float smoothedFov = WORLD_FOV_DYNAMICS.update(targetFov);
        return worldCurve == null || worldCurve.isSmooth() ? smoothedFov : targetFov;
    }

    private static float applyGunModelFovModifying(float originalFov) {
        EntityLivingBase living = getRenderViewLivingEntity();
        if (living == null) {
            return ITEM_MODEL_FOV_DYNAMICS.update(originalFov);
        }
        ItemStack stack = getRenderedMainItem(living);
        IGun iGun = IGun.getIGunOrNull(stack);
        if (iGun == null) {
            return ITEM_MODEL_FOV_DYNAMICS.update(originalFov);
        }
        GunDisplayInstance displayInstance = resolveGunDisplayInstance(iGun, stack);
        // 枪械常驻状态使用 display 的 model_fov（缺省 70，最小化回退原 fov）。
        float modelFov = displayInstance != null && displayInstance.getModelFov() > 0.0f
                ? displayInstance.getModelFov() : originalFov;
        float modifiedFov = resolveGunItemModelFovTarget(iGun, stack, originalFov);
        float aimingProgress = resolveAimingProgress(living);
        AdsCurve modelCurve = displayInstance == null || displayInstance.getAdsFov() == null
                ? null : displayInstance.getAdsFov().getModel();
        float targetFov = blendItemModelFov(modelFov, modifiedFov, aimingProgress, modelCurve);
        float smoothedFov = ITEM_MODEL_FOV_DYNAMICS.update(targetFov);
        return modelCurve == null || modelCurve.isSmooth() ? smoothedFov : targetFov;
    }

    @Nullable
    private static GunDisplayInstance resolveGunDisplayInstance(IGun iGun, ItemStack stack) {
        ResourceLocation displayId = TACZGunPackPresentation.INSTANCE.resolveGunDisplayId(
                TACZGunPackRuntimeRegistry.currentSnapshotForJava(),
                iGun.getGunId(stack)
        );
        return displayId == null ? null : TACZClientAssetManager.INSTANCE.getGunDisplayInstance(displayId);
    }

    private static float resolveGunItemModelFovTarget(IGun iGun, ItemStack stack, float originalFov) {
        ItemStack scopeStack = iGun.getAttachment(stack, AttachmentType.SCOPE);
        if (scopeStack.isEmpty()) {
            scopeStack = iGun.getBuiltinAttachment(stack, AttachmentType.SCOPE);
        }
        if (!scopeStack.isEmpty()) {
            IAttachment iAttachment = IAttachment.getIAttachmentOrNull(scopeStack);
            if (iAttachment != null) {
                ClientAttachmentIndex attachmentIndex = TACZClientAssetManager.INSTANCE.getAttachmentIndex(iAttachment.getAttachmentId(scopeStack));
                if (attachmentIndex != null) {
                    return resolveItemModelFovTarget(
                            attachmentIndex.getViewsFov(),
                            iAttachment.getZoomNumber(scopeStack),
                            null,
                            originalFov
                    );
                }
            }
        }

        GunDisplayInstance displayInstance = resolveGunDisplayInstance(iGun, stack);
        Float zoomModelFov = displayInstance == null ? null : displayInstance.getZoomModelFov();
        return resolveItemModelFovTarget(null, 0, zoomModelFov, originalFov);
    }

    @Nullable
    private static EntityLivingBase getRenderViewLivingEntity() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft == null) {
            return null;
        }
        Entity entity = minecraft.getRenderViewEntity();
        return entity instanceof EntityLivingBase ? (EntityLivingBase) entity : null;
    }

    private static ItemStack getRenderedMainItem(EntityLivingBase living) {
        if (living instanceof EntityPlayerSP && KeepingItemRenderer.getRenderer() != null) {
            ItemStack currentItem = KeepingItemRenderer.getRenderer().getCurrentItem();
            if (currentItem != null && !currentItem.isEmpty()) {
                return currentItem;
            }
        }
        return living.getHeldItemMainhand();
    }

    private static float resolveAimingProgress(EntityLivingBase living) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft != null && living == minecraft.player) {
            Float preparedAiming = FirstPersonRenderGunEvent.getPreparedAimingProgress();
            if (preparedAiming != null) {
                return MathHelper.clamp(preparedAiming, 0.0f, 1.0f);
            }
            return MathHelper.clamp(FirstPersonRenderGunEvent.getLastPreparedAimingProgress(), 0.0f, 1.0f);
        }
        return MathHelper.clamp(IGunOperator.fromLivingEntity(living).getSynAimingProgress(), 0.0f, 1.0f);
    }
}