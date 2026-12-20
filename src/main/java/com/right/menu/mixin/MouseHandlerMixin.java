package com.right.menu.mixin;

import com.right.menu.CursorPreserver;
import net.minecraft.client.MouseHandler;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 原版 grabMouse / releaseMouse 会把光标重置到屏幕中央（内部 grabOrReleaseMouse →
 * glfwSetCursorPos(center)）。在「打开工作站」期间（CursorPreserver 处于保持状态），
 * 居中后立即把光标恢复到打开前的位置。
 *
 * <p>覆盖「首次打开」「已打开时再次打开/切换」（该路径会经 clientSideCloseContainer →
 * setScreen(null) 触发 grabMouse）「关闭后重开」等所有情况；仅保持期间生效，不影响
 * 物品栏/聊天/暂停/游戏内鼠标抓取释放，也不每 tick 强制复位。
 */
@OnlyIn(Dist.CLIENT)
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    @Inject(method = "grabMouse", at = @At("TAIL"))
    private void rightMenu$restoreCursorAfterGrab(CallbackInfo ci) {
        CursorPreserver.restoreIfActive();
    }

    @Inject(method = "releaseMouse", at = @At("TAIL"))
    private void rightMenu$restoreCursorAfterRelease(CallbackInfo ci) {
        CursorPreserver.restoreIfActive();
    }
}
