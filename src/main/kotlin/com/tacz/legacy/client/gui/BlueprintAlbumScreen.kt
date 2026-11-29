package com.tacz.legacy.client.gui

import com.tacz.legacy.client.album.AlbumClientState
import com.tacz.legacy.common.item.BlueprintItem
import com.tacz.legacy.common.resource.TACZGunPackPresentation
import com.tacz.legacy.common.resource.TACZGunPackRuntimeRegistry
import net.minecraft.client.gui.GuiButton
import net.minecraft.client.gui.GuiScreen
import net.minecraft.client.resources.I18n
import net.minecraft.util.ResourceLocation
import net.minecraftforge.fml.relauncher.Side
import net.minecraftforge.fml.relauncher.SideOnly
import kotlin.math.ceil

/**
 * 制式档案图鉴屏：列出当前枪包全部枪型，已收录的显示本地化枪名与档位，
 * 未收录的显示占位，不暴露具体资源 id。纯展示，无容器槽位。
 */
@SideOnly(Side.CLIENT)
internal class BlueprintAlbumScreen : GuiScreen() {

    private var page: Int = 0
    private lateinit var prevButton: GuiButton
    private lateinit var nextButton: GuiButton

    private val guns: List<ResourceLocation>
        get() = TACZGunPackRuntimeRegistry.getSnapshot().guns.keys.toList()

    override fun initGui() {
        super.initGui()
        buttonList.clear()
        val centerX = width / 2
        val bottom = height / 2 + PANEL_H / 2 - 22
        prevButton = GuiButton(PREV_ID, centerX - PANEL_W / 2 + 8, bottom, 18, 20, "<")
        nextButton = GuiButton(NEXT_ID, centerX + PANEL_W / 2 - 26, bottom, 18, 20, ">")
        buttonList.add(prevButton)
        buttonList.add(nextButton)
    }

    override fun actionPerformed(button: GuiButton) {
        when (button.id) {
            PREV_ID -> page = (page - 1).coerceAtLeast(0)
            NEXT_ID -> page = (page + 1).coerceAtMost(maxPage)
        }
    }

    override fun doesGuiPauseGame(): Boolean = false

    override fun drawScreen(mouseX: Int, mouseY: Int, partialTicks: Float) {
        drawDefaultBackground()
        val snapshot = TACZGunPackRuntimeRegistry.getSnapshot()
        val total = guns.size
        val collected = AlbumClientState.entries.size

        val guiLeft = (width - PANEL_W) / 2
        val guiTop = (height - PANEL_H) / 2

        // 面板底
        drawRect(guiLeft, guiTop, guiLeft + PANEL_W, guiTop + PANEL_H, PANEL_BG)

        // 标题与进度
        drawCenteredString(fontRenderer, I18n.format("gui.tacz.album.title"), width / 2, guiTop + 10, COLOR_TITLE)
        drawCenteredString(
            fontRenderer,
            I18n.format("gui.tacz.album.progress", collected, total),
            width / 2,
            guiTop + 24,
            COLOR_NORMAL,
        )

        // 当前页条目
        val start = page * PAGE_SIZE
        val end = minOf(start + PAGE_SIZE, total)
        for (index in start until end) {
            val id = guns[index]
            val rowY = guiTop + 42 + (index - start) * ROW_H
            val tier = AlbumClientState.entries[id.toString()]
            if (tier != null) {
                val name = TACZGunPackPresentation.localizedGunName(snapshot, id)
                val tierKey = if (tier == BlueprintItem.TIER_ELITE) {
                    "tooltip.tacz.blueprint.tier.elite"
                } else {
                    "tooltip.tacz.blueprint.tier.basic"
                }
                drawString(fontRenderer, name, guiLeft + 12, rowY, COLOR_NORMAL)
                val tierLabel = I18n.format(tierKey)
                drawString(fontRenderer, tierLabel, guiLeft + PANEL_W - 12 - fontRenderer.getStringWidth(tierLabel), rowY, COLOR_MUTED)
            } else {
                drawString(fontRenderer, I18n.format("gui.tacz.album.unknown"), guiLeft + 12, rowY, COLOR_DIM)
            }
        }

        prevButton.enabled = page > 0
        nextButton.enabled = page < maxPage

        super.drawScreen(mouseX, mouseY, partialTicks)
    }

    private val maxPage: Int
        get() = maxOf(0, ceil(guns.size.toDouble() / PAGE_SIZE).toInt() - 1)

    private companion object {
        const val PANEL_W = 220
        const val PANEL_H = 180
        const val ROW_H = 16
        const val PAGE_SIZE = 10

        const val PREV_ID = 0
        const val NEXT_ID = 1

        const val PANEL_BG = 0xC0101010.toInt()
        const val COLOR_TITLE = 0xFFFFFFFF.toInt()
        const val COLOR_NORMAL = 0xFFFFFFFF.toInt()
        const val COLOR_MUTED = 0xFFAAAAAA.toInt()
        const val COLOR_DIM = 0xFF555555.toInt()
    }
}
