package com.right.menu;

import com.right.menu.api.MenuGroup;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/**
 * 菜单功能组注册表（通用/服务端安全）：记录每个 group id 的唯一定义。
 * 相同定义的重复注册幂等；同 id 不同定义直接报错，避免排序歧义。
 */
public final class MenuGroupRegistry {

    private static final Map<ResourceLocation, MenuGroup> GROUPS = new ConcurrentHashMap<>();

    private MenuGroupRegistry() {
    }

    public static MenuGroup register(MenuGroup group) {
        Objects.requireNonNull(group, "group");
        Objects.requireNonNull(group.id(), "group.id");
        MenuGroup previous = GROUPS.putIfAbsent(group.id(), group);
        if (previous != null && !previous.equals(group)) {
            throw new IllegalArgumentException("Conflicting menu group id: " + group.id());
        }
        return previous != null ? previous : group;
    }

    public static MenuGroup get(ResourceLocation id) {
        return id == null ? null : GROUPS.get(id);
    }

    public static Collection<MenuGroup> getAll() {
        return Collections.unmodifiableCollection(GROUPS.values());
    }
}
