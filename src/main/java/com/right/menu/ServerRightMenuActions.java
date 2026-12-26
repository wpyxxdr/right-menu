package com.right.menu;

import com.right.menu.api.RightMenuApi;
import com.right.menu.api.ServerActionHandler;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuConstructor;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 服务端权威的物品栏操作实现。
 */
@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.FORGE, modid = RightMenuMod.MOD_ID)
public class ServerRightMenuActions {

    private static final Map<UUID, ActiveUse> ACTIVE_USES = new HashMap<>();

    /** 规则拒绝时的居中提示文字（沿用现有 showToast 提示框样式）。 */
    public static final String TOAST_CANNOT_UNEQUIP = "无法卸下该物品";
    public static final String TOAST_CANNOT_EQUIP = "无法装备该物品";
    public static final String TOAST_CANNOT_REPLACE = "无法替换该物品";

    static {
        RightMenuApi.registerServerAction(RightMenuActionIds.USE, (player, slotIndex, amount, extra) -> {
            if (isValidSlotIndex(player, slotIndex)) {
                startUse(player, slotIndex);
            }
        });
        RightMenuApi.registerServerAction(RightMenuActionIds.DROP, (player, slotIndex, amount, extra) -> {
            if (isValidSlotIndex(player, slotIndex)) {
                drop(player, slotIndex, amount);
            }
        });
        RightMenuApi.registerServerAction(RightMenuActionIds.SPLIT, (player, slotIndex, amount, extra) -> {
            if (isValidSlotIndex(player, slotIndex)) {
                split(player, slotIndex, amount);
            }
        });
        RightMenuApi.registerServerAction(RightMenuActionIds.EQUIP, (player, slotIndex, amount, extra) -> {
            if (isValidSlotIndex(player, slotIndex)) {
                equip(player, slotIndex);
            }
        });
        RightMenuApi.registerServerAction(RightMenuActionIds.UNEQUIP, (player, slotIndex, amount, extra) -> {
            if (isValidSlotIndex(player, slotIndex) && !isSlotLockedByActiveUse(player, slotIndex)) {
                Slot slot = player.containerMenu.getSlot(slotIndex);
                if (!SlotUnequipRegistry.canUnequip(player, slot)) {
                    NetworkHandler.sendToast(player, TOAST_CANNOT_UNEQUIP);
                    return;
                }
                if (SlotUnequipRegistry.unequip(player, slot)) {
                    player.containerMenu.broadcastChanges();
                }
            }
        });
        RightMenuApi.registerServerAction(RightMenuActionIds.OPEN, (player, slotIndex, amount, extra) -> {
            if (isValidSlotIndex(player, slotIndex)) {
                openWorkstation(player, slotIndex);
            }
        });
        RightMenuApi.registerServerAction(RightMenuActionIds.CANCEL, new ServerActionHandler() {
            @Override
            public void handle(ServerPlayer player, int slotIndex, int amount, CompoundTag extra) {
                cancelUse(player);
            }

            @Override
            public boolean requiresSlot() {
                return false;
            }

            @Override
            public boolean requiresItem() {
                return false;
            }
        });
    }

    /** 槽位下标是否在当前容器菜单合法范围内（防伪造包负数/越界导致 IndexOutOfBoundsException）。 */
    public static boolean isValidSlotIndex(ServerPlayer player, int slotIndex) {
        if (player == null) {
            return false;
        }
        AbstractContainerMenu menu = player.containerMenu;
        return menu != null && slotIndex >= 0 && slotIndex < menu.slots.size();
    }

    /** 校验并取槽位；越界或菜单为空返回 null。 */
    private static Slot resolveSlot(ServerPlayer player, int slotIndex) {
        if (!isValidSlotIndex(player, slotIndex)) {
            return null;
        }
        return player.containerMenu.getSlot(slotIndex);
    }

    /** 触发类初始化以注册内置服务端处理器（commonSetup 调用，确保服务端路由已就绪）。 */
    public static void ensureRegistered() {
    }

    /** 通用网络包入口：按 action id 路由到服务端注册表（附属可通过公开 API 注册自定义处理器）。 */
    public static void handle(ServerPlayer player, RightMenuPacket packet) {
        ServerActionRegistry.dispatch(player, packet.getActionId(), packet.getSlotIndex(), packet.getAmount(),
                packet.getExtra());
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        Iterator<Map.Entry<UUID, ActiveUse>> it = ACTIVE_USES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, ActiveUse> entry = it.next();
            ActiveUse use = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            if (!player.isUsingItem()) {
                finishActiveUse(player, use);
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ActiveUse use = ACTIVE_USES.remove(sp.getUUID());
            if (use != null) {
                sp.stopUsingItem();
                finishActiveUse(sp, use);
            }
        }
    }

    private static void startUse(ServerPlayer player, int slotIndex) {
        if (ACTIVE_USES.containsKey(player.getUUID()) || player.isUsingItem()) {
            return;
        }
        AbstractContainerMenu menu = player.containerMenu;
        Slot slot = resolveSlot(player, slotIndex);
        if (slot == null || !slot.hasItem()) {
            return;
        }
        ItemStack stack = slot.getItem();
        if (stack.getUseDuration() <= 0 || stack.getUseDuration() >= 72000) {
            return;
        }
        // 仅玩家物品栏槽位可发起使用；箱子/熔炉/工作站自带槽位不在此列（避免把容器物品换到主手）。
        if (slot.container != player.getInventory() || slot.getSlotIndex() < 0 || slot.getSlotIndex() >= 36) {
            return;
        }

        Inventory inv = player.getInventory();
        int selected = inv.selected;
        // 目标槽位就是当前快捷栏选中槽（主手）时无需交换，物品已在主手
        boolean targetIsMainHand = slot.container == inv && slot.getSlotIndex() == selected;
        // 锁定槽位在 Inventory.items 里的下标（0..35）；非玩家背包槽（如合成格）记 -1，
        // 此时 Inventory.getFreeSlot 本就不会命中它，无需拦截。
        int lockedInvIndex = slot.container == inv ? slot.getSlotIndex() : -1;

        ItemStack mainHandBackup;
        if (targetIsMainHand) {
            mainHandBackup = ItemStack.EMPTY;
        } else {
            // 主手原有物品先暂存，再把目标物品换到主手
            mainHandBackup = inv.getItem(selected).copy();
            ItemStack item = slot.remove(stack.getCount());
            inv.setItem(selected, item);
            inv.setChanged();
        }
        player.startUsingItem(InteractionHand.MAIN_HAND);
        menu.broadcastChanges();

        ACTIVE_USES.put(player.getUUID(), new ActiveUse(slotIndex, selected, mainHandBackup, lockedInvIndex));
    }

    private static void finishActiveUse(ServerPlayer player, ActiveUse use) {
        Inventory inv = player.getInventory();
        ItemStack result = inv.getItem(use.selectedSlot).copy();
        inv.setItem(use.selectedSlot, use.mainHandBackup);

        AbstractContainerMenu menu = player.containerMenu;
        Slot slot = menu.getSlot(use.slotIndex);
        if (slot != null && !slot.hasItem()) {
            slot.container.setItem(slot.getSlotIndex(), result);
        } else if (!result.isEmpty()) {
            if (!inv.add(result)) {
                player.drop(result, false);
            }
        }
        inv.setChanged();
        menu.broadcastChanges();
    }

    private static void cancelUse(ServerPlayer player) {
        ActiveUse use = ACTIVE_USES.remove(player.getUUID());
        if (use == null) {
            return;
        }
        player.stopUsingItem();
        finishActiveUse(player, use);
    }

    private static void drop(ServerPlayer player, int slotIndex, int amount) {
        if (isSlotLockedByActiveUse(player, slotIndex)
                || !isValidSlotIndex(player, slotIndex)) {
            return;
        }
        AbstractContainerMenu menu = player.containerMenu;
        Slot slot = menu.getSlot(slotIndex);
        if (slot == null || !slot.hasItem()) {
            return;
        }
        int count = Math.min(amount, slot.getItem().getCount());
        if (count <= 0) {
            return;
        }
        ItemStack dropped = slot.remove(count);
        if (!dropped.isEmpty()) {
            player.drop(dropped, false);
        }
        menu.broadcastChanges();
    }

    private static void split(ServerPlayer player, int slotIndex, int amount) {
        if (isSlotLockedByActiveUse(player, slotIndex)
                || !isValidSlotIndex(player, slotIndex)) {
            return;
        }
        AbstractContainerMenu menu = player.containerMenu;
        Slot slot = menu.getSlot(slotIndex);
        if (slot == null || !slot.hasItem()) {
            return;
        }
        int count = Math.min(amount, slot.getItem().getCount());
        if (count <= 0) {
            return;
        }
        ItemStack carried = menu.getCarried();
        ItemStack slotStack = slot.getItem();
        if (carried.isEmpty()) {
            ItemStack toCarry = slot.remove(count);
            menu.setCarried(toCarry);
        } else {
            if (carried.getItem() != slotStack.getItem()
                    || !ItemStack.isSameItemSameTags(carried, slotStack)
                    || carried.getCount() + count > carried.getMaxStackSize()) {
                return;
            }
            carried.grow(count);
            slot.remove(count);
            menu.setCarried(carried);
        }
        menu.broadcastChanges();
    }

    private static void equip(ServerPlayer player, int slotIndex) {
        if (isSlotLockedByActiveUse(player, slotIndex)
                || !isValidSlotIndex(player, slotIndex)) {
            return;
        }
        AbstractContainerMenu menu = player.containerMenu;
        Slot slot = menu.getSlot(slotIndex);
        if (slot == null || !slot.hasItem()) {
            return;
        }
        Item item = slot.getItem().getItem();
        if (!(item instanceof Equipable equipable) || !equipable.getEquipmentSlot().isArmor()) {
            return;
        }
        EquipmentSlot equipSlot = equipable.getEquipmentSlot();
        int armorIdx = armorSlotIndex(equipSlot);
        int srcIdx = slot.getSlotIndex();
        // 仅玩家物品栏槽位可发起装备；箱子/熔炉/工作站自带槽位不在此列（否则旧盔甲会错放回错误的容器槽）。
        if (armorIdx < 0 || slot.container != player.getInventory() || srcIdx < 0 || srcIdx >= 36) {
            return;
        }
        Inventory inv = player.getInventory();
        // 旧盔甲（当前盔甲槽）取引用，稍后换回源槽；新盔甲从源槽取出，避免双引用
        ItemStack oldArmor = inv.getItem(armorIdx);
        // 尊重原版盔甲槽卸下规则（如生存/冒险模式的绑定诅咒）：旧盔甲不可移出则整个替换拒绝，不取出新盔甲
        if (!oldArmor.isEmpty() && !canArmorItemBeUnequipped(player, equipSlot, oldArmor)) {
            NetworkHandler.sendToast(player, TOAST_CANNOT_REPLACE);
            return;
        }
        ItemStack newArmor = slot.remove(slot.getItem().getCount());
        // 用 setItemSlot 装备新盔甲：内部 verifyEquippedItem + onEquipItem，
        // 自动播放 Equipable.getEquipSound()（ArmorItem 取材质音效，其余回退 ARMOR_EQUIP_GENERIC），
        // 并触发 GameEvent.EQUIP 与各模组的装备变更回调，不吞物品、不复制。
        player.setItemSlot(equipSlot, newArmor);
        inv.setItem(srcIdx, oldArmor);
        inv.setChanged();
        menu.broadcastChanges();
    }

    /**
     * 盔甲槽卸下（由 {@link SlotUnequipRegistry} 内置 provider 调用）：
     * 用 {@code setItemSlot(equipSlot, ItemStack.EMPTY)} 取出装备，内部 onEquipItem + equipmentHasChanged
     * 触发装备变更回调与属性更新（卸下为空栈不播装备音，符合原版行为），物品安全放回玩家物品栏；
     * 放不下则放回原盔甲槽，不吞、不复制、不掉虚空。
     */
    public static boolean unequipArmor(ServerPlayer player, Slot slot) {
        if (slot == null || !slot.hasItem()) {
            return false;
        }
        if (!canArmorSlotBeUnequipped(player, slot)) {
            return false;
        }
        int idx = slot.getSlotIndex();
        if (slot.container != player.getInventory() || idx < 36 || idx >= 40) {
            return false;
        }
        EquipmentSlot equipSlot = EquipmentSlot.byTypeAndIndex(EquipmentSlot.Type.ARMOR, idx - 36);
        ItemStack removed = slot.getItem().copy();
        player.setItemSlot(equipSlot, ItemStack.EMPTY);
        Inventory inv = player.getInventory();
        inv.add(removed);
        if (!removed.isEmpty()) {
            // 物品栏放不下：放回原盔甲槽（不吞、不复制、不掉虚空）
            player.setItemSlot(equipSlot, removed);
        }
        inv.setChanged();
        return true;
    }

    /**
     * 原版盔甲槽卸下规则校验：非创造模式下的绑定诅咒不可卸下，且尊重原版槽位 mayPickup
     * （等价于原版 ArmorSlot 的 canTakeStack 校验）。客户端预检与服务端权威校验共用。
     */
    public static boolean canArmorSlotBeUnequipped(Player player, Slot slot) {
        if (player == null || slot == null || !slot.hasItem()) {
            return false;
        }
        ItemStack stack = slot.getItem();
        if (!player.isCreative() && EnchantmentHelper.hasBindingCurse(stack)) {
            return false;
        }
        return slot.mayPickup(player);
    }

    /**
     * 按装备槽位查找当前容器中的盔甲槽并校验旧盔甲能否移出（绑定诅咒 / mayPickup）。
     * 无对应槽位时仅按绑定诅咒与模式校验；空旧盔甲视为允许。
     */
    public static boolean canArmorItemBeUnequipped(Player player, EquipmentSlot equipSlot, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return true;
        }
        if (player == null || equipSlot == null) {
            return false;
        }
        if (!player.isCreative() && EnchantmentHelper.hasBindingCurse(stack)) {
            return false;
        }
        int armorIdx = armorSlotIndex(equipSlot);
        if (armorIdx < 0 || player.containerMenu == null) {
            return true;
        }
        for (Slot s : player.containerMenu.slots) {
            if (s != null && s.container == player.getInventory() && s.getSlotIndex() == armorIdx) {
                return s.mayPickup(player);
            }
        }
        return true;
    }

    private static void openWorkstation(ServerPlayer player, int slotIndex) {
        Slot slot = resolveSlot(player, slotIndex);
        if (slot == null || !slot.hasItem()) {
            return;
        }
        Item item = slot.getItem().getItem();
        MenuConstructor constructor = Workstations.getMenuConstructor(item);
        if (constructor == null) {
            return;
        }
        Component title = item.getDescription();
        player.openMenu(new SimpleMenuProvider(constructor, title));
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

    /**
     * 使用期间被锁定的“原始槽位”（AbstractContainerMenu 的 menu slot index）。
     * 无活动使用返回 -1。供 AbstractContainerMenuMixin 在服务端兜底拦截向该槽位
     * 放入物品的点击（手动放入 / Shift 点击 / 数字键交换 / 拖拽 / 快捷移动等）。
     */
    public static int getLockedSlot(ServerPlayer player) {
        ActiveUse use = ACTIVE_USES.get(player.getUUID());
        return use != null ? use.slotIndex : -1;
    }

    /**
     * 使用期间被锁定槽位在 Inventory.items 里的下标（0..35）；非玩家背包槽（如合成格）
     * 或未使用时返回 -1。供 InventoryMixin 拦截 Inventory.getFreeSlot，避免拾取/Inventory.add
     * 把物品塞进该锁定槽位。
     */
    public static int getLockedInventoryIndex(ServerPlayer player) {
        ActiveUse use = ACTIVE_USES.get(player.getUUID());
        return use != null ? use.lockedInvIndex : -1;
    }

    /**
     * 目标槽是否处于活动使用的锁定范围内：原槽位（use.slotIndex）、原槽在 Inventory.items
     * 中的下标（use.lockedInvIndex）以及主手选中槽（use.selectedSlot，使用期间暂存被使用物品）。
     * 供 split/drop/equip 等可能移动或拿走物品的服务端处理器以及附属自定义处理器拒绝操作。
     * 越界槽位返回 false（调用方仍需先做 isValidSlotIndex 校验）。
     */
    public static boolean isSlotLockedByActiveUse(ServerPlayer player, int slotIndex) {
        if (player == null) {
            return false;
        }
        ActiveUse use = ACTIVE_USES.get(player.getUUID());
        if (use == null) {
            return false;
        }
        if (!isValidSlotIndex(player, slotIndex)) {
            return false;
        }
        if (slotIndex == use.slotIndex) {
            return true;
        }
        Slot slot = player.containerMenu.getSlot(slotIndex);
        if (slot.container == player.getInventory()) {
            int invIndex = slot.getSlotIndex();
            return invIndex == use.lockedInvIndex || invIndex == use.selectedSlot;
        }
        return false;
    }

    private static class ActiveUse {
        final int slotIndex;
        final int selectedSlot;
        final ItemStack mainHandBackup;
        final int lockedInvIndex;

        ActiveUse(int slotIndex, int selectedSlot, ItemStack mainHandBackup, int lockedInvIndex) {
            this.slotIndex = slotIndex;
            this.selectedSlot = selectedSlot;
            this.mainHandBackup = mainHandBackup;
            this.lockedInvIndex = lockedInvIndex;
        }
    }
}
