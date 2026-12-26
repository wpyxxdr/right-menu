package com.right.menu;

import com.right.menu.api.MenuAction;
import com.right.menu.api.MenuActionContext;
import com.right.menu.api.MenuGroup;
import com.right.menu.api.RightMenuApi;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 内置菜单项（使用/装备或替换/打开/拆分/丢弃）全部注册到 MenuActionRegistry，行为与原硬编码一致。
 */
@OnlyIn(Dist.CLIENT)
final class BuiltinMenuActions {

    private static final String USE = "使用";
    private static final String EQUIP = "装备";
    private static final String REPLACE = "替换";
    private static final String UNEQUIP = "卸下";
    private static final String OPEN = "打开";
    private static final String SPLIT = "拆分";
    private static final String DROP = "丢弃";
    private static final String ATTRIBUTES = "属性";

    private BuiltinMenuActions() {
    }

    static void registerAll() {
        RightMenuApi.registerMenuGroup(MenuGroup.CORE);
        RightMenuApi.registerMenuGroup(MenuGroup.ATTRIBUTES);
        RightMenuApi.registerMenuAction(new UseAction());
        RightMenuApi.registerMenuAction(new EquipAction());
        RightMenuApi.registerMenuAction(new UnequipAction());
        RightMenuApi.registerMenuAction(new OpenAction());
        RightMenuApi.registerMenuAction(new SplitAction());
        RightMenuApi.registerMenuAction(new DropAction());
        RightMenuApi.registerMenuAction(new AttributeAction());
    }

    /** 标签「功能名（当前绑定键）」，改键后动态更新。 */
    private static Component shortcutLabel(String name, KeyMapping mapping) {
        return Component.literal(name + "（" + RightMenuKeyMappings.getBoundKeyName(mapping).getString() + "）");
    }

    private abstract static class BaseAction implements MenuAction {
        private final ResourceLocation id;
        private final int order;

        BaseAction(ResourceLocation id, int order) {
            this.id = id;
            this.order = order;
        }

        @Override
        public ResourceLocation id() {
            return id;
        }

        @Override
        public MenuGroup group() {
            return MenuGroup.CORE;
        }

        @Override
        public int order() {
            return order;
        }
    }

    private static final class UseAction extends BaseAction {
        UseAction() {
            super(RightMenuActionIds.USE, 10);
        }

        @Override
        public KeyMapping shortcut() {
            return RightMenuKeyMappings.USE;
        }

        @Override
        public Component displayName(MenuActionContext ctx) {
            return shortcutLabel(USE, RightMenuKeyMappings.USE);
        }

        @Override
        public boolean isAvailable(MenuActionContext ctx) {
            ItemStack stack = ctx.stack();
            int duration = stack.getUseDuration();
            int idx = ctx.containerSlotIndex();
            Player player = ctx.player();
            return duration > 0 && duration < 72000
                    && player != null
                    && ctx.slot().container == player.getInventory()
                    && idx >= 0 && idx < 36;
        }

        @Override
        public boolean isEnabled(MenuActionContext ctx) {
            return !ctx.isUsing();
        }

        @Override
        public boolean isUseAction() {
            return true;
        }

        @Override
        public boolean trigger(MenuActionContext ctx) {
            Slot slot = ctx.slot();
            int duration = slot.getItem().getUseDuration();
            RightMenuApi.sendRequest(RightMenuActionIds.USE, slot.index, 0);
            Player player = Minecraft.getInstance().player;
            ClientRightMenuState.useProgress = new ClientRightMenuState.UseProgress(
                    slot.index, slot.getItem().copy(), duration, player.tickCount + duration);
            return true;
        }
    }

    private static final class EquipAction extends BaseAction {
        EquipAction() {
            super(RightMenuActionIds.EQUIP, 20);
        }

        @Override
        public KeyMapping shortcut() {
            return RightMenuKeyMappings.EQUIP;
        }

        @Override
        public boolean isAvailable(MenuActionContext ctx) {
            Item item = ctx.stack().getItem();
            Player player = ctx.player();
            int idx = ctx.containerSlotIndex();
            return item instanceof Equipable equipable
                    && equipable.getEquipmentSlot().isArmor()
                    && player != null
                    && ctx.slot().container == player.getInventory()
                    && idx >= 0 && idx < 36;
        }

        @Override
        public Component displayName(MenuActionContext ctx) {
            boolean replace = isReplace(ctx);
            return shortcutLabel(replace ? REPLACE : EQUIP, RightMenuKeyMappings.EQUIP);
        }

        private static boolean isReplace(MenuActionContext ctx) {
            Item item = ctx.stack().getItem();
            if (!(item instanceof Equipable equipable)) {
                return false;
            }
            int armorIdx = ClientRightMenuState.armorSlotIndex(equipable.getEquipmentSlot());
            Player player = Minecraft.getInstance().player;
            return player != null && armorIdx >= 0 && !player.getInventory().getItem(armorIdx).isEmpty();
        }

        @Override
        public boolean trigger(MenuActionContext ctx) {
            Player player = ctx.player();
            Slot slot = ctx.slot();
            if (player != null && slot != null && ctx.stack() != null && !ctx.stack().isEmpty()
                    && ctx.stack().getItem() instanceof Equipable equipable
                    && equipable.getEquipmentSlot().isArmor()) {
                int armorIdx = ClientRightMenuState.armorSlotIndex(equipable.getEquipmentSlot());
                if (armorIdx >= 0) {
                    ItemStack oldArmor = player.getInventory().getItem(armorIdx);
                    if (!oldArmor.isEmpty()
                            && !ServerRightMenuActions.canArmorItemBeUnequipped(player, equipable.getEquipmentSlot(), oldArmor)) {
                        ClientRightMenuState.showToast(ServerRightMenuActions.TOAST_CANNOT_REPLACE);
                        return true;
                    }
                }
            }
            RightMenuApi.sendRequest(RightMenuActionIds.EQUIP, ctx.slot().index, 0);
            return true;
        }
    }

    private static final class UnequipAction extends BaseAction {
        UnequipAction() {
            super(RightMenuActionIds.UNEQUIP, 25);
        }

        @Override
        public Component displayName(MenuActionContext ctx) {
            // 严格单行纯文字，不拼接快捷键、不注册 KeyMapping
            return Component.literal(UNEQUIP);
        }

        @Override
        public boolean isAvailable(MenuActionContext ctx) {
            // 基于槽位上下文能力判断：槽位属于可卸下的装备/饰品槽且槽内有物品才显示；
            // 普通背包/快捷栏/空槽/副手不显示。盔甲与 Curios 各自 provider 注册进 SlotUnequipRegistry，无需在此硬编码。
            return ctx.stack() != null && !ctx.stack().isEmpty()
                    && SlotUnequipRegistry.isUnequippable(ctx.slot());
        }

        @Override
        public boolean trigger(MenuActionContext ctx) {
            if (!SlotUnequipRegistry.canUnequip(ctx.player(), ctx.slot())) {
                ClientRightMenuState.showToast(ServerRightMenuActions.TOAST_CANNOT_UNEQUIP);
                return true;
            }
            RightMenuApi.sendRequest(RightMenuActionIds.UNEQUIP, ctx.slot().index, 0);
            return true;
        }
    }

    private static final class OpenAction extends BaseAction {
        OpenAction() {
            super(RightMenuActionIds.OPEN, 30);
        }

        @Override
        public KeyMapping shortcut() {
            return RightMenuKeyMappings.OPEN;
        }

        @Override
        public boolean isAvailable(MenuActionContext ctx) {
            return Workstations.isWorkstation(ctx.stack().getItem());
        }

        @Override
        public Component displayName(MenuActionContext ctx) {
            return shortcutLabel(OPEN, RightMenuKeyMappings.OPEN);
        }

        @Override
        public boolean trigger(MenuActionContext ctx) {
            CursorPreserver.capture();
            RightMenuApi.sendRequest(RightMenuActionIds.OPEN, ctx.slot().index, 0);
            return true;
        }
    }

    private static final class SplitAction extends BaseAction {
        SplitAction() {
            super(RightMenuActionIds.SPLIT, 40);
        }

        @Override
        public KeyMapping shortcut() {
            return RightMenuKeyMappings.SPLIT;
        }

        @Override
        public Component displayName(MenuActionContext ctx) {
            return shortcutLabel(SPLIT, RightMenuKeyMappings.SPLIT);
        }

        @Override
        public boolean trigger(MenuActionContext ctx) {
            ClientRightMenuState.openSubWindow(ctx.screen(), ctx.slot(),
                    ClientRightMenuState.SubWindow.Type.SPLIT);
            return false;
        }
    }

    private static final class DropAction extends BaseAction {
        DropAction() {
            super(RightMenuActionIds.DROP, 50);
        }

        @Override
        public KeyMapping shortcut() {
            return RightMenuKeyMappings.DROP;
        }

        @Override
        public Component displayName(MenuActionContext ctx) {
            return shortcutLabel(DROP, RightMenuKeyMappings.DROP);
        }

        @Override
        public boolean trigger(MenuActionContext ctx) {
            ClientRightMenuState.openSubWindow(ctx.screen(), ctx.slot(),
                    ClientRightMenuState.SubWindow.Type.DROP);
            return false;
        }
    }

    /**
     * 属性（查看 NBT）：纯客户端只读查询。独立 MenuGroup（right_menu:attributes，
     * alwaysLast=true）强制置底；纯文本单行、无快捷键、不注册 KeyMapping、isUseAction=false
     * （不弹「正在使用物品」误报）。对有物品的任意槽位显示，触发时本地打开 NBT 查看窗口，
     * 关闭主菜单、不发包、不改服务端物品。
     */
    private static final class AttributeAction implements MenuAction {

        private static final ResourceLocation ID = new ResourceLocation(RightMenuMod.MOD_ID, "attributes");

        @Override
        public ResourceLocation id() {
            return ID;
        }

        @Override
        public MenuGroup group() {
            return MenuGroup.ATTRIBUTES;
        }

        @Override
        public int order() {
            return 0;
        }

        @Override
        public Component displayName(MenuActionContext ctx) {
            return Component.literal(ATTRIBUTES);
        }

        @Override
        public boolean isAvailable(MenuActionContext ctx) {
            return ctx.stack() != null && !ctx.stack().isEmpty();
        }

        @Override
        public boolean trigger(MenuActionContext ctx) {
            // 本地打开 NBT 窗口（内部同时 closeMenu），返回 false 避免调用方 reset() 清掉 nbtWindow
            ClientRightMenuState.openNbtWindow(ctx.screen(), ctx.slot());
            return false;
        }
    }
}
