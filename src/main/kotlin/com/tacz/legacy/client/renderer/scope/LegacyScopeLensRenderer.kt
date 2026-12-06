package com.tacz.legacy.client.renderer.scope

import com.tacz.legacy.client.resource.pojo.display.attachment.ScopeLensConfig
import com.tacz.legacy.client.resource.pojo.display.attachment.ScopeVisionMode
import com.tacz.legacy.common.config.LegacyConfigManager
import com.tacz.legacy.util.ColorHex
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.Tessellator
import net.minecraft.client.renderer.vertex.DefaultVertexFormats
import net.minecraftforge.client.event.RenderGameOverlayEvent
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL13
import org.lwjgl.opengl.GL20
import org.apache.logging.log4j.LogManager

/**
 * 瞄具镜片屏幕空间主 pass（#333 档2-B）。
 *
 * <p>链路：附件渲染时记录目镜几何与配置（capture）→ 帧末 Pre(ALL) 消费：把主帧颜色
 * copy 进一张快照纹理，再用 GLSL120 镜片 shader 逐目镜画畸变 / 色差 / 边缘柔化 / 暗角 /
 * 染色 / 夜视 / 热成像伪彩，写回主帧。
 *
 * <p>本档位裁剪：孔位 Mask / JFA 轮廓距离场 / 热源实体遮罩三个自建 FBO 子系统尚未移植，
 * 对应采样槽绑 0，shader 走椭圆 SDF 兜底与场景亮度伪彩路径；子系统接入后再启用 ready 位。
 * 主帧快照用 glCopyTexSubImage2D（GL1.1），不开反馈环、不另建主 FBO。
 */
internal object LegacyScopeLensRenderer {

    private const val MIN_CAPTURE_RADIUS = 0.01f
    private const val MARKER_LOGGER = "tacz"

    /** 单条目镜捕获：854x480 基准画布像素，与遮罩圆盘同一坐标系。 */
    data class CapturedOcular(val canvasX: Float, val canvasY: Float, val canvasRadius: Float)

    // ---- capture 状态（GL 线程独占）----

    /** 当前正在渲染的瞄具镜片配置（附件渲染入口设置）。 */
    private var lensConfig: ScopeLensConfig? = null

    /** 捕获时刻的配置快照：endAttachmentRender 会清 lensConfig，帧末 pass 必须读快照。 */
    private var capturedConfig: ScopeLensConfig? = null

    private var hasCapture = false
    private val capturedOculars = ArrayList<CapturedOcular>()
    private var capturedCenterX = 0f
    private var capturedCenterY = 0f
    private var capturedRadius = 0f

    // ---- shader / 快照纹理状态（GL 线程独占）----

    private var snapshotTexture = 0
    private var snapshotWidth = 0
    private var snapshotHeight = 0
    private var program = 0
    private var shaderFailed = false

    private var registered = false

    // ---- AttachmentRender / 附件模型钩子 ----

    /** 瞄具渲染入口：提供镜片配置（null 表示该瞄具无配置，镜头 pass 跳过）。 */
    @JvmStatic
    fun beginAttachmentRender(config: ScopeLensConfig?) {
        lensConfig = config
    }

    /** 瞄具渲染结束（AttachmentRender finally 调用）。 */
    @JvmStatic
    fun endAttachmentRender() {
        lensConfig = null
    }

    /**
     * 目镜圆盘记录（BedrockAttachmentModel 的 fan 循环调用；854x480 基准画布像素）。
     */
    @JvmStatic
    fun captureOcular(centerX: Float, centerY: Float, radius: Float) {
        val config = lensConfig ?: return
        if (!centerX.isFinite() || !centerY.isFinite() || !radius.isFinite() || radius <= MIN_CAPTURE_RADIUS) {
            return
        }
        hasCapture = true
        if (capturedConfig == null) {
            capturedConfig = config
        }
        capturedOculars.add(CapturedOcular(centerX, centerY, radius))
        capturedCenterX = centerX
        capturedCenterY = centerY
        capturedRadius = radius
    }

    /** Mask 孔位截图钩子占位：Mask 子系统未搬，空操作。 */
    @JvmStatic
    fun captureStencilAperture() {
    }

    // ---- 帧生命周期 ----

    /** 每帧世界渲染前清空上帧捕获。 */
    @JvmStatic
    fun beginFrame() {
        hasCapture = false
        capturedConfig = null
        capturedRadius = 0f
        capturedOculars.clear()
    }

    /** 事件注册（ClientProxy 客户端 setup 调一次）。 */
    @JvmStatic
    fun register() {
        if (!registered) {
            registered = true
            MinecraftForge.EVENT_BUS.register(this)
        }
    }

    // ---- 事件入口 ----

    /**
     * Pre(ALL)：光影 composite 完成、HUD 绘制前。
     */
    @SubscribeEvent
    fun onRenderGameOverlayPre(event: RenderGameOverlayEvent.Pre) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) {
            return
        }
        try {
            if (!lensPassAllowed()) {
                return
            }
            val config = capturedConfig
            if (!hasCapture || config == null || capturedOculars.isEmpty()) {
                return
            }
            if (shaderFailed) {
                return
            }
            renderLensPass(config)
        } finally {
            beginFrame()
        }
    }

    /** 总开关 + 能力门禁：配置关闭或 GPU 能力不满足时不进入 pass。 */
    private fun lensPassAllowed(): Boolean {
        if (!LegacyConfigManager.isExperimentalScopeLensEnabledForJava()) {
            return false
        }
        val mc = Minecraft.getMinecraft() ?: return false
        val mode = ScopeCaps.RenderMode.fromString(LegacyConfigManager.getScopeRenderModeForJava())
        val caps = ScopeCaps.probe(mc, mode)
        return caps.lensPassAllowed()
    }

    // ---- 主 pass ----

    private fun renderLensPass(config: ScopeLensConfig) {
        val mc = Minecraft.getMinecraft() ?: return
        val width = mc.displayWidth
        val height = mc.displayHeight
        if (width <= 0 || height <= 0) {
            return
        }
        if (GL11.glGetError() != GL11.GL_NO_ERROR) {
            return
        }
        if (program == 0 && !compileProgram()) {
            return
        }

        val oculars = ArrayList(capturedOculars)
        val oldProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM)
        val oldActive = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE)
        val oldMatrixMode = GL11.glGetInteger(GL11.GL_MATRIX_MODE)
        val oldDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST)
        val oldDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK)
        val oldCull = GL11.glIsEnabled(GL11.GL_CULL_FACE)
        val oldBlend = GL11.glIsEnabled(GL11.GL_BLEND)
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0)
        GL13.glActiveTexture(GL13.GL_TEXTURE0)
        val oldTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)
        val oldTextureEnabled = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)

        var projectionPushed = false
        var modelViewPushed = false
        try {
            GlStateManager.disableDepth()
            GlStateManager.depthMask(false)
            GlStateManager.disableCull()
            GlStateManager.disableBlend()
            GlStateManager.enableTexture2D()

            // 快照主帧到纹理（同帧同源，copy 一次；逐目镜复用）。
            if (snapshotTexture == 0) {
                snapshotTexture = GL11.glGenTextures()
            }
            GlStateManager.bindTexture(snapshotTexture)
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, snapshotTexture)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE)
            if (snapshotWidth != width || snapshotHeight != height) {
                GL11.glTexImage2D(
                    GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0,
                    GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, null as java.nio.ByteBuffer?
                )
                if (GL11.glGetError() != GL11.GL_NO_ERROR) {
                    snapshotWidth = 0
                    snapshotHeight = 0
                    return
                }
                snapshotWidth = width
                snapshotHeight = height
            }
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height)
            if (GL11.glGetError() != GL11.GL_NO_ERROR) {
                return
            }

            GlStateManager.matrixMode(GL11.GL_PROJECTION)
            GlStateManager.pushMatrix()
            projectionPushed = true
            GlStateManager.loadIdentity()
            GlStateManager.ortho(0.0, width.toDouble(), height.toDouble(), 0.0, 1000.0, 3000.0)
            GlStateManager.matrixMode(GL11.GL_MODELVIEW)
            GlStateManager.pushMatrix()
            modelViewPushed = true
            GlStateManager.loadIdentity()
            GlStateManager.translate(0f, 0f, -2000f)

            GL20.glUseProgram(program)
            for (ocular in oculars) {
                val screenCx = ocular.canvasX * width / 854f
                val screenCy = ocular.canvasY * height / 480f
                val radiusPx = ocular.canvasRadius * height / 480f
                setupUniforms(config, width, height, screenCx, screenCy, radiusPx)
                drawLensQuad(width, height)
            }
        } finally {
            GL20.glUseProgram(oldProgram)
            if (modelViewPushed) {
                GlStateManager.matrixMode(GL11.GL_MODELVIEW)
                GlStateManager.popMatrix()
            }
            if (projectionPushed) {
                GlStateManager.matrixMode(GL11.GL_PROJECTION)
                GlStateManager.popMatrix()
            }
            GlStateManager.matrixMode(oldMatrixMode)
            GL13.glActiveTexture(GL13.GL_TEXTURE0)
            GlStateManager.bindTexture(oldTexture)
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, oldTexture)
            if (oldTextureEnabled) {
                GlStateManager.enableTexture2D()
            } else {
                GlStateManager.disableTexture2D()
            }
            GlStateManager.setActiveTexture(oldActive)
            GL13.glActiveTexture(oldActive)
            if (oldDepth) GlStateManager.enableDepth() else GlStateManager.disableDepth()
            GlStateManager.depthMask(oldDepthMask)
            if (oldCull) GlStateManager.enableCull() else GlStateManager.disableCull()
            if (oldBlend) GlStateManager.enableBlend() else GlStateManager.disableBlend()
        }
    }

    private fun setupUniforms(
        config: ScopeLensConfig,
        width: Int,
        height: Int,
        cx: Float,
        cy: Float,
        radiusPx: Float,
    ) {
        val u = { name: String -> GL20.glGetUniformLocation(program, name) }
        GL20.glUniform2f(u("ScreenSize"), width.toFloat(), height.toFloat())
        GL20.glUniform1i(u("Screen"), 0)
        // 三个未接入子系统的采样槽绑 0；ready 位全 0，shader 不采样、走兜底分支。
        GL20.glUniform1i(u("ApertureMask"), 1)
        GL20.glUniform1i(u("ContourMap"), 2)
        GL20.glUniform1i(u("ThermalMask"), 3)
        GL20.glUniform1i(u("ThermalReady"), 0)
        GL20.glUniform1i(u("ContourReady"), 0)
        GL20.glUniform1i(u("HasApertureMask"), 0)

        // LensCenter 用 bottom-up 契约：cy 是 top-down 屏幕像素，传入前翻转 y。
        GL20.glUniform2f(u("LensCenter"), cx / width, (height - cy) / height)
        GL20.glUniform2f(u("LensRadius"), radiusPx / width, radiusPx / height)

        GL20.glUniform1f(u("Distortion"), config.distortion)
        GL20.glUniform1f(u("Aberration"), config.aberration)
        GL20.glUniform1f(u("EdgeWidth"), config.edgeWidth)
        GL20.glUniform1f(u("VignetteStrength"), config.vignetteStrength)
        GL20.glUniform1f(u("VignetteWidth"), config.vignetteWidth)

        val tint = ColorHex.lensTint(config.tint, config.tintStrength)
        GL20.glUniform3f(u("LensTint"), tint[0], tint[1], tint[2])

        // 热成像总开关关闭时降级为 NORMAL（对齐上游语义）。
        val mode = config.visionMode
        val effective = if (mode.isThermal && !LegacyConfigManager.isScopeThermalEnabledForJava()) {
            ScopeVisionMode.NORMAL
        } else {
            mode
        }
        GL20.glUniform1i(u("VisionMode"), effective.ordinal)
        GL20.glUniform1f(u("VisionGain"), config.visionGain)
        GL20.glUniform1f(u("VisionNoise"), config.visionNoise)
        GL20.glUniform1f(u("SensorTime"), (System.currentTimeMillis() % 60000) / 1000f)
    }

    private fun drawLensQuad(width: Int, height: Int) {
        val tessellator = Tessellator.getInstance()
        val buffer = tessellator.buffer
        // 全屏 quad：shader 内部用 LensCenter/LensRadius 判断镜内/镜外。
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX)
        buffer.pos(0.0, 0.0, 0.0).tex(0.0, 1.0).endVertex()
        buffer.pos(width.toDouble(), 0.0, 0.0).tex(1.0, 1.0).endVertex()
        buffer.pos(width.toDouble(), height.toDouble(), 0.0).tex(1.0, 0.0).endVertex()
        buffer.pos(0.0, height.toDouble(), 0.0).tex(0.0, 0.0).endVertex()
        tessellator.draw()
    }

    // ---- shader 编译 ----

    private fun compileProgram(): Boolean {
        val vs = compileShader(GL20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GL20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        if (vs == 0 || fs == 0) {
            shaderFailed = true
            return false
        }
        val p = GL20.glCreateProgram()
        GL20.glAttachShader(p, vs)
        GL20.glAttachShader(p, fs)
        GL20.glLinkProgram(p)
        if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
            val log = GL20.glGetProgramInfoLog(p, 1200)
            LogManager.getLogger(MARKER_LOGGER).error("[ScopeLens] program link FAILED: {}", log)
            shaderFailed = true
            GL20.glDeleteProgram(p)
            return false
        }
        program = p
        return true
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GL20.glCreateShader(type)
        if (shader == 0) {
            return 0
        }
        GL20.glShaderSource(shader, source)
        GL20.glCompileShader(shader)
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
            val log = GL20.glGetShaderInfoLog(shader, 1200)
            LogManager.getLogger(MARKER_LOGGER).error(
                "[ScopeLens] shader compile FAILED (type={}): {}",
                if (type == GL20.GL_VERTEX_SHADER) "vertex" else "fragment", log
            )
            shaderFailed = true
            GL20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private const val VERTEX_SHADER: String = """
        #version 120
        void main() {
            gl_Position = ftransform();
            gl_TexCoord[0] = gl_MultiTexCoord0;
        }
    """

    /** 镜片效果 GLSL120：恒椭圆 SDF 兜底；热源/轮廓/遮罩 ready 位接回后走对应分支。 */
    private const val FRAGMENT_SHADER: String = """
        #version 120
        uniform sampler2D Screen;
        uniform sampler2D ApertureMask;
        uniform sampler2D ContourMap;
        uniform int ContourReady;
        uniform vec4 ContourRect;
        uniform vec2 ContourSize;
        uniform int HasApertureMask;
        uniform vec2 ScreenSize;
        uniform vec2 LensCenter;
        uniform vec2 LensRadius;
        uniform float Distortion;
        uniform float Aberration;
        uniform float EdgeWidth;
        uniform float VignetteStrength;
        uniform float VignetteWidth;
        uniform sampler2D ThermalMask;
        uniform int ThermalReady;
        uniform vec3 LensTint;
        uniform int VisionMode;
        uniform float VisionGain;
        uniform float VisionNoise;
        uniform float SensorTime;

        vec2 clampUv(vec2 uv) {
            vec2 halfTexel = 0.5 / ScreenSize;
            return clamp(uv, halfTexel, 1.0 - halfTexel);
        }

        float luminance(vec3 color) {
            return dot(color, vec3(0.2126, 0.7152, 0.0722));
        }

        float grain() {
            vec2 pixel = floor(gl_FragCoord.xy);
            float frame = floor(SensorTime * 30.0);
            return fract(sin(dot(pixel, vec2(12.9898, 78.233)) + frame * 37.719) * 43758.5453) - 0.5;
        }

        vec3 ironbow(float heat) {
            vec3 cold = vec3(0.015, 0.01, 0.06);
            vec3 purple = vec3(0.30, 0.025, 0.48);
            vec3 red = vec3(0.90, 0.10, 0.035);
            vec3 yellow = vec3(1.0, 0.82, 0.12);
            if (heat < 0.35) return mix(cold, purple, heat / 0.35);
            if (heat < 0.65) return mix(purple, red, (heat - 0.35) / 0.30);
            if (heat < 0.85) return mix(red, yellow, (heat - 0.65) / 0.20);
            return mix(yellow, vec3(1.0), (heat - 0.85) / 0.15);
        }

        float distanceToEdge(vec2 uv) {
            if (ContourReady != 0) {
                vec2 cellSize = ContourRect.zw / ContourSize;
                vec2 cell = clamp(floor((gl_FragCoord.xy - ContourRect.xy) / cellSize), vec2(0.0), ContourSize - 1.0);
                vec4 bytes = floor(texture2D(ContourMap, (cell + 0.5) / 512.0) * 255.0 + 0.5);
                vec2 seed = vec2(bytes.r * 256.0 + bytes.g, bytes.b * 256.0 + bytes.a) - 1.0;
                if (seed.x < 0.0) return 1e6;
                vec2 exterior = ContourRect.xy + (seed + 0.5) * cellSize;
                float pixels = max(length(gl_FragCoord.xy - exterior) - 0.5 * min(cellSize.x, cellSize.y), 0.0);
                return pixels / max(min(LensRadius.x * ScreenSize.x, LensRadius.y * ScreenSize.y), 1.0);
            }
            return 1.0 - clamp(length((uv - LensCenter) / max(LensRadius, vec2(0.00001))), 0.0, 1.0);
        }

        void main() {
            vec2 uv = gl_FragCoord.xy / ScreenSize;
            vec2 relative = uv - LensCenter;
            if (HasApertureMask != 0 && texture2D(ApertureMask, uv).r < 0.5) discard;

            // 镜片效果不拥有孔外像素；镜筒遮挡由既有 stencil 几何负责，不全屏黑兜底。
            float lensDistance = distanceToEdge(uv);
            if (ContourReady == 0 && lensDistance <= 0.0) {
                discard;
            }

            float ramp = 0.0;
            if (EdgeWidth > 0.0) {
                float width = 0.155 * EdgeWidth;
                ramp = 1.0 - smoothstep(0.0, min(width * 3.0, 1.0), lensDistance);
            }

            vec2 sampleUv = uv - relative * Distortion * ramp;
            bool digital = VisionMode == 1 || VisionMode == 2 || VisionMode >= 3;
            vec2 split = digital ? vec2(0.0) : relative * Aberration * ramp;
            vec3 scene = vec3(
                texture2D(Screen, clampUv(sampleUv - split)).r,
                texture2D(Screen, clampUv(sampleUv)).g,
                texture2D(Screen, clampUv(sampleUv + split)).b
            );
            vec3 color = scene * LensTint;
            if (VisionMode == 1 || VisionMode == 2) {
                float signal = 1.0 - exp(-pow(max(luminance(scene), 0.0), 0.65) * VisionGain);
                signal = clamp(signal + grain() * VisionNoise, 0.0, 1.0);
                vec3 phosphor = VisionMode == 1 ? vec3(0.18, 1.0, 0.28) : vec3(0.82, 0.94, 1.0);
                color = phosphor * signal;
            } else if (VisionMode >= 3) {
                bool hot = ThermalReady != 0 && texture2D(ThermalMask, clampUv(sampleUv)).r > 0.5;
                float detail = clamp(luminance(scene), 0.0, 1.0);
                float target = clamp(luminance(scene), 0.0, 1.0);
                float heat = hot
                    ? clamp(0.88 + detail * 0.12 + grain() * VisionNoise, 0.0, 1.0)
                    : mix(0.06 + detail * 0.24, 0.78 + detail * 0.20, target);
                heat = clamp(heat + grain() * VisionNoise, 0.0, 1.0);
                if (VisionMode == 3) color = vec3(heat);
                else if (VisionMode == 4) color = vec3(1.0 - heat);
                else color = ironbow(heat);
            }
            float edge = 0.0;
            if (VignetteStrength > 0.0 && VignetteWidth > 0.0) {
                float falloff = lensDistance / (0.155 * VignetteWidth);
                edge = exp(-falloff * falloff) * VignetteStrength;
            }
            gl_FragColor = vec4(color * (1.0 - edge), 1.0);
        }
    """
}
