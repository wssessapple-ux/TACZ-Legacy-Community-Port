package com.tacz.legacy.api.entity

import java.util.function.Supplier

/**
 * 枪手怪决策 brain 的公开注册点。
 *
 * 附属 mod 可在自身 preInit 阶段 [registerFactory] 注册一个 brain 工厂：
 * 此后每只枪手怪出生时都会用该工厂创建独立 brain 实例（实例内部保留冷却、
 * 横移相位等状态，必须每实体一份，不要在工厂里复用单例）。
 *
 * 未注册工厂时，实体回退到内置默认战术 brain。
 */
public object GunMobBrainRegistry {

    private var factory: Supplier<out IGunMobBrain>? = null

    /**
     * 注册自定义 brain 工厂；传 null 等价于 [clearFactory]，恢复内置默认。
     */
    @JvmStatic
    public fun registerFactory(supplier: Supplier<out IGunMobBrain>?): Unit {
        factory = supplier
    }

    /** 清空自定义工厂，后续出生的怪物回退内置默认 brain。 */
    @JvmStatic
    public fun clearFactory(): Unit {
        factory = null
    }

    /**
     * 实体出生时调用：有自定义工厂则创建新实例；返回 null 表示使用内置默认。
     */
    @JvmStatic
    public fun create(): IGunMobBrain? = factory?.get()
}
