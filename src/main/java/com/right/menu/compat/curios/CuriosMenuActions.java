package com.right.menu.compat.curios;

import com.right.menu.ClientRightMenuState;
import com.right.menu.RightMenuMod;
import com.right.menu.ServerRightMenuActions;
import com.right.menu.api.MenuAction;
import com.right.menu.api.MenuActionContext;
import com.right.menu.api.MenuGroup;
import com.right.menu.api.RightMenuApi;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.ISlotType;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * Curios 饰品装备/替换菜单项（客户端软依赖）。
 * 独立 MenuGroup（right_menu:curios，order=200）排在 CORE 与 JEI 之后；
 * 纯文字“装备饰品/替换饰品”，无快捷键；仅在 Curios 已加载且目标物品可装备到
 * Curios 且来源为玩家物品栏时显示，未装 Curios 静默跳过、不加载 Curios 类。
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD, modid = RightMenuMod.MOD_ID)
public final class CuriosMenuActions {

    private static final String EQUIP_LABEL = "装备饰品";
    private static final String REPLACE_LABEL = "替换饰品";
    private static final String COSMETIC_EQUIP_LABEL = "装备到装饰饰品栏";
    private static final MenuGroup CURIOS_GROUP = MenuGroup.of(RightMenuMod.MOD_ID, "curios", 200);

    private static boolean registered = false;

    private CuriosMenuActions() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        register();
    }

    /** 仅当 Curios 已加载时注册菜单项；重复调用幂等。 */
    public static void register() {
        if (registered || !CuriosCompat.isLoaded()) {
            return;
        }
        registered = true;
        RightMenuApi.registerMenuGroup(CURIOS_GROUP);
        RightMenuApi.registerMenuAction(new CuriosEquipAction());
        RightMenuApi.registerMenuAction(new CuriosEquipCosmeticAction());
    }

    /** 通用 action id（与 {@link ServerCuriosActions#EQUIP} 一致）。 */
    private static final class CuriosEquipAction implements MenuAction {

        private static final ResourceLocation ID = new ResourceLocation(RightMenuMod.MOD_ID, "curios_equip");

        @Override
        public ResourceLocation id() {
            return ID;
        }

        @Override
        public MenuGroup group() {
            return CURIOS_GROUP;
        }

        @Override
        public int order() {
            return 10;
        }

        @Override
        public Component displayName(MenuActionContext ctx) {
            return Component.literal(isReplace(ctx.stack(), ctx.player()) ? REPLACE_LABEL : EQUIP_LABEL);
        }

        @Override
        public boolean isAvailable(MenuActionContext ctx) {
            // 使用中不打断：来源槽是使用中锁定槽时隐藏（服务端仍会二次校验拒绝）
            if (ctx.isSlotLocked()) {
                return false;
            }
            Slot slot = ctx.slot();
            Player player = ctx.player();
            if (player == null) {
                return false;
            }
            // 仅玩家物品栏槽位（可安全把旧饰品映射回原槽）；工作站自带槽位不显示
            if (slot.container != player.getInventory() || slot.getSlotIndex() < 0 || slot.getSlotIndex() >= 36) {
                return false;
            }
            return !CuriosApi.getItemStackSlots(ctx.stack(), player).isEmpty();
        }

        @Override
        public boolean trigger(MenuActionContext ctx) {
            if (!validateBeforeSend(ctx, false)) {
                return true;
            }
            RightMenuApi.sendRequest(ID, ctx.slot().index, 0);
            return true;
        }
    }

    /** 纯文本“装备到装饰饰品栏”：无快捷键、无 KeyMapping；仅目标物品可被 Curios 识别且存在匹配装饰槽时显示。 */
    private static final class CuriosEquipCosmeticAction implements MenuAction {

        private static final ResourceLocation ID = new ResourceLocation(RightMenuMod.MOD_ID, "curios_equip_cosmetic");

        @Override
        public ResourceLocation id() {
            return ID;
        }

        @Override
        public MenuGroup group() {
            return CURIOS_GROUP;
        }

        @Override
        public int order() {
            return 20;
        }

        @Override
        public Component displayName(MenuActionContext ctx) {
            return Component.literal(COSMETIC_EQUIP_LABEL);
        }

        @Override
        public boolean isAvailable(MenuActionContext ctx) {
            // 使用中不打断：来源槽是使用中锁定槽时隐藏（服务端仍会二次校验拒绝）
            if (ctx.isSlotLocked()) {
                return false;
            }
            Slot slot = ctx.slot();
            Player player = ctx.player();
            if (player == null) {
                return false;
            }
            // 仅玩家物品栏槽位（可安全把旧装饰饰品映射回原槽）；工作站自带槽位不显示
            if (slot.container != player.getInventory() || slot.getSlotIndex() < 0 || slot.getSlotIndex() >= 36) {
                return false;
            }
            return hasCosmeticSlot(ctx.stack(), player);
        }

        @Override
        public boolean trigger(MenuActionContext ctx) {
            if (!validateBeforeSend(ctx, true)) {
                return true;
            }
            RightMenuApi.sendRequest(ID, ctx.slot().index, 0);
            return true;
        }
    }

    /**
     * 客户端点击前规则预检（不替代服务端权威校验）：按与服务端一致的槽位选择逻辑，
     * 校验待放入物品 canEquip，替换时同时校验旧饰品 canUnequip；任一不允许则弹出
     * 居中半透明提示并返回 false（调用方关闭菜单、不发包，不移动物品）。
     */
    private static boolean validateBeforeSend(MenuActionContext ctx, boolean cosmetic) {
        Player player = ctx.player();
        ItemStack stack = ctx.stack();
        LazyOptional<ICuriosItemHandler> lo = player == null ? LazyOptional.empty() : CuriosApi.getCuriosInventory(player);
        ICuriosItemHandler handler = player == null ? null : lo.resolve().orElse(null);
        Optional<CuriosRules.EquipTarget> targetOpt = handler == null
                ? Optional.empty() : CuriosRules.findEquipTarget(player, stack, handler, cosmetic);
        if (targetOpt.isEmpty()) {
            ClientRightMenuState.showToast(ServerRightMenuActions.TOAST_CANNOT_EQUIP);
            return false;
        }
        CuriosRules.EquipTarget target = targetOpt.get();
        if (target.replace()) {
            boolean ok = CuriosRules.canUnequip(player, target.existing(), target.identifier(), target.index(),
                    target.cosmetic(), target.visible())
                    && CuriosRules.canEquip(player, stack, target.identifier(), target.index(),
                    target.cosmetic(), target.visible());
            if (!ok) {
                ClientRightMenuState.showToast(ServerRightMenuActions.TOAST_CANNOT_REPLACE);
            }
            return ok;
        }
        boolean ok = CuriosRules.canEquip(player, stack, target.identifier(), target.index(),
                target.cosmetic(), target.visible());
        if (!ok) {
            ClientRightMenuState.showToast(ServerRightMenuActions.TOAST_CANNOT_EQUIP);
        }
        return ok;
    }

    /** 目标物品可被 Curios 识别，且存在匹配的装饰槽（hasCosmetic）能力；否则不显示装饰栏菜单项。 */
    private static boolean hasCosmeticSlot(ItemStack stack, Player player) {
        if (player == null || stack == null || stack.isEmpty()) {
            return false;
        }
        Map<String, ISlotType> slots = CuriosApi.getItemStackSlots(stack, player);
        if (slots.isEmpty()) {
            return false;
        }
        LazyOptional<ICuriosItemHandler> lo = CuriosApi.getCuriosInventory(player);
        ICuriosItemHandler handler = lo.resolve().orElse(null);
        if (handler == null) {
            return false;
        }
        for (String identifier : slots.keySet()) {
            Optional<ICurioStacksHandler> shOpt = handler.getStacksHandler(identifier);
            if (shOpt.isPresent() && shOpt.get().hasCosmetic()) {
                return true;
            }
        }
        return false;
    }

    /** 按与服务端一致的槽位选择逻辑，目标全满需交换旧饰品时视为“替换”。 */
    private static boolean isReplace(ItemStack stack, Player player) {
        if (player == null || stack == null || stack.isEmpty()) {
            return false;
        }
        LazyOptional<ICuriosItemHandler> lo = CuriosApi.getCuriosInventory(player);
        ICuriosItemHandler handler = lo.resolve().orElse(null);
        if (handler == null) {
            return false;
        }
        return CuriosRules.findEquipTarget(player, stack, handler, false)
                .map(CuriosRules.EquipTarget::replace)
                .orElse(false);
    }
}
