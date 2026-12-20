package com.right.menu;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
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
    }

    public static void sendToServer(RightMenuPacket packet) {
        CHANNEL.sendToServer(packet);
    }
}
