package com.tacz.legacy.client.gui

import com.tacz.legacy.api.DefaultAssets
import com.tacz.legacy.api.item.IAmmoBox
import com.tacz.legacy.client.foundation.TACZAsciiFontHelper
import com.tacz.legacy.common.inventory.AmmoBoxContainer
import com.tacz.legacy.common.resource.TACZGunPackPresentation
import com.tacz.legacy.common.resource.TACZGunPackRuntimeRegistry
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.inventory.GuiContainer
import net.minecraft.client.resources.I18n
import net.minecraft.entity.player.InventoryPlayer
import net.minecraft.util.ResourceLocation
import net.minecraftforge.fml.relauncher.Side
import net.minecraftforge.fml.relauncher.SideOnly

@SideOnly(Side.CLIENT)
internal class AmmoBoxScreen(
    private val menu: AmmoBoxContainer,
    playerInventory: InventoryPlayer,
) : GuiContainer(menu) {

    init {
        xSize = 176
        ySize = 178
    }

    override fun drawGuiContainerBackgroundLayer(partialTicks: Float, mouseX: Int, mouseY: Int) {
        // 整幅纯色面板底（不再切贴图，避免背景贴不上 / 格子错位）。
        drawRect(guiLeft, guiTop, guiLeft + xSize, guiTop + ySize, PANEL)

        // 弹药槽
        drawSlotCell(guiLeft + AmmoBoxContainer.AMMO_SLOT_X, guiTop + AmmoBoxContainer.AMMO_SLOT_Y)
        // 玩家背包 27 格
        for (row in 0 until 3) {
            for (col in 0 until 9) {
                drawSlotCell(
                    guiLeft + AmmoBoxContainer.INVENTORY_X + col * AmmoBoxContainer.SLOT_PITCH,
                    guiTop + AmmoBoxContainer.INVENTORY_Y + row * AmmoBoxContainer.SLOT_PITCH,
                )
            }
        }
        // 快捷栏 9 格
        for (col in 0 until 9) {
            drawSlotCell(
                guiLeft + AmmoBoxContainer.INVENTORY_X + col * AmmoBoxContainer.SLOT_PITCH,
                guiTop + AmmoBoxContainer.HOTBAR_Y,
            )
        }

        // 外边框：左上亮，右下暗
        drawRect(guiLeft, guiTop, guiLeft + xSize, guiTop + 1, BORDER_LIGHT)
        drawRect(guiLeft, guiTop, guiLeft + 1, guiTop + ySize, BORDER_LIGHT)
        drawRect(guiLeft, guiTop + ySize - 1, guiLeft + xSize, guiTop + ySize, BORDER_DARK)
        drawRect(guiLeft + xSize - 1, guiTop, guiLeft + xSize, guiTop + ySize, BORDER_DARK)
    }

    /** 画一个 18×18 槽格外框 + 16×16 内底；(x,y) 为内框左上。 */
    private fun drawSlotCell(x: Int, y: Int) {
        Gui.drawRect(x - 1, y - 1, x + AmmoBoxContainer.CELL + 1, y, BORDER_LIGHT)
        Gui.drawRect(x - 1, y, x, y + AmmoBoxContainer.CELL, BORDER_LIGHT)
        Gui.drawRect(x + AmmoBoxContainer.CELL, y, x + AmmoBoxContainer.CELL + 1, y + AmmoBoxContainer.CELL, BORDER_DARK)
        Gui.drawRect(x - 1, y + AmmoBoxContainer.CELL, x + AmmoBoxContainer.CELL + 1, y + AmmoBoxContainer.CELL + 1, BORDER_DARK)
        Gui.drawRect(x, y, x + AmmoBoxContainer.CELL, y + AmmoBoxContainer.CELL, CELL_FILL)
    }

    override fun drawGuiContainerForegroundLayer(mouseX: Int, mouseY: Int) {
        val box = menu.ammoBox.item as? IAmmoBox
        val ammoId = menu.ammoInventory.ammoId
        val empty = ammoId == DefaultAssets.EMPTY_AMMO_ID
        val slotStack = menu.inventorySlots.getOrNull(0)?.stack
        val count = if (slotStack == null || slotStack.isEmpty) 0 else slotStack.count
        val max = menu.ammoInventory.maxStackLimit
        val creative = box != null && (box.isCreative(menu.ammoBox) || box.isAllTypeCreative(menu.ammoBox))

        val statusColor = when {
            creative -> COLOR_FULL
            empty -> COLOR_EMPTY
            count >= max -> COLOR_FULL
            else -> COLOR_NORMAL
        }

        // 标题
        TACZAsciiFontHelper.drawStringWithShadow(fontRenderer, titleName, 8f, 6f, COLOR_NORMAL)

        // 当前口径
        val ammoName = if (empty) I18n.format("gui.tacz.ammo_box.empty") else localizedAmmoName(ammoId)
        TACZAsciiFontHelper.drawStringWithShadow(fontRenderer, ammoName, 50f, 34f, statusColor)

        // 存量 / 容量
        if (!empty) {
            val countText = if (creative) "∞" else "$count/$max"
            TACZAsciiFontHelper.drawStringWithShadow(fontRenderer, countText, 50f, 46f, statusColor)
        }

        TACZAsciiFontHelper.drawStringWithShadow(
            fontRenderer,
            I18n.format("gui.tacz.ammo_box.inventory"),
            8f,
            72f,
            COLOR_NORMAL,
        )

        // 底部版权署名（居中，暗灰）
        val copyright = I18n.format("gui.tacz.chunk_loader.copyright")
        TACZAsciiFontHelper.drawCenteredStringWithShadow(
            fontRenderer,
            copyright,
            xSize / 2,
            165,
            COLOR_COPYRIGHT,
        )
    }

    private val titleName: String
        get() = menu.ammoBox.displayName

    private fun localizedAmmoName(ammoId: ResourceLocation): String {
        val snapshot = TACZGunPackRuntimeRegistry.getSnapshot()
        return TACZGunPackPresentation.localizedAmmoName(snapshot, ammoId, ammoId.toString())
    }

    private companion object {
        const val COLOR_EMPTY = 0xFFAAAAAA.toInt()
        const val COLOR_NORMAL = 0xFFFFFFFF.toInt()
        const val COLOR_FULL = 0xFF55FF55.toInt()
        const val COLOR_COPYRIGHT = 0xFF6A707C.toInt()

        const val PANEL = 0xC01E1E1E.toInt()
        const val CELL_FILL = 0xFF2A2D33.toInt()
        const val BORDER_LIGHT = 0xFF454B57.toInt()
        const val BORDER_DARK = 0xFF0E1013.toInt()
    }
}
