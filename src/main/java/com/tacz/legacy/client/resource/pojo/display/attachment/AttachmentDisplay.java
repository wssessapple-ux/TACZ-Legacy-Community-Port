package com.tacz.legacy.client.resource.pojo.display.attachment;

import com.google.common.collect.Maps;
import com.google.gson.annotations.SerializedName;
import com.tacz.legacy.client.resource.pojo.display.LaserConfig;
import com.tacz.legacy.client.resource.pojo.display.SoundData;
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

    /**
     * 安装该配件后，是否显示枪械模型上由 {@code adapter} 指定的转接座（挂载点）。
     * 上游默认 true；设为 false 可避免配件自带转接结构时出现重叠。
     */
    @SerializedName("show_mount")
    private boolean showMount = true;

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
    private Map<String, SoundData> sounds;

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

    /**
     * 瞄具静止（腰射）时第一人称枪模的额外高度补偿（上游 idle_scope_height_adjust）。
     * 单位 1/16 块；消费侧（开镜高度过渡）接入前先存字段。
     */
    @SerializedName("idle_scope_height_adjust")
    private float idleScopeHeightAdjust = 0f;

    /**
     * 装上该枪口配件后枪口火光/烟沿枪管前移的距离（上游 muzzle_flash_offset，单位 1/16 块）。
     * 缺省 0 = 不偏移，与旧行为一致。
     */
    @SerializedName("muzzle_flash_offset")
    private float muzzleFlashOffset = 0f;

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

    public boolean isShowMount() {
        return showMount;
    }

    public float getIdleScopeHeightAdjust() {
        return idleScopeHeightAdjust;
    }

    public float getMuzzleFlashOffset() {
        return muzzleFlashOffset;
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
    public Map<String, SoundData> getSounds() {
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
