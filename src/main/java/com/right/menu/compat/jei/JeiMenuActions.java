package com.right.menu.compat.jei;

import com.right.menu.RightMenuKeyMappings;
import com.right.menu.RightMenuMod;
import com.right.menu.api.MenuAction;
import com.right.menu.api.MenuActionContext;
import com.right.menu.api.MenuGroup;
import com.right.menu.api.RightMenuApi;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

/**
 * JEI 只读查询菜单项注册：独立 MenuGroup（right_menu:jei，order=100）排在 CORE 之后，
 * 仅使用扩展快捷键机制与纯本地触发，不发包、不触碰服务端逻辑。
 */
@OnlyIn(Dist.CLIENT)
public final class JeiMenuActions {

    private static final String SHOW_RECIPES = "查看配方";
    private static final String SHOW_USES = "查看用途";
    private static final String SET_BOOKMARK = "收藏";
    private static final String UNSET_BOOKMARK = "取消收藏";
    private static final String KEY_SHOW_RECIPES = "key.right_menu.jei.show_recipes";
    private static final String KEY_SHOW_USES = "key.right_menu.jei.show_uses";
    private static final MenuGroup JEI_GROUP = MenuGroup.of(RightMenuMod.MOD_ID, "jei", 100);

    private static KeyMapping showRecipesKey;
    private static KeyMapping showUsesKey;
    private static boolean registered = false;

    private JeiMenuActions() {
    }

    /** 由 @JeiPlugin 构造阶段调用：先登记可改键的扩展快捷键，再注册两个只读查询项。 */
    public static void registerAll() {
        if (registered) {
            return;
        }
        registered = true;
        showRecipesKey = RightMenuKeyMappings.registerExtraMapping(KEY_SHOW_RECIPES, GLFW.GLFW_KEY_U);
        showUsesKey = RightMenuKeyMappings.registerExtraMapping(KEY_SHOW_USES, GLFW.GLFW_KEY_T);
        RightMenuApi.registerMenuGroup(JEI_GROUP);
        RightMenuApi.registerMenuAction(new ShowRecipesAction());
        RightMenuApi.registerMenuAction(new ShowUsesAction());
        RightMenuApi.registerMenuAction(new ToggleBookmarkAction());
    }

    /** 标签「功能名（当前绑定键）」，改键后动态更新。 */
    private static Component shortcutLabel(String name, KeyMapping mapping) {
        return Component.literal(name + "（" + RightMenuKeyMappings.getBoundKeyName(mapping).getString() + "）");
    }

    private abstract static class BaseAction implements MenuAction {
        private final ResourceLocation id;
        private final int order;

        BaseAction(ResourceLocation id, int order) {
            this.id = id;
            this.order = order;
        }

        @Override
        public ResourceLocation id() {
            return id;
        }

        @Override
        public MenuGroup group() {
            return JEI_GROUP;
        }

        @Override
        public int order() {
            return order;
        }
    }

    private static final class ShowRecipesAction extends BaseAction {
        ShowRecipesAction() {
            super(new ResourceLocation(RightMenuMod.MOD_ID, "jei_show_recipes"), 10);
        }

        @Override
        public KeyMapping shortcut() {
            return showRecipesKey;
        }

        @Override
        public Component displayName(MenuActionContext ctx) {
            return shortcutLabel(SHOW_RECIPES, showRecipesKey);
        }

        @Override
        public boolean isAvailable(MenuActionContext ctx) {
            return JeiCompat.hasRecipes(ctx.stack());
        }

        @Override
        public boolean trigger(MenuActionContext ctx) {
            return JeiCompat.showRecipes(ctx.stack());
        }
    }

    private static final class ShowUsesAction extends BaseAction {
        ShowUsesAction() {
            super(new ResourceLocation(RightMenuMod.MOD_ID, "jei_show_uses"), 20);
        }

        @Override
        public KeyMapping shortcut() {
            return showUsesKey;
        }

        @Override
        public Component displayName(MenuActionContext ctx) {
            return shortcutLabel(SHOW_USES, showUsesKey);
        }

        @Override
        public boolean isAvailable(MenuActionContext ctx) {
            return JeiCompat.hasUses(ctx.stack());
        }

        @Override
        public boolean trigger(MenuActionContext ctx) {
            return JeiCompat.showUses(ctx.stack());
        }
    }

    /** JEI 书签切换：纯功能名、无快捷键；未收藏显示「收藏」，已收藏显示「取消收藏」。 */
    private static final class ToggleBookmarkAction extends BaseAction {
        ToggleBookmarkAction() {
            super(new ResourceLocation(RightMenuMod.MOD_ID, "jei_toggle_bookmark"), 30);
        }

        @Override
        public Component displayName(MenuActionContext ctx) {
            return Component.literal(JeiCompat.isBookmarked(ctx.stack()) ? UNSET_BOOKMARK : SET_BOOKMARK);
        }

        @Override
        public boolean isAvailable(MenuActionContext ctx) {
            return JeiCompat.isBookmarkable(ctx.stack());
        }

        @Override
        public boolean trigger(MenuActionContext ctx) {
            return JeiCompat.toggleBookmark(ctx.stack());
        }
    }
}
