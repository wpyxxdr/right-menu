package com.right.menu;

import com.right.menu.api.ServerActionHandler;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;

/**
 * 服务端菜单动作处理器注册表（通用/服务端安全，不引用任何客户端类）。
 * 客户端只读动作无需注册服务端处理器，直接在客户端 MenuAction#trigger 内执行。
 *
 * <p>分发前统一做模式限制、槽位越界、锁定槽拒绝、空槽/数量等防吞/防复制基础校验，
 * 再调用 {@link ServerActionHandler#handle}；处理器仍需做自身业务权威校验。
 */
public final class ServerActionRegistry {

    private static final Map<ResourceLocation, ServerActionHandler> HANDLERS = new ConcurrentHashMap<>();

    private ServerActionRegistry() {
    }

    public static void register(ResourceLocation actionId, ServerActionHandler handler) {
        Objects.requireNonNull(actionId, "actionId");
        Objects.requireNonNull(handler, "handler");
        ServerActionHandler previous = HANDLERS.putIfAbsent(actionId, handler);
        if (previous != null) {
            throw new IllegalArgumentException("Duplicate server menu action handler: " + actionId);
        }
    }

    public static boolean isRegistered(ResourceLocation actionId) {
        return actionId != null && HANDLERS.containsKey(actionId);
    }

    /** 兼容旧调用：无附加数据分发。 */
    public static void dispatch(ServerPlayer player, ResourceLocation actionId, int slotIndex, int amount) {
        dispatch(player, actionId, slotIndex, amount, null);
    }

    /**
     * 按 action id 路由并统一先做基础校验，再分发处理器：
     * <ul>
     *   <li>未知 id / 非生存冒险模式 / 负数 amount 直接忽略；</li>
     *   <li>默认需要有效槽位（0 &lt;= idx &lt; slots.size()）且非空槽、非使用中锁定槽；</li>
     *   <li>无槽位语义的动作可通过 handler 的 requiresSlot()/requiresItem() 关闭槽位基础校验。</li>
     * </ul>
     */
    public static void dispatch(ServerPlayer player, ResourceLocation actionId, int slotIndex, int amount, CompoundTag extra) {
        if (player == null || actionId == null) {
            return;
        }
        if (player.gameMode == null || !RightMenuGameModes.isAllowed(player.gameMode.getGameModeForPlayer())) {
            return;
        }
        ServerActionHandler handler = HANDLERS.get(actionId);
        if (handler == null) {
            return;
        }
        if (amount < 0) {
            return;
        }
        if (handler.requiresSlot()) {
            if (!ServerRightMenuActions.isValidSlotIndex(player, slotIndex)) {
                return;
            }
            Slot slot = player.containerMenu.getSlot(slotIndex);
            if (slot == null || slot.container == null) {
                return;
            }
            if (ServerRightMenuActions.isSlotLockedByActiveUse(player, slotIndex)) {
                return;
            }
            if (handler.requiresItem() && !slot.hasItem()) {
                return;
            }
        }
        handler.handle(player, slotIndex, amount, extra == null ? new CompoundTag() : extra);
    }
}
