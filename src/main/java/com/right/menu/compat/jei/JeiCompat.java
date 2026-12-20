package com.right.menu.compat.jei;

import com.right.menu.ClientRightMenuState;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IBookmarkManager;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * JEI 只读查询联动（纯客户端软依赖）：仅通过 JEI API 判断配方/用途并打开 JEI 配方界面。
 * 未安装 JEI 时本类不会被加载；runtime 为空时一律视为不可用。
 */
@OnlyIn(Dist.CLIENT)
public final class JeiCompat {

    private static volatile IJeiRuntime runtime;

    private JeiCompat() {
    }

    static void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    static void onRuntimeUnavailable() {
        runtime = null;
    }

    /** 目标物品在 JEI 中是否有对应配方（OUTPUT 焦点）。 */
    public static boolean hasRecipes(ItemStack stack) {
        return hasAny(stack, false);
    }

    /** 目标物品在 JEI 中是否有对应用途（INPUT/CATALYST 焦点，与 JEI“查看用途”一致）。 */
    public static boolean hasUses(ItemStack stack) {
        return hasAny(stack, true);
    }

    /** 打开 JEI“查看配方”页面；成功发起界面切换返回 true（调用方据此关闭右键菜单）。 */
    public static boolean showRecipes(ItemStack stack) {
        return show(stack, false);
    }

    /** 打开 JEI“查看用途”页面；成功发起界面切换返回 true。 */
    public static boolean showUses(ItemStack stack) {
        return show(stack, true);
    }

    /** 目标物品是否可作为 JEI 书签操作（runtime 可用且能规范化成有效 ItemStack 成分）。 */
    public static boolean isBookmarkable(ItemStack stack) {
        return createBookmarkIngredient(stack) != null;
    }

    /** 目标物品当前是否已在 JEI 书签/收藏列表中。 */
    public static boolean isBookmarked(ItemStack stack) {
        IJeiRuntime rt = runtime;
        ITypedIngredient<?> typed = createBookmarkIngredient(rt, stack);
        if (typed == null) {
            return false;
        }
        try {
            return rt.getBookmarkManager().contains(typed);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * 切换 JEI 书签状态：已收藏则移除、未收藏则加入（纯客户端本地状态，不改服务端物品）。
     *
     * @return true 表示操作完成（调用方据此关闭右键菜单）
     */
    public static boolean toggleBookmark(ItemStack stack) {
        IJeiRuntime rt = runtime;
        ITypedIngredient<?> typed = createBookmarkIngredient(rt, stack);
        if (typed == null) {
            return false;
        }
        try {
            IBookmarkManager bookmarks = rt.getBookmarkManager();
            if (bookmarks.contains(typed)) {
                bookmarks.remove(typed);
            } else {
                bookmarks.add(typed);
            }
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static ITypedIngredient<?> createBookmarkIngredient(ItemStack stack) {
        return createBookmarkIngredient(runtime, stack);
    }

    private static ITypedIngredient<?> createBookmarkIngredient(IJeiRuntime rt, ItemStack stack) {
        if (rt == null || stack == null || stack.isEmpty()) {
            return null;
        }
        try {
            IIngredientManager ingredientManager = rt.getIngredientManager();
            Optional<ITypedIngredient<ItemStack>> typed = ingredientManager.createTypedIngredient(
                    VanillaTypes.ITEM_STACK, stack.copy());
            if (typed.isEmpty()) {
                return null;
            }
            return ingredientManager.normalizeTypedIngredient(typed.get());
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static boolean hasAny(ItemStack stack, boolean uses) {
        IJeiRuntime rt = runtime;
        if (rt == null || stack == null || stack.isEmpty()) {
            return false;
        }
        try {
            List<IFocus<?>> focuses = createFocuses(rt, stack, uses);
            return focuses != null && hasMatchingRecipe(rt, focuses);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean show(ItemStack stack, boolean uses) {
        IJeiRuntime rt = runtime;
        if (rt == null || stack == null || stack.isEmpty()) {
            return false;
        }
        try {
            List<IFocus<?>> focuses = createFocuses(rt, stack, uses);
            if (focuses == null || !hasMatchingRecipe(rt, focuses)) {
                return false;
            }
            IRecipesGui recipesGui = rt.getRecipesGui();
            // 打开 JEI 界面会触发原容器界面的 ScreenEvent.Closing；置位让 onClosing 不取消正在使用的物品。
            ClientRightMenuState.preserveUseStateOnClose = true;
            try {
                recipesGui.show(focuses);
            } finally {
                ClientRightMenuState.preserveUseStateOnClose = false;
            }
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static List<IFocus<?>> createFocuses(IJeiRuntime rt, ItemStack stack, boolean uses) {
        IIngredientManager ingredientManager = rt.getIngredientManager();
        Optional<ITypedIngredient<ItemStack>> typed = ingredientManager.createTypedIngredient(
                VanillaTypes.ITEM_STACK, stack.copy());
        if (typed.isEmpty()) {
            return null;
        }
        IFocusFactory focusFactory = rt.getJeiHelpers().getFocusFactory();
        ITypedIngredient<ItemStack> ingredient = typed.get();
        if (uses) {
            return List.<IFocus<?>>of(
                    focusFactory.createFocus(RecipeIngredientRole.INPUT, ingredient),
                    focusFactory.createFocus(RecipeIngredientRole.CATALYST, ingredient));
        }
        return List.<IFocus<?>>of(focusFactory.createFocus(RecipeIngredientRole.OUTPUT, ingredient));
    }

    private static boolean hasMatchingRecipe(IJeiRuntime rt, List<IFocus<?>> focuses) {
        IRecipeManager recipeManager = rt.getRecipeManager();
        // 与 JEI IRecipesGui#show / RecipeGuiLogic#showFocus 相同的类别查找条件：有可见配方时才返回非空。
        return recipeManager.createRecipeCategoryLookup()
                .limitFocus(focuses)
                .get()
                .findAny()
                .isPresent();
    }
}
