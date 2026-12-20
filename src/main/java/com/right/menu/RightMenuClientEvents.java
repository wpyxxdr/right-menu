package com.right.menu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE, modid = RightMenuMod.MOD_ID)
public class RightMenuClientEvents {

    /**
     * 切换键的物理按下锁存：一次按住只处理一次（忽略系统按键重复），也避免同一次按键
     * 被重复事件触发两次切换。松开在 KeyReleased / 切屏（onInit/onClosing）清零。
     */
    private static boolean toggleKeyLatched = false;

    /** 切换键松开时清除锁存。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKeyReleased(ScreenEvent.KeyReleased.Pre event) {
        if (RightMenuKeyMappings.TOGGLE_MODE.matches(event.getKeyCode(), event.getScanCode())) {
            toggleKeyLatched = false;
        }
    }

    /** 切换模式：与物品栏上方开关按钮一致（先 reset 关菜单再 toggle），按钮渲染每帧读取 enabled 自动同步。 */
    private static void toggleMenuMode() {
        ClientRightMenuState.reset();
        ClientRightMenuState.toggle();
    }

    /** 当前客户端游戏模式是否允许右键菜单：仅 SURVIVAL / ADVENTURE；CREATIVE / SPECTATOR 完全禁用。 */
    public static boolean isMenuGameModeAllowed() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.gameMode != null
                && RightMenuGameModes.isAllowed(mc.gameMode.getPlayerMode());
    }

    /** 创造/旁观模式下（切换游戏模式/命令导致）立即关闭已打开的菜单与子窗口。 */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!isMenuGameModeAllowed()
                && (ClientRightMenuState.menuOpen
                    || ClientRightMenuState.subWindow != null
                    || ClientRightMenuState.nbtWindow != null)) {
            ClientRightMenuState.reset();
        }
    }

    /** 需要打字的界面（聊天/搜索框/铁砧/告示牌/成书/按键绑定重绑）不响应切换键。 */
    private static boolean isTypingScreen(Screen screen) {
        if (screen instanceof ChatScreen
                || screen instanceof KeyBindsScreen
                || screen instanceof AbstractSignEditScreen
                || screen instanceof BookEditScreen) {
            return true;
        }
        return screen.getFocused() instanceof EditBox editBox && editBox.canConsumeInput();
    }

    /**
     * 返回可作为右键菜单载体的容器屏幕。已泛化为任意 AbstractContainerScreen：
     * 玩家物品栏、创造物品栏、各工作站、Curios 饰品栏、箱子/熔炉以及任意模组的
     * 物品栏/容器界面均生效。打字界面（聊天/输入框/铁砧改名等）由 isTypingScreen
     * 单独拦截，不在此处判断；告示牌/成书等非容器界面自然返回 null。
     */
    private static AbstractContainerScreen<?> asRightMenuScreen(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> abs ? abs : null;
    }

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        AbstractContainerScreen<?> inv = asRightMenuScreen(event.getScreen());
        if (inv == null) {
            return;
        }
        toggleKeyLatched = false;
        ClientRightMenuState.activeScreen = inv;

        // 创造/旁观模式完全禁用：不显示开关按钮，并清理可能残留的菜单/子窗口
        if (!isMenuGameModeAllowed()) {
            ClientRightMenuState.reset();
            CursorPreserver.end();
            return;
        }

        // 开关按钮在玩家物品栏与各工作站容器顶部外侧都显示；按容器 leftPos/topPos/imageWidth 动态定位并钳制在屏幕内
        int w = 74;
        int h = 18;
        int bx = clampToScreen(inv.getGuiLeft() + inv.getXSize() - w, inv.width - w - 2);
        int by = clampToScreen(inv.getGuiTop() - h - 4, inv.height - h - 2);
        ClientRightMenuState.toggleX = bx;
        ClientRightMenuState.toggleY = by;
        ClientRightMenuState.toggleW = w;
        ClientRightMenuState.toggleH = h;
        event.addListener(new ToggleButton(bx, by, w, h));

        // 工作站界面已初始化完成，结束光标保持（MouseHandlerMixin 不再恢复）
        CursorPreserver.end();
    }

    /**
     * 菜单/子窗口打开期间抑制一切原版物品悬停 Tooltip。
     *
     * <p>AbstractContainerScreenMixin.renderTooltip 的 HEAD 取消只覆盖「调用 super.renderTooltip」
     * 的屏幕；CuriosScreen/CuriosScreenV2 覆盖了 renderTooltip 且不调用 super（直接经
     * GuiGraphics.renderTooltip 画 Curios 槽/按钮提示），HEAD 注入不会命中。这里改为在
     * RenderTooltipEvent.Pre（所有 Tooltip 渲染的统一入口，含 Curios）取消，实现对所有
     * AbstractContainerScreen（Curios、工作站、玩家物品栏、箱子/熔炉等）统一抑制；
     * 关闭菜单后条件不再满足，原版悬停提示立即恢复。
     */
    @SubscribeEvent
    public static void onRenderTooltip(RenderTooltipEvent.Pre event) {
        if (ClientRightMenuState.menuOpen || ClientRightMenuState.subWindow != null
                || ClientRightMenuState.nbtWindow != null) {
            event.setCanceled(true);
        }
    }

    /**
     * Curios 饰品栏屏幕的顶层菜单绘制（软依赖字符串探测，未装 Curios 不加载 Curios 类）。
     *
     * <p>CuriosScreen/CuriosScreenV2 在 super.render（AbstractContainerScreen.render，即
     * AbstractContainerScreenMixin.render TAIL）之后，手动遍历 renderables 调用
     * {@code RenderButton#renderButtonOverlay} 绘制「切换饰品可见性」按钮并 disableDepthTest，
     * 因此 render TAIL 注入会被该按钮盖住。这里改为在 ScreenEvent.Render.Post（Forge 在
     * Screen.renderWithTooltip 完全结束后触发，晚于可见性按钮与 Tooltip）对 Curios 屏幕绘制
     * 菜单/子窗口，确保置顶。坐标/拖动/命中检测与 mixin 路径完全一致（复用
     * {@link MenuRenderer#renderOverlay}）；Tooltip 抑制仍由 onRenderTooltip 统一处理。
     */
    @SubscribeEvent
    public static void onRenderPost(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof AbstractContainerScreen<?> inv) || !CuriosScreenCompat.isCuriosScreen(screen)) {
            return;
        }
        MenuRenderer.renderOverlay(event.getGuiGraphics(), inv, event.getMouseX(), event.getMouseY());
    }

    @SubscribeEvent
    public static void onMousePressed(ScreenEvent.MouseButtonPressed.Pre event) {
        AbstractContainerScreen<?> inv = asRightMenuScreen(event.getScreen());
        if (inv == null) {
            return;
        }
        if (!isMenuGameModeAllowed()) {
            if (ClientRightMenuState.menuOpen || ClientRightMenuState.subWindow != null
                    || ClientRightMenuState.nbtWindow != null) {
                ClientRightMenuState.reset();
            }
            return;
        }
        if (!ClientRightMenuState.enabled) {
            return;
        }
        int mx = (int) event.getMouseX();
        int my = (int) event.getMouseY();
        int button = event.getButton();

        // 命中顺序与绘制层级一致：最顶层窗口优先（NBT 窗口最后绘制在最上层，其次拆分/丢弃子窗口），
        // 落在最顶层窗口矩形内的点击一律由该窗口消费，不再落到开关按钮/主菜单/底层槽位。
        if (ClientRightMenuState.nbtWindow != null) {
            event.setCanceled(true);
            handleNbtWindowPress(inv, mx, my, button);
            return;
        }

        if (ClientRightMenuState.subWindow != null) {
            event.setCanceled(true);
            handleSubWindowPress(mx, my, button);
            return;
        }

        if (inside(ClientRightMenuState.toggleX, ClientRightMenuState.toggleY,
                ClientRightMenuState.toggleW, ClientRightMenuState.toggleH, mx, my)) {
            ClientRightMenuState.reset();
            return;
        }

        if (ClientRightMenuState.menuOpen) {
            event.setCanceled(true);
            MenuDispatcher.handleMenuMousePressed(inv, mx, my, button);
            return;
        }

        // 使用期间锁定原槽位与主手选中槽，防止手动移动造成冲突
        if (ClientRightMenuState.useProgress != null) {
            Slot hovered = inv.getSlotUnderMouse();
            if (hovered != null) {
                var player = Minecraft.getInstance().player;
                int mainHandIndex = player != null ? 36 + player.getInventory().selected : -1;
                if (hovered.index == mainHandIndex || hovered.index == ClientRightMenuState.useProgress.slotIndex) {
                    event.setCanceled(true);
                    return;
                }
            }
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            Slot slot = inv.getSlotUnderMouse();
            if (slot != null && slot.hasItem()) {
                event.setCanceled(true);
                ClientRightMenuState.openMenu(inv, slot, mx, my);
            }
        }
    }

    @SubscribeEvent
    public static void onMouseDragged(ScreenEvent.MouseDragged.Pre event) {
        AbstractContainerScreen<?> inv = asRightMenuScreen(event.getScreen());
        if (inv == null) {
            return;
        }
        if (!isMenuGameModeAllowed()) {
            ClientRightMenuState.reset();
            return;
        }
        int mx = (int) event.getMouseX();
        int my = (int) event.getMouseY();

        NbtViewWindow nw = ClientRightMenuState.nbtWindow;
        if (nw != null && nw.draggingScrollbar) {
            event.setCanceled(true);
            nw.updateScrollFromThumb(my);
            return;
        }
        if (nw != null && nw.draggingWindow) {
            event.setCanceled(true);
            nw.x = clampToScreen(mx - nw.dragOffX, inv.width - nw.w - 2);
            nw.y = clampToScreen(my - nw.dragOffY, inv.height - nw.h - 2);
            nw.layout(inv.width, inv.height);
            return;
        }

        ClientRightMenuState.SubWindow sw = ClientRightMenuState.subWindow;
        if (sw == null) {
            return;
        }
        if (sw.draggingBar) {
            event.setCanceled(true);
            updateSelectedFromMouse(sw, mx);
            return;
        }
        if (sw.draggingWindow) {
            event.setCanceled(true);
            sw.x = clampToScreen(mx - sw.dragOffX, inv.width - sw.w - 2);
            sw.y = clampToScreen(my - sw.dragOffY, inv.height - sw.h - 2);
            ClientRightMenuState.layoutSubWindow(sw);
        }
    }

    @SubscribeEvent
    public static void onMouseReleased(ScreenEvent.MouseButtonReleased.Pre event) {
        if (asRightMenuScreen(event.getScreen()) == null) {
            return;
        }
        if (!isMenuGameModeAllowed()) {
            return;
        }

        ClientRightMenuState.SubWindow sw = ClientRightMenuState.subWindow;
        NbtViewWindow nw = ClientRightMenuState.nbtWindow;
        boolean dragging = (sw != null && (sw.draggingBar || sw.draggingWindow))
                || (nw != null && (nw.draggingWindow || nw.draggingScrollbar));
        if (!ClientRightMenuState.menuOpen && sw == null && nw == null && !dragging) {
            return;
        }
        event.setCanceled(true);
        if (sw != null) {
            sw.draggingBar = false;
            sw.draggingWindow = false;
        }
        if (nw != null) {
            nw.draggingWindow = false;
            nw.draggingScrollbar = false;
        }
    }

    /**
     * NBT 查看窗口打开时拦截鼠标滚轮：鼠标在文本页/滚动条区域则滚动文本并取消事件，
     * 不在该区域也取消事件，避免滚轮穿透到底层物品栏/Curios 标签；窗口关闭后恢复正常滚轮。
     */
    @SubscribeEvent
    public static void onMouseScrolled(ScreenEvent.MouseScrolled.Pre event) {
        AbstractContainerScreen<?> inv = asRightMenuScreen(event.getScreen());
        if (inv == null) {
            return;
        }
        if (!isMenuGameModeAllowed()) {
            return;
        }
        NbtViewWindow w = ClientRightMenuState.nbtWindow;
        if (w == null) {
            return;
        }
        event.setCanceled(true);
        if (w.maxScroll() <= 0) {
            return; // 未溢出：不滚动，但吞掉滚轮不穿透到底层
        }
        int mx = (int) event.getMouseX();
        int my = (int) event.getMouseY();
        boolean inText = inside(w.textX, w.textY, w.textW, w.textH, mx, my);
        boolean inScroll = mx >= w.scrollX && mx < w.scrollX + w.scrollW
                && my >= w.scrollUpY && my < w.scrollDownY + w.scrollDownH;
        if (inText || inScroll) {
            double d = event.getScrollDelta();
            int dir = d < 0 ? 1 : -1;
            w.scrollBy(dir * 3);
        }
    }

    /**
     * 菜单快捷键拦截（F/R/C/Q/O）+ 切换键（默认 V）。
     *
     * <p>切换键在任意受支持的 AbstractContainerScreen（玩家物品栏/创造物品栏/工作站/
     * Curios 饰品栏/箱子/熔炉/任意模组容器）且切换按钮可见时生效：
     * 界面打开期间 KeyMapping 的 clickCount 不累加（原版只在 screen==null 时
     * KeyMapping.click），必须在 ScreenEvent.KeyPressed.Pre 里用当前绑定键比对并消费。
     * 非容器界面（聊天/暂停/标题等）不处理；聊天、输入框、搜索框、铁砧改名、
     * 告示牌/成书、按键绑定重绑界面不拦截，保证正常输入。无界面状态不切换。
     * 命中后 setCanceled(true) 避免 V 落到界面或被原版处理；锁存保证一次按住只切换一次。
     *
     * <p>其余菜单快捷键仅在“主菜单打开且无子窗口”时拦截，命中即 setCanceled 并执行对应菜单项；
     * 未命中不拦截，菜单未打开时不拦截任何键。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        Screen screen = event.getScreen();
        AbstractContainerScreen<?> inv = asRightMenuScreen(screen);
        Minecraft mc = Minecraft.getInstance();
        if (inv != null
                && mc.player != null
                && mc.level != null
                && isMenuGameModeAllowed()
                && !isTypingScreen(screen)
                && RightMenuKeyMappings.TOGGLE_MODE.matches(event.getKeyCode(), event.getScanCode())) {
            event.setCanceled(true);
            if (!toggleKeyLatched) {
                toggleKeyLatched = true;
                toggleMenuMode();
            }
            return;
        }

        if (inv == null || !isMenuGameModeAllowed()) {
            return;
        }

        if (ClientRightMenuState.menuOpen && ClientRightMenuState.subWindow == null) {
            MenuEntry entry = MenuDispatcher.matchShortcut(event.getKeyCode(), event.getScanCode());
            if (entry != null) {
                event.setCanceled(true);
                if (MenuDispatcher.trigger(entry)) {
                    ClientRightMenuState.closeMenu();
                }
                return;
            }
        }

        if (event.getKeyCode() != GLFW.GLFW_KEY_ESCAPE) {
            return;
        }
        if (ClientRightMenuState.subWindow != null) {
            event.setCanceled(true);
            ClientRightMenuState.reset();
            return;
        }
        if (ClientRightMenuState.nbtWindow != null) {
            event.setCanceled(true);
            ClientRightMenuState.reset();
            return;
        }
        if (ClientRightMenuState.menuOpen) {
            event.setCanceled(true);
            ClientRightMenuState.reset();
        }
    }

    @SubscribeEvent
    public static void onClosing(ScreenEvent.Closing event) {
        if (asRightMenuScreen(event.getScreen()) != null) {
            toggleKeyLatched = false;
            boolean preserveUse = ClientRightMenuState.preserveUseStateOnClose;
            if (!preserveUse && ClientRightMenuState.useProgress != null) {
                MenuDispatcher.sendRequest(RightMenuActionIds.CANCEL, 0, 0);
            }
            ClientRightMenuState.reset();
            if (!preserveUse) {
                ClientRightMenuState.useProgress = null;
            }
            ClientRightMenuState.toastStartMs = 0;
            ClientRightMenuState.suppressNextRelease = false;
            ClientRightMenuState.activeScreen = null;
        }
    }

    private static void handleSubWindowPress(int mx, int my, int button) {
        ClientRightMenuState.SubWindow sw = ClientRightMenuState.subWindow;
        if (sw == null) {
            return;
        }
        // 清除可能残留的拖动状态，命中与渲染统一使用当前实时 sw.x/sw.y
        sw.draggingWindow = false;
        sw.draggingBar = false;
        boolean left = button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
        if (left && inside(sw.closeX, sw.closeY, sw.closeW, sw.closeH, mx, my)) {
            ClientRightMenuState.reset();
            return;
        }
        if (left && inside(sw.x, sw.y, sw.w, ClientRightMenuState.SUBWINDOW_TITLE_H, mx, my)) {
            sw.draggingWindow = true;
            sw.dragOffX = mx - sw.x;
            sw.dragOffY = my - sw.y;
            return;
        }
        if (left && inside(sw.minusX, sw.minusY, sw.minusW, sw.minusH, mx, my)) {
            sw.selected = Math.max(0, sw.selected - 1);
            return;
        }
        if (left && inside(sw.plusX, sw.plusY, sw.plusW, sw.plusH, mx, my)) {
            sw.selected = Math.min(sw.total, sw.selected + 1);
            return;
        }
        if (left && inside(sw.barX, sw.barY, sw.barW, sw.barH, mx, my)) {
            sw.draggingBar = true;
            updateSelectedFromMouse(sw, mx);
            return;
        }
        if (left && inside(sw.confirmX, sw.confirmY, sw.confirmW, sw.confirmH, mx, my)) {
            confirmSubWindow(sw);
            return;
        }
        if (inside(sw.x, sw.y, sw.w, sw.h, mx, my)) {
            return;
        }
        // 点击子窗口外部：同时关闭子窗口与整个右键主菜单，回到 IDLE（该次按下已在 onMousePressed 中 setCanceled）
        ClientRightMenuState.reset();
    }

    /**
     * NBT 查看窗口鼠标按下命中（该次按下已在 onMousePressed 中 setCanceled）。
     * 命中优先级：贴边扁平 X → 右下角确定 → 预留滚动条区域 → 顶部边缘拖动；
     * 窗口内其它空白吞掉不穿透；窗口外左键关闭，右键另一有物品槽位切换主菜单，均不穿透。
     */
    private static void handleNbtWindowPress(AbstractContainerScreen<?> inv, int mx, int my, int button) {
        NbtViewWindow w = ClientRightMenuState.nbtWindow;
        if (w == null) {
            return;
        }
        // 清除可能残留的拖动状态，命中与渲染统一使用当前实时 w.x/w.y
        w.draggingWindow = false;
        w.draggingScrollbar = false;
        boolean left = button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
        if (left && inside(w.closeX, w.closeY, w.closeW, w.closeH, mx, my)) {
            ClientRightMenuState.reset();
            return;
        }
        if (left && inside(w.confirmX, w.confirmY, w.confirmW, w.confirmH, mx, my)) {
            playButtonClick();
            ClientRightMenuState.reset();
            return;
        }
        // 滚动条：仅内容溢出时生效；上/下箭头微调并播放按钮音，滑块/轨道按下开始拖动（按比例映射滚动）
        if (w.maxScroll() > 0) {
            if (left && inside(w.scrollUpX, w.scrollUpY, w.scrollUpW, w.scrollUpH, mx, my)) {
                w.scrollBy(-1);
                playButtonClick();
                return;
            }
            if (left && inside(w.scrollDownX, w.scrollDownY, w.scrollDownW, w.scrollDownH, mx, my)) {
                w.scrollBy(1);
                playButtonClick();
                return;
            }
            if (left && inside(w.scrollX, w.scrollY, w.scrollW, w.scrollH, mx, my)) {
                w.draggingScrollbar = true;
                w.updateScrollFromThumb(my);
                return;
            }
        }
        // 顶部边缘拖动（命中在 X 之后，保证 X 优先于拖动）
        if (left && inside(w.x, w.y, w.w, NbtViewWindow.DRAG_H, mx, my)) {
            w.draggingWindow = true;
            w.dragOffX = mx - w.x;
            w.dragOffY = my - w.y;
            return;
        }
        if (inside(w.x, w.y, w.w, w.h, mx, my)) {
            return; // 窗口内空白：吞掉不穿透
        }
        // 窗口外：右键另一有物品槽位切换主菜单；否则关闭整个窗口与菜单
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            Slot slot = inv.getSlotUnderMouse();
            if (slot != null && slot.hasItem()) {
                ClientRightMenuState.nbtWindow = null;
                ClientRightMenuState.openMenu(inv, slot, mx, my);
                return;
            }
        }
        ClientRightMenuState.reset();
    }

    /** 播放原版按钮点击音效（确定/滚动箭头等交互）。 */
    private static void playButtonClick() {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private static void updateSelectedFromMouse(ClientRightMenuState.SubWindow sw, int mx) {
        if (sw.total <= 0) {
            return;
        }
        int rel = Math.max(0, Math.min(sw.barW, mx - sw.barX));
        sw.selected = (int) Math.round(sw.total * rel / (double) sw.barW);
        sw.selected = Math.max(0, Math.min(sw.total, sw.selected));
    }

    private static void confirmSubWindow(ClientRightMenuState.SubWindow sw) {
        if (sw.selected <= 0) {
            return;
        }
        ResourceLocation actionId = sw.type == ClientRightMenuState.SubWindow.Type.SPLIT
                ? RightMenuActionIds.SPLIT : RightMenuActionIds.DROP;
        MenuDispatcher.sendRequest(actionId, sw.slotIndex, sw.selected);
        ClientRightMenuState.subWindow = null;
        ClientRightMenuState.reset();
        // 关键：确认动作会由服务端把拆分/丢弃结果同步到 carried。
        // 紧接着的这次左键释放会命中原版 AbstractContainerScreen.mouseReleased 的
        // “carried 非空 -> slotClicked”分支，把物品放回槽位或丢出。标记后由
        // AbstractContainerScreenMixin 在 mouseReleased HEAD 取消整次释放。
        ClientRightMenuState.suppressNextRelease = true;
    }

    private static boolean inside(int x, int y, int w, int h, int mx, int my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static int clampToScreen(int v, int maxBound) {
        return Math.max(2, Math.min(v, maxBound));
    }
}
