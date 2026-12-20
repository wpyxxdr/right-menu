package com.right.menu.mixin;

import com.mojang.logging.LogUtils;
import com.right.menu.MenuRenderer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 渲染层级修复（Forge 1.20.1 / Mojang 映射）。
 *
 * 根因：InventoryScreen.render 中的人物模型在 GUI 正交投影下写入深度缓冲
 * （renderEntityInInventory 使用 pose.translate(...,50) 绘制，物品在 Z=150，
 * 拖拽物品在 Z=232）。GuiGraphics.fill 使用 RenderType.gui()（LEQUAL 深度测试），
 * 若菜单仍画在默认 Z=0，会因深度更远被人物/物品/耐久条拒绝绘制。
 *
 * 修复：
 * 在 render 的 TAIL（背景、槽位、物品、人物模型、原版 Tooltip 全部画完后）
 * 先 disableDepthTest，再 pose.pushPose + translate(0,0,MENU_Z_OFFSET=500) 抬高 Z 层，
 * 使菜单/子窗口/进度条/提示框在 LEQUAL 深度下通过，绘制后恢复状态。
 * Z 平移只影响深度，不改变 X/Y，命中检测坐标不变。
 * 注意 MENU_Z_OFFSET 必须 &gt;400：原版物品 Tooltip（含 Curios 覆盖的 renderTooltip）
 * 固定画在 Z=400，取 500 才能确保菜单深度更近、拒绝其后绘制的 Tooltip。
 * （原版 Tooltip 抑制见 AbstractContainerScreenMixin 与 RightMenuClientEvents.onRenderTooltip。）
 */
@OnlyIn(Dist.CLIENT)
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean renderTailHitLogged = false;

    @Inject(method = "render", at = @At("TAIL"))
    private void rightMenu$renderOverlay(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (!renderTailHitLogged) {
            renderTailHitLogged = true;
            LOGGER.debug("right_menu render TAIL hit");
        }
        InventoryScreen screen = (InventoryScreen) (Object) this;
        MenuRenderer.renderOverlay(guiGraphics, screen, mouseX, mouseY);
    }
}
