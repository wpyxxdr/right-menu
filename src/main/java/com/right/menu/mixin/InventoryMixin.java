package com.right.menu.mixin;

import com.right.menu.ServerRightMenuActions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 使用期间锁定槽位不能接收拾取 / Inventory.add 进来的物品（服务端兜底）。
 *
 * <p>Inventory.add(ItemStack) 的“找空槽”最终都落到 getFreeSlot()：损坏物品直接走它，
 * 可堆叠物品走 addResource → getSlotWithRemainingSpace(合并) → getFreeSlot()。
 * ItemEntity.playerTouch 拾取也走 {@code player.getInventory().add(itemstack)}。
 * 这里在服务端把锁定槽位从 getFreeSlot 的候选里剔除：
 * <ul>
 *   <li>还有其他空槽 → 物品落到下一个空槽；</li>
 *   <li>只剩锁定槽可放 → 返回 -1，add 返回 false，拾取方把物品留在地面/原实体，不吞不复制不销毁。</li>
 * </ul>
 * 使用完成/取消/登出移除 activeUseMap 条目后，getLockedInventoryIndex 返回 -1，恢复正常拾取。
 */
@Mixin(Inventory.class)
public abstract class InventoryMixin {

    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void rightMenu$skipLockedSlot(CallbackInfoReturnable<Integer> cir) {
        Inventory inv = (Inventory) (Object) this;
        Player player = inv.player;
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        int locked = ServerRightMenuActions.getLockedInventoryIndex(serverPlayer);
        if (locked < 0 || locked >= inv.items.size()) {
            return;
        }
        for (int i = 0; i < inv.items.size(); i++) {
            if (i != locked && inv.items.get(i).isEmpty()) {
                cir.setReturnValue(i);
                return;
            }
        }
        cir.setReturnValue(-1);
    }
}
