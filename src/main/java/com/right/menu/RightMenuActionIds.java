package com.right.menu;

import net.minecraft.resources.ResourceLocation;

/**
 * 菜单动作唯一 ID（客户端菜单项、网络包 action id 与服务端处理器共用）。
 */
public final class RightMenuActionIds {

    public static final ResourceLocation USE = new ResourceLocation(RightMenuMod.MOD_ID, "use");
    public static final ResourceLocation EQUIP = new ResourceLocation(RightMenuMod.MOD_ID, "equip");
    /** 统一卸下：盔甲/饰品/装饰槽共用的通用动作 id，按槽位上下文能力分发。 */
    public static final ResourceLocation UNEQUIP = new ResourceLocation(RightMenuMod.MOD_ID, "unequip");
    public static final ResourceLocation OPEN = new ResourceLocation(RightMenuMod.MOD_ID, "open");
    public static final ResourceLocation SPLIT = new ResourceLocation(RightMenuMod.MOD_ID, "split");
    public static final ResourceLocation DROP = new ResourceLocation(RightMenuMod.MOD_ID, "drop");
    /** 界面关闭时取消使用：停止使用并还原主手/原槽。 */
    public static final ResourceLocation CANCEL = new ResourceLocation(RightMenuMod.MOD_ID, "cancel");

    private RightMenuActionIds() {
    }
}
