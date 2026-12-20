package com.right.menu.mixin;

import com.right.menu.ServerRightMenuActions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 使用期间锁定“原始槽位”（服务端兜底，不依赖客户端）。
 *
 * <p>注入 {@link AbstractContainerMenu#clicked(int, int, ClickType, Player)}，
 * 这是服务端处理容器点击的唯一入口（ServerGamePacketListenerImpl.handleContainerClick
 * 调用 {@code menu.clicked(...)}）。当服务端 activeUseMap 存在、且本次点击会向正在使用的
 * 原始槽位放入物品时，取消整次点击：
 * <ul>
 *   <li>{@code slotNum == lockedSlot}：手动放入(PICKUP)、数字键交换(SWAP)、拖拽经过(QUICK_CRAFT)、
 *       丢弃(THROW)、创造复制(CLONE)、双击收集(PICKUP_ALL) 等任何直接落在锁定槽位的点击；</li>
 *   <li>{@code clickType == QUICK_MOVE}：Shift 点击/快捷移动可能路由到锁定槽位，使用期间一律拒绝
 *       （简单且安全，避免逐菜单预测 quickMoveStack 目标）。</li>
 * </ul>
 *
 * <p>取消后 handleContainerClick 仍会 {@code broadcastChanges()}：它先把包里的 changedSlots 写回
 * remoteSlots，再广播权威状态，因此客户端预测会被自动回滚，不吞物品、不复制、不丢物品。
 * 使用完成/取消/登出会移除 activeUseMap 条目，锁定随之解除，不会永久卡槽。
 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenuMixin {

    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void rightMenu$blockLockedSlot(int slotNum, int buttonNum, ClickType clickType, Player player, CallbackInfo ci) {
        // 仅服务端兜底（ServerPlayer 只在服务端存在；客户端预测走 LocalPlayer，不拦截）。
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        int lockedSlot = ServerRightMenuActions.getLockedSlot(serverPlayer);
        if (lockedSlot < 0) {
            return;
        }
        if (slotNum == lockedSlot || clickType == ClickType.QUICK_MOVE) {
            ci.cancel();
        }
    }
}
