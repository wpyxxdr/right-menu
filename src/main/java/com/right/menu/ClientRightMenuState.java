package com.right.menu;

import com.right.menu.api.MenuGroup;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 客户端右键菜单状态（纯客户端）。
 */
@OnlyIn(Dist.CLIENT)
public class ClientRightMenuState {

    public static boolean enabled = false;

    public static AbstractContainerScreen<?> activeScreen = null;

    public static Slot menuSlot = null;
    public static List<MenuEntry> menuItems = new ArrayList<>();
    public static int menuX, menuY, menuW, menuH;
    public static boolean menuOpen = false;

    public static int toggleX, toggleY, toggleW, toggleH;
    /** 拆分/丢弃子窗口标题栏高度（= 顶部拖动区域，与 NBT 窗口标题栏统一）。 */
    public static final int SUBWINDOW_TITLE_H = 16;

    public static SubWindow subWindow = null;
    /** NBT 查看窗口（纯客户端只读）；与 subWindow / 主菜单互斥。 */
    public static NbtViewWindow nbtWindow = null;
    /** 拆分/丢弃确认后置位：吞掉紧随其后的同一次点击的 mouseReleased，避免 carried 被原版再次当点击放回/丢弃。 */
    public static boolean suppressNextRelease = false;
    public static UseProgress useProgress = null;
    public static long toastStartMs = 0;
    public static final long TOAST_DURATION_MS = 1500;
    public static final String DEFAULT_TOAST_TEXT = "正在使用物品";
    /** 当前提示框文字（沿用居中半透明提示框样式，短暂淡出）。 */
    public static String toastText = DEFAULT_TOAST_TEXT;
    /** JEI 纯查询打开界面期间置位：onClosing 跳过发送 CANCEL 与清空 useProgress，不打断正在使用的物品。 */
    public static boolean preserveUseStateOnClose = false;

    public static void toggle() {
        enabled = !enabled;
    }

    public static void reset() {
        menuOpen = false;
        menuSlot = null;
        menuItems.clear();
        subWindow = null;
        nbtWindow = null;
    }

    /** 仅关闭主菜单，保留子窗口/使用进度/提示框等状态（供快捷键分发使用）。 */
    public static void closeMenu() {
        menuOpen = false;
        menuSlot = null;
        menuItems.clear();
    }

    public static void showToast() {
        showToast(DEFAULT_TOAST_TEXT);
    }

    public static void showToast(String text) {
        toastText = text == null || text.isEmpty() ? DEFAULT_TOAST_TEXT : text;
        toastStartMs = System.currentTimeMillis();
    }

    public static void openMenu(AbstractContainerScreen<?> screen, Slot slot, int mx, int my) {
        menuSlot = slot;
        menuItems = MenuActionRegistry.buildEntries(screen, slot);

        Font font = Minecraft.getInstance().font;
        int maxW = 0;
        for (MenuEntry entry : menuItems) {
            maxW = Math.max(maxW, font.width(entry.label()));
        }
        // 按屏幕宽度钳制菜单宽度（左右各留 2px 边距），menuX 与命中检测均使用钳制后的 menuW
        int availW = Math.max(1, screen.width - 4);
        menuW = Math.min(maxW + 2 * MenuRenderer.MENU_PADDING_X, availW);

        layoutMenuEntries();

        menuX = Math.max(2, Math.min(mx, screen.width - menuW - 2));
        menuY = Math.max(2, Math.min(my, screen.height - menuH - 2));
        applyEntryRects();
        menuOpen = true;
    }

    /**
     * 按 group 生成布局：同组相邻项前插入小分割线并占 SMALL_DIVIDER_H 高度，
     * 跨组项前插入大分割线并占 BIG_DIVIDER_H 高度；分割线占位与渲染位置使用同一常量。
     */
    private static void layoutMenuEntries() {
        int y = MenuRenderer.MENU_PADDING_Y;
        MenuGroup prevGroup = null;
        for (MenuEntry entry : menuItems) {
            MenuGroup group = entry.action().group();
            if (prevGroup != null) {
                if (prevGroup.id().equals(group.id())) {
                    entry.setDividerBefore(MenuEntry.Divider.SMALL);
                    y += MenuRenderer.SMALL_DIVIDER_H;
                } else {
                    entry.setDividerBefore(MenuEntry.Divider.BIG);
                    y += MenuRenderer.BIG_DIVIDER_H;
                }
            }
            entry.setRelY(y);
            y += MenuRenderer.ITEM_H;
            prevGroup = group;
        }
        menuH = y + MenuRenderer.MENU_PADDING_Y;
    }

    /** 菜单坐标确定后一次性写入每个菜单项的绝对布局矩形（整行悬停/文本/命中统一使用）。 */
    private static void applyEntryRects() {
        int entryX = menuX + MenuRenderer.MENU_BORDER_W;
        int entryW = Math.max(0, menuW - 2 * MenuRenderer.MENU_BORDER_W);
        for (MenuEntry entry : menuItems) {
            entry.setEntryRect(entryX, menuY + entry.relY(), entryW, MenuRenderer.ITEM_H);
        }
    }

    public static void openSubWindow(AbstractContainerScreen<?> screen, Slot slot, SubWindow.Type type) {
        SubWindow sw = new SubWindow();
        sw.type = type;
        sw.slotIndex = slot.index;
        sw.total = slot.getItem().getCount();
        sw.selected = 0;
        sw.w = 140;
        sw.h = 84;
        sw.x = (screen.width - sw.w) / 2;
        sw.y = (screen.height - sw.h) / 2;
        layoutSubWindow(sw);
        // 与 NBT 窗口互斥：当前只保留最顶层子窗口，渲染与命中顺序一致
        nbtWindow = null;
        subWindow = sw;
    }

    public static void layoutSubWindow(SubWindow sw) {
        // 标题栏右上角贴边扁平 X（与外框重合，不跳出窗口）
        sw.closeX = sw.x + sw.w - 18;
        sw.closeY = sw.y + 1;
        sw.closeW = 18;
        sw.closeH = SUBWINDOW_TITLE_H;
        // 数量进度条：两侧留出 -/+ 步进按钮空间
        int btn = 12;
        int gap = 4;
        int margin = 6;
        sw.barX = sw.x + margin + btn + gap;
        sw.barY = sw.y + 44;
        sw.barW = sw.w - 2 * (margin + btn + gap);
        sw.barH = 8;
        sw.minusX = sw.x + margin;
        sw.minusW = btn;
        sw.minusH = btn;
        sw.minusY = sw.barY + (sw.barH - btn) / 2;
        sw.plusX = sw.x + sw.w - margin - btn;
        sw.plusW = btn;
        sw.plusH = btn;
        sw.plusY = sw.minusY;
        sw.confirmX = sw.x + 30;
        sw.confirmY = sw.y + 62;
        sw.confirmW = sw.w - 60;
        sw.confirmH = 16;
    }

    /**
     * 本地打开 NBT 查看窗口：只读取客户端槽位 ItemStack 的只读 NBT（含 Curios 槽、工作站槽位，
     * 不限于玩家背包索引），格式化折行后关闭主菜单并置 nbtWindow。不发包、不请求服务端、不 getOrCreateTag()。
     */
    public static void openNbtWindow(AbstractContainerScreen<?> screen, Slot slot) {
        NbtViewWindow w = new NbtViewWindow();
        w.w = NbtViewWindow.DEFAULT_WIDTH;
        w.h = NbtViewWindow.DEFAULT_HEIGHT;
        w.x = (screen.width - w.w) / 2;
        w.y = (screen.height - w.h) / 2;
        w.stack = slot.getItem().copy();
        w.layout(screen.width, screen.height);
        w.computeLines(Minecraft.getInstance().font);
        w.clampScroll();
        // 关闭主菜单但保留 NBT 窗口（reset 会连 nbtWindow 一起清掉，故用 closeMenu）
        closeMenu();
        subWindow = null;
        nbtWindow = w;
    }

    public static int armorSlotIndex(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> 39;
            case CHEST -> 38;
            case LEGS -> 37;
            case FEET -> 36;
            default -> -1;
        };
    }

    public static class SubWindow {
        public enum Type { SPLIT, DROP }

        public Type type;
        public int slotIndex;
        public int total;
        public int selected;
        public int x, y, w, h;
        public boolean draggingBar;
        public boolean draggingWindow;
        public int dragOffX, dragOffY;
        public int closeX, closeY, closeW, closeH;
        public int barX, barY, barW, barH;
        public int minusX, minusY, minusW, minusH;
        public int plusX, plusY, plusW, plusH;
        public int confirmX, confirmY, confirmW, confirmH;
    }

    public static class UseProgress {
        public int slotIndex;
        public ItemStack item;
        public int totalTicks;
        public long endTick;

        public UseProgress(int slotIndex, ItemStack item, int totalTicks, long endTick) {
            this.slotIndex = slotIndex;
            this.item = item;
            this.totalTicks = totalTicks;
            this.endTick = endTick;
        }
    }
}
