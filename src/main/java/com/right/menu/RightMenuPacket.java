package com.right.menu;

import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/**
 * 客户端 -> 服务端 通用菜单操作请求包：actionId + 目标槽位 + 参数 amount + 可选 CompoundTag extra。
 * 服务端按 actionId 路由到公开 API/内部注册的处理器（未知 id 忽略）。
 * extra 默认空；解码兼容不含 extra 的旧格式包。
 */
public class RightMenuPacket {

    private final ResourceLocation actionId;
    private final int slotIndex;
    private final int amount;
    private final CompoundTag extra;

    public RightMenuPacket(ResourceLocation actionId, int slotIndex, int amount) {
        this(actionId, slotIndex, amount, null);
    }

    public RightMenuPacket(ResourceLocation actionId, int slotIndex, int amount, CompoundTag extra) {
        this.actionId = actionId;
        this.slotIndex = slotIndex;
        this.amount = amount;
        this.extra = extra == null ? new CompoundTag() : extra;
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

    /** 可选附加数据，永不为 null（默认空 CompoundTag）。 */
    public CompoundTag getExtra() {
        return extra;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(actionId == null ? "" : actionId.toString());
        buf.writeInt(slotIndex);
        buf.writeInt(amount);
        if (!extra.isEmpty()) {
            buf.writeBoolean(true);
            buf.writeNbt(extra);
        } else {
            buf.writeBoolean(false);
        }
    }

    public static RightMenuPacket decode(FriendlyByteBuf buf) {
        String raw = buf.readUtf();
        ResourceLocation id = raw.isEmpty() ? null : ResourceLocation.tryParse(raw);
        int slotIndex = buf.readInt();
        int amount = buf.readInt();
        CompoundTag extra = new CompoundTag();
        // 兼容旧包：旧格式到这里已无可读字节
        if (buf.isReadable()) {
            boolean hasExtra = buf.readBoolean();
            if (hasExtra) {
                CompoundTag decoded = buf.readNbt();
                if (decoded != null) {
                    extra = decoded;
                }
            }
        }
        return new RightMenuPacket(id, slotIndex, amount, extra);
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
