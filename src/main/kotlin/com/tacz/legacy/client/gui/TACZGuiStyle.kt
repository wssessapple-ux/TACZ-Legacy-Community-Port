package com.tacz.legacy.client.gui

import net.minecraft.client.gui.Gui

/**
 * 公共 GUI 结构样式：面板 / 边框 / 槽格的共享配色与绘制 helper。
 *
 * 仅收敛三屏（弹药箱 / 弹药库 / 区块加载器）重复出现的结构色与自绘边框、槽格；
 * 各屏特有的状态色、文本语义色与局部高亮保留在各自屏幕内，不在此强行统一。
 * 取值与原各屏私有副本保持一致，抽离不改视觉。
 */
internal object TACZGuiStyle {
    /** 整幅面板底（半透明深灰）。 */
    const val PANEL = 0xC01E1E1E.toInt()
    /** 顶部标题条底色。 */
    const val TITLE_BAR = 0xFF262A31.toInt()
    /** 标题条下沿分隔线。 */
    const val TITLE_DIVIDER = 0xFF101216.toInt()
    /** 状态带底色。 */
    const val STATUS_BAR = 0xFF202329.toInt()
    /** 槽格内底。 */
    const val CELL_FILL = 0xFF2A2D33.toInt()
    /** 边框受光边（左上）。 */
    const val BORDER_LIGHT = 0xFF454B57.toInt()
    /** 边框背光边（右下）。 */
    const val BORDER_DARK = 0xFF0E1013.toInt()

    /**
     * 画面板外边框：左上受光边、右下背光边，与各屏原 4 条 drawRect 等价。
     *
     * @param left 面板左上 x（含 guiLeft 偏移）
     * @param top 面板左上 y（含 guiTop 偏移）
     * @param w 面板宽（xSize）
     * @param h 面板高（ySize）
     */
    fun drawBorder(left: Int, top: Int, w: Int, h: Int) {
        Gui.drawRect(left, top, left + w, top + 1, BORDER_LIGHT)
        Gui.drawRect(left, top, left + 1, top + h, BORDER_LIGHT)
        Gui.drawRect(left, top + h - 1, left + w, top + h, BORDER_DARK)
        Gui.drawRect(left + w - 1, top, left + w, top + h, BORDER_DARK)
    }

    /**
     * 画一个槽格：外框 18×18（含受光/背光边）+ 内底 16×16；(x,y) 为内框左上。
     *
     * @param cell 内框边长（通常 16）
     */
    fun drawSlotCell(x: Int, y: Int, cell: Int) {
        Gui.drawRect(x - 1, y - 1, x + cell + 1, y, BORDER_LIGHT)
        Gui.drawRect(x - 1, y, x, y + cell, BORDER_LIGHT)
        Gui.drawRect(x + cell, y, x + cell + 1, y + cell, BORDER_DARK)
        Gui.drawRect(x - 1, y + cell, x + cell + 1, y + cell + 1, BORDER_DARK)
        Gui.drawRect(x, y, x + cell, y + cell, CELL_FILL)
    }
}
