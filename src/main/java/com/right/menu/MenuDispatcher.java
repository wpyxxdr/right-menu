package com.right.menu;

import com.right.menu.api.MenuActionContext;
import com.right.menu.api.RightMenuApi;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

/**
 * 菜单交互统一分发层：
 * <ul>
 *   <li>菜单打开时：点击菜单项、点击空白关闭不穿透、右键另一槽位切换菜单（主菜单不可拖动）；</li>
 *   <li>快捷键匹配与点击最终都走 {@link #trigger(MenuEntry)} -> MenuAction#trigger；</li>
 *   <li>所有客户端 -> 服务端菜单请求统一经 {@link #sendRequest} 发送通用 RightMenuPacket。</li>
 * </ul>
 */
@OnlyIn(Dist.CLIENT)
public final class MenuDispatcher {

    private MenuDispatcher() {
    }

    /** 菜单打开时的鼠标按下：处理菜单内点击或右键切换/空白关闭（主菜单不可拖动），事件由调用方取消。 */
    public static void handleMenuMousePressed(AbstractContainerScreen<?> inv, int mx, int my, int button) {
        if (inside(ClientRightMenuState.menuX, ClientRightMenuState.menuY,
                ClientRightMenuState.menuW, ClientRightMenuState.menuH, mx, my)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                int hit = hitTestMenu(mx, my);
                if (hit >= 0 && trigger(ClientRightMenuState.menuItems.get(hit))) {
                    ClientRightMenuState.reset();
                }
            }
            return;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            Slot slot = inv.getSlotUnderMouse();
            if (slot != null && slot.hasItem()) {
                ClientRightMenuState.openMenu(inv, slot, mx, my);
                return;
            }
        }
        ClientRightMenuState.reset();
    }

    /** 菜单项命中测试：直接复用每个菜单项的布局矩形（分割线/内边距空白不可命中）；未命中返回 -1。 */
    public static int hitTestMenu(int mx, int my) {
        if (!ClientRightMenuState.menuOpen) {
            return -1;
        }
        for (int i = 0; i < ClientRightMenuState.menuItems.size(); i++) {
            if (ClientRightMenuState.menuItems.get(i).contains(mx, my)) {
                return i;
            }
        }
        return -1;
    }

    /** 在当前显示的菜单项里找与本次按键匹配的项；未命中返回 null。 */
    public static MenuEntry matchShortcut(int keyCode, int scanCode) {
        for (MenuEntry entry : ClientRightMenuState.menuItems) {
            if (entry.matchesShortcut(keyCode, scanCode)) {
                return entry;
            }
        }
        return null;
    }

    /** 点击与快捷键统一触发入口：禁用项只弹提示框；可用项执行 MenuAction#trigger。 */
    public static boolean trigger(MenuEntry entry) {
        Slot slot = ClientRightMenuState.menuSlot;
        if (slot == null) {
            return true;
        }
        if (!entry.enabled()) {
            ClientRightMenuState.showToast();
            return true;
        }
        MenuActionContext ctx = MenuActionContext.of(ClientRightMenuState.activeScreen, slot);
        return entry.action().trigger(ctx);
    }

    /** 客户端 -> 服务端通用菜单请求唯一入口：action id + 目标槽位 + 参数 amount。 */
    public static void sendRequest(ResourceLocation actionId, int slotIndex, int amount) {
        RightMenuApi.sendRequest(actionId, slotIndex, amount);
    }

    public static boolean inside(int x, int y, int w, int h, int mx, int my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
