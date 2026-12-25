package com.right.menu.compat.curios;

import com.right.menu.RightMenuMod;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 开发环境 Curios 测试饰品注册。
 * 仅在 CuriosCompat.isDevTestEnabled()（已加载 Curios 且非生产环境）时才由主类加载本类，
 * 未装 Curios 或正式环境不会加载任何 Curios 相关类，也不注册该物品。
 */
public final class DevCuriosItems {

    public static final String DEV_TEST_RING_ID = "dev_test_ring";

    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, RightMenuMod.MOD_ID);

    public static final RegistryObject<Item> DEV_TEST_RING = ITEMS.register(
            DEV_TEST_RING_ID,
            () -> new DevCurioRingItem(new Item.Properties().stacksTo(1)));

    private DevCuriosItems() {
    }

    /** 在 mod 构造阶段注册物品与创造模式标签页监听；仅开发环境调用。 */
    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(DevCuriosItems::onBuildCreativeTab);
    }

    private static void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (!CuriosCompat.isDevTestEnabled()) {
            return;
        }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(DEV_TEST_RING);
        }
    }
}
