package com.right.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ToggleButton extends Button {

    public ToggleButton(int x, int y, int w, int h) {
        super(x, y, w, h, Component.empty(), b -> {
            if (RightMenuClientEvents.isMenuGameModeAllowed()) {
                ClientRightMenuState.toggle();
            }
        }, Button.DEFAULT_NARRATION);
    }

    @Override
    public void renderWidget(GuiGraphics g, int mx, int my, float partialTick) {
        // 创造/旁观模式不显示开关按钮（含界面打开期间通过命令切换模式的情况）
        if (!RightMenuClientEvents.isMenuGameModeAllowed()) {
            return;
        }
        boolean on = ClientRightMenuState.enabled;
        int x = getX();
        int y = getY();
        g.fill(x, y, x + width, y + height, on ? 0xFF8B0000 : 0xFF000000);
        MenuRenderer.drawBorder(g, x, y, width, height, 0xFF8B0000);
        String text = "右键菜单: " + (on ? "开" : "关");
        int tx = x + (width - Minecraft.getInstance().font.width(text)) / 2;
        int ty = y + (height - 8) / 2;
        g.drawString(Minecraft.getInstance().font, text, tx, ty, 0xFFFFFFFF);
    }
}
