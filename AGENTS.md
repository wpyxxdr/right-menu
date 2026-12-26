# right_menu 项目速览（Forge 1.20.1）

## 1. 项目基础
- 根目录：仓库根 `.`（本地开发目录路径因人而异，勿写入仓库）
- Forge 1.20.1 / Java 17 / Mojang（official）映射 / `mod_id = right_menu`
- `build.gradle`：`renamer.enableMixinRefmaps { config/source/jar/run }`；`right_menu.mixins.json` client 段 `InventoryScreenMixin`、`AbstractContainerScreenMixin`、`MouseHandlerMixin`，公共 `mixins` 段 `AbstractContainerMenuMixin`、`InventoryMixin`；refmap `right_menu.refmap.json`。
- 软依赖（`mods.toml`）：`jei`（`mandatory=false`、`[15.75.0,)`、`AFTER`、`CLIENT`）、`curios`（`mandatory=false`、`[5.14.0,)`、`AFTER`、`BOTH`）；未装时 compat 包不加载，静默跳过。
- 字体：`right_menu:smileysans`，定义 `assets/right_menu/font/smileysans.json`（`type=ttf`、`file=right_menu:smileysans.ttf`、`size=10.0`、`oversample=2.0`、`shift=[0,1]`、`skip=""`；附 `reference` 回退 `minecraft:include/default`），字体文件 `assets/right_menu/font/smileysans.ttf`（合法 TrueType，SFNT 头 `00 01 00 00`）。路径必须全小写，`file` 不得带 `font/` 前缀；仅用于关闭 X、属性/NBT 标题与正文、拆分/丢弃标题，不全局替换游戏字体。

## 2. 构建、发布与静态验证
- 构建：`.\gradlew.bat build --offline`。存量警告仅 ResourceLocation / FMLJavaModLoadingContext 弃用，无 Mixin 描述符警告；均 BUILD SUCCESSFUL。若 mavenizer 提示 launcher manifest 需联网，先联网运行一次刷新本地缓存再离线构建。
- 本地模组（`libs/` 与 `run/mods/` 下的第三方 jar 全部仅本地/开发测试用，不提交、**不得进入正式产物**）：
  - `jei-1.20.1-forge-15.75.0.244.jar`、`curios-forge-5.14.1+1.20.1.jar`：`compileOnly`，运行时软依赖；
  - 其余本地 jar（如 JEI 的 dev 运行时依赖、本地开发测试模组）不参与编译、不打包。
- 禁止：`fg.deobf`、对 jei/curios 使用 `implementation`/`runtimeOnly`、新增远程 maven 仓库、引入 JUnit 或新依赖、打包第三方类。
- `.\gradlew.bat remapLocalMods --offline`：用 `renamer.classes('remapLocalMod_<安全名>')`（`reverse + naiveSrg + accessTransformers`、`archiveClassifier=''`、映射走 `renamer.mappings`=`minecraft.dependency.toSrgFile`）把 `libs/*.jar` 从 SRG→official 输出到 `run/mods/` 同名 jar；新增 Forge jar 后执行一次，不从 `assemble` 自动触发。`libs/` 下的本地 jar 按需执行一次重映射。
- 正式发布产物红线（`build/libs/right_menu-1.1.jar`，`renameJar` 输出；`*-unobfuscated.jar` 仅源码参考、不发布）：
  - 不得包含 JEI（`mezz/jei/`）、MezzConfig（`mezzdev/config/`）、Curios（`top/theillusivec4/curios/`）、dream_relics 类，也不得包含任何 `DevCurio*` 开发测试类；
  - 不得包含 `data/curios/**`，不得出现 `dev_test_ring` 数据或语言键（开发测试戒指已从源码树移除；`jar` 仍排除 `data/curios/**`，`verifyDistribution` 校验 `data/curios/**`、`dev_test_ring` 与 `DevCurio*` 类均不存在）；
  - 必须包含 `right_menu.refmap.json` 且 7 条核心映射齐全、MANIFEST 含 `MixinConfigs: right_menu.mixins.json`、jar 内 `mods.toml` 中 jei/curios 为 `mandatory=false`。
- refmap 7 条必需映射（searge，包名省略 `net/minecraft/client/gui/screens/inventory/`）：`InventoryScreenMixin.render`/`AbstractContainerScreenMixin.render` → `m_88315_(GuiGraphics;IIF)V`；`renderTooltip` → `m_280072_(GuiGraphics;II)V`；`mouseReleased` → `m_6348_(DDI)Z`；`AbstractContainerMenuMixin.clicked` → `net/minecraft/world/inventory/AbstractContainerMenu;m_150399_(IILClickType;LPlayer;)V`；`MouseHandlerMixin.grabMouse`/`releaseMouse` → `m_91601_()V`/`m_91602_()V`；另含 `InventoryMixin.getFreeSlot` → `m_36062_()I`。中间产物 `build/tmp/compileJava/compileJava-refmap.json`。**禁止手写 MixinConfigs 或 `-Dmixin.config`**（生产 jar 由 `jar()`/renamer 自动写入）。
- 静态验证任务（独立任务，不接入 `assemble`/`build`/`check`，离线可用、兼容配置缓存，执行期扫描）：
  - `.\gradlew.bat verifyDistribution --offline`：检查 `build/libs` 下 `right_menu-1.1.jar` 及非源码产物（排除 `-unobfuscated/-sources/-javadoc/-plain`）的类/数据隔离（含 `DevCurio*` 开发测试类）、refmap 7 条映射、MANIFEST `MixinConfigs`、jar 内 `mods.toml` 软依赖、`build.gradle` 禁用项。
  - `.\gradlew.bat verifyResources --offline`：检查 lang 无 BOM/可解析/key 集合一致/必要 key、`smileysans.json` 路径与回退提供器、ttf 仅读前 4 字节校验 SFNT 头、资源路径全小写（`META-INF/` 标准元数据除外）。
  - 可一起运行：`.\gradlew.bat verifyDistribution verifyResources --offline`；失败信息逐项列出缺失/多余/不符项。

## 3. 已实现功能 & 关键文件
功能：
- 载体：`screen instanceof AbstractContainerScreen<?>`（物品栏/创造/工作站/箱炉/Curios/任意模组容器）均生效；`asRightMenuScreen` 统一判断，打字界面与暂停/标题界面除外。`enabled` 全局不随切屏重置；开关按钮在 Init.Post 动态 add、按容器左上+尺寸 `clampToScreen` 置于顶部外侧，每帧读 `enabled` 同步，切屏不残留。
- 右键物品弹菜单；`V` 仅在载体界面且非打字界面经 `KeyPressed.Pre` 切换（无界面/暂停按 V 无效），`toggleMenuMode()` = `reset()` + `toggle()`。
- 内置菜单项：使用(F)、装备/替换(R)、拆分(C)、丢弃(Q)、打开工作站(O)、属性、卸下（纯文字）；标签「功能名（当前绑定键）」改键动态更新。属性组 `right_menu:attributes` 以 `alwaysLast=true` 强制置底，以后新增任何功能组都排在属性组上方；跨组大分割线按 group id 变化自动插入且只出现一条。
- 使用中不可中断、禁用项深灰、F 或点击禁用项只弹 50% 透明「正在使用物品」提示框并 1.5 秒淡出；弓/弩/谜语类不显示使用项。提示框文案由 `ClientRightMenuState.toastText` 提供（默认 `DEFAULT_TOAST_TEXT`），装备/替换/卸下的拒绝提示复用同一提示框：`无法卸下该物品` / `无法装备该物品` / `无法替换该物品`。
- 使用动画走主手；装备走 `setItemSlot` 播材质音效/GameEvent.EQUIP；拆分/丢弃确认后 carried 悬停，子窗口复用同一组件，X/点外部/ESC 关闭时一并 `reset()` 主菜单。
- 拆分子窗口数量进度条：-/+ 与可拖手柄，`selected` 钳制 0..总数，Z=0 确认无效，手柄/按钮在子窗口最上层；顶部标题「拆分」「丢弃」可拖动。
- 使用中锁槽（客户端点击/QUICK_MOVE 拦截 + 服务端 `getFreeSlot` 跳过 + 处理器校验），完成/取消/登出解锁。
- 工作站光标保持：`CursorPreserver` OPEN 记录 → `MouseHandlerMixin` grabMouse/releaseMouse 居中后恢复 → Init.Post `end()`，窗口像素坐标。
- 属性（查看 NBT）：纯客户端本地只读窗口，见第 4 节；`BuiltinMenuActions` 注册内置「属性」项（id `right_menu:attributes`、group=ATTRIBUTES、无快捷键、有物品即显示），trigger 本地打开并关闭主菜单、返回 false。
- 扩展 API：内置项迁移至注册表，通用 id/包/服务端处理器注册点，分组、分割线、排序、统一分发。
- JEI（客户端）：`right_menu:jei`（order=100）查看配方(U)/查看用途(T)/收藏·取消收藏，按焦点/书签状态显示，纯本地不发包。
- Curios（双端）：`right_menu:curios`（order=200）装备饰品/替换饰品/装备到装饰饰品栏（纯文字无快捷键）；仅玩家物品栏槽，服务端通用包权威处理，整堆装备/交换、旧饰品回原槽、播饰品固有音效。装备前按饰品自身 `canEquip` / `canUnequip` 与服务端原生槽位校验（`isItemValid` / `extractItem` 模拟，触发 `CurioEquipEvent` / `CurioUnequipEvent`）通用校验，失败时不移动物品并提示。
- 统一卸下：CORE 组「卸下」，经 `SlotUnequipRegistry` 按槽位能力判断（盔甲槽 36..40、Curios 普通/装饰槽），物品安全回背包，背包满保留原槽。卸下前经 `SlotUnequipRegistry.canUnequip` 校验（盔甲：绑定诅咒 + `Slot#mayPickup`；Curios：`CuriosRules.canUnequip`），失败时服务端 `sendToast(TOAST_CANNOT_UNEQUIP)` 拒绝。
- 装备/替换校验：盔甲槽旧盔甲为空或通过 `ServerRightMenuActions.canArmorItemBeUnequipped`（绑定诅咒 + `mayPickup`）才允许替换；客户端 `BuiltinMenuActions` 预检失败直接 `showToast` 并返回，不发包；服务端 `ServerRightMenuActions` 权威拒绝同样 `sendToast`，不取出新物品、不改槽位。
- 游戏模式：仅 SURVIVAL/ADVENTURE 可用；创造/旁观隐藏按钮、V 无效、右键不弹、菜单/窗口立即 reset，服务端 `dispatch` 统一拒绝。
- 进入世界欢迎信息：`ServerPlayer` 发送，蓝色「作者」可点击链接（B站 503831146）。
- 拒绝提示：服务端权威拒绝经 `RightMenuToastPacket`（S2C，id=1，`writeUtf` 最大 128 字符）→ `ClientToastHandler.show` → `ClientRightMenuState.showToast(String)`；客户端预检拒绝直接 `showToast(String)`；提示框与「正在使用物品」共用 1.5 秒淡出样式。开发测试饰品已从源码树移除，不再随仓库发布。

关键文件（`src/main/java/com/right/menu/`）：
- `RightMenuMod.java`（MOD_ID；commonSetup 调 `NetworkHandler.init()`/`ServerRightMenuActions.ensureRegistered()`/`CuriosCompat.registerServer()`；构造器注册欢迎事件）、`RightMenuClientEvents.java`（Init/鼠标事件/onKeyPressed(HIGHEST)/onKeyReleased/onClosing/onClientTick/onRenderPost/onRenderTooltip/onMouseScrolled/asRightMenuScreen/toggleMenuMode/isTypingScreen/isMenuGameModeAllowed/toggleKeyLatched；按顶层窗口优先路由鼠标）、`ClientRightMenuState.java`（状态/布局/hitTest 委托 `MenuDispatcher`、closeMenu/reset/toggle/confirmSubWindow/showToast()/showToast(String)/activeScreen/preserveUseStateOnClose/SubWindow/nbtWindow；`DEFAULT_TOAST_TEXT="正在使用物品"`、`toastText`、`SUBWINDOW_TITLE_H=16`、`TOAST_DURATION_MS=1500`）、`RightMenuKeyMappings.java`（6 内置键 + `registerExtraMapping`/CATEGORY/getBoundKey/Name）。
- `MenuRenderer.java`（`drawOverlay` 顺序 drawUseProgress→drawMenu→drawSubWindow→drawNbtWindow→drawToast；`renderOverlay` 统一 disableDepthTest + Z 抬升；常量 `MENU_Z_OFFSET=500`、`SUBWINDOW_Z_OFFSET=100`、`HANDLE=0xFFD6C7B0`、`ITEM_H=14`、`MENU_PADDING_X=8`、`MENU_PADDING_Y=1`、`MENU_BORDER_W=1`、`SMALL_DIVIDER_H=1`、`BIG_DIVIDER_H=1`；配色见第 4 节；窗口分区/无阴影/滚动条/关闭 X 字形绘制）、`ToggleButton.java`、`CursorPreserver.java`、`RightMenuPlayerEvents.java`、`RightMenuGameModes.java`（`isAllowed(GameType)` 仅 SURVIVAL/ADVENTURE）、`CuriosScreenCompat.java`（类名前缀字符串探测 CuriosScreen，不加载 Curios 类）。
- `NbtViewWindow.java`（NBT 窗口布局/滚动状态；默认 280×184、最小 240×160、`PADDING=6`、`DRAG_H=16`、`TITLE_H=16`、`BUTTONBAR_H=28`、`CLOSE_W=18`、`CONFIRM_W=56`、`CONFIRM_H=18`、`CONFIRM_PAD=8`、`SCROLL_W=12`、`SCROLL_THUMB_W=5`、`SCROLL_ARROW_H=10`、`LINE_H=14`、`TEXT_CLIP_PAD=3`、`TEXT_TOP_INSET=2`、`THUMB_MIN_H=10`；`layout/computeLines/visibleLines/maxScroll/clampScroll/scrollBy/layoutThumb/updateScrollFromThumb`）、`RightMenuFonts.java`（`SMILEY_SANS=right_menu:smileysans`、`SMILEY_SANS_STYLE`、`smileySans(String)`）。
- `ServerRightMenuActions.java`（startUse/finishActiveUse/equip/unequipArmor/ActiveUse/槽位校验与锁槽查询/静态块注册内置处理器；拒绝提示常量 `TOAST_CANNOT_UNEQUIP`/`TOAST_CANNOT_EQUIP`/`TOAST_CANNOT_REPLACE`，公开校验 `canArmorSlotBeUnequipped`/`canArmorItemBeUnequipped`）、`ServerActionRegistry.java`（`dispatch` 校验游戏模式与 id）、`NetworkHandler.java`（`PROTOCOL_VERSION`；注册 `RightMenuPacket`(id=0, C2S) 与 `RightMenuToastPacket`(id=1, S2C)；`sendToast(ServerPlayer, String)`）、`RightMenuToastPacket.java` / `ClientToastHandler.java`（服务端权威拒绝 → 客户端提示，`ClientToastHandler` 隔离 `@OnlyIn(CLIENT)` 引用）。
- 扩展 API：`MenuAction.java`/`MenuActionContext.java`/`MenuGroup.java`（record 含 `alwaysLast`，保留 2 参便捷构造默认 false；内置 CORE order=0、JEI=100、Curios=200、ATTRIBUTES `right_menu:attributes` order=0 alwaysLast=true）/`MenuEntry.java`（统一 `entryX/entryY/entryW/entryH` 矩形与 `contains`）/`MenuActionRegistry.java`（排序首列 `alwaysLast`）/`BuiltinMenuActions.java`/`MenuDispatcher.java`（客户端；主菜单无拖动）。
- 卸下：`SlotUnequipProvider.java`（含默认方法 `canUnequip(Player, Slot)`，默认 `true`，供客户端预检与服务端校验）/ `SlotUnequipRegistry.java`（可扩展能力注册表 + `canUnequip(Player, Slot)`；内置盔甲 provider 委托 `ServerRightMenuActions.canArmorSlotBeUnequipped`）。
- `compat/jei/`：`RightMenuJeiPlugin.java`（`@JeiPlugin` uid `right_menu:jei`）、`JeiMenuActions.java`、`JeiCompat.java`。`compat/curios/`：`CuriosCompat.java`（软依赖守卫 `isLoaded()`/`registerServer()`）、`CuriosRules.java`（通用规则：`EquipTarget`/`context`/`isVisible`/`canEquip`/`canUnequip`/`findEquipTarget`/`checkEquipNative`/`checkUnequipNative`）、`ServerCuriosActions.java`、`CuriosMenuActions.java`。
- 规则要点：`CuriosRules.findEquipTarget` 按 `getItemStackSlots` 类型顺序取首个空槽，全满则选槽 0 且 `replace=true`；`cosmeticOnly` 跳过无装饰槽类型；服务端写入前用 `IDynamicStackHandler#isItemValid`（触发 `CurioEquipEvent`）与 `extractItem(..., true)`（触发 `CurioUnequipEvent`）原生模拟校验；Curios 5.14.1 实际事件为 `CurioEquipEvent` / `CurioUnequipEvent`。禁止硬编码物品 ID / 模组名 / 黑名单。
- Mixin：`InventoryScreenMixin.java`（render TAIL 抬 Z→`MenuRenderer.renderOverlay`）、`AbstractContainerScreenMixin.java`（renderTooltip/mouseReleased HEAD 取消 + render TAIL）、`AbstractContainerMenuMixin.java`（clicked HEAD 取消）、`InventoryMixin.java`（getFreeSlot 跳槽）、`MouseHandlerMixin.java`（光标恢复）。
- 资源：`right_menu.mixins.json`、`assets/right_menu/lang/{zh_cn,en_us}.json`、`assets/right_menu/font/{smileysans.json,smileysans.ttf}`、`META-INF/mods.toml`、`build.gradle`。

## 4. 必须遵守的交互 / 渲染 / 网络约束（只留结论）
交互 / 按键：
- 事件/网络包/GUI 正确 side 判断；客户端类只在 client 段引用。坐标用 GUI 缩放后的鼠标坐标（渲染与命中同一变量），光标保持另用 glfw 窗口像素坐标，勿混用。
- 菜单期间锁定输入：原槽位 + 主手选中槽 `36 + selected`（非副手 45）；仅 SURVIVAL/ADVENTURE 生效。
- KeyMapping clickCount 仅在 `mc.screen == null` 累加（setScreen 会 releaseAll）；**界面内菜单键不能用 consumeClick**，须在 ScreenEvent.KeyPressed.Pre / InputEvent.Key 用 `getBoundKey`/`matches(keyCode,scanCode)` 比对；`consumeClick()` 用 while 清空。
- V 单路径 `onKeyPressed(KeyPressed.Pre, HIGHEST)`：`asRightMenuScreen != null && player/level 非空 && !isTypingScreen && 模式允许` 时 `TOGGLE_MODE.matches` 即 setCanceled + `toggleMenuMode()`；无界面不处理。`toggleKeyLatched` 忽略按住重复（action=2），在 onKeyReleased(Pre)/onInit/onClosing 清零。打字界面（Chat/KeyBinds/AbstractSignEdit/BookEdit/焦点 EditBox 且 `canConsumeInput()`，含铁砧改名）不拦截。
- 菜单快捷键 `onKeyPressed(HIGHEST)` 且 `menuOpen && subWindow==null`，命中即 setCanceled + `MenuDispatcher.trigger(entry)`，仅返回 true 才 `closeMenu()`，false 保留主菜单（SPLIT/DROP 开子窗口与点击一致）；未命中不拦截；F/Q/U/T 等默认键与原版重复但不拦截属预期。新增附属功能不注册快捷键（`shortcut()` 返回 null、纯功能名）。
- 鼠标按下优先级：当前最顶层窗口优先——NBT 窗口 → 拆分/丢弃子窗口 → 开关按钮 → 主菜单；两个窗口按下前先清残留拖动标志，命中与渲染统一用实时 `x/y`。窗口打开或拖动后落在窗口矩形内一律消费，不触发主菜单/开关按钮/底层槽位；只有点击最顶层窗口外部才关闭。
- 主菜单**禁止拖动**（左键直接命中项/空白 reset）；仅拆分/丢弃子窗口与属性/NBT 窗口保留顶部边缘拖动。子窗口/NBT 窗口打开时主菜单不显示悬停高亮。`openSubWindow`/`openNbtWindow` 互斥清理另一窗口状态，保持唯一顶层窗口。
- 拆分子窗口拖动区域用 `SUBWINDOW_TITLE_H`；关闭 X 命中优先于拖动；确认/拆分/丢弃逻辑不变。

渲染（层级关键）：
- 普通容器：只在 `render` 的 `@Inject(TAIL)` 绘制（`InventoryScreenMixin` 处理 InventoryScreen、`AbstractContainerScreenMixin.render` 处理其余，`instanceof InventoryScreen` 跳过防双画）。**禁止回退 `super.render` 阶段**（早于人物/槽位绘制必被遮挡）。
- Curios 屏幕（`CuriosScreen`/`CuriosScreenV2`）：其可见性按钮 `RenderButton` 在 `super.render` 之后手动绘制且 `disableDepthTest`，TAIL 抬 Z 无效；改由 `ScreenEvent.Render.Post`（最终绘制点）经 `MenuRenderer.renderOverlay` 绘制，`instanceof` 判断改用 `CuriosScreenCompat.isCuriosScreen` 类名前缀探测（不加载 Curios 类）；未装 Curios 恒 false。
- `GuiGraphics.fill` 用 RenderType.gui()（LEQUAL）默认 Z=0 会被人物/物品挡住；单独 disableDepthTest 无效（flush 重开 LEQUAL）。统一 `MenuRenderer.renderOverlay`：disableDepthTest → pushPose + translate(`MENU_Z_OFFSET=500`) → drawOverlay → popPose + enableDepthTest + setShaderColor(1,1,1,1)。Z 只改深度不改 X/Y，命中不变；fill/drawString 自带 TRANSLUCENT_TRANSPARENCY，无需处理混合。
- 原版 Tooltip 固定画在 Z=400，菜单 Z=500 更近 + `RenderTooltipEvent.Pre` 在 `menuOpen||subWindow!=null||nbtWindow!=null` 时统一 setCanceled（含 Curios 覆盖的 renderTooltip），双保险；关闭后悬停提示恢复。
- 子窗口靠 `SUBWINDOW_Z_OFFSET=100`（Z=600 > 主菜单 500 + Tooltip 400）盖住主菜单文字；NBT 窗口复用同一 Z=600；`subWindow==null`/`nbtWindow==null` 直接 return；手柄/-+ 按钮画在同一 pushPose 块内保持最上层。
- mouseReleased 注入目标返回 boolean，回调必须 `CallbackInfoReturnable<Boolean>` + `cir.setReturnValue(false)`，不能用 CallbackInfo/ci.cancel()（render/renderTooltip/clicked 返回 void，用 CallbackInfo）。
- GuiGraphics 1.20.1 无圆 API，`fillCircle` 逐行填充；手柄位置 `barX+round(barW*selected/total)` 与 `updateSelectedFromMouse` 线性映射互逆；容器统一用 `getSlotUnderMouse/getGuiLeft/getGuiTop/getXSize/getYSize`，不硬编码物品栏坐标。
- `menuW = min(maxW+16, max(1, screen.width-4))`、`menuX` 随之钳制；悬停右边缘与 `hitTestMenu` 统一 `mx < entryX + entryW`；`drawMenu` 先画整行悬停底色再画分割线/文字；文本单行 `drawString` 不折行。
- 主菜单项矩形：`entryX = menuX + MENU_BORDER_W`、`entryW = menuW - 2*MENU_BORDER_W`、`entryY = menuY + entry.relY()`、`entryH = ITEM_H`；悬停底色覆盖整行且不盖外框；文字从 `x + MENU_PADDING_X` 起按 `entryH` 与 `font.lineHeight` 垂直居中；命中统一 `entry.contains(mx,my)`。
- 分割线：同组小分割线 1px `DIVIDER=0xFF5A0000`、跨组大分割线 1px通栏 `BORDER=0xFF8B0000`；两者都不缩进（外框内侧满宽）、各自独立占 1px（`SMALL_DIVIDER_H=1`、`BIG_DIVIDER_H=1`），画在菜单项矩形之外并与相邻项贴合无空隙，不显示高亮、不可点击；`layoutMenuEntries` 据此算 `relY/menuH`，命中/拖动/子窗口自动同步。
- 窗口统一分区配色：外框 `WINDOW_BORDER=0xFF6E1010`、面板 `WINDOW_PANEL=0xFF141010`、标题栏 `WINDOW_TITLEBAR=0xFF4A1515`、内容区 `WINDOW_CONTENT=0xFF0A0808`、按钮栏 `WINDOW_BUTTONBAR=0xFF1E1414`、交互高亮 `WINDOW_HIGHLIGHT=0xFFC53030`、滚动条轨道 `SCROLL_TRACK=0xFF241818`、滚动条滑块 `SCROLL_THUMB=0xFF8B1A1A`；标题 `TITLE=0xFFF5EFE6`、NBT 正文 `NBT_TEXT=0xFFD8D0C6`、深灰禁用 `TEXT_DISABLED=0xFF555555`、手柄 `HANDLE=0xFFD6C7B0`。窗口标题/正文/按钮文字关闭 dropShadow（1.20.1 `GuiGraphics` 无 6 参 `drawCenteredString`，居中用 `font.width` 手算后 `drawString(...,false)`）。
- 字体渲染规则：得意黑文本一律用 `RightMenuFonts.smileySans(...)` 包装后按 `font.width/split(Component)` 测量与绘制；NBT 内容用 `NbtUtils.toPrettyComponent(tag).getString()` 折行并按 `enableScissor/disableScissor` 裁剪（上下各扩 `TEXT_CLIP_PAD`、`TEXT_TOP_INSET`、`LINE_H=14`），不溢出到滚动条/按钮/外框。

属性组与 NBT 窗口规则：
- 属性组 `right_menu:attributes` 以 `alwaysLast=true` 显式强制置底，排序比较器首列即 alwaysLast、不依赖 order 数值；以后新增任何功能组都排在属性组上方，尽量放在属性组上方。跨组大分割线由既有 `layoutMenuEntries` 按 group id 变化自动插入，属性组与上方只出现一条大分割线、不重复。
- NBT 窗口纯客户端本地打开：不发 RightMenuPacket、不请求服务端、不调用 `getOrCreateTag()`，只读快照 `ItemStack.copy()` 的 NBT（含 Curios 槽/工作站槽，不限背包索引）；无 NBT 或空 CompoundTag 正文居中显示「无 NBT 标签」并隐藏滚动条/箭头。
- 布局：默认 280×184、最小 240×160，标题栏 `TITLE_H=16`、底部按钮栏 `BUTTONBAR_H=28`、贴边 X `CLOSE_W=18`、确定 `CONFIRM_W=56×18`（右/下内边距 8）、滚动条交互区宽 12/滑块宽 5/箭头高 10、文本页 `PADDING=6`、`LINE_H=14`；坐标随窗口 `x/y` 偏移并钳制屏幕内，渲染与命中同一套 GUI 坐标。
- 命中优先级：NBT 窗口内贴边 X → 右下角确定 → 上/下箭头（`scrollBy(±1)`）→ 滑块/轨道（拖动 + 比例映射）→ 顶部边缘拖动；窗口内其它空白吞掉不穿透，窗口外点击/ESC/X/确定关闭整个右键菜单并 reset。
- 滚动：仅内容溢出（`maxScroll()>0`）时显示并响应滚动条/箭头/滚轮；文本页打开时一次性 `font.split` 折行缓存，滚动/箭头/拖动只改 `scrollOffset`（钳制 `[0,maxScroll]`）；滚轮打开时无条件取消（不穿透），仅鼠标在文本页/滚动条区域才 `scrollBy(±3)`。滚轮监听见 `RightMenuClientEvents.onMouseScrolled`（`ScreenEvent.MouseScrolled.Pre`）。
- 输入锁定：NBT 窗口打开时仅吞掉物品栏 GUI 操作，不发取消使用包、不中断进行中的物品使用；右键另一有物品槽位切换主菜单、不留残留；创造/旁观（模式切换）立即关闭。

网络 / 状态：
- USE/EQUIP/OPEN 发包，SPLIT/DROP 仅开子窗口确认再发包；JEI 查询/书签、欢迎信息、属性/NBT 窗口纯本地；Curios 装备/装饰/卸下、统一卸下走通用包服务端权威处理。
- startUse：目标非选中槽时备份主手换到 MAIN_HAND 后 startUsingItem；finishActiveUse 还原主手并把消耗结果放回原槽（inv.add/drop 兜底）。USE/EQUIP 客户端 `isAvailable` 与服务端起手均要求 `slot.container == player.getInventory()`（防把箱炉/工作台槽误当背包）。
- equip：`player.setItemSlot(equipSlot, newArmor)`，旧盔甲回源槽（srcIdx 0..35）；否则不播装备音效/不触发 GameEvent.EQUIP，LivingEquipmentChangeEvent 由 LivingEntity.tick 补发；音效链 ArmorItem 材质音效 → Equipable 默认 ARMOR_EQUIP_GENERIC。
- 拆分/丢弃确认：Forge `AbstractContainerScreen.mouseReleased` 首行 `super.mouseReleased(...)` 丢弃返回值，仅取消 Released.Pre 无效；`suppressNextRelease` 在 mouseReleased HEAD 取消整次释放，onClosing 兜底清除；`confirmSubWindow` selected<=0 直接 return。
- 使用中锁槽：`AbstractContainerMenuMixin.clicked` HEAD 在 ServerPlayer 且活动使用时 slotNum==lockedSlot 或 clickType==QUICK_MOVE 即 ci.cancel()，broadcastChanges 回滚预测；`InventoryMixin.getFreeSlot` 服务端跳过 lockedInvIndex，无空槽返回 -1 使 add=false、物品留地面不吞不复制。
- 服务端权威校验：`isValidSlotIndex`（0<=idx<slots.size()）在路由与处理器双重校验，非法 id/负数/越界忽略；`isSlotLockedByActiveUse` 覆盖 `use.slotIndex`/`lockedInvIndex`/`use.selectedSlot`，drop/split/equip 命中即拒；两方法公开供附属复用。`ServerActionRegistry.dispatch` 入口校验游戏模式。
- 卸下：经 `SlotUnequipRegistry` 按槽位能力判断（盔甲槽 36..40 `setItemSlot(..., EMPTY)`、Curios 普通槽 `setEquippedCurio(..., EMPTY)`、装饰槽 `getCosmeticStacks().setStackInSlot(..., EMPTY)`），空槽不显示、背包满写回原槽、不吞不复制；触发走通用包，处理后 `broadcastChanges` 并关菜单。
- Curios：仅玩家物品栏槽（container==Inventory 且 0..35），工作台自带槽不显示且服务端拒绝；`getItemStackSlots` 非空才显示，普通槽优先空 `setEquippedCurio`、全满交换，装饰槽走 `hasCosmetic()/getCosmeticStacks().setStackInSlot`（Curios tick 自动同步、无事件/属性）；整堆移入不吞不复制；不调用已弃用 `getLockedSlots()`/`isLocked()`；装备/替换/卸下成功播 `ICurio#getEquipSound(SlotContext)` 固有音效（无则回退 ARMOR_EQUIP_GENERIC），替换只播新饰品、背包满卸下不播。
- 子窗口 X/点外部/ESC 关闭统一 `ClientRightMenuState.reset()`（清 menuOpen/menuSlot/menuItems/subWindow/nbtWindow/menuDragging 等）；确认按钮本就 reset()。打开 JEI 界面触发 Closing 时 `preserveUseStateOnClose` 跳过 CANCEL 与清空 `useProgress`。

菜单扩展 API：
- `MenuAction`（`@OnlyIn(CLIENT)`）：`id()` 唯一 ResourceLocation；`group()`=`MenuGroup(id, order, alwaysLast)`（内置 CORE order=0、JEI=100、Curios=200、ATTRIBUTES `right_menu:attributes` order=0 alwaysLast=true）；`order()` 组内权重；`displayName(ctx)` Component；`shortcut()` 可选 KeyMapping（新附属一律 null）；`isAvailable(ctx)` false 隐藏；`isEnabled(ctx)` 非 use 类禁用即隐藏，use 类禁用保留深灰且点击/快捷键只弹 1.5s 提示；`trigger(ctx)` 返回 true 关主菜单、false 保留。`MenuActionContext` 提供 `screen/slot/stack/player`、`isUsing()`=`useProgress!=null`、`slotIndex()`/`containerSlotIndex()`。
- 注册 `MenuActionRegistry.register(action)`（客户端，重复 id 抛异常；内置 5 项+属性+卸下在 `BuiltinMenuActions` 静态初始化注册）；附属各自 `MenuGroup`，额外键位构造阶段 `registerExtraMapping` 并补 lang。`buildEntries` 按 `group.alwaysLast→group.order→group.id→action.order→action.id` 排序过滤隐藏；`layoutMenuEntries` 算 `relY/menuH`；命中按 `entry.relY`。
- 分发 `MenuDispatcher`：`handleMenuMousePressed`（点项/右键切槽/点空白 reset 不穿透，仅左键直接命中）、`matchShortcut`；禁用项统一 showToast，否则 `MenuAction.trigger(ctx)`。
- `RightMenuPacket(actionId, slotIndex, amount)` = `writeUtf + writeInt + writeInt`，解码 `readUtf`→`ResourceLocation.tryParse`（空/非法 null 忽略）；客户端只经 `MenuDispatcher.sendRequest` 发包，服务端 `RightMenuPacket.handle`→`ServerRightMenuActions.handle`→`ServerActionRegistry.dispatch`；内置 id `right_menu:{use,equip,open,split,drop,cancel,jei_show_recipes,jei_show_uses,jei_toggle_bookmark,curios_equip,curios_equip_cosmetic,curios_unequip,unequip}`。附属服务端处理器 `ServerActionRegistry.register(id, (player, slotIndex, amount) -> ...)`（公共类、不引用客户端类）并自行调用 `isValidSlotIndex`/`isSlotLockedByActiveUse`；纯本地查询/收藏/属性窗口直接在 trigger 执行。
- 不要改光标/按钮定位、渲染层级、子窗口滑块视觉。

## 5. 已知坑 & 待办
已知坑：
- 渲染：普通容器走 render TAIL、Curios 走 Render.Post（其可见性按钮 disableDepthTest 手动绘制，TAIL 抬 Z 无效）；禁用 `super.render` 阶段（会被遮挡）；菜单 Z=500、子窗口/NBT 窗口 Z=600、Tooltip Z=400；disableDepthTest 单独无效；Curios 类只用字符串探测不加载。
- Screen 打开期间 clickCount 不累加，菜单键与 V 必须走 KeyPressed.Pre；action=2 重复须锁存；打字界面/KeyBindsScreen 跳过 V。
- mouseReleased 返回 boolean，回调签名不可写错；拆分/丢弃确认必须抑制同一次释放，否则 carried 被放回/丢出。
- 锁槽须同时覆盖 clicked/QUICK_MOVE、getFreeSlot 与服务端处理器校验；解锁依赖 activeUseMap 移除，勿留永久卡槽。
- lang UTF-8 无 BOM、分类键 `right_menu`；光标用 glfw 窗口像素坐标勿与 GUI 坐标混用；超长标签仅钳制背景未裁剪文字、菜单高度未做屏幕高度钳制；通用注册表不强制槽位校验，附属须自行校验。
- 字体/资源路径大小写：`ResourceLocation` 路径只允许小写，`file` 不加 `font/` 前缀；字体回退提供器 `minecraft:include/default` 覆盖 ASCII/拉丁，若实测 CJK 缺字再考虑换 `minecraft:default`；得意黑 size/shift 与标题/按钮像素位置未经 runClient 实测，异常时微调 `size`/`shift` 或回退原版字体。
- 第三方 jar（JEI/Curios 及其本地 dev 依赖）为 SRG 生产 jar，dev official 映射，直接放 `run/mods` 会 `NoSuchMethodError`（JEI `Component.m_237110_`）或 `@Shadow field f_35978_ was not located` 等 Mixin 崩溃；须先 `remapLocalMods`，且这些 jar 仅本地/开发测试用，不得进入正式产物。FG7 无 `fg.deobf`/`createSrgToMcp`/`-Dmixin.env.refMapRemappingFile`，refmap 由 renamer 处理；Jar 须 Forge 版（Fabric 版不识别）；JEI 强制依赖 `mezz_config`（`[0.6.10,1.0.0)`）；Curios refmap 保留 SRG 亦可，Forge 运行时按 `formatDevMixinMappings.srg` 自动重映射。
- 构建/验证：`verifyDistribution`/`verifyResources` 为独立任务，不接入 `assemble/build/check`；修改 `build.gradle` 时校验逻辑自身不参与扫描（以“以下为纯静态验证任务定义”注释分隔）；离线构建若 mavenizer 报 launcher manifest 需联网，先联网刷新缓存一次。

待办（需用户实测，AI 无法交互 GUI）：
1. 各容器右键弹菜单与子窗口置顶于人物模型/盔甲槽/图标/耐久条/原版 Tooltip/Curios 可见性与标签按钮；点击/点空白关闭不穿透、右键切槽、V 与开关同步、ESC 关闭；创造/旁观不弹，箱子/熔炉同样生效。
2. 拆分确认物品持续悬停到下次点槽位、丢弃确认丢出指定数量；不吞/不复制/不卡。
3. 食物「使用」：主手进食动画/粒子/音效、进度条与幽灵占位在原槽、成品回原槽、关闭或取消 stopUsingItem 并还原主手、使用中向原槽手动/Shift/数字键/拖拽放入均被拒且不丢不复制。
4. 按键绑定分类与 6 键中文可改；载体界面 V 切换、长按不连跳；聊天/输入框/告示牌/成书/重绑界面按 V 不误触发；改键菜单文字与拦截同步。
5. F/R/C/Q/O 触发（R 不触发 JEI）、SPLIT/DROP 开子窗口后主菜单保留；使用中 USE 深灰且 F 只弹提示；「卸下」在盔甲/普通饰品/装饰槽显示、物品安全回背包、背包满保留原槽。
6. 装备播放材质音效、旧盔甲回原槽；Curios 装备/替换/装饰槽/卸下各播一次饰品固有音效、替换不叠播、背包满卸下不播；外观属性生效。
7. 拆分子窗口：手柄拖动 Z 线性变化与放大恢复、-/+ 加减 1 并钳制 0..总数；X/确认/拖顶/点外部关闭一并关主菜单；Z=0 确认无效；手柄/按钮始终最上层。
8. 工作站光标首次/再次/切换/关闭重开不跳中央；按钮不与槽位/标题重叠、点击不穿透。
9. 联机/伪造包：越界/负数 action 被忽略且不崩、锁槽物品 drop/split/equip 被拒；创造/旁观服务端全部操作被拒；`mc_develop` vanillaSource 未安装（精确核对需装源码包）。
10. JEI/Curios：`runClient` 确认 Mod List 出现且无 `NoSuchMethodError`、菜单出现 JEI/Curios 分组（配方/用途/收藏按状态、装备饰品/装饰饰品），点击后关主菜单或使用状态保留；无 JEI/Curios 时静默跳过。
11. 拒绝提示：生存模式下给盔甲附绑定诅咒后尝试替换/卸下、给 Curios 穿戴不满足 `canEquip` 条件或不可卸下的饰品时，客户端弹出「无法卸下该物品」/「无法装备该物品」/「无法替换该物品」并关闭菜单，物品不移动、不吞不复制；创造模式不弹菜单；服务端拒绝（如伪造包）同样提示且槽位不变。
12. 属性/NBT 窗口：右键「属性」打开，无 NBT 显示「无 NBT 标签」；滚动条/箭头/滑块拖动/滚轮在溢出时生效、不溢出时不穿透；标题栏拖动/贴边 X/确定/点外部/ESC 关闭；窗口置顶且主菜单不悬停不误触；字体无方块、无裁切/重叠；创造/旁观立即关闭。

每次结束必须更新 AGENTS.md

## 6. 版本记录
- 1.1：新增卸下/替换通用规则校验（`CuriosRules`、`SlotUnequipProvider#canUnequip`、盔甲绑定诅咒/`mayPickup` 校验）与服务端权威拒绝提示（`RightMenuToastPacket`、`ClientToastHandler`、`ClientRightMenuState.showToast(String)`）；修正 `curios` 装备/替换/装饰槽的槽位目标选择（首个空槽优先、全满替换）；源码树移除开发测试戒指（`DevCuriosItems`/`DevCurioRingItem`/`data/curios/tags/items/ring.json`/语言键）与 `InventoryScreenMixin` 残留调试日志；`verifyDistribution` 增加 `DevCurio*` 类检查；`API_VERSION` 仍为 1（仅新增默认方法，二进制兼容）。
- 1.0.1：公开兼容 API（`com.right.menu.api`）与 `docs/API.md` 收口；纯逻辑 helper 抽取（`logic/`）；新增离线静态验证任务 `verifyDistribution` / `verifyResources`；清理旧版根包重复类与本地路径；开发测试饰品仅在开发环境加载，`data/curios/**` 不进入正式 jar。
