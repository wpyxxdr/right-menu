package com.right.menu;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;

/**
 * 槽位卸下能力注册表：统一「卸下」核心菜单项的槽位能力判断与服务端分发。
 * 内置盔甲槽 provider；Curios 等附属在软依赖满足时注册自己的 provider。
 */
public final class SlotUnequipRegistry {

    private static final Map<String, SlotUnequipProvider> PROVIDERS = new LinkedHashMap<>();

    static {
        register(new ArmorProvider());
    }

    private SlotUnequipRegistry() {
    }

    /** 注册卸下能力提供者；按 id 去重，重复注册静默忽略。 */
    public static void register(SlotUnequipProvider provider) {
        Objects.requireNonNull(provider, "provider");
        PROVIDERS.putIfAbsent(provider.id(), provider);
    }

    /** 该槽是否属于可卸下的装备/饰品槽且槽内有物品（客户端菜单项 isAvailable 判断）。 */
    public static boolean isUnequippable(Slot slot) {
        if (slot == null || !slot.hasItem()) {
            return false;
        }
        for (SlotUnequipProvider provider : PROVIDERS.values()) {
            if (provider.matches(slot)) {
                return true;
            }
        }
        return false;
    }

    /** 按槽位上下文分发到首个匹配的 provider 校验是否允许卸下（客户端预检与服务端前置校验共用）。 */
    public static boolean canUnequip(Player player, Slot slot) {
        if (player == null || slot == null || !slot.hasItem()) {
            return false;
        }
        for (SlotUnequipProvider provider : PROVIDERS.values()) {
            if (provider.matches(slot)) {
                return provider.canUnequip(player, slot);
            }
        }
        return false;
    }

    /** 按槽位上下文分发到首个匹配的 provider 执行卸下；无匹配或卸下失败返回 false。 */
    public static boolean unequip(ServerPlayer player, Slot slot) {
        if (player == null || slot == null || !slot.hasItem()) {
            return false;
        }
        for (SlotUnequipProvider provider : PROVIDERS.values()) {
            if (provider.matches(slot)) {
                return provider.unequip(player, slot);
            }
        }
        return false;
    }

    /** 内置盔甲槽卸下 provider（vanilla，无需软依赖）。 */
    private static final class ArmorProvider implements SlotUnequipProvider {

        @Override
        public String id() {
            return RightMenuMod.MOD_ID + ":armor";
        }

        @Override
        public boolean matches(Slot slot) {
            // 玩家物品栏的 4 个盔甲槽（Inventory 槽位下标 36..39）；不含副手(40)与物品栏/快捷栏(0..35)
            return slot.container instanceof net.minecraft.world.entity.player.Inventory
                    && slot.getSlotIndex() >= 36
                    && slot.getSlotIndex() < 40;
        }

        @Override
        public boolean canUnequip(Player player, Slot slot) {
            return ServerRightMenuActions.canArmorSlotBeUnequipped(player, slot);
        }

        @Override
        public boolean unequip(ServerPlayer player, Slot slot) {
            return ServerRightMenuActions.unequipArmor(player, slot);
        }
    }
}
