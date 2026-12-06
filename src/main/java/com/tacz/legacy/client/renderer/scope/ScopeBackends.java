package com.tacz.legacy.client.renderer.scope;

import org.lwjgl.opengl.ARBFramebufferObject;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * {@link ScopeBackend} 工厂与三套实现。
 *
 * <p>后端选择顺序：core 3.0 → ARB_framebuffer_object → EXT_framebuffer_object → NONE。
 * 探测只读 {@link ContextCapabilities}，不做完整性校验；完整性在 FBO 创建后由
 * {@link ScopeBackend#checkStatus()} 运行期判定（约束一）。
 */
public final class ScopeBackends {

    public static final ScopeBackend NONE = new NoneBackend();

    private ScopeBackends() {
    }

    public static ScopeBackend detect(ContextCapabilities caps) {
        if (caps == null) {
            return NONE;
        }
        if (caps.OpenGL30) {
            return CoreBackend.INSTANCE;
        }
        if (caps.GL_ARB_framebuffer_object) {
            return ArbBackend.INSTANCE;
        }
        if (caps.GL_EXT_framebuffer_object) {
            return ExtBackend.INSTANCE;
        }
        return NONE;
    }

    // ------------------------------------------------------------------
    // core 3.0
    // ------------------------------------------------------------------

    private static final class CoreBackend implements ScopeBackend {
        static final CoreBackend INSTANCE = new CoreBackend();

        @Override
        public Kind kind() {
            return Kind.CORE_30;
        }

        @Override
        public boolean isNone() {
            return false;
        }

        @Override
        public int framebufferTarget() {
            return GL30.GL_FRAMEBUFFER;
        }

        @Override
        public int colorAttachment0() {
            return GL30.GL_COLOR_ATTACHMENT0;
        }

        @Override
        public int depthAttachment() {
            return GL30.GL_DEPTH_ATTACHMENT;
        }

        @Override
        public int stencilAttachment() {
            return GL30.GL_STENCIL_ATTACHMENT;
        }

        @Override
        public int depthStencilAttachment() {
            return GL30.GL_DEPTH_STENCIL_ATTACHMENT;
        }

        @Override
        public int renderbufferTarget() {
            return GL30.GL_RENDERBUFFER;
        }

        @Override
        public int completeStatus() {
            return GL30.GL_FRAMEBUFFER_COMPLETE;
        }

        @Override
        public int depth24Stencil8Format() {
            return GL30.GL_DEPTH24_STENCIL8;
        }

        @Override
        public int stencilIndex8Format() {
            return GL30.GL_STENCIL_INDEX8;
        }

        @Override
        public boolean supportsCombinedDepthStencil() {
            return true;
        }

        @Override
        public int genFramebuffer() {
            return GL30.glGenFramebuffers();
        }

        @Override
        public void bindFramebuffer(int fbo) {
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        }

        @Override
        public void deleteFramebuffer(int fbo) {
            if (fbo != 0) {
                GL30.glDeleteFramebuffers(fbo);
            }
        }

        @Override
        public int genRenderbuffer() {
            return GL30.glGenRenderbuffers();
        }

        @Override
        public void bindRenderbuffer(int rb) {
            GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, rb);
        }

        @Override
        public void deleteRenderbuffer(int rb) {
            if (rb != 0) {
                GL30.glDeleteRenderbuffers(rb);
            }
        }

        @Override
        public void renderbufferStorage(int format, int width, int height) {
            GL30.glRenderbufferStorage(GL30.GL_RENDERBUFFER, format, width, height);
        }

        @Override
        public void attachTexture2D(int attachment, int texture, int level) {
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, texture, level);
        }

        @Override
        public void attachRenderbuffer(int attachment, int renderbuffer) {
            GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, attachment, GL30.GL_RENDERBUFFER, renderbuffer);
        }

        @Override
        public int checkStatus() {
            return GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        }
    }

    // ------------------------------------------------------------------
    // ARB_framebuffer_object（方法名无后缀，常量无前缀）
    // ------------------------------------------------------------------

    private static final class ArbBackend implements ScopeBackend {
        static final ArbBackend INSTANCE = new ArbBackend();

        @Override
        public Kind kind() {
            return Kind.ARB;
        }

        @Override
        public boolean isNone() {
            return false;
        }

        @Override
        public int framebufferTarget() {
            return ARBFramebufferObject.GL_FRAMEBUFFER;
        }

        @Override
        public int colorAttachment0() {
            return ARBFramebufferObject.GL_COLOR_ATTACHMENT0;
        }

        @Override
        public int depthAttachment() {
            return ARBFramebufferObject.GL_DEPTH_ATTACHMENT;
        }

        @Override
        public int stencilAttachment() {
            return ARBFramebufferObject.GL_STENCIL_ATTACHMENT;
        }

        @Override
        public int depthStencilAttachment() {
            return ARBFramebufferObject.GL_DEPTH_STENCIL_ATTACHMENT;
        }

        @Override
        public int renderbufferTarget() {
            return ARBFramebufferObject.GL_RENDERBUFFER;
        }

        @Override
        public int completeStatus() {
            return ARBFramebufferObject.GL_FRAMEBUFFER_COMPLETE;
        }

        @Override
        public int depth24Stencil8Format() {
            return ARBFramebufferObject.GL_DEPTH24_STENCIL8;
        }

        @Override
        public int stencilIndex8Format() {
            return ARBFramebufferObject.GL_STENCIL_INDEX8;
        }

        @Override
        public boolean supportsCombinedDepthStencil() {
            return true;
        }

        @Override
        public int genFramebuffer() {
            return ARBFramebufferObject.glGenFramebuffers();
        }

        @Override
        public void bindFramebuffer(int fbo) {
            ARBFramebufferObject.glBindFramebuffer(ARBFramebufferObject.GL_FRAMEBUFFER, fbo);
        }

        @Override
        public void deleteFramebuffer(int fbo) {
            if (fbo != 0) {
                ARBFramebufferObject.glDeleteFramebuffers(fbo);
            }
        }

        @Override
        public int genRenderbuffer() {
            return ARBFramebufferObject.glGenRenderbuffers();
        }

        @Override
        public void bindRenderbuffer(int rb) {
            ARBFramebufferObject.glBindRenderbuffer(ARBFramebufferObject.GL_RENDERBUFFER, rb);
        }

        @Override
        public void deleteRenderbuffer(int rb) {
            if (rb != 0) {
                ARBFramebufferObject.glDeleteRenderbuffers(rb);
            }
        }

        @Override
        public void renderbufferStorage(int format, int width, int height) {
            ARBFramebufferObject.glRenderbufferStorage(ARBFramebufferObject.GL_RENDERBUFFER, format, width, height);
        }

        @Override
        public void attachTexture2D(int attachment, int texture, int level) {
            ARBFramebufferObject.glFramebufferTexture2D(
                    ARBFramebufferObject.GL_FRAMEBUFFER, attachment, GL11.GL_TEXTURE_2D, texture, level);
        }

        @Override
        public void attachRenderbuffer(int attachment, int renderbuffer) {
            ARBFramebufferObject.glFramebufferRenderbuffer(
                    ARBFramebufferObject.GL_FRAMEBUFFER, attachment, ARBFramebufferObject.GL_RENDERBUFFER, renderbuffer);
        }

        @Override
        public int checkStatus() {
            return ARBFramebufferObject.glCheckFramebufferStatus(ARBFramebufferObject.GL_FRAMEBUFFER);
        }
    }

    // ------------------------------------------------------------------
    // EXT_framebuffer_object（方法名/常量全带 _EXT 后缀；无组合 depth-stencil 附件）
    // ------------------------------------------------------------------

    private static final class ExtBackend implements ScopeBackend {
        static final ExtBackend INSTANCE = new ExtBackend();

        @Override
        public Kind kind() {
            return Kind.EXT;
        }

        @Override
        public boolean isNone() {
            return false;
        }

        @Override
        public int framebufferTarget() {
            return EXTFramebufferObject.GL_FRAMEBUFFER_EXT;
        }

        @Override
        public int colorAttachment0() {
            return EXTFramebufferObject.GL_COLOR_ATTACHMENT0_EXT;
        }

        @Override
        public int depthAttachment() {
            return EXTFramebufferObject.GL_DEPTH_ATTACHMENT_EXT;
        }

        @Override
        public int stencilAttachment() {
            return EXTFramebufferObject.GL_STENCIL_ATTACHMENT_EXT;
        }

        @Override
        public int depthStencilAttachment() {
            return 0;
        }

        @Override
        public int renderbufferTarget() {
            return EXTFramebufferObject.GL_RENDERBUFFER_EXT;
        }

        @Override
        public int completeStatus() {
            return EXTFramebufferObject.GL_FRAMEBUFFER_COMPLETE_EXT;
        }

        @Override
        public int depth24Stencil8Format() {
            return 0;
        }

        @Override
        public int stencilIndex8Format() {
            return EXTFramebufferObject.GL_STENCIL_INDEX8_EXT;
        }

        @Override
        public boolean supportsCombinedDepthStencil() {
            return false;
        }

        @Override
        public int genFramebuffer() {
            return EXTFramebufferObject.glGenFramebuffersEXT();
        }

        @Override
        public void bindFramebuffer(int fbo) {
            EXTFramebufferObject.glBindFramebufferEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT, fbo);
        }

        @Override
        public void deleteFramebuffer(int fbo) {
            if (fbo != 0) {
                EXTFramebufferObject.glDeleteFramebuffersEXT(fbo);
            }
        }

        @Override
        public int genRenderbuffer() {
            return EXTFramebufferObject.glGenRenderbuffersEXT();
        }

        @Override
        public void bindRenderbuffer(int rb) {
            EXTFramebufferObject.glBindRenderbufferEXT(EXTFramebufferObject.GL_RENDERBUFFER_EXT, rb);
        }

        @Override
        public void deleteRenderbuffer(int rb) {
            if (rb != 0) {
                EXTFramebufferObject.glDeleteRenderbuffersEXT(rb);
            }
        }

        @Override
        public void renderbufferStorage(int format, int width, int height) {
            EXTFramebufferObject.glRenderbufferStorageEXT(EXTFramebufferObject.GL_RENDERBUFFER_EXT, format, width, height);
        }

        @Override
        public void attachTexture2D(int attachment, int texture, int level) {
            EXTFramebufferObject.glFramebufferTexture2DEXT(
                    EXTFramebufferObject.GL_FRAMEBUFFER_EXT, attachment, GL11.GL_TEXTURE_2D, texture, level);
        }

        @Override
        public void attachRenderbuffer(int attachment, int renderbuffer) {
            EXTFramebufferObject.glFramebufferRenderbufferEXT(
                    EXTFramebufferObject.GL_FRAMEBUFFER_EXT, attachment, EXTFramebufferObject.GL_RENDERBUFFER_EXT, renderbuffer);
        }

        @Override
        public int checkStatus() {
            return EXTFramebufferObject.glCheckFramebufferStatusEXT(EXTFramebufferObject.GL_FRAMEBUFFER_EXT);
        }
    }

    // ------------------------------------------------------------------
    // 无 FBO 能力：不抛异常，恒返回不可用，上层靠 Caps 判定不进入后端。
    // ------------------------------------------------------------------

    private static final class NoneBackend implements ScopeBackend {
        @Override
        public Kind kind() {
            return Kind.NONE;
        }

        @Override
        public boolean isNone() {
            return true;
        }

        @Override
        public int framebufferTarget() {
            return 0;
        }

        @Override
        public int colorAttachment0() {
            return 0;
        }

        @Override
        public int depthAttachment() {
            return 0;
        }

        @Override
        public int stencilAttachment() {
            return 0;
        }

        @Override
        public int depthStencilAttachment() {
            return 0;
        }

        @Override
        public int renderbufferTarget() {
            return 0;
        }

        @Override
        public int completeStatus() {
            return 0;
        }

        @Override
        public int depth24Stencil8Format() {
            return 0;
        }

        @Override
        public int stencilIndex8Format() {
            return 0;
        }

        @Override
        public boolean supportsCombinedDepthStencil() {
            return false;
        }

        @Override
        public int genFramebuffer() {
            return 0;
        }

        @Override
        public void bindFramebuffer(int fbo) {
        }

        @Override
        public void deleteFramebuffer(int fbo) {
        }

        @Override
        public int genRenderbuffer() {
            return 0;
        }

        @Override
        public void bindRenderbuffer(int rb) {
        }

        @Override
        public void deleteRenderbuffer(int rb) {
        }

        @Override
        public void renderbufferStorage(int format, int width, int height) {
        }

        @Override
        public void attachTexture2D(int attachment, int texture, int level) {
        }

        @Override
        public void attachRenderbuffer(int attachment, int renderbuffer) {
        }

        @Override
        public int checkStatus() {
            return 0;
        }
    }
}
