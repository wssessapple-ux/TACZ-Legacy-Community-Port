package com.tacz.legacy.client.resource.pojo.display.attachment;

import com.google.common.collect.Maps;
import com.google.gson.annotations.SerializedName;
import com.tacz.legacy.client.resource.pojo.display.LaserConfig;
import com.tacz.legacy.client.resource.pojo.display.gun.TextShow;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Map;

/**
 * Attachment display POJO — deserialized from gun pack attachment display JSON.
 * Port of upstream TACZ AttachmentDisplay.
 */
public class AttachmentDisplay {
    @SerializedName("slot")
    private ResourceLocation slotTextureLocation;

    @SerializedName("model")
    private ResourceLocation model;

    @SerializedName("texture")
    private ResourceLocation texture;

    @Nullable
    @SerializedName("lod")
    private AttachmentLod attachmentLod;

    @Nullable
    @SerializedName("adapter")
    private String adapterNodeName;

    @SerializedName("show_muzzle")
    private boolean showMuzzle = false;

    @Nullable
    @SerializedName("zoom")
    private float[] zoom;

    @Nullable
    @SerializedName("views")
    private int[] views;

    @SerializedName("scope")
    private boolean isScope = false;

    @SerializedName("sight")
    private boolean isSight = false;

    @SerializedName("fov")
    private float fov = 70;

    @Nullable
    @SerializedName("views_fov")
    private float[] viewsFov;

    @Nullable
    @SerializedName("sounds")
    private Map<String, ResourceLocation> sounds;

    @Nullable
    @SerializedName("laser")
    private LaserConfig laserConfig;

    @SerializedName("text_show")
    private Map<String, TextShow> textShows = Maps.newHashMap();

    /**
     * 变体渲染模式：replace（默认，替换附件模型）| overlay（叠层）。
     * 附件自身 display 不消费；变体 display 用它决定渲染方式。
     */
    @SerializedName("mode")
    private String variantMode = "replace";

    /**
     * 叠层/适配器挂载偏移（mount_offset [x,y,z]，单位 1/16 块）。
     * 用 float[]：单测环境无 LWJGL，Gson 反射解析 float[] 无依赖。
     */
    @Nullable
    @SerializedName("mount_offset")
    private float[] mountOffset;

    @Nullable
    @SerializedName("scope_lens")
    private ScopeLensConfig scopeLens = new ScopeLensConfig();

    public String getVariantMode() {
        return variantMode == null ? "replace" : variantMode;
    }

    @Nullable
    public float[] getMountOffset() {
        return mountOffset;
    }

    public ScopeLensConfig getScopeLens() {
        return scopeLens;
    }

    public ResourceLocation getSlotTextureLocation() {
        return slotTextureLocation;
    }

    public ResourceLocation getModel() {
        return model;
    }

    public ResourceLocation getTexture() {
        return texture;
    }

    @Nullable
    public AttachmentLod getAttachmentLod() {
        return attachmentLod;
    }

    @Nullable
    public String getAdapterNodeName() {
        return adapterNodeName;
    }

    public boolean isShowMuzzle() {
        return showMuzzle;
    }

    @Nullable
    public float[] getZoom() {
        return zoom;
    }

    @Nullable
    public int[] getViews() {
        return views;
    }

    public boolean isScope() {
        return isScope;
    }

    public boolean isSight() {
        return isSight;
    }

    public float getFov() {
        return fov;
    }

    @Nullable
    public float[] getViewsFov() {
        return viewsFov;
    }

    @Nullable
    public Map<String, ResourceLocation> getSounds() {
        return sounds;
    }

    @Nullable
    public LaserConfig getLaserConfig() {
        return laserConfig;
    }

    public Map<String, TextShow> getTextShows() {
        return textShows;
    }

    /**
     * Post-deserialization texture path conversion.
     */
    public void init() {
        if (slotTextureLocation != null) {
            slotTextureLocation = expandTexturePath(slotTextureLocation);
        }
        if (texture != null) {
            texture = expandTexturePath(texture);
        }
        if (attachmentLod != null && attachmentLod.getModelTexture() != null) {
            attachmentLod.setModelTexture(expandTexturePath(attachmentLod.getModelTexture()));
        }
        // scope_lens 允许 json 显式写 null 关闭（回默认实例），并做范围收敛。
        if (scopeLens == null) {
            scopeLens = new ScopeLensConfig();
        }
        scopeLens.init();
    }

    private static ResourceLocation expandTexturePath(ResourceLocation shortId) {
        return new ResourceLocation(shortId.getNamespace(), "textures/" + shortId.getPath() + ".png");
    }
}
