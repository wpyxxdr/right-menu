package com.right.menu.compat.curios;

import net.minecraft.world.item.Item;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/**
 * 开发环境专用 Curios 测试饰品：实现 ICurioItem，由 Curios 自动附加 ICurio 能力；
 * 槽位类型由 data/curios/tags/items/ring.json 的 curios:ring 标签指定。
 * 该类仅在开发环境且 Curios 已加载时注册的物品中被引用。
 */
public class DevCurioRingItem extends Item implements ICurioItem {

    public DevCurioRingItem(Properties properties) {
        super(properties);
    }
}
