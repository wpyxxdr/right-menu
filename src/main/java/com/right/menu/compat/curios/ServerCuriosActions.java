package com.right.menu.compat.curios;

import com.right.menu.NetworkHandler;
import com.right.menu.RightMenuMod;
import com.right.menu.ServerRightMenuActions;
import com.right.menu.SlotUnequipProvider;
import com.right.menu.SlotUnequipRegistry;
import com.right.menu.api.RightMenuApi;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.LazyOptional;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.ISlotType;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;
import top.theillusivec4.curios.common.inventory.CurioSlot;

/**
 * Curios 饰品装备/替换的服务端权威处理（软依赖，仅在 Curios 已加载时注册）。
 * 复用通用 RightMenuPacket / ServerActionRegistry，不另写网络通道；装备走 Curios 原生
 * {@code ICuriosItemHandler#setEquippedCurio}，让装备音效、属性更新与 CurioChangeEvent 自然触发。
 */
public final class ServerCuriosActions {

    /** 通用 action id（客户端菜单项、网络包与服务端处理器共用）。 */
    public static final ResourceLocation EQUIP = new ResourceLocation(RightMenuMod.MOD_ID, "curios_equip");
    /** 装备到装饰槽（cosmetic）的 action id；Curios 5.x 无 cosmetic 参数重载，等价写法走 getCosmeticStacks()。 */
    public static final ResourceLocation EQUIP_COSMETIC = new ResourceLocation(RightMenuMod.MOD_ID, "curios_equip_cosmetic");

    private ServerCuriosActions() {
    }

    public static void register() {
        RightMenuApi.registerServerAction(EQUIP, (player, slotIndex, amount, extra) -> handleEquip(player, slotIndex, amount));
        RightMenuApi.registerServerAction(EQUIP_COSMETIC, (player, slotIndex, amount, extra) -> handleEquipCosmetic(player, slotIndex, amount));
        // 注册 Curios 卸下能力：供统一「卸下」核心菜单项按槽位上下文匹配（客户端 isAvailable）与服务端执行；
        // 本方法由 commonSetup 调用（双端均执行），未装 Curios 时 CuriosCompat.registerServer 直接跳过。
        SlotUnequipRegistry.register(new CuriosUnequipProvider());
    }

    private static void handleEquip(ServerPlayer player, int slotIndex, int amount) {
        // 槽位合法 + 使用中锁定槽校验；不合法直接忽略
        if (!ServerRightMenuActions.isValidSlotIndex(player, slotIndex)
                || ServerRightMenuActions.isSlotLockedByActiveUse(player, slotIndex)) {
            return;
        }
        AbstractContainerMenu menu = player.containerMenu;
        Slot slot = menu.getSlot(slotIndex);
        if (slot == null || !slot.hasItem()) {
            return;
        }
        // 只允许玩家物品栏槽位（可安全把旧饰品映射回原槽）；工作站自带槽位不处理
        if (slot.container != player.getInventory() || slot.getSlotIndex() < 0 || slot.getSlotIndex() >= 36) {
            return;
        }
        // 物品可被 Curios 识别
        Map<String, ISlotType> slots = CuriosApi.getItemStackSlots(slot.getItem(), player);
        if (slots.isEmpty()) {
            return;
        }
        LazyOptional<ICuriosItemHandler> lo = CuriosApi.getCuriosInventory(player);
        ICuriosItemHandler handler = lo.resolve().orElse(null);
        if (handler == null) {
            return;
        }
        ItemStack requested = slot.getItem();
        Optional<CuriosRules.EquipTarget> targetOpt = CuriosRules.findEquipTarget(player, requested, handler, false);
        if (targetOpt.isEmpty()) {
            return;
        }
        CuriosRules.EquipTarget target = targetOpt.get();
        // 服务端权威校验：替换时先校验旧饰品 canUnequip（含事件），再校验新饰品 canEquip（含事件）；任一拒绝则整个操作不移动任何物品
        if (target.replace()) {
            if (!CuriosRules.checkUnequipNative(target, target.existing())
                    || !CuriosRules.checkEquipNative(target, requested)) {
                NetworkHandler.sendToast(player, ServerRightMenuActions.TOAST_CANNOT_REPLACE);
                return;
            }
        } else if (!CuriosRules.checkEquipNative(target, requested)) {
            NetworkHandler.sendToast(player, ServerRightMenuActions.TOAST_CANNOT_EQUIP);
            return;
        }
        // 校验通过后才修改槽位：整堆移入，替换时旧饰品安全放回原物品栏槽位（不吞、不复制、不掉虚空）
        ItemStack oldCurio = target.replace() ? target.existing().copy() : ItemStack.EMPTY;
        ItemStack toEquip = slot.remove(requested.getCount());
        if (toEquip.isEmpty()) {
            return;
        }
        handler.setEquippedCurio(target.identifier(), target.index(), toEquip);
        if (target.replace()) {
            slot.container.setItem(slot.getSlotIndex(), oldCurio);
        }
        // 播放新装备饰品自身的固有装备音效（服务端权威、单次广播）；替换只播新饰品音效，避免新旧叠播
        playCurioEquipSound(player, toEquip, target.identifier(), target.index(), false, target.visible());
        menu.broadcastChanges();
    }

    /**
     * 装备到装饰槽（cosmetic）：Curios 5.x 的 {@code setEquippedCurio(String,int,ItemStack)} 无 cosmetic
     * 参数重载，也无 {@code setCosmeticCurio}/{@code getCosmeticCurio}；等价原生 API 是
     * {@code ICurioStacksHandler#getCosmeticStacks()#setStackInSlot(int, ItemStack)}（仅对 {@code hasCosmetic()}
     * 为 true 的槽位类型有效）。装饰槽变化由 Curios 每 tick 快照对比自动同步到客户端，无需手动发包。
     */
    private static void handleEquipCosmetic(ServerPlayer player, int slotIndex, int amount) {
        // 槽位合法 + 使用中锁定槽校验；不合法直接忽略
        if (!ServerRightMenuActions.isValidSlotIndex(player, slotIndex)
                || ServerRightMenuActions.isSlotLockedByActiveUse(player, slotIndex)) {
            return;
        }
        AbstractContainerMenu menu = player.containerMenu;
        Slot slot = menu.getSlot(slotIndex);
        if (slot == null || !slot.hasItem()) {
            return;
        }
        // 只允许玩家物品栏槽位（可安全把旧装饰饰品映射回原槽）；工作站自带槽位不处理
        if (slot.container != player.getInventory() || slot.getSlotIndex() < 0 || slot.getSlotIndex() >= 36) {
            return;
        }
        // 物品可被 Curios 识别
        Map<String, ISlotType> slots = CuriosApi.getItemStackSlots(slot.getItem(), player);
        if (slots.isEmpty()) {
            return;
        }
        LazyOptional<ICuriosItemHandler> lo = CuriosApi.getCuriosInventory(player);
        ICuriosItemHandler handler = lo.resolve().orElse(null);
        if (handler == null) {
            return;
        }
        ItemStack requested = slot.getItem();
        Optional<CuriosRules.EquipTarget> targetOpt = CuriosRules.findEquipTarget(player, requested, handler, true);
        if (targetOpt.isEmpty()) {
            return;
        }
        CuriosRules.EquipTarget target = targetOpt.get();
        // 装饰槽同样校验目标饰品 canEquip（cosmetic SlotContext）与被替换旧装饰饰品 canUnequip；任一拒绝则整个操作不移动物品
        if (target.replace()) {
            if (!CuriosRules.checkUnequipNative(target, target.existing())
                    || !CuriosRules.checkEquipNative(target, requested)) {
                NetworkHandler.sendToast(player, ServerRightMenuActions.TOAST_CANNOT_REPLACE);
                return;
            }
        } else if (!CuriosRules.checkEquipNative(target, requested)) {
            NetworkHandler.sendToast(player, ServerRightMenuActions.TOAST_CANNOT_EQUIP);
            return;
        }
        // 校验通过后才修改槽位：整堆移入，替换时旧装饰饰品安全放回原物品栏槽位（不吞、不复制、不掉虚空）
        ItemStack oldCosmetic = target.replace() ? target.existing().copy() : ItemStack.EMPTY;
        ItemStack toEquip = slot.remove(requested.getCount());
        if (toEquip.isEmpty()) {
            return;
        }
        target.handler().setStackInSlot(target.index(), toEquip);
        if (target.replace()) {
            slot.container.setItem(slot.getSlotIndex(), oldCosmetic);
        }
        // 装饰槽：播放新装备饰品自身的固有装备音效（cosmetic=true）；替换只播新饰品音效，避免新旧叠播
        playCurioEquipSound(player, toEquip, target.identifier(), target.index(), true, true);
        menu.broadcastChanges();
    }

    /**
     * Curios 卸下能力：匹配 CurioSlot（含装饰槽 CosmeticCurioSlot），服务端走 Curios 原生卸下 API。
     * <ul>
     *   <li>普通槽：{@code ICuriosItemHandler#setEquippedCurio(identifier, index, ItemStack.EMPTY)}，触发 CurioChangeEvent/属性更新；</li>
     *   <li>装饰槽：{@code ICurioStacksHandler#getCosmeticStacks()#setStackInSlot(index, ItemStack.EMPTY)}，纯外观、由 Curios tick 自动同步；</li>
     * </ul>
     * 卸下的物品安全放回玩家物品栏，放不下则保留在原槽，不吞、不复制、不掉虚空。
     */
    private static final class CuriosUnequipProvider implements SlotUnequipProvider {

        @Override
        public String id() {
            return RightMenuMod.MOD_ID + ":curios";
        }

        @Override
        public boolean matches(Slot slot) {
            return slot instanceof CurioSlot;
        }

        @Override
        public boolean canUnequip(Player player, Slot slot) {
            if (player == null || !(slot instanceof CurioSlot curioSlot) || !slot.hasItem()) {
                return false;
            }
            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) {
                return false;
            }
            LazyOptional<ICuriosItemHandler> lo = CuriosApi.getCuriosInventory(player);
            ICuriosItemHandler handler = lo.resolve().orElse(null);
            if (handler == null) {
                return false;
            }
            String identifier = curioSlot.getIdentifier();
            int index = curioSlot.getSlotIndex();
            Optional<ICurioStacksHandler> shOpt = handler.getStacksHandler(identifier);
            if (shOpt.isEmpty()) {
                return false;
            }
            boolean cosmetic = curioSlot.isCosmetic();
            boolean visible = cosmetic || CuriosRules.isVisible(shOpt.get(), index);
            return CuriosRules.canUnequip(player, stack, identifier, index, cosmetic, visible);
        }

        @Override
        public boolean unequip(ServerPlayer player, Slot slot) {
            if (!(slot instanceof CurioSlot curioSlot)) {
                return false;
            }
            String identifier = curioSlot.getIdentifier();
            int index = curioSlot.getSlotIndex();
            boolean cosmetic = curioSlot.isCosmetic();

            LazyOptional<ICuriosItemHandler> lo = CuriosApi.getCuriosInventory(player);
            ICuriosItemHandler handler = lo.resolve().orElse(null);
            if (handler == null) {
                return false;
            }
            Optional<ICurioStacksHandler> shOpt = handler.getStacksHandler(identifier);
            if (shOpt.isEmpty()) {
                return false;
            }
            ICurioStacksHandler sh = shOpt.get();
            IDynamicStackHandler stacks = cosmetic ? sh.getCosmeticStacks() : sh.getStacks();
            if (stacks == null || index < 0 || index >= stacks.getSlots()) {
                return false;
            }
            ItemStack removed = stacks.getStackInSlot(index).copy();
            if (removed.isEmpty()) {
                return false;
            }
            // 服务端权威卸下校验（普通槽与装饰槽均校验）：canUnequip(SlotContext) + Curios 原生卸下事件；
            // 不可卸下直接拒绝且不改动槽位/背包/不播放音效。
            if (!CuriosRules.checkUnequipNative(stacks, index, removed)) {
                NetworkHandler.sendToast(player, ServerRightMenuActions.TOAST_CANNOT_UNEQUIP);
                return false;
            }
            if (cosmetic) {
                stacks.setStackInSlot(index, ItemStack.EMPTY);
            } else {
                handler.setEquippedCurio(identifier, index, ItemStack.EMPTY);
            }

            // 保留一份副本用于成功后播放音效（inv.add 会消耗 removed 的堆叠数）
            ItemStack soundStack = removed.copy();
            Inventory inv = player.getInventory();
            inv.add(removed);
            if (!removed.isEmpty()) {
                // 物品栏放不下：放回原饰品槽（不吞、不复制、不掉虚空）
                if (cosmetic) {
                    sh.getCosmeticStacks().setStackInSlot(index, removed);
                } else {
                    handler.setEquippedCurio(identifier, index, removed);
                }
                return false;
            }
            // 卸下成功：播放被卸下饰品自身的固有装备音效（cosmetic 槽 visible=true）
            playCurioEquipSound(player, soundStack, identifier, index, cosmetic,
                    cosmetic || isVisible(sh, index));
            inv.setChanged();
            return true;
        }
    }

    /**
     * 播放饰品自身固有装备音效（服务端权威）：通过 Curios 原生
     * {@code CuriosApi.getCurio(stack).resolve().get().getEquipSound(SlotContext)} 读取该饰品
     * 重写的固有音效（对应 {@code ICurioItem#getEquipSound}）；未重写时 Curios 默认即
     * {@code ARMOR_EQUIP_GENERIC}，仅在此回退默认值，绝不把所有饰品写死成同一声音。
     * 用 {@code level().playSound(null, ...)} 在服务端播放并广播给本人及周围玩家，避免双端各播一次。
     */
    private static void playCurioEquipSound(ServerPlayer player, ItemStack stack, String identifier,
                                            int index, boolean cosmetic, boolean visible) {
        if (player == null || stack == null || stack.isEmpty()) {
            return;
        }
        SlotContext slotContext = new SlotContext(identifier, player, index, cosmetic, visible);
        ICurio curio = CuriosApi.getCurio(stack).resolve().orElse(null);
        ICurio.SoundInfo soundInfo = curio != null ? curio.getEquipSound(slotContext) : null;
        SoundEvent soundEvent = soundInfo != null ? soundInfo.soundEvent() : null;
        float volume = soundInfo != null ? soundInfo.volume() : 1.0F;
        float pitch = soundInfo != null ? soundInfo.pitch() : 1.0F;
        if (soundEvent == null) {
            soundEvent = SoundEvents.ARMOR_EQUIP_GENERIC;
            volume = 1.0F;
            pitch = 1.0F;
        }
        player.level().playSound(null, player.blockPosition(), soundEvent, player.getSoundSource(), volume, pitch);
    }

    /** 读取饰品槽位当前渲染可见性，供 SlotContext 使用（与 Curios tick 对装备槽可见性取值一致）。 */
    private static boolean isVisible(ICurioStacksHandler sh, int index) {
        if (sh == null) {
            return true;
        }
        NonNullList<Boolean> renders = sh.getRenders();
        return renders != null && index >= 0 && index < renders.size() && Boolean.TRUE.equals(renders.get(index));
    }
}
