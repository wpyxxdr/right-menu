package com.right.menu.mixin;

import com.right.menu.ClientRightMenuState;
import com.right.menu.CuriosScreenCompat;
import com.right.menu.MenuRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 在菜单/子窗口打开期间跳过原版槽位悬停 Tooltip。
 *
 * renderTooltip 声明在 AbstractContainerScreen（而非 InventoryScreen），
 * 因此单独用该 Mixin 注入，避免 Mixin 注解处理器因继承方法无法确定描述符。
 * 只有 right_menu 的菜单/子窗口状态打开时才取消（这些状态仅在容器界面被置位）。
 *
 * 该 HEAD 取消只覆盖「调用 super.renderTooltip」的屏幕；CuriosScreen/CuriosScreenV2
 * 覆盖了 renderTooltip 且不调用 super，其 Tooltip 由 RightMenuClientEvents 里的
 * RenderTooltipEvent.Pre 统一抑制（见 onRenderTooltip），本 Mixin 无需写死 Curios 类名。
 */
@OnlyIn(Dist.CLIENT)
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {

    @Inject(method = "renderTooltip", at = @At("HEAD"), cancellable = true)
    private void rightMenu$suppressTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (ClientRightMenuState.menuOpen || ClientRightMenuState.subWindow != null) {
            ci.cancel();
        }
    }

    /**
     * 拆分/丢弃确认按钮点击后，服务端把结果写入 carried（菜单悬停物品）。
     * 若把这次点击的“释放”交给原版处理，AbstractContainerScreen.mouseReleased
     * 在 carried 非空时会再次调用 slotClicked 把物品放回/丢出。
     * 注意：原版(Forge 补丁后)的 mouseReleased 丢弃了 super.mouseReleased 的返回值，
     * 因此只取消 MouseButtonReleased.Pre 事件无法阻止 slot 逻辑，必须直接取消整个方法。
     */
    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void rightMenu$suppressReleaseAfterConfirm(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (ClientRightMenuState.suppressNextRelease) {
            ClientRightMenuState.suppressNextRelease = false;
            cir.setReturnValue(false);
        }
    }

    /**
     * 非 InventoryScreen 容器（工作站/创造物品栏/箱子等）的渲染置顶。
     * 这些屏幕的 render 最终都会调用 AbstractContainerScreen.render（经 super.render），
     * 故在此 TAIL 抬 Z 绘制菜单/子窗口；部分子类会在 super.render 之后自己再调用
     * renderTooltip（原版 Tooltip 画在 Z=400），MENU_Z_OFFSET=500 保证菜单深度更近，
     * 拒绝其后绘制的 Tooltip（抑制逻辑见 RightMenuClientEvents.onRenderTooltip）。
     * InventoryScreen 覆盖了 render 且要画人物模型，仍由 InventoryScreenMixin 在其
     * render TAIL 处理，这里跳过以免重复绘制。
     * Curios 饰品栏（CuriosScreen/CuriosScreenV2）在 super.render 之后手动绘制可见性按钮
     * （RenderButton#renderButtonOverlay，且 disableDepthTest），本 TAIL 仍早于它会被盖住，
     * 故对 Curios 屏幕跳过，改由 RightMenuClientEvents 的 ScreenEvent.Render.Post 在其
     * 最终绘制阶段之后绘制（软依赖字符串探测，未装 Curios 不加载 Curios 类）。
     */
    @Inject(method = "render", at = @At("TAIL"))
    private void rightMenu$renderOverlay(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if ((Object) this instanceof InventoryScreen) {
            return;
        }
        AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) (Object) this;
        if (CuriosScreenCompat.isCuriosScreen(screen)) {
            return;
        }
        MenuRenderer.renderOverlay(guiGraphics, screen, mouseX, mouseY);
    }
}
