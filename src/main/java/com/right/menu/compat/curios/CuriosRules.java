package com.right.menu.compat.curios;

import java.util.Map;
import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.ISlotType;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * Curios 5.14.1 通用规则校验（双端共用，仅在 Curios 已加载时由 compat 代码调用）。
 * 所有判断均来自饰品自身 ICurioItem/ICurio 回调与 Curios 原版槽位校验 API，
 * 不写死任何物品 ID、模组名或黑名单。
 *
 * <ul>
 *   <li>客户端预检：{@link #canEquip}/{@link #canUnequip} 直接调用
 *       {@code CuriosApi.getCurio(stack)} 的 {@code ICurio#canEquip(SlotContext)} /
 *       {@code ICurio#canUnequip(SlotContext)}（含实体/槽位上下文）。</li>
 *   <li>服务端权威校验：{@link #checkEquipNative}/{@link #checkUnequipNative} 调用
 *       Curios 原生 {@code IDynamicStackHandler#isItemValid(int, ItemStack)} /
 *       {@code extractItem(int, int, true)} 模拟，由 Curios 自行执行 canEquip/canUnequip
 *       并触发/尊重 {@code CurioEquipEvent}/{@code CurioUnequipEvent}（5.14.1 的
 *       HasResult 事件，等价于旧称 CurioCanEquipEvent/CurioCanUnequipEvent）。</li>
 * </ul>
 */
public final class CuriosRules {

    private CuriosRules() {
    }

    /** 一次装备/替换/装饰槽操作的目标槽位快照。 */
    public record EquipTarget(String identifier, int index, ICurioStacksHandler stacksHandler,
                              IDynamicStackHandler handler, boolean cosmetic, boolean replace,
                              ItemStack existing, boolean visible) {
    }

    public static SlotContext context(Player player, String identifier, int index, boolean cosmetic, boolean visible) {
        return new SlotContext(identifier, player, index, cosmetic, visible);
    }

    public static boolean isVisible(ICurioStacksHandler sh, int index) {
        if (sh == null) {
            return true;
        }
        NonNullList<Boolean> renders = sh.getRenders();
        return renders != null && index >= 0 && index < renders.size() && Boolean.TRUE.equals(renders.get(index));
    }

    /** ICurioItem/ICurio canEquip(SlotContext, stack) 回调校验（不触发服务端事件）。 */
    public static boolean canEquip(Player player, ItemStack stack, String identifier, int index,
                                   boolean cosmetic, boolean visible) {
        if (player == null || stack == null || stack.isEmpty()) {
            return false;
        }
        SlotContext ctx = context(player, identifier, index, cosmetic, visible);
        return CuriosApi.getCurio(stack).resolve()
                .map(curio -> curio.canEquip(ctx))
                .orElse(false);
    }

    /** ICurioItem/ICurio canUnequip(SlotContext, stack) 回调校验（不触发服务端事件）。 */
    public static boolean canUnequip(Player player, ItemStack stack, String identifier, int index,
                                     boolean cosmetic, boolean visible) {
        if (player == null || stack == null || stack.isEmpty()) {
            return false;
        }
        SlotContext ctx = context(player, identifier, index, cosmetic, visible);
        return CuriosApi.getCurio(stack).resolve()
                .map(curio -> curio.canUnequip(ctx))
                .orElse(true);
    }

    /**
     * 按 Curios 槽位顺序选择操作目标：首个空槽优先；该类型全满时选第一个槽位替换；
     * cosmeticOnly=true 时跳过无装饰槽（hasCosmetic=false）的槽位类型。
     * 客户端预检、标签判断与服务端执行共用同一套选择逻辑。
     */
    public static Optional<EquipTarget> findEquipTarget(Player player, ItemStack stack,
                                                        ICuriosItemHandler handler, boolean cosmeticOnly) {
        if (player == null || stack == null || stack.isEmpty() || handler == null) {
            return Optional.empty();
        }
        Map<String, ISlotType> slots = CuriosApi.getItemStackSlots(stack, player);
        if (slots.isEmpty()) {
            return Optional.empty();
        }
        for (String identifier : slots.keySet()) {
            Optional<ICurioStacksHandler> shOpt = handler.getStacksHandler(identifier);
            if (shOpt.isEmpty()) {
                continue;
            }
            ICurioStacksHandler sh = shOpt.get();
            if (cosmeticOnly && !sh.hasCosmetic()) {
                continue;
            }
            IDynamicStackHandler stacks = cosmeticOnly ? sh.getCosmeticStacks() : sh.getStacks();
            if (stacks == null) {
                continue;
            }
            int size = Math.min(sh.getSlots(), stacks.getSlots());
            if (size <= 0) {
                continue;
            }
            for (int i = 0; i < size; i++) {
                if (stacks.getStackInSlot(i).isEmpty()) {
                    boolean visible = cosmeticOnly || isVisible(sh, i);
                    return Optional.of(new EquipTarget(identifier, i, sh, stacks, cosmeticOnly, false,
                            ItemStack.EMPTY, visible));
                }
            }
            ItemStack existing = stacks.getStackInSlot(0);
            boolean visible = cosmeticOnly || isVisible(sh, 0);
            return Optional.of(new EquipTarget(identifier, 0, sh, stacks, cosmeticOnly, true, existing, visible));
        }
        return Optional.empty();
    }

    /** 服务端原生装备校验：Curios DynamicStackHandler#isItemValid（canEquip + CurioEquipEvent）。 */
    public static boolean checkEquipNative(EquipTarget target, ItemStack stack) {
        if (target == null || target.handler() == null || stack == null || stack.isEmpty()) {
            return false;
        }
        int index = target.index();
        if (index < 0 || index >= target.handler().getSlots()) {
            return false;
        }
        return target.handler().isItemValid(index, stack);
    }

    /** 服务端原生卸下校验：Curios DynamicStackHandler#extractItem 模拟（canUnequip + CurioUnequipEvent）。 */
    public static boolean checkUnequipNative(EquipTarget target, ItemStack stack) {
        if (target == null) {
            return false;
        }
        return checkUnequipNative(target.handler(), target.index(), stack);
    }

    /** 指定 Curios 槽位当前物品是否允许被移出（模拟提取，不改动槽位）。 */
    public static boolean checkUnequipNative(IDynamicStackHandler handler, int index, ItemStack stack) {
        if (handler == null || stack == null || stack.isEmpty()) {
            return false;
        }
        if (index < 0 || index >= handler.getSlots()) {
            return false;
        }
        ItemStack simulated = handler.extractItem(index, Math.max(1, stack.getCount()), true);
        return !simulated.isEmpty();
    }
}
