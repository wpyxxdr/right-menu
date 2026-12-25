package com.right.menu.api;

import com.right.menu.MenuActionRegistry;
import com.right.menu.MenuGroupRegistry;
import com.right.menu.NetworkHandler;
import com.right.menu.RightMenuPacket;
import com.right.menu.ServerActionRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLEnvironment;

/**
 * 右键菜单公开 API 唯一入口：其他模组只依赖 {@code com.right.menu.api} 包即可主动兼容。
 *
 * <ul>
 *   <li>{@link #registerMenuGroup(MenuGroup)}：注册功能组（可重复同定义幂等，同 id 不同定义报错）；</li>
 *   <li>{@link #registerMenuAction(MenuAction)}：客户端注册菜单项（重复 id 报错）；</li>
 *   <li>{@link #registerServerAction(ResourceLocation, ServerActionHandler)}：服务端注册动作处理器；</li>
 *   <li>{@link #sendRequest}：客户端触发需服务端权威执行的动作，发送通用请求包；</li>
 *   <li>{@link #API_VERSION}：当前公开 API 版本，接入方可按需校验。</li>
 * </ul>
 */
public final class RightMenuApi {

    /** 公开 API 版本号；不兼容变更时递增。 */
    public static final int API_VERSION = 1;

    /** 本模组 id（供 API 常量使用，避免外部依赖内部实现类）。 */
    public static final String MOD_ID = "right_menu";

    private RightMenuApi() {
    }

    /**
     * 注册菜单功能组。第三方组应使用自己的命名空间并保持 alwaysLast=false，
     * 从而始终排在强制置底的属性组（{@link MenuGroup#ATTRIBUTES}）上方。
     */
    public static MenuGroup registerMenuGroup(MenuGroup group) {
        return MenuGroupRegistry.register(group);
    }

    /**
     * 客户端注册菜单项（仅客户端调用；重复 id 抛 IllegalArgumentException）。
     * 未显式注册过的 group 会随之自动登记。
     */
    public static MenuAction registerMenuAction(MenuAction action) {
        return MenuActionRegistry.register(action);
    }

    /**
     * 服务端注册动作处理器（双端安全；重复 id 抛 IllegalArgumentException）。
     * 仅涉及服务端物品/状态变更的动作需要注册；纯客户端只读动作不需要。
     */
    public static void registerServerAction(ResourceLocation actionId, ServerActionHandler handler) {
        ServerActionRegistry.register(actionId, handler);
    }

    /**
     * 客户端发送菜单动作请求到服务端（默认无附加数据）。仅客户端有效；服务端调用为空操作。
     */
    public static void sendRequest(ResourceLocation actionId, int slotIndex, int amount) {
        sendRequest(actionId, slotIndex, amount, null);
    }

    /**
     * 客户端发送菜单动作请求到服务端，附带可选 CompoundTag 数据（null 视为空）。
     * 仅客户端有效；服务端调用为空操作。
     */
    public static void sendRequest(ResourceLocation actionId, int slotIndex, int amount, CompoundTag extra) {
        if (FMLEnvironment.dist.isClient()) {
            NetworkHandler.sendToServer(new RightMenuPacket(actionId, slotIndex, amount, extra));
        }
    }
}
