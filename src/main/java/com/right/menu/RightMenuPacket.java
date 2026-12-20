package com.right.menu;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * 客户端 -> 服务端 通用菜单操作请求包：actionId + 目标槽位 + 参数 amount。
 * 服务端按 actionId 路由到 {@link ServerActionRegistry} 注册的处理器（未知 id 忽略）。
 */
public class RightMenuPacket {

    private final ResourceLocation actionId;
    private final int slotIndex;
    private final int amount;

    public RightMenuPacket(ResourceLocation actionId, int slotIndex, int amount) {
        this.actionId = actionId;
        this.slotIndex = slotIndex;
        this.amount = amount;
    }

    public ResourceLocation getActionId() {
        return actionId;
    }

    public int getSlotIndex() {
        return slotIndex;
    }

    public int getAmount() {
        return amount;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(actionId == null ? "" : actionId.toString());
        buf.writeInt(slotIndex);
        buf.writeInt(amount);
    }

    public static RightMenuPacket decode(FriendlyByteBuf buf) {
        String raw = buf.readUtf();
        ResourceLocation id = raw.isEmpty() ? null : ResourceLocation.tryParse(raw);
        return new RightMenuPacket(id, buf.readInt(), buf.readInt());
    }

    public void handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ServerPlayer player = ctx.getSender();
        if (player != null) {
            ServerRightMenuActions.handle(player, this);
        }
        ctx.setPacketHandled(true);
    }
}
