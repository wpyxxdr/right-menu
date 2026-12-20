package com.right.menu;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 得意黑（Smiley Sans Oblique）本地字体工具：仅对指定 UI 文本应用 {@code right_menu:smileysans}，
 * 不做全局字体替换。所有需要该字体的文本都经 {@link #smileySans(String)} 包装为带字体样式的
 * {@link Component}，再以 {@code Font.width(Component)} 测量、{@code GuiGraphics.drawString(Font, Component, ...)}
 * 绘制，避免用无样式 String 宽度测量导致单行溢出或窗口宽度算错。
 */
@OnlyIn(Dist.CLIENT)
public final class RightMenuFonts {

    public static final ResourceLocation SMILEY_SANS = new ResourceLocation(RightMenuMod.MOD_ID, "smileysans");
    public static final Style SMILEY_SANS_STYLE = Style.EMPTY.withFont(SMILEY_SANS);

    private RightMenuFonts() {
    }

    /** 用 smileysans 字体样式包装纯文本。 */
    public static Component smileySans(String text) {
        return Component.literal(text).withStyle(SMILEY_SANS_STYLE);
    }
}
