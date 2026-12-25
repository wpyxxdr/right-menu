package com.right.menu.logic;

/**
 * 游戏模式规则（纯逻辑，不依赖 Minecraft 类型，可独立单测）。
 * 仅生存（SURVIVAL）与冒险（ADVENTURE）允许；创造（CREATIVE）与旁观（SPECTATOR）禁用。
 */
public final class GameModeRules {

    private GameModeRules() {
    }

    public static boolean isAllowed(String gameTypeName) {
        return "SURVIVAL".equals(gameTypeName) || "ADVENTURE".equals(gameTypeName);
    }
}
