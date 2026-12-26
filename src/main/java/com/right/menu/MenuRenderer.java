package com.right.menu;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class MenuRenderer {

    public static final int BG = 0xFF000000;
    public static final int BORDER = 0xFF8B0000;
    public static final int HOVER = 0xFF8B0000;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_DISABLED = 0xFF555555;
    public static final int DIVIDER = 0xFF5A0000;
    /** 拆分子窗口数量进度条滑块手柄底色（#D6C7B0）。 */
    public static final int HANDLE = 0xFFD6C7B0;
    /** 窗口标题颜色 #F5EFE6（属性/NBT 与拆分/丢弃窗口标题统一）。 */
    public static final int TITLE = 0xFFF5EFE6;
    /** NBT 内容文本颜色 #D8D0C6（只读、可滚动）。 */
    public static final int NBT_TEXT = 0xFFD8D0C6;
    /** 窗口深红外框 #6E1010。 */
    public static final int WINDOW_BORDER = 0xFF6E1010;
    /** 窗口面板底（偏红近黑）#141010。 */
    public static final int WINDOW_PANEL = 0xFF141010;
    /** 标题栏暗红底 #4A1515。 */
    public static final int WINDOW_TITLEBAR = 0xFF4A1515;
    /** 内容区（比面板底更暗一档）#0A0808。 */
    public static final int WINDOW_CONTENT = 0xFF0A0808;
    /** 底部按钮栏（略亮暗色）#1E1414。 */
    public static final int WINDOW_BUTTONBAR = 0xFF1E1414;
    /** 交互高亮亮红 #C53030（悬停/按下）。 */
    public static final int WINDOW_HIGHLIGHT = 0xFFC53030;
    /** 滚动条轨道深暗色 #241818。 */
    public static final int SCROLL_TRACK = 0xFF241818;
    /** 滚动条滑块暗红 #8B1A1A。 */
    public static final int SCROLL_THUMB = 0xFF8B1A1A;
    public static final int ITEM_H = 14;
    /** 菜单文字左右内边距（并用于 menuW = maxW + 2 * MENU_PADDING_X）；整行悬停高亮只让出外框线宽。 */
    public static final int MENU_PADDING_X = 8;
    /** 主菜单上下留白取外框线宽，首尾菜单项整行高亮与外框内缘贴合无空隙。 */
    public static final int MENU_PADDING_Y = 1;
    /** 主菜单外框线宽：菜单项整行矩形取外框内侧，不覆盖外框。 */
    public static final int MENU_BORDER_W = 1;
    /** 同组小分割线占用的总高度（1px 分割线，独立占位并贴合相邻菜单项）。 */
    public static final int SMALL_DIVIDER_H = 1;
    /** 跨组大分割线占用的总高度（1px 通栏分割线，独立占位并贴合相邻菜单项无空隙）。 */
    public static final int BIG_DIVIDER_H = 1;
    /** 主菜单 overlay 的 Z 抬升量。原版物品 Tooltip（含 Curios 覆盖的 renderTooltip）固定画在 Z=400，
     *  因此菜单必须 &gt;400（这里取 500）才能在 LEQUAL 深度测试下比 Tooltip 更近、拒绝其后绘制；
     *  同时大于人物模型(50)/槽位物品(150)/携带物品(232)。子窗口在此基础上再加 SUBWINDOW_Z_OFFSET。 */
    public static final float MENU_Z_OFFSET = 500.0F;
    /** 子窗口相对主菜单的额外 Z 抬升量，确保子窗口（背景/控件/文字）严格盖在主菜单文字之上。 */
    private static final float SUBWINDOW_Z_OFFSET = 100.0F;

    /**
     * 统一「顶层 overlay」绘制入口：保存/恢复渲染状态（深度测试 + 矩阵 + 颜色），
     * 在 MENU_Z_OFFSET 深度下调用 {@link #drawOverlay}。InventoryScreen / AbstractContainerScreen
     * 的 render TAIL Mixin 与 Curios 屏幕的 ScreenEvent.Render.Post 均复用此方法，
     * 保证坐标、拖动偏移、命中检测与 Z 层级完全一致，避免散落实现造成点击错位或渲染状态泄漏。
     */
    public static void renderOverlay(GuiGraphics g, AbstractContainerScreen<?> screen, int mouseX, int mouseY) {
        RenderSystem.disableDepthTest();
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, MENU_Z_OFFSET);
        try {
            drawOverlay(g, screen, mouseX, mouseY);
        } finally {
            g.pose().popPose();
            RenderSystem.enableDepthTest();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    public static void drawOverlay(GuiGraphics g, AbstractContainerScreen<?> screen, int mouseX, int mouseY) {
        drawUseProgress(g, screen);
        if (ClientRightMenuState.menuOpen) {
            drawMenu(g, screen, mouseX, mouseY);
        }
        if (ClientRightMenuState.subWindow != null) {
            drawSubWindow(g, mouseX, mouseY);
        }
        if (ClientRightMenuState.nbtWindow != null) {
            drawNbtWindow(g, mouseX, mouseY);
        }
        drawToast(g, screen);
    }

    public static void drawMenu(GuiGraphics g, AbstractContainerScreen<?> screen, int mx, int my) {
        int x = ClientRightMenuState.menuX;
        int y = ClientRightMenuState.menuY;
        int w = ClientRightMenuState.menuW;
        int h = ClientRightMenuState.menuH;
        Font font = Minecraft.getInstance().font;

        g.fill(x, y, x + w, y + h, BG);
        drawBorder(g, x, y, w, h, BORDER);

        for (int i = 0; i < ClientRightMenuState.menuItems.size(); i++) {
            MenuEntry entry = ClientRightMenuState.menuItems.get(i);
            int ex = entry.entryX();
            int ey = entry.entryY();
            int ew = entry.entryW();
            int eh = entry.entryH();
            boolean hovered = ClientRightMenuState.subWindow == null && ClientRightMenuState.nbtWindow == null
                    && entry.contains(mx, my);
            if (hovered) {
                // 悬停底色覆盖整行菜单项：y 与外框内侧对齐，高度为 entryH，不覆盖外框/相邻项/分割线
                g.fill(ex, ey, ex + ew, ey + eh, HOVER);
            }
            // 分割线各自使用与布局累计一致的占位高度，画在菜单项矩形之外并与之贴合无空隙；
            // 小/大分割线均取外框内侧整行宽度，与悬停高亮左右边缘对齐（不盖住外框、两侧不留空隙）
            if (entry.dividerBefore() == MenuEntry.Divider.SMALL) {
                int divY = ey - SMALL_DIVIDER_H;
                g.fill(x + MENU_BORDER_W, divY, x + w - MENU_BORDER_W, divY + 1, DIVIDER);
            } else if (entry.dividerBefore() == MenuEntry.Divider.BIG) {
                int divY = ey - BIG_DIVIDER_H;
                g.fill(x + MENU_BORDER_W, divY, x + w - MENU_BORDER_W, divY + 1, BORDER);
            }
            int color = entry.enabled() ? TEXT : TEXT_DISABLED;
            int textY = ey + (eh - font.lineHeight) / 2;
            g.drawString(font, entry.label(), x + MENU_PADDING_X, textY, color);
        }
    }

    public static void drawSubWindow(GuiGraphics g, int mx, int my) {
        ClientRightMenuState.SubWindow sw = ClientRightMenuState.subWindow;
        if (sw == null) {
            return;
        }
        Font font = Minecraft.getInstance().font;

        // 子窗口抬高 Z：GuiGraphics 按 RenderType 分批 flush（text 批晚于 gui 批），
        // 若与主菜单共用同一 Z，主菜单文字（text）会盖在子窗口背景（gui）之上。
        // 抬高 Z 后子窗口深度更近，主菜单文字在重叠处被 LEQUAL 深度测试拒绝。
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, SUBWINDOW_Z_OFFSET);
        try {
            // 面板底 + 深红外框（与 NBT 窗口统一）
            g.fill(sw.x, sw.y, sw.x + sw.w, sw.y + sw.h, WINDOW_PANEL);
            drawBorder(g, sw.x, sw.y, sw.w, sw.h, WINDOW_BORDER);

            // 标题栏暗红底 + 顶部标题（拆分/丢弃，得意黑 + 标题色，无阴影，单行）
            int titleH = ClientRightMenuState.SUBWINDOW_TITLE_H;
            g.fill(sw.x + 1, sw.y + 1, sw.x + sw.w - 1, sw.y + 1 + titleH, WINDOW_TITLEBAR);
            Component title = RightMenuFonts.smileySans(
                    sw.type == ClientRightMenuState.SubWindow.Type.SPLIT ? "拆分" : "丢弃");
            g.drawString(font, title, sw.x + 6, sw.y + 1 + (titleH - font.lineHeight) / 2, TITLE, false);

            // 关闭 X：深红底，悬停/按下亮红，无阴影
            boolean xHover = mx >= sw.closeX && mx < sw.closeX + sw.closeW
                    && my >= sw.closeY && my < sw.closeY + sw.closeH;
            g.fill(sw.closeX, sw.closeY, sw.closeX + sw.closeW, sw.closeY + sw.closeH,
                    xHover ? WINDOW_HIGHLIGHT : WINDOW_TITLEBAR);
            Component xText = RightMenuFonts.smileySans("X");
            int xw = font.width(xText);
            g.drawString(font, xText, sw.closeX + (sw.closeW - xw) / 2,
                    sw.closeY + (sw.closeH - font.lineHeight) / 2, TEXT, false);

            String text = sw.selected + "/" + sw.total;
            g.drawString(font, text, sw.x + sw.w / 2 - font.width(text) / 2, sw.y + 28, TEXT, false);

            // 数量进度条：轨道背景 + 已填充 + 边框（保持既有视觉与手柄 #D6C7B0）
            g.fill(sw.barX, sw.barY, sw.barX + sw.barW, sw.barY + sw.barH, TEXT_DISABLED);
            int filled = sw.total <= 0 ? 0 : (int) (sw.barW * sw.selected / (double) sw.total);
            g.fill(sw.barX, sw.barY, sw.barX + filled, sw.barY + sw.barH, HOVER);
            drawBorder(g, sw.barX, sw.barY, sw.barW, sw.barH, BORDER);

            // -/+ 步进按钮与滑块手柄
            drawStepButton(g, sw.minusX, sw.minusY, sw.minusW, sw.minusH, false);
            drawStepButton(g, sw.plusX, sw.plusY, sw.plusW, sw.plusH, true);
            drawSliderHandle(g, sw);

            // 确认按钮：深红底，悬停/按下亮红，无阴影
            boolean confirmHover = mx >= sw.confirmX && mx < sw.confirmX + sw.confirmW
                    && my >= sw.confirmY && my < sw.confirmY + sw.confirmH;
            g.fill(sw.confirmX, sw.confirmY, sw.confirmX + sw.confirmW, sw.confirmY + sw.confirmH,
                    confirmHover ? WINDOW_HIGHLIGHT : WINDOW_BORDER);
            String confirmText = sw.type == ClientRightMenuState.SubWindow.Type.SPLIT ? "拆分" : "丢弃";
            g.drawString(font, confirmText, sw.x + sw.w / 2 - font.width(confirmText) / 2,
                    sw.confirmY + (sw.confirmH - font.lineHeight) / 2, TEXT, false);
        } finally {
            g.pose().popPose();
        }
    }

    /** NBT 查看窗口：面板黑红底 + 深红外框 + 标题栏/内容区/按钮栏分区 + 只读文本 + 低调滚动条。 */
    public static void drawNbtWindow(GuiGraphics g, int mx, int my) {
        NbtViewWindow w = ClientRightMenuState.nbtWindow;
        if (w == null) {
            return;
        }
        Font font = Minecraft.getInstance().font;

        // 抬高 Z：与子窗口一致，保证严格盖在主菜单文字/人物/槽位/Curios 按钮/Tooltip 之上
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, SUBWINDOW_Z_OFFSET);
        try {
            int ix = w.x + 1;
            int iy = w.y + 1;
            int iw = w.w - 2;
            int ih = w.h - 2;

            // 面板底 + 深红细外框
            g.fill(w.x, w.y, w.x + w.w, w.y + w.h, WINDOW_PANEL);
            drawBorder(g, w.x, w.y, w.w, w.h, WINDOW_BORDER);

            // 标题栏（暗红底）
            g.fill(ix, iy, ix + iw, iy + NbtViewWindow.TITLE_H, WINDOW_TITLEBAR);

            // 内容区（更暗一档，1px 内缩内凹感）
            int contentTop = iy + NbtViewWindow.TITLE_H;
            int contentBottom = iy + ih - NbtViewWindow.BUTTONBAR_H;
            g.fill(ix, contentTop, ix + iw, contentBottom, WINDOW_CONTENT);

            // 底部按钮栏（略亮暗色，与内容区分开）
            g.fill(ix, contentBottom, ix + iw, iy + ih, WINDOW_BUTTONBAR);

            // 顶部标题「NBT标签」（得意黑 + 标题色，无阴影，单行）
            g.drawString(font, RightMenuFonts.smileySans("NBT标签"), ix + NbtViewWindow.PADDING,
                    iy + (NbtViewWindow.TITLE_H - font.lineHeight) / 2, TITLE, false);

            // 右上角贴边扁平关闭 X（深红底，悬停/按下亮红）
            boolean xHover = mx >= w.closeX && mx < w.closeX + w.closeW
                    && my >= w.closeY && my < w.closeY + w.closeH;
            g.fill(w.closeX, w.closeY, w.closeX + w.closeW, w.closeY + w.closeH,
                    xHover ? WINDOW_HIGHLIGHT : WINDOW_TITLEBAR);
            drawCloseX(g, w);

            // 右下角确定按钮（按钮栏内，深红底，悬停/按下亮红，无阴影）
            boolean confirmHover = mx >= w.confirmX && mx < w.confirmX + w.confirmW
                    && my >= w.confirmY && my < w.confirmY + w.confirmH;
            g.fill(w.confirmX, w.confirmY, w.confirmX + w.confirmW, w.confirmY + w.confirmH,
                    confirmHover ? WINDOW_HIGHLIGHT : WINDOW_BORDER);
            g.drawString(font, "确定", w.confirmX + w.confirmW / 2 - font.width("确定") / 2,
                    w.confirmY + (w.confirmH - font.lineHeight) / 2, TEXT, false);

            if (w.empty) {
                // 空状态：正文居中，不显示滚动条/箭头
                if (!w.lines.isEmpty()) {
                    int tw = font.width(w.lines.get(0));
                    int tx = w.textX + (w.textW - tw) / 2;
                    int ty = w.textY + (w.textH - NbtViewWindow.LINE_H) / 2;
                    g.drawString(font, w.lines.get(0), tx, ty, NBT_TEXT, false);
                }
            } else {
                // 只读文本页：scissor 限定在文本区（上下各留余量落在内容区内），按 scrollOffset 绘制可见行，不溢出到滚动条/按钮
                g.enableScissor(w.textX, w.textY - NbtViewWindow.TEXT_CLIP_PAD,
                        w.textX + w.textW, w.textY + w.textH + NbtViewWindow.TEXT_CLIP_PAD);
                try {
                    int start = w.scrollOffset;
                    int end = Math.min(w.lines.size(), start + w.visibleLines());
                    int ty = w.textY + NbtViewWindow.TEXT_TOP_INSET;
                    for (int i = start; i < end; i++) {
                        g.drawString(font, w.lines.get(i), w.textX, ty, NBT_TEXT, false);
                        ty += NbtViewWindow.LINE_H;
                    }
                } finally {
                    g.disableScissor();
                }

                // 滚动条：仅内容溢出时显示
                if (w.maxScroll() > 0) {
                    drawScrollbar(g, w, mx, my);
                }
            }
        } finally {
            g.pose().popPose();
        }
    }

    /** 关闭 X 字形（得意黑，白色，无阴影），居中在深红扁平关闭按钮内；背景由调用方按悬停态绘制。 */
    private static void drawCloseX(GuiGraphics g, NbtViewWindow w) {
        Font font = Minecraft.getInstance().font;
        Component x = RightMenuFonts.smileySans("X");
        int tw = font.width(x);
        g.drawString(font, x, w.closeX + (w.closeW - tw) / 2,
                w.closeY + (w.closeH - font.lineHeight) / 2, TEXT, false);
    }

    /** 滚动条：窄轨道 + 暗红滑块（悬停亮红）+ 上下箭头，整体低调不铺大块亮红。 */
    private static void drawScrollbar(GuiGraphics g, NbtViewWindow w, int mx, int my) {
        int tx = w.scrollX + (w.scrollW - NbtViewWindow.SCROLL_THUMB_W) / 2;
        g.fill(tx, w.scrollY, tx + NbtViewWindow.SCROLL_THUMB_W, w.scrollY + w.scrollH, SCROLL_TRACK);
        boolean thumbHover = mx >= w.scrollX && mx < w.scrollX + w.scrollW
                && my >= w.thumbY && my < w.thumbY + w.thumbH;
        g.fill(tx, w.thumbY, tx + NbtViewWindow.SCROLL_THUMB_W, w.thumbY + w.thumbH,
                thumbHover ? WINDOW_HIGHLIGHT : SCROLL_THUMB);
        drawScrollArrow(g, w.scrollUpX, w.scrollUpY, w.scrollUpW, w.scrollUpH, true, mx, my);
        drawScrollArrow(g, w.scrollDownX, w.scrollDownY, w.scrollDownW, w.scrollDownH, false, mx, my);
    }

    /** 滚动条上下箭头：窄小三角形，悬停亮红底 + 白三角（up=true 向上、false 向下）。 */
    private static void drawScrollArrow(GuiGraphics g, int x, int y, int w, int h, boolean up, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        if (hover) {
            g.fill(x, y, x + w, y + h, WINDOW_HIGHLIGHT);
        }
        int cx = x + w / 2;
        int r = Math.max(1, Math.min(w, h) / 2 - 1);
        for (int i = 0; i < r; i++) {
            int yy = up ? (y + 1 + i) : (y + h - 2 - i);
            g.fill(cx - i, yy, cx + i + 1, yy + 1, hover ? TEXT : NBT_TEXT);
        }
    }

    /** 数量进度条滑块手柄：长方形、细深红描边、底色 #D6C7B0，中心画深红空心圆；拖动时放大约 2px。 */
    private static void drawSliderHandle(GuiGraphics g, ClientRightMenuState.SubWindow sw) {
        boolean dragging = sw.draggingBar;
        int handleW = dragging ? 10 : 8;
        int handleH = dragging ? 16 : 14;
        int cx = sw.barX + (sw.total <= 0 ? 0 : (int) Math.round(sw.barW * sw.selected / (double) sw.total));
        int cy = sw.barY + sw.barH / 2;
        int hx = cx - handleW / 2;
        int hy = cy - handleH / 2;
        g.fill(hx, hy, hx + handleW, hy + handleH, HANDLE);
        drawBorder(g, hx, hy, handleW, handleH, BORDER);
        // 中心空心圆：先画深红圆，再覆盖底色小圆，留出 1px 深红环
        int r = 3;
        fillCircle(g, cx, cy, r, BORDER);
        fillCircle(g, cx, cy, r - 1, HANDLE);
    }

    /** -/+ 步进按钮：深红底 + 描边 + 白色符号（minus=false 只画横线，plus=true 画十字）。 */
    private static void drawStepButton(GuiGraphics g, int x, int y, int w, int h, boolean plus) {
        g.fill(x, y, x + w, y + h, HOVER);
        drawBorder(g, x, y, w, h, BORDER);
        int cx = x + w / 2;
        int cy = y + h / 2;
        g.fill(x + 3, cy, x + w - 3, cy + 1, TEXT);
        if (plus) {
            g.fill(cx, y + 3, cx + 1, y + h - 3, TEXT);
        }
    }

    /** 用逐行水平填充绘制实心圆（1.20.1 GuiGraphics 无圆 API）。 */
    private static void fillCircle(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.round(Math.sqrt(Math.max(0, r * r - dy * dy)));
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    public static void drawToast(GuiGraphics g, AbstractContainerScreen<?> screen) {
        if (ClientRightMenuState.toastStartMs <= 0) {
            return;
        }
        long elapsed = System.currentTimeMillis() - ClientRightMenuState.toastStartMs;
        if (elapsed >= ClientRightMenuState.TOAST_DURATION_MS) {
            ClientRightMenuState.toastStartMs = 0;
            return;
        }
        float alpha = 0.5f * (1f - elapsed / (float) ClientRightMenuState.TOAST_DURATION_MS);
        Font font = Minecraft.getInstance().font;
        String text = ClientRightMenuState.toastText == null || ClientRightMenuState.toastText.isEmpty()
                ? ClientRightMenuState.DEFAULT_TOAST_TEXT : ClientRightMenuState.toastText;
        int tw = font.width(text);
        int boxW = tw + 24;
        int boxH = 24;
        int bx = (screen.width - boxW) / 2;
        int by = (screen.height - boxH) / 2;
        int a = (int) (alpha * 255);
        g.fill(bx, by, bx + boxW, by + boxH, (a << 24) | 0x000000);
        drawBorder(g, bx, by, boxW, boxH, (a << 24) | 0x8B0000);
        g.drawString(font, text, bx + 12, by + (boxH - 8) / 2, (a << 24) | 0xFFFFFF);
    }

    public static void drawUseProgress(GuiGraphics g, AbstractContainerScreen<?> screen) {
        ClientRightMenuState.UseProgress up = ClientRightMenuState.useProgress;
        if (up == null) {
            return;
        }
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        int remaining = (int) (up.endTick - player.tickCount);
        if (remaining <= 0) {
            ClientRightMenuState.useProgress = null;
            return;
        }
        Slot slot = screen.getMenu().getSlot(up.slotIndex);
        if (slot == null) {
            return;
        }
        int sx = screen.getGuiLeft() + slot.x;
        int sy = screen.getGuiTop() + slot.y;

        // 幽灵物品占位（半透明），避免进度条盖在空气上
        RenderSystem.setShaderColor(1f, 1f, 1f, 0.45f);
        g.renderItem(up.item, sx, sy);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

        int filled = (int) (16 * remaining / (double) up.totalTicks);
        g.fill(sx, sy + 14, sx + 16, sy + 16, 0xFF000000);
        g.fill(sx, sy + 14, sx + filled, sy + 16, HOVER);
    }

    public static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }
}
