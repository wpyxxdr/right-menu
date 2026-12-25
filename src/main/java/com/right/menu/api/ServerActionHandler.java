package com.right.menu.api;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/**
 * 服务端菜单动作处理器（双端安全，不得引用任何客户端类）。
 *
 * <p>通用请求在分发前已经由服务端统一完成：游戏模式限制（仅 SURVIVAL/ADVENTURE）、
 * action id 路由、槽位越界校验、使用中锁定槽拒绝、空槽/数量基础校验。
 * 处理器仍必须自行做业务权威校验（物品类型、容器归属、数量上限、槽位能力等），
 * 涉及移动/消耗物品的操作不得只依赖客户端。
 */
@FunctionalInterface
public interface ServerActionHandler {

    /**
     * 处理服务端菜单请求。
     *
     * @param player    发起请求的服务端玩家
     * @param slotIndex 目标槽位在当前容器菜单中的下标（已通过基础槽位校验）
     * @param amount    数量参数（非负；无数量语义时为 0）
     * @param extra     可选附加数据（永不为 null，默认空 CompoundTag）
     */
    void handle(ServerPlayer player, int slotIndex, int amount, CompoundTag extra);

    /**
     * 是否需要目标槽位。默认 true：分发前统一做槽位越界/锁定槽/空槽校验；
     * 仅不依赖槽位的特殊动作（例如取消进行中的使用）可返回 false。
     */
    default boolean requiresSlot() {
        return true;
    }

    /**
     * 目标槽位是否必须非空。默认 true；仅 requiresSlot 为 true 时生效。
     */
    default boolean requiresItem() {
        return true;
    }
}
