package com.right.menu;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * NBT 查看窗口（纯客户端、只读）：点击「属性」后本地打开，展示当前客户端槽位 ItemStack 的
 * 格式化 NBT 文本。不发送任何网络包、不改服务端物品、不调用 getOrCreateTag()。
 *
 * <p>布局坐标全部以窗口左上角 {@code (x, y)} 为基准计算，随拖动整体偏移；渲染与命中检测
 * 复用同一套 GUI 坐标（见 {@link #layout(int, int)}）。
 *
 * <p>命中优先级：右上角贴边扁平 X → 右下角确定 → 滚动条（上下箭头 + 滑块拖动）→ 顶部边缘拖动；
 * 点击窗口内其它空白吞掉不穿透，点击窗口外关闭整个窗口与右键菜单。
 */
@OnlyIn(Dist.CLIENT)
public final class NbtViewWindow {

    /** 窗口默认尺寸（紧凑居中，非铺满屏幕）。 */
    public static final int DEFAULT_WIDTH = 280;
    public static final int DEFAULT_HEIGHT = 184;
    /** 最小尺寸，防止内容溢出或过小。 */
    public static final int MIN_WIDTH = 240;
    public static final int MIN_HEIGHT = 160;

    /** 内容区内边距。 */
    public static final int PADDING = 6;
    /** 顶部拖动条高度（= 标题栏高，保证 X 命中优先于拖动）。 */
    public static final int DRAG_H = 16;
    /** 标题栏高度。 */
    public static final int TITLE_H = 16;
    /** 底部按钮栏高度（容纳确定按钮）。 */
    public static final int BUTTONBAR_H = 28;

    /** 右上角贴边扁平关闭 X（与外框重合不跳出窗口）。 */
    public static final int CLOSE_W = 18;

    /** 右下角确定按钮（置于底部按钮栏，右侧留内边距，不贴死边框）。 */
    public static final int CONFIRM_W = 56;
    public static final int CONFIRM_H = 18;
    public static final int CONFIRM_PAD = 8;

    /** 右侧垂直滚动条：交互区宽度 / 滑块视觉宽度 / 上下箭头高度。 */
    public static final int SCROLL_W = 12;
    public static final int SCROLL_THUMB_W = 5;
    public static final int SCROLL_ARROW_H = 10;
    /** 文本行高（得意黑 size=10 实际字形高度留足余量，避免上下重叠/裁切）。 */
    public static final int LINE_H = 14;
    /** 文本裁剪区上下余量（px）：给得意黑字形顶部/底部留白，避免首行/末行被切。 */
    public static final int TEXT_CLIP_PAD = 3;
    /** 首行相对文本区顶部的内缩（px），首行不贴顶。 */
    public static final int TEXT_TOP_INSET = 2;
    /** 滚动条滑块最小可抓取高度。 */
    public static final int THUMB_MIN_H = 10;

    public int x, y, w, h;

    /** 子区域矩形（随窗口拖动偏移）。 */
    public int closeX, closeY, closeW, closeH;
    public int confirmX, confirmY, confirmW, confirmH;
    public int textX, textY, textW, textH;
    public int scrollX, scrollY, scrollW, scrollH;
    public int scrollUpX, scrollUpY, scrollUpW, scrollUpH;
    public int scrollDownX, scrollDownY, scrollDownW, scrollDownH;

    /** 窗口打开时的槽位 ItemStack 快照（只读）。 */
    public ItemStack stack;
    /** 已按文本页宽度折行后的显示行（打开时一次性缓存，滚动/箭头/拖动只改 scrollOffset 不重算）。 */
    public List<FormattedCharSequence> lines = new ArrayList<>();
    /** 空状态（无 NBT 或空 CompoundTag）：正文居中显示「无 NBT 标签」，不显示滚动条/箭头。 */
    public boolean empty;

    public boolean draggingWindow;
    public int dragOffX, dragOffY;

    /** 滚动状态：当前顶部可见行索引；滚动条拖动中标志。 */
    public int scrollOffset;
    public boolean draggingScrollbar;
    /** 滚动条滑块几何（随 scrollOffset 与内容比例计算，渲染与命中共用）。 */
    public int thumbY, thumbH;

    /**
     * 依据当前 {@code (x, y, w, h)} 计算所有子区域矩形，并把窗口钳制在屏幕内
     * （不得拖出屏幕，内容不得溢出外框）。拖动只改 {@code x/y}，{@code w/h} 不变，
     * 因此文本页宽度与已折行结果保持稳定，无需重新折行。
     */
    public void layout(int screenW, int screenH) {
        w = Math.max(MIN_WIDTH, Math.min(w, screenW - 4));
        h = Math.max(MIN_HEIGHT, Math.min(h, screenH - 4));
        x = Math.max(2, Math.min(x, screenW - w - 2));
        y = Math.max(2, Math.min(y, screenH - h - 2));

        int ix = x + 1;   // 内区（外框 1px 之内）
        int iy = y + 1;
        int iw = w - 2;
        int ih = h - 2;

        // 右上角贴边扁平 X（右/顶缘与外框重合）
        closeW = CLOSE_W;
        closeH = TITLE_H;
        closeX = x + w - closeW;
        closeY = y;

        // 底部按钮栏 + 右下角确定按钮（留内边距，不贴死边框）
        int barTop = iy + ih - BUTTONBAR_H;
        confirmW = CONFIRM_W;
        confirmH = CONFIRM_H;
        confirmX = ix + iw - CONFIRM_PAD - confirmW;
        confirmY = barTop + (BUTTONBAR_H - confirmH) / 2;

        // 内容区（标题栏与按钮栏之间）
        int contentTop = iy + TITLE_H;
        int contentBottom = barTop;

        // 右侧滚动条（交互区贴内容区右缘，滑块视觉窄于交互区）
        scrollW = SCROLL_W;
        scrollX = ix + iw - PADDING - scrollW;
        scrollUpX = scrollX;
        scrollUpW = scrollW;
        scrollUpH = SCROLL_ARROW_H;
        scrollUpY = contentTop + PADDING;
        scrollDownX = scrollX;
        scrollDownW = scrollW;
        scrollDownH = SCROLL_ARROW_H;
        scrollDownY = contentBottom - PADDING - scrollDownH;
        scrollY = scrollUpY + scrollUpH + 1;
        scrollH = Math.max(1, scrollDownY - scrollY - 1);

        // 只读文本区（无外框）
        textX = ix + PADDING;
        textY = contentTop + PADDING;
        textW = Math.max(1, scrollX - textX - 2);
        textH = Math.max(1, contentBottom - PADDING - textY);

        // 窗口拖动后 scrollY/textH 变化，滑块几何须随之同步
        layoutThumb();
    }

    /**
     * 读取快照 ItemStack 的只读 NBT 并格式化为折行文本行。
     * 无 NBT 或空 CompoundTag 统一显示「无 NBT 标签」；优先使用 1.20.1 原版
     * {@link NbtUtils#toPrettyComponent} 的 pretty 输出，再按文本页宽度折行。
     * 仅在打开时调用一次，之后滚动/箭头/拖动只更新 scrollOffset。
     */
    public void computeLines(Font font) {
        CompoundTag tag = stack == null ? null : stack.getTag();
        if (tag == null || tag.isEmpty()) {
            empty = true;
            lines = new ArrayList<>();
            lines.add(RightMenuFonts.smileySans("无 NBT 标签").getVisualOrderText());
            return;
        }
        empty = false;
        String pretty = NbtUtils.toPrettyComponent(tag).getString();
        List<FormattedCharSequence> out = new ArrayList<>();
        for (String raw : pretty.split("\n", -1)) {
            if (raw.isEmpty()) {
                out.add(FormattedCharSequence.EMPTY);
                continue;
            }
            // 用得意黑字体的 Component 折行，宽度按该字体测量，避免与默认字体宽度不一致
            out.addAll(font.split(RightMenuFonts.smileySans(raw), textW));
        }
        lines = out;
    }

    /** 一屏可见行数（按文本页高度、首行内缩与裁剪余量、行高）。 */
    public int visibleLines() {
        int usable = Math.max(1, textH - TEXT_TOP_INSET + TEXT_CLIP_PAD);
        return Math.max(1, usable / LINE_H);
    }

    /** 最大滚动偏移（0 表示内容不足一页）。 */
    public int maxScroll() {
        return Math.max(0, lines.size() - visibleLines());
    }

    /** 把滚动偏移钳制到 [0, maxScroll] 并刷新滑块几何。 */
    public void clampScroll() {
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll()));
        layoutThumb();
    }

    /** 以行数为步长滚动（正数向下、负数向上）。 */
    public void scrollBy(int delta) {
        scrollOffset += delta;
        clampScroll();
    }

    /** 依据内容/可见行比例与当前偏移刷新滑块位置与高度。 */
    public void layoutThumb() {
        int total = lines.size();
        int vis = visibleLines();
        if (total <= vis) {
            thumbH = scrollH;
            thumbY = scrollY;
            return;
        }
        thumbH = Math.max(THUMB_MIN_H, (int) Math.round(scrollH * vis / (double) total));
        thumbH = Math.min(thumbH, scrollH);
        int travel = scrollH - thumbH;
        thumbY = scrollY + (int) Math.round(travel * scrollOffset / (double) maxScroll());
        thumbY = Math.max(scrollY, Math.min(thumbY, scrollY + travel));
    }

    /**
     * 滚动条拖动：把鼠标在轨道内的相对位置按比例映射为滚动偏移（快速拖动）。
     * 与 {@link #layoutThumb()} 的线性映射互逆，内容不足一页时恒为 0。
     */
    public void updateScrollFromThumb(int mouseY) {
        if (scrollH <= 0) {
            scrollOffset = 0;
            layoutThumb();
            return;
        }
        int rel = Math.max(0, Math.min(scrollH, mouseY - scrollY));
        scrollOffset = (int) Math.round(maxScroll() * rel / (double) scrollH);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll()));
        layoutThumb();
    }
}
