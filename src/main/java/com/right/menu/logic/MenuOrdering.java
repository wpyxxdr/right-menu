package com.right.menu.logic;

/**
 * 菜单项排序纯逻辑（不依赖 Minecraft 类型，可独立单测）。
 * 排序优先级：alwaysLast（false 在前）→ group.order → group.id → action.order → action.id。
 */
public final class MenuOrdering {

    private MenuOrdering() {
    }

    public record SortKey(boolean alwaysLast, int groupOrder, String groupId, int actionOrder, String actionId) {
    }

    public static int compare(SortKey a, SortKey b) {
        int result = Boolean.compare(a.alwaysLast(), b.alwaysLast());
        if (result != 0) {
            return result;
        }
        result = Integer.compare(a.groupOrder(), b.groupOrder());
        if (result != 0) {
            return result;
        }
        result = a.groupId().compareTo(b.groupId());
        if (result != 0) {
            return result;
        }
        result = Integer.compare(a.actionOrder(), b.actionOrder());
        if (result != 0) {
            return result;
        }
        return a.actionId().compareTo(b.actionId());
    }
}
