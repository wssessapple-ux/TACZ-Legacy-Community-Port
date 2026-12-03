package com.tacz.legacy.common.resource

import com.tacz.legacy.api.DefaultAssets
import com.tacz.legacy.api.item.IGun
import com.tacz.legacy.api.item.attachment.AttachmentType
import com.tacz.legacy.api.modifier.Modifier
import com.tacz.legacy.api.modifier.ModifierEvaluator
import com.tacz.legacy.common.config.LegacyConfigManager
import net.minecraft.item.ItemStack
import net.minecraft.util.ResourceLocation
import kotlin.math.roundToInt

public data class TACZNearbyFireSoundProfile(
    val soundDistance: Int,
    val useSilenceSound: Boolean,
)

public object TACZGunSoundRouting {
    /** DEFAULT billboard uses the effective MUZZLE attachment's typed silence flag, as upstream. */
    @JvmStatic
    public fun shouldHideDefaultMuzzleFlash(stack: ItemStack): Boolean {
        val gun = stack.item as? IGun ?: return false
        val installed = gun.getAttachmentId(stack, AttachmentType.MUZZLE)
        val id = if (installed != DefaultAssets.EMPTY_ATTACHMENT_ID) installed
            else gun.getBuiltInAttachmentId(stack, AttachmentType.MUZZLE)
        if (id == DefaultAssets.EMPTY_ATTACHMENT_ID) return false
        val snapshot = TACZGunPackRuntimeRegistry.getSnapshot()
        val value = TACZGunPropertyResolver.attachmentDataFor(snapshot, id)
            ?.modifiers?.get("silence")?.getValue() as? TACZSilenceModifierValue
        return value?.useSilenceSound == true
    }

    @JvmStatic
    public fun resolveNearbyFireSoundProfile(stack: ItemStack): TACZNearbyFireSoundProfile {
        val defaultDistance = LegacyConfigManager.common.defaultGunFireSoundDistance.coerceAtLeast(0)
        val iGun = stack.item as? IGun ?: return TACZNearbyFireSoundProfile(defaultDistance, false)
        val modifiers = mutableListOf<Modifier>()
        val useSilenceFlags = mutableListOf<Boolean>()
        val snapshot = TACZGunPackRuntimeRegistry.getSnapshot()

        collectAttachmentIds(stack, iGun).forEach { attachmentId ->
            val typed = snapshot.attachments[attachmentId]
                ?.data
                ?.modifiers
                ?.get("silence")
                ?.getValue() as? TACZSilenceModifierValue
                ?: return@forEach
            modifiers += typed.distance
            useSilenceFlags += typed.useSilenceSound
        }

        val distance = ModifierEvaluator.eval(modifiers, defaultDistance.toDouble()).roundToInt().coerceAtLeast(0)
        val useSilenceSound = ModifierEvaluator.eval(useSilenceFlags, false)
        return TACZNearbyFireSoundProfile(soundDistance = distance, useSilenceSound = useSilenceSound)
    }

    private fun collectAttachmentIds(stack: ItemStack, iGun: IGun): Set<ResourceLocation> {
        val result = linkedSetOf<ResourceLocation>()
        AttachmentType.values()
            .asSequence()
            .filter { type -> type != AttachmentType.NONE }
            .forEach { type ->
                val attachmentId = iGun.getAttachmentId(stack, type)
                if (attachmentId != DefaultAssets.EMPTY_ATTACHMENT_ID) {
                    result += attachmentId
                }
                val builtInAttachmentId = iGun.getBuiltInAttachmentId(stack, type)
                if (builtInAttachmentId != DefaultAssets.EMPTY_ATTACHMENT_ID) {
                    result += builtInAttachmentId
                }
            }
        return result
    }
}
