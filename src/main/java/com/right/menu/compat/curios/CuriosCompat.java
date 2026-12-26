package com.right.menu.compat.curios;

import net.minecraftforge.fml.ModList;

/**
 * Curios 软依赖守卫：仅在检测到 Curios 已加载时才触发附属注册；
 * 主类与未装 Curios 时绝不加载任何 Curios 类，避免 NoClassDefFoundError 或专用服务端崩溃。
 */
public final class CuriosCompat {

    public static final String CURIOS_MOD_ID = "curios";

    private CuriosCompat() {
    }

    /** 运行时判断是否安装 Curios（ModList 在加载阶段即可用）。 */
    public static boolean isLoaded() {
        return ModList.get().isLoaded(CURIOS_MOD_ID);
    }

    /** 服务端（含集成服）注册 Curios 装备处理器；未装 Curios 静默跳过。 */
    public static void registerServer() {
        if (isLoaded()) {
            ServerCuriosActions.register();
        }
    }
}
