package com.right.menu;

import com.right.menu.api.MenuAction;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 菜单生成阶段解析出的单行条目：动作 + 当前快照（标签/是否可用）+ 布局位置。
 */
@OnlyIn(Dist.CLIENT)
public final class MenuEntry {

    public enum Divider {
        NONE,
        SMALL,
        BIG
    }

    private final MenuAction action;
    private final Component label;
    private final boolean enabled;
    private Divider dividerBefore = Divider.NONE;
    /** 行顶部相对菜单 Y 的偏移（含跨组大分割线/同组小分割线占用的高度）。 */
    private int relY;
    /** 统一布局矩形（屏幕 GUI 坐标）：悬停底色、文本排版、命中检测共用。 */
    private int entryX;
    private int entryY;
    private int entryW;
    private int entryH;

    MenuEntry(MenuAction action, Component label, boolean enabled) {
        this.action = action;
        this.label = label;
        this.enabled = enabled;
    }

    public MenuAction action() {
        return action;
    }

    public Component label() {
        return label;
    }

    public boolean enabled() {
        return enabled;
    }

    public Divider dividerBefore() {
        return dividerBefore;
    }

    public int relY() {
        return relY;
    }

    public int entryX() {
        return entryX;
    }

    public int entryY() {
        return entryY;
    }

    public int entryW() {
        return entryW;
    }

    public int entryH() {
        return entryH;
    }

    /** 统一命中判定：与渲染矩形完全一致，右边缘统一 mx &lt; entryX + entryW。 */
    public boolean contains(int mx, int my) {
        return mx >= entryX && mx < entryX + entryW && my >= entryY && my < entryY + entryH;
    }

    void setDividerBefore(Divider dividerBefore) {
        this.dividerBefore = dividerBefore;
    }

    void setRelY(int relY) {
        this.relY = relY;
    }

    void setEntryRect(int entryX, int entryY, int entryW, int entryH) {
        this.entryX = entryX;
        this.entryY = entryY;
        this.entryW = entryW;
        this.entryH = entryH;
    }

    /** 当前绑定键是否匹配本次按键（读取动作的 KeyMapping）。 */
    public boolean matchesShortcut(int keyCode, int scanCode) {
        KeyMapping mapping = action.shortcut();
        return mapping != null && mapping.matches(keyCode, scanCode);
    }
}
