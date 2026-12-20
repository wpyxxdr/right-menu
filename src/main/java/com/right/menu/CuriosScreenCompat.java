package com.right.menu;

import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Curios 饰品栏屏幕的软依赖探测（纯字符串类名比较，不加载任何 Curios 类）。
 *
 * <p>Curios 5.x 用两个独立 Screen（{@code CuriosScreen} / {@code CuriosScreenV2}，均继承
 * {@code EffectRenderingInventoryScreen}）替换打开饰品栏。它们在 {@code super.render} 之后
 * 手动遍历 renderables 调用 {@code RenderButton#renderButtonOverlay} 绘制「切换饰品可见性」
 * 按钮（且该绘制会 disableDepthTest），因此绘制晚于 {@code AbstractContainerScreen.render}
 * 的 TAIL 注入。此处仅通过运行时类名判断是否属于这两个屏幕，供渲染阶段隔离使用；
 * 未装 Curios 时字符串必然不匹配，绝不触发类加载，无 NoClassDefFoundError 风险。
 */
@OnlyIn(Dist.CLIENT)
public final class CuriosScreenCompat {

    /** CuriosScreen 与 CuriosScreenV2 共享的类名前缀（含包名）。 */
    private static final String CURIOS_SCREEN_PREFIX = "top.theillusivec4.curios.client.gui.CuriosScreen";

    private CuriosScreenCompat() {
    }

    /** 该屏幕是否为 Curios 饰品栏屏幕（CuriosScreen / CuriosScreenV2 及其子类）。 */
    public static boolean isCuriosScreen(Screen screen) {
        if (screen == null) {
            return false;
        }
        return screen.getClass().getName().startsWith(CURIOS_SCREEN_PREFIX);
    }
}
