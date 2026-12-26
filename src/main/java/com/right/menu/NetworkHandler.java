package com.right.menu;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public class NetworkHandler {

    private static final String PROTOCOL_VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(RightMenuMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    public static void init() {
        CHANNEL.messageBuilder(RightMenuPacket.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RightMenuPacket::encode)
                .decoder(RightMenuPacket::decode)
                .consumerMainThread(RightMenuPacket::handle)
                .add();
        CHANNEL.messageBuilder(RightMenuToastPacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RightMenuToastPacket::encode)
                .decoder(RightMenuToastPacket::decode)
                .consumerMainThread(RightMenuToastPacket::handle)
                .add();
    }

    public static void sendToServer(RightMenuPacket packet) {
        CHANNEL.sendToServer(packet);
    }

    /** 服务端权威拒绝时向本人发送提示框文字，避免静默失败。 */
    public static void sendToast(ServerPlayer player, String message) {
        if (player != null && message != null && !message.isEmpty()) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RightMenuToastPacket(message));
        }
    }
}
