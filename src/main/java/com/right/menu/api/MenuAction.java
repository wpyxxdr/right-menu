package com.right.menu.api;

import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * 公开右键菜单项契约（仅客户端：菜单生成、渲染、命中、触发都在客户端）。
 *
 * <p>外部模组通过 {@link RightMenuApi#registerMenuAction(MenuAction)} 注册本项；
 * 需要服务端执行的项在 trigger 内调用 {@link RightMenuApi#sendRequest} 发送通用请求，
 * 并在服务端用 {@link RightMenuApi#registerServerAction} 注册同 id 的 {@link ServerActionHandler}。
 * 纯客户端只读项（如本地窗口、查询）直接在本接口 trigger 内完成，不发包也不注册服务端处理器。
 */
@OnlyIn(Dist.CLIENT)
public interface MenuAction {

    /** 唯一 id（同时作为网络包 action id 与注册去重键，必须使用自己的模组命名空间）。 */
    ResourceLocation id();

    /** 所属功能组：同组内小分割线，跨组大分割线；不同模组应使用自己的 group。 */
    MenuGroup group();

    /** 同组内排序权重（升序，越小越靠前）。 */
    default int order() {
        return 0;
    }

    /** 显示名称（Component，可动态生成）；必须保持单行纯文本。 */
    Component displayName(MenuActionContext ctx);

    /** 快捷键（可选，null 表示无快捷键）；新增附属功能应返回 null，不加默认快捷键。 */
    default KeyMapping shortcut() {
        return null;
    }

    /** 是否显示：返回 false 的项不会进入菜单。 */
    default boolean isAvailable(MenuActionContext ctx) {
        return true;
    }

    /** 是否可用：不可用且非使用/消耗类（isUseAction=false）默认隐藏；使用/消耗类保留深灰显示。 */
    default boolean isEnabled(MenuActionContext ctx) {
        return true;
    }

    /**
     * 是否属于“使用/消耗类”操作：使用中不可中断；被禁用的此类项保留深灰显示，
     * 点击/快捷键只弹提示框。
     */
    default boolean isUseAction() {
        return false;
    }

    /**
     * 点击菜单项与按快捷键统一调用的触发回调。
     *
     * @return true 关闭主菜单；false 保留主菜单（例如打开本地窗口或仍处于交互流程）
     */
    boolean trigger(MenuActionContext ctx);
}
