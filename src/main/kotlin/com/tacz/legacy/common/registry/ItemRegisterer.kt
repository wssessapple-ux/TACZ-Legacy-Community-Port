package com.tacz.legacy.common.registry

import com.tacz.legacy.TACZLegacy
import com.tacz.legacy.common.item.LegacyItems
import com.tacz.legacy.common.item.equipment.LegacyCompatItems
import net.minecraft.item.Item
import net.minecraftforge.event.RegistryEvent
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent

internal object ItemRegisterer {
    @SubscribeEvent
    internal fun onRegister(event: RegistryEvent.Register<Item>): Unit {
        LegacyItems.registerAll(event.registry)
        LegacyCompatItems.registerAll(event.registry)
        TACZLegacy.logger.info(
            "Registered {} TACZ foundation items (plus {} LRT compat bridges).",
            LegacyItems.allItems.size,
            LegacyCompatItems.compatItems.size,
        )
    }
}
