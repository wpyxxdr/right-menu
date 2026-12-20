package com.right.menu.compat.jei;

import com.right.menu.RightMenuMod;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * JEI 插件入口：仅由 JEI 客户端插件扫描按 @JeiPlugin 注解加载；
 * 未安装 JEI 时此类不会被加载或引用，不产生 NoClassDefFoundError。
 */
@JeiPlugin
@OnlyIn(Dist.CLIENT)
public class RightMenuJeiPlugin implements IModPlugin {

    public RightMenuJeiPlugin() {
        JeiMenuActions.registerAll();
    }

    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(RightMenuMod.MOD_ID, "jei");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        JeiCompat.onRuntimeAvailable(jeiRuntime);
    }

    @Override
    public void onRuntimeUnavailable() {
        JeiCompat.onRuntimeUnavailable();
    }
}
