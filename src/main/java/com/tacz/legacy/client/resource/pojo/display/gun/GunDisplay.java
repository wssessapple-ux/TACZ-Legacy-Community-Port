package com.tacz.legacy.client.resource.pojo.display.gun;

import com.google.common.collect.Maps;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.annotations.SerializedName;
import com.tacz.legacy.api.item.gun.FireMode;
import com.tacz.legacy.client.resource.pojo.display.LaserConfig;
import com.tacz.legacy.client.resource.pojo.display.SoundData;
import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Gun display POJO — deserialized from gun pack display JSON.
 * Port of upstream TACZ GunDisplay with fields needed for rendering.
 * <p>
 * Texture path conversion (FileToIdConverter equivalent)
 * is handled by {@link #init()} post-deserialization.
 */
public class GunDisplay {
    @SerializedName("model_type")
    private String modelType = "default";
    @SerializedName("model")
    private ResourceLocation modelLocation;
    @SerializedName("texture")
    private ResourceLocation modelTexture;
    @SerializedName("iron_zoom")
    private float ironZoom = 1.2f;
    @SerializedName("zoom_model_fov")
    private float zoomModelFov = 70f;

    /** 常驻（腰射）状态第一人称枪模型 FOV（上游 model_fov）。 */
    @SerializedName("model_fov")
    private float modelFov = 70f;

    /** 开镜定位分轴曲线（上游 ads_path）；可空，无配置时保留线性插值。 */
    @Nullable
    @SerializedName("ads_path")
    private AdsPath adsPath;

    /** 世界/模型 FOV 开镜过渡曲线（上游 ads_fov）；可空，回退线性。 */
    @Nullable
    @SerializedName("ads_fov")
    private AdsFov adsFov;

    /** ADS 曲线预设引用（上游 ads_preset），指向包内 ads_presets 下的预设；合并接入前先存引用。 */
    @Nullable
    @SerializedName("ads_preset")
    private ResourceLocation adsPreset;
    @Nullable
    @SerializedName("lod")
    private GunLod gunLod;
    @Nullable
    @SerializedName("hud")
    private ResourceLocation hudTextureLocation;
    @Nullable
    @SerializedName("hud_empty")
    private ResourceLocation hudEmptyTextureLocation;
    @Nullable
    @SerializedName("slot")
    private ResourceLocation slotTextureLocation;
    @Nullable
    @SerializedName("third_person_animation")
    private String thirdPersonAnimation;
    @Nullable
    @SerializedName("animation")
    private ResourceLocation animationLocation;
    @Nullable
    @SerializedName("state_machine")
    private ResourceLocation stateMachineLocation;
    @Nullable
    @SerializedName("state_machine_param")
    private Map<String, Object> stateMachineParam;
    @Nullable
    @SerializedName("use_default_animation")
    private DefaultAnimationType defaultAnimationType;
    @Nullable
    @SerializedName("default_animation")
    private ResourceLocation defaultAnimation;
    @Nullable
    @SerializedName("player_animator_3rd")
    private ResourceLocation playerAnimator3rd;
    @SerializedName("3rd_fixed_hand")
    private boolean playerAnimator3rdFixedHand = false;
    @Nullable
    @SerializedName("sounds")
    private Map<String, SoundData> sounds;
    @Nullable
    @SerializedName("transform")
    private GunTransform transform;
    @Nullable
    @SerializedName("shell")
    private ShellEjection shellEjection;
    @Nullable
    @SerializedName("ammo")
    private GunAmmo gunAmmo;
    @Nullable
    @SerializedName("muzzle_flash")
    private MuzzleFlash muzzleFlash;
    @Nullable
    @SerializedName("laser")
    private LaserConfig laserConfig;
    @SerializedName("show_crosshair")
    private boolean showCrosshair = false;
    @SerializedName("ammo_count_style")
    private AmmoCountStyle ammoCountStyle = AmmoCountStyle.NORMAL;
    @SerializedName("text_show")
    private Map<String, TextShow> textShows = Maps.newHashMap();

    /**
     * 伤害数字的统计方式（total / per_projectile）。1.12.2 移植层没有伤害数字渲染路径，
     * 字段仅解析保留，语义默认为 PER_PROJECTILE。
     */
    @SerializedName("damage_style")
    private DamageStyle damageStyle = DamageStyle.PER_PROJECTILE;

    /** 进入世界时需要预加载的音效键（{@code sounds} 中的键名）；音效预登记并入后续音效档。 */
    @Nullable
    @SerializedName("preload_sounds")
    private List<String> preloadSounds;

    /**
     * 副手枪械显示参数。上游是 {@code {pos, rotate, scale}} 对象；
     * 本移植额外接受布尔简写 {@code false} 用于关闭副手渲染。
     */
    @SerializedName("offhand_show")
    private LayerGunShow offhandShow = new LayerGunShow();

    /** 快捷栏枪械显示参数（键为快捷栏索引）；1.12.2 无 HUD 3D 图层路径，字段仅解析保留。 */
    @Nullable
    @SerializedName("hotbar_show")
    private Map<String, LayerGunShow> hotbarShow;

    /** 手柄震动参数（按开火模式索引）；1.12.2 无手柄震动 API，字段仅解析保留。 */
    @JsonAdapter(ControllableData.MapDeserializer.class)
    @SerializedName("controllable")
    private EnumMap<FireMode, ControllableData> controllableData = Maps.newEnumMap(FireMode.class);

    /** 是否使用半透明混合模式渲染枪模型；渲染接入留待后续渲染档。 */
    @SerializedName("enable_transparency")
    private boolean enableTransparency = false;

    public String getModelType() {
        return modelType;
    }

    public ResourceLocation getModelLocation() {
        return modelLocation;
    }

    public ResourceLocation getModelTexture() {
        return modelTexture;
    }

    @Nullable
    public GunLod getGunLod() {
        return gunLod;
    }

    @Nullable
    public ResourceLocation getHudTextureLocation() {
        return hudTextureLocation;
    }

    @Nullable
    public ResourceLocation getHudEmptyTextureLocation() {
        return hudEmptyTextureLocation;
    }

    @Nullable
    public ResourceLocation getSlotTextureLocation() {
        return slotTextureLocation;
    }

    @Nullable
    public ResourceLocation getAnimationLocation() {
        return animationLocation;
    }

    @Nullable
    public ResourceLocation getStateMachineLocation() {
        return stateMachineLocation;
    }

    @Nullable
    public Map<String, Object> getStateMachineParam() {
        return stateMachineParam;
    }

    @Nullable
    public DefaultAnimationType getDefaultAnimationType() {
        return defaultAnimationType;
    }

    @Nullable
    public ResourceLocation getDefaultAnimation() {
        return defaultAnimation;
    }

    @Nullable
    public ResourceLocation getPlayerAnimator3rd() {
        return playerAnimator3rd;
    }

    public boolean is3rdFixedHand() {
        return playerAnimator3rdFixedHand;
    }

    @Nullable
    public String getThirdPersonAnimation() {
        return thirdPersonAnimation;
    }

    @Nullable
    public Map<String, SoundData> getSounds() {
        return sounds;
    }

    @Nullable
    public GunTransform getTransform() {
        return transform;
    }

    @Nullable
    public ShellEjection getShellEjection() {
        return shellEjection;
    }

    @Nullable
    public GunAmmo getGunAmmo() {
        return gunAmmo;
    }

    @Nullable
    public MuzzleFlash getMuzzleFlash() {
        return muzzleFlash;
    }

    public float getIronZoom() {
        return ironZoom;
    }

    public float getZoomModelFov() {
        return zoomModelFov;
    }

    public float getModelFov() {
        return modelFov;
    }

    @Nullable
    public AdsPath getAdsPath() {
        return adsPath;
    }

    @Nullable
    public AdsFov getAdsFov() {
        return adsFov;
    }

    @Nullable
    public ResourceLocation getAdsPreset() {
        return adsPreset;
    }

    /**
     * ADS 预设回填：资源加载层把 preset 的 ads_path/ads_fov 合并进来。
     * 内联配置优先——仅当本 display 对应字段为空时才用预设补缺。
     */
    public void applyPreset(@Nullable AdsPath presetPath, @Nullable AdsFov presetFov) {
        if (this.adsPath == null && presetPath != null && presetPath.isValid()) {
            this.adsPath = presetPath;
        }
        if (this.adsFov == null && presetFov != null) {
            this.adsFov = presetFov;
        }
    }

    public boolean isShowCrosshair() {
        return showCrosshair;
    }

    public AmmoCountStyle getAmmoCountStyle() {
        return ammoCountStyle;
    }

    @Nullable
    public LaserConfig getLaserConfig() {
        return laserConfig;
    }

    public Map<String, TextShow> getTextShows() {
        return textShows != null ? textShows : Maps.newHashMap();
    }

    public DamageStyle getDamageStyle() {
        // 显式写 "damage_style": null 时 Gson 会覆盖初始值，兜底回默认档。
        return damageStyle != null ? damageStyle : DamageStyle.PER_PROJECTILE;
    }

    @Nullable
    public List<String> getPreloadSounds() {
        return preloadSounds;
    }

    public LayerGunShow getOffhandShow() {
        return offhandShow != null ? offhandShow : new LayerGunShow();
    }

    @Nullable
    public Map<String, LayerGunShow> getHotbarShow() {
        return hotbarShow;
    }

    public EnumMap<FireMode, ControllableData> getControllableData() {
        return controllableData != null ? controllableData : Maps.newEnumMap(FireMode.class);
    }

    public boolean enablesTransparency() {
        return enableTransparency;
    }

    /**
     * Post-deserialization texture path conversion.
     * Converts short texture names (e.g. {@code tacz:gun/uv/ak47})
     * to full resource paths (e.g. {@code tacz:textures/gun/uv/ak47.png}).
     * Equivalent to upstream's FileToIdConverter("textures", ".png").idToFile().
     */
    public void init() {
        if (modelTexture != null) {
            modelTexture = expandTexturePath(modelTexture);
        }
        if (hudTextureLocation != null) {
            hudTextureLocation = expandTexturePath(hudTextureLocation);
        }
        if (hudEmptyTextureLocation != null) {
            hudEmptyTextureLocation = expandTexturePath(hudEmptyTextureLocation);
        }
        if (slotTextureLocation != null) {
            slotTextureLocation = expandTexturePath(slotTextureLocation);
        }
        if (gunLod != null && gunLod.getModelTexture() != null) {
            gunLod.setModelTexture(expandTexturePath(gunLod.getModelTexture()));
        }
        if (muzzleFlash != null && muzzleFlash.texture != null) {
            muzzleFlash.texture = expandTexturePath(muzzleFlash.texture);
        }
    }

    /**
     * Expands a short texture ID (e.g. {@code tacz:gun/uv/ak47}) to the full
     * resource path ({@code tacz:textures/gun/uv/ak47.png}).
     * Replicates upstream's FileToIdConverter("textures", ".png").idToFile().
     */
    private static ResourceLocation expandTexturePath(ResourceLocation shortId) {
        return new ResourceLocation(shortId.getNamespace(), "textures/" + shortId.getPath() + ".png");
    }
}
