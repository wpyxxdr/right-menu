package com.right.menu;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** 客户端提示包处理隔离类：专用服务端永不加载。 */
@OnlyIn(Dist.CLIENT)
final class ClientToastHandler {

    private ClientToastHandler() {
    }

    static void show(String message) {
        ClientRightMenuState.showToast(message);
    }
}
