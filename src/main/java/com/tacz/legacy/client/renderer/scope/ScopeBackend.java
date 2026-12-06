package com.tacz.legacy.client.renderer.scope;

/**
 * 瞄具镜片 pass 的 FBO 后端抽象。
 *
 * <p>约束二（ARB / EXT 双后端）：同一个镜片链路在 core 3.0、{@code ARB_framebuffer_object}、
 * {@code EXT_framebuffer_object} 三套入口上行为一致。三套的枚举值、删除语义、绑定 0 的细节差异
 * 全部收口在各后端实现内部，上层（Mask / Distance / Thermal）只调本接口，不直接碰
 * {@code GL30} / {@code ARBFramebufferObject} / {@code EXTFramebufferObject}。
 *
 * <p>注意 EXT 是更早的扩展：它没有 depth-stencil 组合附件（{@code GL_DEPTH_STENCIL_ATTACHMENT} /
 * {@code GL_DEPTH24_STENCIL8}），需要时只能拆成 depth renderbuffer + stencil renderbuffer 两个附件，
 * 见 {@link #supportsCombinedDepthStencil()}。
 */
public interface ScopeBackend {

    /** 后端入口类型。{@link Kind#NONE} 表示当前上下文没有任何 FBO 能力。 */
    enum Kind {
        CORE_30, ARB, EXT, NONE
    }

    Kind kind();

    boolean isNone();

    // ------------------------------------------------------------------
    // 枚举常量：按后端取对应值，禁止把 GL30 常量直接喂给 EXT 后端。
    // ------------------------------------------------------------------

    /** 绑定目标：GL_FRAMEBUFFER / GL_FRAMEBUFFER_EXT。 */
    int framebufferTarget();

    int colorAttachment0();

    int depthAttachment();

    int stencilAttachment();

    /** EXT 返回 0（不支持组合附件）。 */
    int depthStencilAttachment();

    int renderbufferTarget();

    /** GL_FRAMEBUFFER_COMPLETE / GL_FRAMEBUFFER_COMPLETE_EXT。 */
    int completeStatus();

    /** EXT 返回 0（不支持该组合内部格式）。 */
    int depth24Stencil8Format();

    int stencilIndex8Format();

    /** 是否支持 depth-stencil 组合附件。 */
    boolean supportsCombinedDepthStencil();

    // ------------------------------------------------------------------
    // FBO / renderbuffer 操作。target 参数由后端内部填自己的 framebufferTarget()。
    // ------------------------------------------------------------------

    int genFramebuffer();

    void bindFramebuffer(int fbo);

    void deleteFramebuffer(int fbo);

    int genRenderbuffer();

    void bindRenderbuffer(int rb);

    void deleteRenderbuffer(int rb);

    void renderbufferStorage(int format, int width, int height);

    /** 把一张 2D 纹理挂到指定附件点。 */
    void attachTexture2D(int attachment, int texture, int level);

    /** 把一个 renderbuffer 挂到指定附件点。 */
    void attachRenderbuffer(int attachment, int renderbuffer);

    /**
     * 运行期 FBO 完整性校验（约束一）。创建/重挂附件后必须立刻调用；
     * 返回值等于 {@link #completeStatus()} 才算可用，否则当场降到无 PASS 路径。
     */
    int checkStatus();
}
