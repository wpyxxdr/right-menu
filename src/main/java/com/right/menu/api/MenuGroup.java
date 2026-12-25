package com.right.menu.api;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/**
 * 菜单功能组：同组内小分割线，跨组大分割线；group order 决定组间顺序，同 order 按 id 排序。
 * 内置功能统一在 {@link #CORE}；附属联动使用各自独立 group。
 *
 * <p>{@code alwaysLast} 为「始终排最后」标志：为 true 的组在排序时强制置于所有功能组最下方，
 * 不依赖 order 数值大小。当前仅「属性（查看 NBT）」组 {@link #ATTRIBUTES} 使用；
 * 第三方组必须使用 false（普通组），因此无论 order 数值多少都排在属性组上方。
 */
public record MenuGroup(ResourceLocation id, int order, boolean alwaysLast) {

    public static final MenuGroup CORE = new MenuGroup(new ResourceLocation(RightMenuApi.MOD_ID, "core"), 0);

    /** 属性（查看 NBT）：纯只读查询组，始终置底，且与上方所有组之间由一条大分割线隔开。 */
    public static final MenuGroup ATTRIBUTES =
            new MenuGroup(new ResourceLocation(RightMenuApi.MOD_ID, "attributes"), 0, true);

    public MenuGroup {
        Objects.requireNonNull(id, "id");
    }

    /** 便捷构造：普通组，默认 alwaysLast=false。 */
    public MenuGroup(ResourceLocation id, int order) {
        this(id, order, false);
    }

    public static MenuGroup of(String namespace, String path, int order) {
        return new MenuGroup(new ResourceLocation(namespace, path), order, false);
    }
}
