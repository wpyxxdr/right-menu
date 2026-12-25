package com.right.menu;

import com.right.menu.logic.GameModeRules;
import net.minecraft.world.level.GameType;

/**
 * 右键菜单允许的游戏模式（双端共用，公共/服务端安全）。
 * 仅生存（SURVIVAL）与冒险（ADVENTURE）允许；创造（CREATIVE）与旁观（SPECTATOR）完全禁用。
 */
public final class RightMenuGameModes {

    private RightMenuGameModes() {
    }

    public static boolean isAllowed(GameType type) {
        return GameModeRules.isAllowed(type == null ? null : type.name());
    }
}
