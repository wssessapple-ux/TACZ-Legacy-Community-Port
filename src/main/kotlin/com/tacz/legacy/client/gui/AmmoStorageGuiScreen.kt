package com.tacz.legacy.client.gui

import com.tacz.legacy.common.inventory.AmmoStorageContainer
import com.tacz.legacy.common.inventory.LegacyAmmoStorageAction
import com.tacz.legacy.common.network.TACZNetworkHandler
import com.tacz.legacy.common.network.message.client.ClientMessageAmmoStorageClick
import net.minecraft.client.resources.I18n
import net.minecraft.client.gui.Gui
import net.minecraft.client.gui.inventory.GuiContainer
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.RenderHelper
import net.minecraft.inventory.Container
import net.minecraft.inventory.IInventory
import net.minecraft.item.ItemStack

/**
 * 弹药库界面（上游 AmmoStorageScreen 的 1.12.2 等价）。
 *
 * 背景不再切原版 generic_54 纹理：面板与全部槽格由程序按同一套布局常量绘制，
 * 槽位 / 虚拟条目 / 点击命中 / 悬停高亮全部从 (列,行) 公式派生，从根上消除背景格子与槽位错位。
 * 容量满度条三段色 + 条目右下角缩写数量标签 + 虚拟条目点击（shift=快搬/右=半取/左=整取）。
 */
internal class AmmoStorageGuiScreen(
    container: AmmoStorageContainer,
    playerInventory: IInventory,
) : GuiContainer(container as Container) {

    private val menu: AmmoStorageContainer = container
    private var virtualClickButton = -1

    init {
        xSize = 176
        // 高度按最底的快捷栏槽框 + 下边距推算；库存与背包之间保留原有间距。
        ySize = HOTBAR_Y + CELL + 1 + BOTTOM_PADDING
    }

    override fun drawGuiContainerBackgroundLayer(partialTicks: Float, mouseX: Int, mouseY: Int) {
        // 整幅面板底
        drawRect(guiLeft, guiTop, guiLeft + xSize, guiTop + ySize, PANEL)
        // 标题条
        drawRect(guiLeft, guiTop, guiLeft + xSize, guiTop + TITLE_HEIGHT, TITLE_BAR)
        // 状态带
        drawRect(
            guiLeft, guiTop + TITLE_HEIGHT,
            guiLeft + xSize, guiTop + TITLE_HEIGHT + STATUS_HEIGHT,
            STATUS_BAR,
        )

        // 库存 27 格（虚拟条目）
        for (row in 0 until STORAGE_ROWS) {
            for (col in 0 until STORAGE_COLUMNS) {
                drawSlotCell(guiLeft + COL_X + col * SLOT_PITCH, guiTop + STORAGE_Y + row * SLOT_PITCH)
            }
        }
        // 玩家背包 27 格
        for (row in 0 until 3) {
            for (col in 0 until 9) {
                drawSlotCell(guiLeft + COL_X + col * SLOT_PITCH, guiTop + INVENTORY_Y + row * SLOT_PITCH)
            }
        }
        // 快捷栏 9 格
        for (col in 0 until 9) {
            drawSlotCell(guiLeft + COL_X + col * SLOT_PITCH, guiTop + HOTBAR_Y)
        }

        // 外边框：左上亮，右下暗
        drawRect(guiLeft, guiTop, guiLeft + xSize, guiTop + 1, BORDER_LIGHT)
        drawRect(guiLeft, guiTop, guiLeft + 1, guiTop + ySize, BORDER_LIGHT)
        drawRect(guiLeft, guiTop + ySize - 1, guiLeft + xSize, guiTop + ySize, BORDER_DARK)
        drawRect(guiLeft + xSize - 1, guiTop, guiLeft + xSize, guiTop + ySize, BORDER_DARK)

        renderCapacity()

        // 条目渲染
        val entries = menu.getEntries()
        RenderHelper.enableGUIStandardItemLighting()
        for (i in entries.indices) {
            val entry = entries[i]
            val x = guiLeft + COL_X + i % STORAGE_COLUMNS * SLOT_PITCH
            val y = guiTop + STORAGE_Y + i / STORAGE_COLUMNS * SLOT_PITCH
            itemRender.renderItemAndEffectIntoGUI(entry.sample, x, y)
            renderSizeLabel(x, y, formatCount(entry.count))
        }
        RenderHelper.disableStandardItemLighting()

        // 悬停高亮
        val hovered = getVirtualCell(mouseX, mouseY)
        if (hovered >= 0) {
            val x = guiLeft + COL_X + hovered % STORAGE_COLUMNS * SLOT_PITCH
            val y = guiTop + STORAGE_Y + hovered / STORAGE_COLUMNS * SLOT_PITCH
            GlStateManager.disableLighting()
            GlStateManager.disableDepth()
            GlStateManager.colorMask(true, true, true, false)
            drawGradientRect(x, y, x + CELL, y + CELL, -0x807F80, -0x807F80)
            GlStateManager.colorMask(true, true, true, true)
            GlStateManager.enableLighting()
            GlStateManager.enableDepth()
        }
    }

    /** 画一个 18×18 槽格外框 + 16×16 内底；(x,y) 为内框左上。 */
    private fun drawSlotCell(x: Int, y: Int) {
        Gui.drawRect(x - 1, y - 1, x + CELL + 1, y, BORDER_LIGHT)
        Gui.drawRect(x - 1, y, x, y + CELL, BORDER_LIGHT)
        Gui.drawRect(x + CELL, y, x + CELL + 1, y + CELL, BORDER_DARK)
        Gui.drawRect(x - 1, y + CELL, x + CELL + 1, y + CELL + 1, BORDER_DARK)
        Gui.drawRect(x, y, x + CELL, y + CELL, CELL_FILL)
    }

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        drawDefaultBackground()
        super.drawScreen(mouseX, mouseY, partialTicks)
        renderAmmoTooltip(mouseX, mouseY)
    }

    private fun renderAmmoTooltip(mouseX: Int, mouseY: Int) {
        // 状态带 tooltip
        if (isPointInRegion(COL_X, TITLE_HEIGHT, xSize - 16, STATUS_HEIGHT - 5, mouseX, mouseY)) {
            drawHoveringText(
                listOf(
                    I18n.format("gui.tacz.ammo_storage.capacity_detail", menu.getUsedStacks(), menu.getCapacityStacks()),
                    I18n.format("gui.tacz.ammo_storage.free_capacity", maxOf(0, menu.getCapacityStacks() - menu.getUsedStacks())),
                ),
                mouseX, mouseY,
            )
            return
        }
        val cell = getVirtualCell(mouseX, mouseY)
        val entries = menu.getEntries()
        if (cell in entries.indices && draggedStack().isEmpty) {
            val entry = entries[cell]
            val tooltip = ArrayList(entry.sample.getTooltip(mc.player,
                if (mc.gameSettings.advancedItemTooltips) net.minecraft.client.util.ITooltipFlag.TooltipFlags.ADVANCED
                else net.minecraft.client.util.ITooltipFlag.TooltipFlags.NORMAL))
            tooltip.add(
                I18n.format("gui.tacz.ammo_storage.count", entry.count)
                    .replace('&', '\u00a7'),
            )
            val remainingLine = I18n.format("gui.tacz.ammo_storage.remaining", entry.remainingCapacity)
            tooltip.add(if (entry.remainingCapacity == 0L) "\u00a7c$remainingLine" else "\u00a77$remainingLine")
            drawHoveringText(tooltip, mouseX, mouseY)
        }
    }

    override fun mouseClicked(mouseX: Int, mouseY: Int, mouseButton: Int) {
        val cell = getVirtualCell(mouseX, mouseY)
        if (cell >= 0 && (mouseButton == 0 || mouseButton == 1)) {
            val entryId = if (cell < menu.getEntries().size) menu.getEntries()[cell].id else -1
            val action = if (isShiftKeyDown()) {
                LegacyAmmoStorageAction.QUICK_MOVE
            } else if (mouseButton == 1) {
                LegacyAmmoStorageAction.PICKUP_HALF
            } else {
                LegacyAmmoStorageAction.PICKUP
            }
            TACZNetworkHandler.sendToServer(ClientMessageAmmoStorageClick(menu.windowId, entryId, action))
            virtualClickButton = mouseButton
            return
        }
        super.mouseClicked(mouseX, mouseY, mouseButton)
    }

    override fun mouseClickMove(mouseX: Int, mouseY: Int, clickedMouseButton: Int, timeSinceLastClick: Long) {
        if (virtualClickButton >= 0) {
            return
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick)
    }

    override fun mouseReleased(mouseX: Int, mouseY: Int, state: Int) {
        if (state == virtualClickButton) {
            virtualClickButton = -1
            return
        }
        super.mouseReleased(mouseX, mouseY, state)
    }

    private fun getVirtualCell(mouseX: Int, mouseY: Int): Int {
        for (cell in 0 until STORAGE_SLOT_COUNT) {
            val x = COL_X + cell % STORAGE_COLUMNS * SLOT_PITCH
            val y = STORAGE_Y + cell / STORAGE_COLUMNS * SLOT_PITCH
            if (isPointInRegion(x, y, CELL, CELL, mouseX, mouseY)) {
                return cell
            }
        }
        return -1
    }

    private fun renderCapacity() {
        val font = fontRenderer
        val capacity = I18n.format("gui.tacz.ammo_storage.capacity", menu.getUsedStacks(), menu.getCapacityStacks())
        val types = I18n.format("gui.tacz.ammo_storage.types", menu.getEntries().size, STORAGE_SLOT_COUNT)
        font.drawStringWithShadow(
            capacity,
            (guiLeft + 8).toFloat(), (guiTop + TITLE_HEIGHT + 1).toFloat(), TEXT_NORMAL,
        )
        val typesColor = if (menu.getEntries().size == STORAGE_SLOT_COUNT) TEXT_FULL else TEXT_NORMAL
        font.drawStringWithShadow(
            types,
            (guiLeft + xSize - 8 - font.getStringWidth(types)).toFloat(), (guiTop + TITLE_HEIGHT + 1).toFloat(), typesColor,
        )
        val x = guiLeft + 8
        val y = guiTop + TITLE_HEIGHT + 14
        val fullness = if (menu.getCapacityStacks() <= 0) 0.0
        else minOf(1.0, menu.getUsedStacks().toDouble() / menu.getCapacityStacks())
        val color = when {
            fullness >= 1.0 -> 0xFFC45A48.toInt()
            fullness >= 0.75 -> 0xFFD7A744.toInt()
            else -> 0xFF65A85C.toInt()
        }
        Gui.drawRect(x, y, x + 160, y + 6, 0xFF373737.toInt())
        Gui.drawRect(x + 1, y + 1, x + 159, y + 5, 0xFF777777.toInt())
        Gui.drawRect(x + 1, y + 1, x + 1 + Math.round(158 * fullness).toInt(), y + 5, color)
    }

    private fun formatCount(count: Long): String = when {
        count >= 1_000_000_000L -> formatCompact(count, 1_000_000_000L, "b")
        count >= 1_000_000L -> formatCompact(count, 1_000_000L, "m")
        count >= 1_000L -> formatCompact(count, 1_000L, "k")
        else -> count.toString()
    }

    private fun formatCompact(count: Long, unit: Long, suffix: String): String {
        val whole = count / unit
        val decimal = count % unit / (unit / 10)
        return if (decimal == 0L || whole >= 10) "$whole$suffix" else "$whole.$decimal$suffix"
    }

    private fun renderSizeLabel(x: Int, y: Int, text: String) {
        val scale = 0.666f
        GlStateManager.pushMatrix()
        GlStateManager.disableDepth()
        GlStateManager.translate(0f, 0f, 200f)
        GlStateManager.scale(scale, scale, 1f)
        fontRenderer.drawStringWithShadow(
            text,
            ((x + 17 - fontRenderer.getStringWidth(text) * scale) / scale),
            ((y + 12) / scale),
            0xFFFFFFFF.toInt(),
        )
        GlStateManager.popMatrix()
        GlStateManager.enableDepth()
    }

    private fun draggedStack(): ItemStack = menu.getCarriedStack()

    private companion object {
        // 复用容器布局常量，避免界面与槽位各算一套。
        private val TITLE_HEIGHT = AmmoStorageContainer.TITLE_HEIGHT
        private val STATUS_HEIGHT = AmmoStorageContainer.STATUS_HEIGHT
        private val STORAGE_ROWS = AmmoStorageContainer.STORAGE_ROWS
        private val STORAGE_COLUMNS = AmmoStorageContainer.STORAGE_COLUMNS
        private val STORAGE_SLOT_COUNT = AmmoStorageContainer.STORAGE_SLOT_COUNT
        private val COL_X = AmmoStorageContainer.COL_X
        private val SLOT_PITCH = AmmoStorageContainer.SLOT_PITCH
        private val CELL = AmmoStorageContainer.CELL
        private val STORAGE_Y = AmmoStorageContainer.STORAGE_Y
        private val INVENTORY_Y = AmmoStorageContainer.INVENTORY_Y
        private val HOTBAR_Y = AmmoStorageContainer.HOTBAR_Y

        /** 底部留白：快捷栏底框到面板底边。 */
        private const val BOTTOM_PADDING = 8

        private const val PANEL = 0xC01E1E1E.toInt()
        private const val TITLE_BAR = 0xFF262A31.toInt()
        private const val STATUS_BAR = 0xFF202329.toInt()
        private const val CELL_FILL = 0xFF2A2D33.toInt()
        private const val BORDER_LIGHT = 0xFF454B57.toInt()
        private const val BORDER_DARK = 0xFF0E1013.toInt()
        private const val TEXT_NORMAL = 0xFFB0B4BC.toInt()
        private const val TEXT_FULL = 0xFFC45A48.toInt()
    }
}
