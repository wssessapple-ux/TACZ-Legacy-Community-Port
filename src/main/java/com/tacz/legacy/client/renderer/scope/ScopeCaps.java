package com.tacz.legacy.client.renderer.scope;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GLContext;

/**
 * 瞄具镜片 pass 的运行期能力快照。
 *
 * <p>能力矩阵（D0–D4）：
 * <ul>
 *   <li><b>D0_NO_FBO</b>：MC 主 FBO 不存在或上下文无任何 FBO 能力 → 整套跳过，原始画面。</li>
 *   <li><b>D1_ARB_EXT</b>：ARB/EXT FBO、GL&lt;3.0、无 blit → 主 pass 放行；Mask/轮廓走几何 SDF 兜底。</li>
 *   <li><b>D2_FULL</b>：core 3.0、单采样、stencil≥8、blit 可用 → 全功能。</li>
 *   <li><b>D3_MASK_DEGRADED</b>：core 3.0 但 MSAA / stencil 不足 / 缺 blit → 主 pass 照常，Mask 降级 SDF。</li>
 *   <li><b>D4_SHADER_PACK</b>：OptiFine 光影激活 → 主 pass 主动跳过（composite 阶段会重写 framebuffer）。</li>
 * </ul>
 *
 * <p>约束一：本快照只筛「明显不支持」；扩展声明≠实际可用，核显谎报由各自建 FBO 创建后
 * {@link ScopeBackend#checkStatus()} 运行期校验兜底。
 *
 * <p>约束三：{@link #maskAvailable()} 是独立能力位——Mask 不可用只关掉精确孔位遮罩，
 * 不否决 {@link #lensPassAllowed()} 主 pass。
 *
 * <p>必须在 GL 线程调用 {@link #probe(Minecraft, RenderMode)}（要读 GLContext 与 glGetInteger）。
 */
public final class ScopeCaps {

    /** 手动渲染模式；下一档接入 LegacyConfigManager，骨架阶段由调用方传入。 */
    public enum RenderMode {
        AUTO, FULL, COMPAT, OFF;

        /** 从配置字符串解析；无法识别时回 AUTO。 */
        public static RenderMode fromString(String value) {
            if (value == null) {
                return AUTO;
            }
            switch (value.trim().toLowerCase(java.util.Locale.ROOT)) {
                case "full":
                    return FULL;
                case "compat":
                case "compatibility":
                    return COMPAT;
                case "off":
                case "disabled":
                case "false":
                    return OFF;
                default:
                    return AUTO;
            }
        }
    }

    public enum Tier {
        D0_NO_FBO, D1_ARB_EXT, D2_FULL, D3_MASK_DEGRADED, D4_SHADER_PACK
    }

    public final ScopeBackend backend;
    public final boolean mainFboPresent;
    public final boolean shaderAvailable;
    public final int stencilBits;
    public final boolean multisampled;
    public final boolean blitAvailable;
    public final boolean shaderPackActive;
    public final Tier tier;
    public final RenderMode mode;

    private ScopeCaps(Builder b) {
        this.backend = b.backend;
        this.mainFboPresent = b.mainFboPresent;
        this.shaderAvailable = b.shaderAvailable;
        this.stencilBits = b.stencilBits;
        this.multisampled = b.multisampled;
        this.blitAvailable = b.blitAvailable;
        this.shaderPackActive = b.shaderPackActive;
        this.mode = b.mode;
        this.tier = resolveTier();
    }

    public static ScopeCaps probe(Minecraft mc, RenderMode mode) {
        Builder b = new Builder();
        b.mode = mode == null ? RenderMode.AUTO : mode;
        try {
            ContextCapabilities caps = GLContext.getCapabilities();
            b.shaderAvailable = caps.OpenGL20 || caps.OpenGL21;
            b.blitAvailable = caps.OpenGL30 || caps.GL_EXT_framebuffer_blit;
            b.backend = ScopeBackends.detect(caps);

            Framebuffer fb = mc == null ? null : mc.getFramebuffer();
            b.mainFboPresent = OpenGlHelper.framebufferSupported && fb != null && fb.framebufferObject > 0;
            b.stencilBits = safeGetInteger(GL11.GL_STENCIL_BITS);
            b.multisampled = safeGetInteger(GL13.GL_SAMPLES) > 0;
            b.shaderPackActive = detectShaderPackActive();
        } catch (Throwable t) {
            // 探测本身异常按最保守处理：无后端、主 FBO 视为不在，不抛到渲染线程外。
            b.backend = ScopeBackends.NONE;
            b.mainFboPresent = false;
        }
        return new ScopeCaps(b);
    }

    // ------------------------------------------------------------------
    // 派生判定
    // ------------------------------------------------------------------

    /** 主 pass 是否允许运行。OFF 模式、无主 FBO、无后端、无 shader、光影激活一律不跑。 */
    public boolean lensPassAllowed() {
        return mode != RenderMode.OFF
                && mainFboPresent
                && shaderAvailable
                && !backend.isNone()
                && !shaderPackActive;
    }

    /**
     * 孔位 Mask 是否可用（独立能力位）。不可用时主 pass 与轮廓照常，镜片区域退回
     * fan 圆盘椭圆 SDF 几何裁剪，不否决主 pass。
     */
    public boolean maskAvailable() {
        return lensPassAllowed()
                && backend.kind() == ScopeBackend.Kind.CORE_30
                && blitAvailable
                && stencilBits >= 8
                && !multisampled;
    }

    /** 轮廓距离场（自建双 FBO + shader）是否可用。 */
    public boolean contourAvailable() {
        return lensPassAllowed() && !backend.isNone();
    }

    /** 热成像遮罩是否可用；主 FBO 深度附件核对留落地阶段。 */
    public boolean thermalAvailable() {
        return lensPassAllowed();
    }

    /**
     * 是否走半分辨率 compat 档：COMPAT 强制开；AUTO 下非 core 后端（D1 核显/老卡）自动开；
     * FULL 强制全分辨率。半分辨率快照/中间缓冲线性放大，省带宽、观感损失有限。
     */
    public boolean halfResCompat() {
        if (mode == RenderMode.COMPAT) {
            return true;
        }
        if (mode == RenderMode.FULL || mode == RenderMode.OFF) {
            return false;
        }
        return backend.kind() != ScopeBackend.Kind.CORE_30;
    }

    private Tier resolveTier() {
        if (shaderPackActive) {
            return Tier.D4_SHADER_PACK;
        }
        if (!mainFboPresent || backend.isNone()) {
            return Tier.D0_NO_FBO;
        }
        boolean maskReady = backend.kind() == ScopeBackend.Kind.CORE_30
                && blitAvailable && stencilBits >= 8 && !multisampled;
        if (maskReady) {
            return Tier.D2_FULL;
        }
        return backend.kind() == ScopeBackend.Kind.CORE_30 ? Tier.D3_MASK_DEGRADED : Tier.D1_ARB_EXT;
    }

    // ------------------------------------------------------------------
    // 内部工具
    // ------------------------------------------------------------------

    private static int safeGetInteger(int name) {
        try {
            return GL11.glGetInteger(name);
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 反射探测 OptiFine 光影包是否加载；拿不到则按未加载处理。 */
    private static boolean detectShaderPackActive() {
        try {
            Class<?> shaders = Class.forName("net.optifine.shaders.Shaders");
            Object pack = shaders.getMethod("getShaderPackName").invoke(null);
            if (pack instanceof String) {
                String name = (String) pack;
                return !name.isEmpty() && !"OFF".equalsIgnoreCase(name);
            }
        } catch (Throwable ignored) {
            // 无 OptiFine 或方法签名变化：按未加载。
        }
        return false;
    }

    private static final class Builder {
        private ScopeBackend backend = ScopeBackends.NONE;
        private boolean mainFboPresent;
        private boolean shaderAvailable;
        private int stencilBits;
        private boolean multisampled;
        private boolean blitAvailable;
        private boolean shaderPackActive;
        private RenderMode mode = RenderMode.AUTO;
    }
}
