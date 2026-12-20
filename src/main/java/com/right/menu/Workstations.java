package com.right.menu;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MenuConstructor;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * 工作站类物品 -> 对应容器菜单的映射。
 */
public class Workstations {

    private static final Map<Item, MenuConstructor> MENUS = new HashMap<>();

    static {
        MENUS.put(Items.CRAFTING_TABLE, (id, inv, p) -> new CraftingMenu(id, inv, virtualAccess(p)));
        MENUS.put(Items.ANVIL, (id, inv, p) -> new AnvilMenu(id, inv, virtualAccess(p)));
        MENUS.put(Items.CHIPPED_ANVIL, (id, inv, p) -> new AnvilMenu(id, inv, virtualAccess(p)));
        MENUS.put(Items.DAMAGED_ANVIL, (id, inv, p) -> new AnvilMenu(id, inv, virtualAccess(p)));
        MENUS.put(Items.ENCHANTING_TABLE, (id, inv, p) -> new EnchantmentMenu(id, inv, virtualAccess(p)));
        MENUS.put(Items.SMITHING_TABLE, (id, inv, p) -> new SmithingMenu(id, inv, virtualAccess(p)));
        MENUS.put(Items.GRINDSTONE, (id, inv, p) -> new GrindstoneMenu(id, inv, virtualAccess(p)));
        MENUS.put(Items.LOOM, (id, inv, p) -> new LoomMenu(id, inv, virtualAccess(p)));
        MENUS.put(Items.CARTOGRAPHY_TABLE, (id, inv, p) -> new CartographyTableMenu(id, inv, virtualAccess(p)));
        MENUS.put(Items.STONECUTTER, (id, inv, p) -> new StonecutterMenu(id, inv, virtualAccess(p)));
    }

    public static boolean isWorkstation(Item item) {
        return MENUS.containsKey(item);
    }

    public static MenuConstructor getMenuConstructor(Item item) {
        return MENUS.get(item);
    }

    /**
     * 让 stillValid 恒为 true（evaluate 返回 empty），同时 execute 以玩家坐标为上下文执行，
     * 以便容器关闭时 clearContainer 能正常归还槽位物品。
     */
    private static ContainerLevelAccess virtualAccess(Player player) {
        return new ContainerLevelAccess() {
            @Override
            public <T> Optional<T> evaluate(BiFunction<Level, BlockPos, T> func) {
                return Optional.empty();
            }

            @Override
            public void execute(BiConsumer<Level, BlockPos> consumer) {
                consumer.accept(player.level(), player.blockPosition());
            }
        };
    }
}
