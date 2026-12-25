package com.right.menu;

import com.right.menu.api.MenuAction;
import com.right.menu.api.MenuActionContext;
import com.right.menu.api.MenuGroup;
import com.right.menu.logic.MenuOrdering;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 客户端菜单项注册表：内置功能与后续联动模块都通过 {@link #register(MenuAction)} 注册。
 * 重复 id 直接报错；菜单生成时统一收集、按 group/order 排序并过滤隐藏项。
 */
@OnlyIn(Dist.CLIENT)
public final class MenuActionRegistry {

    private static final Map<ResourceLocation, MenuAction> ACTIONS = new LinkedHashMap<>();

    // 排序第一优先：alwaysLast 组显式置底（Boolean false < true，普通组在前），
    // 不依赖 order 数值，确保以后新增任何扩展组都排在属性组上方。
    private static final Comparator<MenuAction> ORDER = (a, b) -> MenuOrdering.compare(sortKey(a), sortKey(b));

    private static MenuOrdering.SortKey sortKey(MenuAction action) {
        MenuGroup group = action.group();
        return new MenuOrdering.SortKey(group.alwaysLast(), group.order(), group.id().toString(),
                action.order(), action.id().toString());
    }

    static {
        BuiltinMenuActions.registerAll();
    }

    private MenuActionRegistry() {
    }

    public static MenuAction register(MenuAction action) {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(action.id(), "action.id");
        Objects.requireNonNull(action.group(), "action.group");
        MenuGroupRegistry.register(action.group());
        MenuAction previous = ACTIONS.putIfAbsent(action.id(), action);
        if (previous != null) {
            throw new IllegalArgumentException("Duplicate menu action id: " + action.id());
        }
        return action;
    }

    public static Collection<MenuAction> getAll() {
        return Collections.unmodifiableCollection(ACTIONS.values());
    }

    public static MenuAction get(ResourceLocation id) {
        return id == null ? null : ACTIONS.get(id);
    }

    /**
     * 收集当前可见菜单项：按 group/order 排序；isAvailable=false 隐藏；
     * isEnabled=false 且非使用/消耗类隐藏；使用/消耗类禁用项保留深灰显示。
     */
    public static List<MenuEntry> buildEntries(AbstractContainerScreen<?> screen, Slot slot) {
        MenuActionContext ctx = MenuActionContext.of(screen, slot);
        List<MenuAction> sorted = new ArrayList<>(ACTIONS.values());
        sorted.sort(ORDER);

        List<MenuEntry> entries = new ArrayList<>();
        for (MenuAction action : sorted) {
            if (!action.isAvailable(ctx)) {
                continue;
            }
            boolean enabled = action.isEnabled(ctx);
            if (!enabled && !action.isUseAction()) {
                continue;
            }
            Component label = action.displayName(ctx);
            entries.add(new MenuEntry(action, label, enabled));
        }
        return entries;
    }
}
