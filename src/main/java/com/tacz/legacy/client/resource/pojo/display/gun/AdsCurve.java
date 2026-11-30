package com.tacz.legacy.client.resource.pojo.display.gun;

import javax.annotation.Nullable;

/**
 * 开镜进度中的一段运动窗口与缓动曲线（上游 AdsCurve 等价移植）。
 * <p>
 * 本轮仅作为数据载体：保存起终点、缓动名、clamp 与 smooth 开关；
 * 缓动求值（24 种 ease）属消费侧，待开镜过渡钩子接入后再补。
 */
public class AdsCurve {
    private float start = 0;
    private float end = 1;
    @Nullable
    private String ease;
    private boolean clamp = true;
    private boolean smooth = true;

    public boolean isValid() {
        return Float.isFinite(start) && Float.isFinite(end)
                && start >= 0 && end <= 1 && start < end && ease != null;
    }

    public float getStart() {
        return start;
    }

    public float getEnd() {
        return end;
    }

    @Nullable
    public String getEase() {
        return ease;
    }

    public boolean isClamp() {
        return clamp;
    }

    public boolean isSmooth() {
        return smooth;
    }
}
