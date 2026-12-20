package com.right.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 菜单项可用性/显示名/触发回调的只读上下文快照。
 */
@OnlyIn(Dist.CLIENT)
public record MenuActionContext(AbstractContainerScreen<?> screen, Slot slot, ItemStack stack, Player player) {

    public static MenuActionContext of(AbstractContainerScreen<?> screen, Slot slot) {
        return new MenuActionContext(screen, slot, slot.getItem(), Minecraft.getInstance().player);
    }

    /** 当前客户端是否处于“正在使用物品”状态（使用中不可中断/深灰禁用判断）。 */
    public boolean isUsing() {
        return ClientRightMenuState.useProgress != null;
    }

    /** 槽位在当前容器菜单中的下标（slot.index，网络包与命中检测使用）。 */
    public int slotIndex() {
        return slot.index;
    }

    /** 槽位在所属容器内的下标（slot.getSlotIndex()）。 */
    public int containerSlotIndex() {
        return slot.getSlotIndex();
    }
}
