package com.right.menu;

import net.minecraft.server.level.ServerPlayer;

/**
 * 服务端菜单动作处理器。处理器必须自行做权威校验（槽位、物品、数量、使用状态等）。
 */
@FunctionalInterface
public interface ServerActionHandler {

    void handle(ServerPlayer player, int slotIndex, int amount);
}
