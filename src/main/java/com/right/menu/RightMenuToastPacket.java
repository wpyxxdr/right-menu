package com.right.menu;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/**
 * 服务端 -> 客户端：规则拒绝提示包（例如 Curios canEquip/canUnequip、原版绑定诅咒拒绝）。
 * 仅携带提示文字，客户端沿用现有居中半透明提示框（showToast）短暂淡出；不改变菜单样式。
 */
public class RightMenuToastPacket {

    private static final int MAX_LEN = 128;
    private final String message;

    public RightMenuToastPacket(String message) {
        this.message = message == null ? "" : message;
    }

    public String getMessage() {
        return message;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(message, MAX_LEN);
    }

    public static RightMenuToastPacket decode(FriendlyByteBuf buf) {
        return new RightMenuToastPacket(buf.readUtf(MAX_LEN));
    }

    public void handle(Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        String text = this.message;
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientToastHandler.show(text));
        ctx.setPacketHandled(true);
    }
}
