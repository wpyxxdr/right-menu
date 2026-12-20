package com.right.menu;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;

/**
 * 工作站打开期间的光标保持。
 *
 * <p>在「打开」动作触发时记录光标窗口像素坐标，由 MouseHandlerMixin 在原版把光标重置到
 * 屏幕中央的调用（{@code grabMouse}/{@code releaseMouse}，内部走 grabOrReleaseMouse →
 * glfwSetCursorPos(center)）之后恢复，最后在新界面初始化完成（Init.Post）时结束。
 *
 * <p>只在「打开」动作到新工作站界面初始化完成之间生效：记录/恢复均用窗口像素坐标
 * （glfwGetCursorPos / glfwSetCursorPos），不做 GUI 缩放换算；不在每 tick 强制复位，
 * 不锁死鼠标，也不影响物品栏/聊天/暂停/游戏内鼠标抓取释放。
 */
@OnlyIn(Dist.CLIENT)
public final class CursorPreserver {

    private static boolean active = false;
    private static double x;
    private static double y;

    private CursorPreserver() {
    }

    /** 记录当前光标位置（窗口像素坐标）并开始保持。 */
    public static void capture() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) {
            return;
        }
        long window = mc.getWindow().getWindow();
        if (window == 0L) {
            return;
        }
        var xb = BufferUtils.createDoubleBuffer(1);
        var yb = BufferUtils.createDoubleBuffer(1);
        GLFW.glfwGetCursorPos(window, xb, yb);
        x = xb.get(0);
        y = yb.get(0);
        active = true;
    }

    /** 若处于保持状态，把光标恢复到记录的位置（供 MouseHandlerMixin 在居中后调用）。 */
    public static void restoreIfActive() {
        if (!active) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) {
            return;
        }
        long window = mc.getWindow().getWindow();
        if (window != 0L) {
            GLFW.glfwSetCursorPos(window, x, y);
        }
    }

    /** 结束保持（新工作站界面初始化完成后调用）。 */
    public static void end() {
        active = false;
    }
}
