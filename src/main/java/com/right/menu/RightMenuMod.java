package com.right.menu;

import com.right.menu.compat.curios.CuriosCompat;
import com.right.menu.compat.curios.DevCuriosItems;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(RightMenuMod.MOD_ID)
public class RightMenuMod {

    public static final String MOD_ID = "right_menu";

    public RightMenuMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::commonSetup);
        if (CuriosCompat.isDevTestEnabled()) {
            DevCuriosItems.register(modBus);
        }
        MinecraftForge.EVENT_BUS.addListener(RightMenuPlayerEvents::onPlayerLoggedIn);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        NetworkHandler.init();
        ServerRightMenuActions.ensureRegistered();
        CuriosCompat.registerServer();
    }
}
