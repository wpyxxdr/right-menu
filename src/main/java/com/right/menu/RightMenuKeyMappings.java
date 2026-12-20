package com.right.menu;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/**
 * 右键菜单快捷键（仅客户端）。
 *
 * <p>全部通过 {@link RegisterKeyMappingsEvent} 注册到原版 Options.keyMappings，
 * 因此都能在“控制 → 按键绑定”里看到并修改，修改结果随 options.txt 持久化。
 *
 * <p>触发方式：界面打开期间 KeyMapping.clickCount 不会累加，统一由 RightMenuClientEvents
 * 在 ScreenEvent.KeyPressed.Pre 中用 KeyMapping.matches(keyCode, scanCode) 比对当前绑定：
 * {@link #TOGGLE_MODE} 在载体容器界面（且非打字界面）切换菜单模式；
 * 其余 5 个内置键与扩展键在“主菜单打开且无子窗口”时由 MenuDispatcher.matchShortcut
 * 按菜单项当前显示的 KeyMapping 匹配并触发，未打开菜单不拦截。
 */
@Mod.EventBusSubscriber(value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD, modid = RightMenuMod.MOD_ID)
public final class RightMenuKeyMappings {

    /** 分类翻译键：原版 KeyBindsList 用 Component.translatable(category) 显示，中文名见 assets/right_menu/lang/zh_cn.json。 */
    public static final String CATEGORY = "right_menu";

    /** 切换右键菜单模式：默认 V。在载体容器界面（非打字界面）由 KeyPressed.Pre 匹配并锁存。 */
    public static final KeyMapping TOGGLE_MODE = new KeyMapping(
            "key.right_menu.toggle_mode", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);

    /** 使用：默认 F。主菜单打开且无子窗口时由 MenuDispatcher.matchShortcut 匹配。 */
    public static final KeyMapping USE = new KeyMapping(
            "key.right_menu.use", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, CATEGORY);

    /** 装备/替换：默认 R。主菜单打开且无子窗口时由 MenuDispatcher.matchShortcut 匹配。 */
    public static final KeyMapping EQUIP = new KeyMapping(
            "key.right_menu.equip", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    /** 拆分：默认 C。主菜单打开且无子窗口时由 MenuDispatcher.matchShortcut 匹配。 */
    public static final KeyMapping SPLIT = new KeyMapping(
            "key.right_menu.split", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, CATEGORY);

    /** 丢弃：默认 Q。主菜单打开且无子窗口时由 MenuDispatcher.matchShortcut 匹配。 */
    public static final KeyMapping DROP = new KeyMapping(
            "key.right_menu.drop", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Q, CATEGORY);

    /** 打开：默认 O。主菜单打开且无子窗口时由 MenuDispatcher.matchShortcut 匹配。 */
    public static final KeyMapping OPEN = new KeyMapping(
            "key.right_menu.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, CATEGORY);

    /** 附属/扩展菜单项额外注册的快捷键（须在 RegisterKeyMappingsEvent 之前登记）。 */
    private static final List<KeyMapping> EXTRA_MAPPINGS = new ArrayList<>();

    private RightMenuKeyMappings() {
    }

    /**
     * 为扩展菜单项注册额外快捷键（同一 right_menu 分类，可在按键绑定界面修改并持久化）。
     * 须在 mod 构造/客户端初始化早期（RegisterKeyMappingsEvent 之前）调用。
     */
    public static KeyMapping registerExtraMapping(String translationKey, int defaultKeyCode) {
        KeyMapping mapping = new KeyMapping(translationKey, InputConstants.Type.KEYSYM, defaultKeyCode, CATEGORY);
        EXTRA_MAPPINGS.add(mapping);
        return mapping;
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_MODE);
        event.register(USE);
        event.register(EQUIP);
        event.register(SPLIT);
        event.register(DROP);
        event.register(OPEN);
        for (KeyMapping mapping : EXTRA_MAPPINGS) {
            event.register(mapping);
        }
    }

    /**
     * 取某个快捷键“当前”的绑定键（玩家在按键绑定界面改过的结果），不是默认键。
     * Forge 的 IForgeKeyMapping#getKey；vanilla 的 getDefaultKey() 才是默认键。
     */
    public static InputConstants.Key getBoundKey(KeyMapping mapping) {
        return mapping.getKey();
    }

    /** 取某个快捷键当前绑定键的显示名（菜单里用来画按键提示）。 */
    public static Component getBoundKeyName(KeyMapping mapping) {
        return mapping.getTranslatedKeyMessage();
    }
}
