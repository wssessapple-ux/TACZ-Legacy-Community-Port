package com.tacz.legacy.client.render;

import java.lang.reflect.Field;

/**
 * OptiFine 阴影 pass 判定（反射读取 {@code net.optifine.shaders.Shaders.isShadowPass}）。
 *
 * <p>实测：OptiFine 阴影 pass 中粒子回调仍被触发，但当前 GL 状态是阴影图 fbo/viewport，
 * 与主 pass 不同。上游枪口焰/弹壳等均做 shadow pass 屏蔽，这里给出同一语义的守卫：
 * 只在 OptiFine 类存在且确处阴影 pass 时返回 true。</p>
 *
 * <p>未安装 OptiFine 时类缺失，字段为 null，恒返回 false，无额外开销。</p>
 */
public final class ShadowPassGuard {
    private static final Field IS_SHADOW_PASS = resolve();

    private ShadowPassGuard() {
    }

    public static boolean isShadowPass() {
        Field field = IS_SHADOW_PASS;
        if (field == null) {
            return false;
        }
        try {
            return field.getBoolean(null);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Field resolve() {
        try {
            Class<?> shaders = Class.forName("net.optifine.shaders.Shaders");
            Field field = shaders.getField("isShadowPass");
            field.setAccessible(true);
            return field;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
