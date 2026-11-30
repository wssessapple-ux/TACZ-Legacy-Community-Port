package com.tacz.legacy.client.resource.pojo.display.gun;

import javax.annotation.Nullable;

/**
 * 第一人称开镜定位的分轴曲线（上游 AdsPath 等价移植）——起终点仍由模型观察节点决定。
 * 数据载体：求值接入延后。
 */
public class AdsPath {
    @Nullable
    private AdsCurve x;
    @Nullable
    private AdsCurve y;
    @Nullable
    private AdsCurve z;
    @Nullable
    private AdsCurve rotation;

    @Nullable
    public AdsCurve getX() {
        return x;
    }

    @Nullable
    public AdsCurve getY() {
        return y;
    }

    @Nullable
    public AdsCurve getZ() {
        return z;
    }

    @Nullable
    public AdsCurve getRotation() {
        return rotation;
    }

    public boolean isValid() {
        return x != null && x.isValid() && y != null && y.isValid()
                && z != null && z.isValid() && rotation != null && rotation.isValid();
    }
}
