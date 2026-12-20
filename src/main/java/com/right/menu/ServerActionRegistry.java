package com.right.menu;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 服务端菜单动作处理器注册表（通用/服务端安全，不引用任何客户端类）。
 * 客户端查询类联动无需注册服务端处理器，直接在客户端 MenuAction#trigger 内执行。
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

    /** 按 action id 路由；未知 id 直接忽略（不信任客户端）；非生存/冒险模式一律拒绝。 */
    public static void dispatch(ServerPlayer player, ResourceLocation actionId, int slotIndex, int amount) {
        if (player == null || actionId == null) {
            return;
        }
        if (player.gameMode == null || !RightMenuGameModes.isAllowed(player.gameMode.getGameModeForPlayer())) {
            return;
        }
        ServerActionHandler handler = HANDLERS.get(actionId);
        if (handler != null) {
            handler.handle(player, slotIndex, amount);
        }
    }
}
