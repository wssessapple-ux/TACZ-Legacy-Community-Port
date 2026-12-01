package com.tacz.legacy.api.entity

/**
 * 枪手怪实体对决策 brain 的公开持有入口。
 *
 * 附属 mod 拿到实体实例后，可用 `entity as? IGunMobBrainHolder` 判断并
 * [setGunMobBrain] 替换该实例的决策层；无需引用模组内部实体类。
 *
 * 替换后新 brain 应自行维护内部状态；旧 brain 的状态不会自动迁移。
 */
public interface IGunMobBrainHolder {

    /** 当前决策 brain。 */
    public fun getGunMobBrain(): IGunMobBrain

    /** 替换决策 brain。 */
    public fun setGunMobBrain(brain: IGunMobBrain): Unit
}
