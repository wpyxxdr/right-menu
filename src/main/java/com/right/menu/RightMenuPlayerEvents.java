package com.right.menu;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * 服务端玩家事件（仅用通用/服务端类，专用服务端可安全加载）。
 */
public final class RightMenuPlayerEvents {

    /** 作者主页（仅作为“作者”二字的点击事件值，不显示在聊天文本中）。 */
    private static final String AUTHOR_URL = "https://space.bilibili.com/503831146";

    private RightMenuPlayerEvents() {
    }

    /**
     * 进入世界欢迎信息：前半段与“<----”为默认颜色且不可点击，
     * 仅“作者”二字为蓝色并带 OPEN_URL 点击事件。
     */
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Component author = Component.literal("作者").withStyle(style -> style
                .withColor(ChatFormatting.BLUE)
                .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, AUTHOR_URL)));
        Component message = Component.literal("欢迎使用右键菜单，这里是")
                .append(author)
                .append(Component.literal("<----"));
        player.sendSystemMessage(message);
    }
}
