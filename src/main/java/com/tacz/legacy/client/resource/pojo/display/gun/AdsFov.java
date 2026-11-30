package com.tacz.legacy.client.resource.pojo.display.gun;

import javax.annotation.Nullable;

/**
 * 模型 / 世界 FOV 的开镜过渡曲线（上游 AdsFov 等价移植）。
 * 缺省或无效通道保留原行为（线性 + 独立平滑器）。数据载体，求值接入延后。
 */
public class AdsFov {
    @Nullable
    private AdsCurve model;
    @Nullable
    private AdsCurve world;

    @Nullable
    public AdsCurve getModel() {
        return model != null && model.isValid() ? model : null;
    }

    @Nullable
    public AdsCurve getWorld() {
        return world != null && world.isValid() ? world : null;
    }
}
