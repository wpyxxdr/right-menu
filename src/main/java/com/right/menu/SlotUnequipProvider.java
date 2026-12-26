package com.right.menu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;

/**
 * 槽位卸下能力提供者：注册后由统一的「卸下」核心菜单项按槽位上下文匹配，
 * 决定该槽是否属于可卸下的装备/饰品槽（且槽内有物品）并在服务端执行卸下。
 * 未来新增槽位模组只需注册新的 provider，不改主菜单底层、不硬编码槽位索引。
 */
public interface SlotUnequipProvider {

    /** 稳定唯一标识，注册去重键（集成服客户端/服务端各注册一次时按此去重）。 */
    String id();

    /** 该槽是否属于本 provider 可卸下的装备/饰品槽（客户端 isAvailable 与服务端分发共用判断）。 */
    boolean matches(Slot slot);

    /**
     * 客户端预检/通用规则校验：当前玩家与该槽位上下文下物品是否允许卸下（例如绑定诅咒、
     * ICurioItem#canUnequip 等）。仅用于提前反馈；服务端仍会在 {@link #unequip} 中权威校验。
     */
    default boolean canUnequip(Player player, Slot slot) {
        return true;
    }

    /**
     * 服务端执行卸下：从槽位取出物品并安全放回玩家物品栏；返回 true 表示完成。
     * 物品栏放不下时不得吞物品/复制/掉落虚空，应安全保留在原槽并返回 false。
     */
    boolean unequip(ServerPlayer player, Slot slot);
}
