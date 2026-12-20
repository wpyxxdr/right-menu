# right_menu 项目速览（Forge 1.20.1）

## 1. 项目基础
- 根目录：仓库根 `.`（本地开发目录路径因人而异，勿写入仓库）
- Forge 1.20.1 / Java 17 / Mojang（official）映射 / `mod_id = right_menu`
- `build.gradle`：`renamer.enableMixinRefmaps { config/source/jar/run }`；`right_menu.mixins.json` client 段 `InventoryScreenMixin`、`AbstractContainerScreenMixin`、`MouseHandlerMixin`，公共 `mixins` 段 `AbstractContainerMenuMixin`、`InventoryMixin`；refmap `right_menu.refmap.json`。
- 软依赖（`mods.toml`）：`jei`（`mandatory=false`、`[15.75.0,)`、`AFTER`、`CLIENT`）、`curios`（`mandatory=false`、`[5.14.0,)`、`AFTER`、`BOTH`）；未装时 compat 包不加载，静默跳过。

## 2. 构建注意事项
- 构建：`.\gradlew.bat build [--offline]`。存量警告仅 ResourceLocation / FMLJavaModLoadingContext 弃用，无 Mixin 描述符警告；均 BUILD SUCCESSFUL（mavenizer 校验 launcher manifest 需联网时 `--offline` 会失败，非代码问题）。
- manifest 拉取超时：复用本地缓存，勿反复联网重试。
- refmap 自动生成：dev `runClient` 由 `run()` 自动加 `--mixin.config`，生产 jar 由 `jar()` 自动写 `MixinConfigs` manifest 与 refmap。**禁止手写 MixinConfigs 或 `-Dmixin.config`**。
- `right_menu.refmap.json` 7 条（searge，包名省略 `net/minecraft/client/gui/screens/inventory/`）：`InventoryScreenMixin.render`/`AbstractContainerScreenMixin.render` → `m_88315_(GuiGraphics;IIF)V`；`renderTooltip` → `m_280072_(GuiGraphics;II)V`；`mouseReleased` → `m_6348_(DDI)Z`；`AbstractContainerMenuMixin.clicked` → `net/minecraft/world/inventory/AbstractContainerMenu;m_150399_(IILClickType;LPlayer;)V`；`MouseHandlerMixin.grabMouse`/`releaseMouse` → `m_91601_()V`/`m_91602_()V`；`InventoryMixin.getFreeSlot` 目标未混淆无条目。中间产物 `build/tmp/compileJava/compileJava-refmap.json`。
- lang：UTF-8 无 BOM，放 `src/main/resources/assets/right_menu/lang/{zh_cn,en_us}.json`；分类键 `right_menu`（KeyMapping 第 4 参数原样），键位键 `key.right_menu.*`，含 `item.right_menu.dev_test_ring`，en_us 兜底防原始键名。
- 本地模组：`compileOnly files('libs/{jei-1.20.1-forge-15.75.0.244,curios-forge-5.14.1+1.20.1}.jar')`；**禁 `fg.deobf`**（FG7 无此 API）、禁 implementation/runtimeOnly/远程 maven、禁打包第三方类。
- `.\gradlew.bat remapLocalMods --offline`：用 `renamer.classes('remapLocalMod_<安全名>')`（`reverse + naiveSrg + accessTransformers`、`archiveClassifier=''`、映射走 `renamer.mappings`=`minecraft.dependency.toSrgFile`）把 `libs/*.jar` 从 SRG→official 输出到 `run/mods/` 同名 jar；新增 Forge jar 后执行一次，不从 `assemble` 自动触发。`libs/` 现 3 个（jei / mezz_config / curios），均已重映射。

## 3. 已实现功能 & 关键文件
功能：
- 载体：`screen instanceof AbstractContainerScreen<?>`（物品栏/创造/工作站/箱炉/Curios/任意模组容器）均生效；`asRightMenuScreen` 统一判断，打字界面与暂停/标题界面除外。`enabled` 全局不随切屏重置；开关按钮在 Init.Post 动态 add、按容器左上+尺寸 `clampToScreen` 置于顶部外侧，每帧读 `enabled` 同步，切屏不残留。
- 右键物品弹菜单；`V` 仅在载体界面且非打字界面经 `KeyPressed.Pre` 切换（无界面/暂停按 V 无效），`toggleMenuMode()` = `reset()` + `toggle()`。
- 内置菜单项：使用(F)、装备/替换(R)、拆分(C)、丢弃(Q)、打开工作站(O)、卸下（纯文字）；标签「功能名（当前绑定键）」改键动态更新。
- 使用中不可中断、禁用项深灰、F 或点击禁用项只弹 50% 透明「正在使用物品」提示框并 1.5 秒淡出；弓/弩/谜语类不显示使用项。
- 使用动画走主手；装备走 `setItemSlot` 播材质音效/GameEvent.EQUIP；拆分/丢弃确认后 carried 悬停，子窗口复用同一组件，X/点外部/ESC 关闭时一并 `reset()` 主菜单。
- 拆分子窗口数量进度条：-/+ 与可拖手柄，`selected` 钳制 0..总数，Z=0 确认无效，手柄/按钮在子窗口最上层。
- 使用中锁槽（客户端点击/QUICK_MOVE 拦截 + 服务端 `getFreeSlot` 跳过 + 处理器校验），完成/取消/登出解锁。
- 工作站光标保持：`CursorPreserver` OPEN 记录 → `MouseHandlerMixin` grabMouse/releaseMouse 居中后恢复 → Init.Post `end()`，窗口像素坐标。
- 扩展 API：内置项迁移至注册表，通用 id/包/服务端处理器注册点，分组、分割线、排序、统一分发。
- JEI（客户端）：`right_menu:jei`（order=100）查看配方(U)/查看用途(T)/收藏·取消收藏，按焦点/书签状态显示，纯本地不发包。
- Curios（双端）：`right_menu:curios`（order=200）装备饰品/替换饰品/装备到装饰饰品栏（纯文字无快捷键）；仅玩家物品栏槽，服务端通用包权威处理，整堆装备/交换、旧饰品回原槽、播饰品固有音效。
- 统一卸下：CORE 组「卸下」，经 `SlotUnequipRegistry` 按槽位能力判断（盔甲槽 36..40、Curios 普通/装饰槽），物品安全回背包，背包满保留原槽。
- 游戏模式：仅 SURVIVAL/ADVENTURE 可用；创造/旁观隐藏按钮、V 无效、右键不弹、菜单立即 reset，服务端 `dispatch` 统一拒绝。
- 进入世界欢迎信息：`ServerPlayer` 发送，蓝色「作者」可点击链接（B站 503831146）。
- dev 测试饰品 `right_menu:dev_test_ring`：仅 dev 且装 Curios 时注册，创造模式工具页可见，`jar` 排除 `data/curios/**`。

关键文件（`src/main/java/com/right/menu/`）：
- `RightMenuMod.java`（MOD_ID；commonSetup 调 `ensureRegistered()`/`CuriosCompat.registerServer()`；构造器注册欢迎事件与 dev 物品）、`RightMenuClientEvents.java`（Init/鼠标三事件/onKeyPressed(HIGHEST)/onKeyReleased/onClosing/onClientTick/onRenderPost/asRightMenuScreen/toggleMenuMode/isTypingScreen/isMenuGameModeAllowed/toggleKeyLatched）、`ClientRightMenuState.java`（状态/布局/hitTest 委托 `MenuDispatcher`、closeMenu/reset/toggle/confirmSubWindow/showToast/activeScreen/preserveUseStateOnClose/SubWindow）、`RightMenuKeyMappings.java`（6 内置键 + `registerExtraMapping`/CATEGORY/getBoundKey/Name）。
- `MenuRenderer.java`（drawOverlay 顺序 drawUseProgress→drawMenu→drawSubWindow→drawToast；drawSliderHandle/drawStepButton/fillCircle；`MENU_Z_OFFSET=500`、`HANDLE=0xFFD6C7B0`、`BIG_DIVIDER_H=2`、小分割线 `DIVIDER=0xFF5A0000` 缩进 6、大分割线 `BORDER=0xFF8B0000` 1px 通栏）；`ToggleButton.java`、`CursorPreserver.java`、`RightMenuPlayerEvents.java`、`RightMenuGameModes.java`（`isAllowed(GameType)` 仅 SURVIVAL/ADVENTURE）、`CuriosScreenCompat.java`（类名前缀字符串探测 CuriosScreen，不加载 Curios 类）。
- `ServerRightMenuActions.java`（startUse/finishActiveUse/equip/unequipArmor/ActiveUse/槽位校验与锁槽查询/静态块注册内置处理器）、`ServerActionRegistry.java`（`dispatch` 校验游戏模式与 id）。
- 扩展 API：`MenuAction.java`/`MenuActionContext.java`/`MenuGroup.java`/`MenuEntry.java`/`MenuActionRegistry.java`/`BuiltinMenuActions.java`/`MenuDispatcher.java`（客户端）；`RightMenuActionIds.java`/`RightMenuPacket.java`/`ServerActionHandler.java`（公共/服务端安全）。
- 卸下：`SlotUnequipProvider.java`/`SlotUnequipRegistry.java`（可扩展能力注册表）。
- `compat/jei/`：`RightMenuJeiPlugin.java`（`@JeiPlugin` uid `right_menu:jei`）、`JeiMenuActions.java`、`JeiCompat.java`。`compat/curios/`：`CuriosCompat.java`、`ServerCuriosActions.java`、`CuriosMenuActions.java`、`DevCurioRingItem.java`/`DevCuriosItems.java`。
- Mixin：`InventoryScreenMixin.java`（render TAIL 抬 Z→`MenuRenderer.renderOverlay`）、`AbstractContainerScreenMixin.java`（renderTooltip/mouseReleased HEAD 取消 + render TAIL）、`AbstractContainerMenuMixin.java`（clicked HEAD 取消）、`InventoryMixin.java`（getFreeSlot 跳槽）、`MouseHandlerMixin.java`（光标恢复）。
- 资源：`right_menu.mixins.json`、`assets/right_menu/lang/{zh_cn,en_us}.json`、`META-INF/mods.toml`、`data/curios/tags/items/ring.json`（仅 dev）、`build.gradle`。

## 4. 必须遵守的交互 / 渲染 / 网络约束（只留结论）
交互 / 按键：
- 事件/网络包/GUI 正确 side 判断；客户端类只在 client 段引用。坐标用 GUI 缩放后的鼠标坐标（渲染与命中同一变量），光标保持另用 glfw 窗口像素坐标，勿混用。
- 菜单期间锁定输入：原槽位 + 主手选中槽 `36 + selected`（非副手 45）；仅 SURVIVAL/ADVENTURE 生效。
- KeyMapping clickCount 仅在 `mc.screen == null` 累加（setScreen 会 releaseAll）；**界面内菜单键不能用 consumeClick**，须在 ScreenEvent.KeyPressed.Pre / InputEvent.Key 用 `getBoundKey`/`matches(keyCode,scanCode)` 比对；`consumeClick()` 用 while 清空。
- V 单路径 `onKeyPressed(KeyPressed.Pre, HIGHEST)`：`asRightMenuScreen != null && player/level 非空 && !isTypingScreen && 模式允许` 时 `TOGGLE_MODE.matches` 即 setCanceled + `toggleMenuMode()`；无界面不处理。`toggleKeyLatched` 忽略按住重复（action=2），在 onKeyReleased(Pre)/onInit/onClosing 清零。打字界面（Chat/KeyBinds/AbstractSignEdit/BookEdit/焦点 EditBox 且 `canConsumeInput()`，含铁砧改名）不拦截。
- 菜单快捷键 `onKeyPressed(HIGHEST)` 且 `menuOpen && subWindow==null`，命中即 setCanceled + `MenuDispatcher.trigger(entry)`，仅返回 true 才 `closeMenu()`，false 保留主菜单（SPLIT/DROP 开子窗口与点击一致）；未命中不拦截；F/Q/U/T 等默认键与原版重复但不拦截属预期。新增附属功能不注册快捷键（`shortcut()` 返回 null、纯功能名）。

渲染（层级关键）：
- 普通容器：只在 `render` 的 `@Inject(TAIL)` 绘制（`InventoryScreenMixin` 处理 InventoryScreen、`AbstractContainerScreenMixin.render` 处理其余，`instanceof InventoryScreen` 跳过防双画）。**禁止回退 `super.render` 阶段**（早于人物/槽位绘制必被遮挡）。
- Curios 屏幕（`CuriosScreen`/`CuriosScreenV2`）：其可见性按钮 `RenderButton` 在 `super.render` 之后手动绘制且 `disableDepthTest`，TAIL 抬 Z 无效；改由 `ScreenEvent.Render.Post`（最终绘制点）经 `MenuRenderer.renderOverlay` 绘制，`instanceof` 判断改用 `CuriosScreenCompat.isCuriosScreen` 类名前缀探测（不加载 Curios 类）；未装 Curios 恒 false。
- `GuiGraphics.fill` 用 RenderType.gui()（LEQUAL）默认 Z=0 会被人物/物品挡住；单独 disableDepthTest 无效（flush 重开 LEQUAL）。统一 `MenuRenderer.renderOverlay`：disableDepthTest → pushPose + translate(`MENU_Z_OFFSET=500`) → drawOverlay → popPose + enableDepthTest + setShaderColor(1,1,1,1)。Z 只改深度不改 X/Y，命中不变；fill/drawString 自带 TRANSLUCENT_TRANSPARENCY，无需处理混合。
- 原版 Tooltip 固定画在 Z=400，菜单 Z=500 更近 + `RenderTooltipEvent.Pre` 在 `menuOpen||subWindow!=null` 时统一 setCanceled（含 Curios 覆盖的 renderTooltip），双保险；关闭后悬停提示恢复。
- 子窗口靠 `SUBWINDOW_Z_OFFSET=100`（Z=600 > 主菜单 500 + Tooltip 400）盖住主菜单文字；`subWindow==null` 时 drawSubWindow 直接 return；手柄/-+ 按钮画在同一 pushPose 块内保持最上层；坐标/拖动/命中不受 Z 影响。
- mouseReleased 注入目标返回 boolean，回调必须 `CallbackInfoReturnable<Boolean>` + `cir.setReturnValue(false)`，不能用 CallbackInfo/ci.cancel()（render/renderTooltip/clicked 返回 void，用 CallbackInfo）。
- GuiGraphics 1.20.1 无圆 API，`fillCircle` 逐行填充；手柄位置 `barX+round(barW*selected/total)` 与 `updateSelectedFromMouse` 线性映射互逆；容器统一用 `getSlotUnderMouse/getGuiLeft/getGuiTop/getXSize/getYSize`，不硬编码物品栏坐标。
- `menuW = min(maxW+16, max(1, screen.width-4))`、`menuX` 随之钳制；悬停右边缘与 `hitTestMenu` 统一 `mx < x + w`；`drawMenu` 先画悬停底色再画分割线；文本单行 `drawString` 不折行。
- 分割线：同组小分割线 1px `DIVIDER=0xFF5A0000` 缩进 6 不额外占高；跨组大分割线 1px 通栏 `BORDER=0xFF8B0000`、`BIG_DIVIDER_H=2` 额外占高；`layoutMenuEntries` 据此算 `relY/menuH`，命中/拖动/子窗口自动同步，大分割线空白不可点。

网络 / 状态：
- USE/EQUIP/OPEN 发包，SPLIT/DROP 仅开子窗口确认再发包；JEI 查询/书签、欢迎信息纯本地；Curios 装备/装饰/卸下、统一卸下走通用包服务端权威处理。
- startUse：目标非选中槽时备份主手换到 MAIN_HAND 后 startUsingItem；finishActiveUse 还原主手并把消耗结果放回原槽（inv.add/drop 兜底）。USE/EQUIP 客户端 `isAvailable` 与服务端起手均要求 `slot.container == player.getInventory()`（防把箱炉/工作台槽误当背包）。
- equip：`player.setItemSlot(equipSlot, newArmor)`，旧盔甲回源槽（srcIdx 0..35）；否则不播装备音效/不触发 GameEvent.EQUIP，LivingEquipmentChangeEvent 由 LivingEntity.tick 补发；音效链 ArmorItem 材质音效 → Equipable 默认 ARMOR_EQUIP_GENERIC。
- 拆分/丢弃确认：Forge `AbstractContainerScreen.mouseReleased` 首行 `super.mouseReleased(...)` 丢弃返回值，仅取消 Released.Pre 无效；`suppressNextRelease` 在 mouseReleased HEAD 取消整次释放，onClosing 兜底清除；`confirmSubWindow` selected<=0 直接 return。
- 使用中锁槽：`AbstractContainerMenuMixin.clicked` HEAD 在 ServerPlayer 且活动使用时 slotNum==lockedSlot 或 clickType==QUICK_MOVE 即 ci.cancel()，broadcastChanges 回滚预测；`InventoryMixin.getFreeSlot` 服务端跳过 lockedInvIndex，无空槽返回 -1 使 add=false、物品留地面不吞不复制。
- 服务端权威校验：`isValidSlotIndex`（0<=idx<slots.size()）在路由与处理器双重校验，非法 id/负数/越界忽略；`isSlotLockedByActiveUse` 覆盖 `use.slotIndex`/`lockedInvIndex`/`use.selectedSlot`，drop/split/equip 命中即拒；两方法公开供附属复用。`ServerActionRegistry.dispatch` 入口校验游戏模式。
- 卸下：经 `SlotUnequipRegistry` 按槽位能力判断（盔甲槽 36..40 `setItemSlot(..., EMPTY)`、Curios 普通槽 `setEquippedCurio(..., EMPTY)`、装饰槽 `getCosmeticStacks().setStackInSlot(..., EMPTY)`），空槽不显示、背包满写回原槽、不吞不复制；触发走通用包，处理后 `broadcastChanges` 并关菜单。
- Curios：仅玩家物品栏槽（container==Inventory 且 0..35），工作台自带槽不显示且服务端拒绝；`getItemStackSlots` 非空才显示，普通槽优先空 `setEquippedCurio`、全满交换，装饰槽走 `hasCosmetic()/getCosmeticStacks().setStackInSlot`（Curios tick 自动同步、无事件/属性）；整堆移入不吞不复制；不调用已弃用 `getLockedSlots()`/`isLocked()`；装备/替换/卸下成功播 `ICurio#getEquipSound(SlotContext)` 固有音效（无则回退 ARMOR_EQUIP_GENERIC），替换只播新饰品、背包满卸下不播。
- 子窗口 X/点外部/ESC 关闭统一 `ClientRightMenuState.reset()`（清 menuOpen/menuSlot/menuItems/subWindow/menuDragging）；确认按钮本就 reset()。打开 JEI 界面触发 Closing 时 `preserveUseStateOnClose` 跳过 CANCEL 与清空 `useProgress`。

菜单扩展 API：
- `MenuAction`（`@OnlyIn(CLIENT)`）：`id()` 唯一 ResourceLocation；`group()`=`MenuGroup(id, order)`（内置 CORE order=0、JEI=100、Curios=200）；`order()` 组内权重；`displayName(ctx)` Component；`shortcut()` 可选 KeyMapping（新附属一律 null）；`isAvailable(ctx)` false 隐藏；`isEnabled(ctx)` 非 use 类禁用即隐藏，use 类禁用保留深灰且点击/快捷键只弹 1.5s 提示；`trigger(ctx)` 返回 true 关主菜单、false 保留。`MenuActionContext` 提供 `screen/slot/stack/player`、`isUsing()`=`useProgress!=null`、`slotIndex()`/`containerSlotIndex()`。
- 注册 `MenuActionRegistry.register(action)`（客户端，重复 id 抛异常；内置 5 项+卸下在 `BuiltinMenuActions` 静态初始化注册）；附属各自 `MenuGroup`，额外键位构造阶段 `registerExtraMapping` 并补 lang。`buildEntries` 按 `group.order→group.id→action.order→action.id` 排序过滤隐藏；`layoutMenuEntries` 算 `relY/menuH`；命中按 `entry.relY`。
- 分发 `MenuDispatcher`：`handleMenuMousePressed`（标题拖动/点项/右键切槽/点空白 reset 不穿透）、`handleDragRelease`、`matchShortcut`；禁用项统一 showToast，否则 `MenuAction.trigger(ctx)`。
- `RightMenuPacket(actionId, slotIndex, amount)` = `writeUtf + writeInt + writeInt`，解码 `readUtf`→`ResourceLocation.tryParse`（空/非法 null 忽略）；客户端只经 `MenuDispatcher.sendRequest` 发包，服务端 `RightMenuPacket.handle`→`ServerRightMenuActions.handle`→`ServerActionRegistry.dispatch`；内置 id `right_menu:{use,equip,open,split,drop,cancel,jei_show_recipes,jei_show_uses,jei_toggle_bookmark,curios_equip,curios_equip_cosmetic,curios_unequip,unequip}`。附属服务端处理器 `ServerActionRegistry.register(id, (player, slotIndex, amount) -> ...)`（公共类、不引用客户端类）并自行调用 `isValidSlotIndex`/`isSlotLockedByActiveUse`；纯本地查询/收藏直接在 trigger 执行。
- 不要改光标/按钮定位、渲染层级、子窗口滑块视觉。

视觉常量：黑底 `0xFF000000`、暗红框/大分割线 `0xFF8B0000`、小分割线 `0xFF5A0000`、深灰禁用 `0xFF555555`、深红悬停、手柄 `0xFFD6C7B0`；提示框 50% 透明、1.5 秒淡出。

## 5. 已知坑 & 待办
已知坑：
- 渲染：普通容器走 render TAIL、Curios 走 Render.Post（其可见性按钮 disableDepthTest 手动绘制，TAIL 抬 Z 无效）；禁用 `super.render` 阶段（会被遮挡）；菜单 Z=500、子窗口 Z=600、Tooltip Z=400；disableDepthTest 单独无效；Curios 类只用字符串探测不加载。
- Screen 打开期间 clickCount 不累加，菜单键与 V 必须走 KeyPressed.Pre；action=2 重复须锁存；打字界面/KeyBindsScreen 跳过 V。
- mouseReleased 返回 boolean，回调签名不可写错；拆分/丢弃确认必须抑制同一次释放，否则 carried 被放回/丢出。
- 锁槽须同时覆盖 clicked/QUICK_MOVE、getFreeSlot 与服务端处理器校验；解锁依赖 activeUseMap 移除，勿留永久卡槽。
- lang UTF-8 无 BOM、分类键 `right_menu`；光标用 glfw 窗口像素坐标勿与 GUI 坐标混用；超长标签仅钳制背景未裁剪文字、菜单高度未做屏幕高度钳制；通用注册表不强制槽位校验，附属须自行校验。
- 第三方 jar（JEI/Curios/mezz_config）为 SRG 生产 jar，dev official 映射，直接放 `run/mods` 会 `NoSuchMethodError`（JEI `Component.m_237110_`）或 `@Shadow field f_35978_ was not located` 等 Mixin 崩溃；须先 `remapLocalMods`。FG7 无 `fg.deobf`/`createSrgToMcp`/`-Dmixin.env.refMapRemappingFile`，refmap 由 renamer 处理；Jar 须 Forge 版（Fabric 版不识别）；JEI 强制依赖 `mezz_config`（`[0.6.10,1.0.0)`）；Curios refmap 保留 SRG 亦可，Forge 运行时按 `formatDevMixinMappings.srg` 自动重映射。

待办（需用户实测，AI 无法交互 GUI）：
1. 各容器右键弹菜单与子窗口置顶于人物模型/盔甲槽/图标/耐久条/原版 Tooltip/Curios 可见性与标签按钮；点击/点空白关闭不穿透、右键切槽、拖动、V 与开关同步、ESC 关闭；创造/旁观不弹，箱子/熔炉同样生效。
2. 拆分确认物品持续悬停到下次点槽位、丢弃确认丢出指定数量；不吞/不复制/不卡。
3. 食物「使用」：主手进食动画/粒子/音效、进度条与幽灵占位在原槽、成品回原槽、关闭或取消 stopUsingItem 并还原主手、使用中向原槽手动/Shift/数字键/拖拽放入均被拒且不丢不复制。
4. 按键绑定分类与 6 键中文可改；载体界面 V 切换、长按不连跳；聊天/输入框/告示牌/成书/重绑界面按 V 不误触发；改键菜单文字与拦截同步。
5. F/R/C/Q/O 触发（R 不触发 JEI）、SPLIT/DROP 开子窗口后主菜单保留；使用中 USE 深灰且 F 只弹提示；「卸下」在盔甲/普通饰品/装饰槽显示、物品安全回背包、背包满保留原槽。
6. 装备播放材质音效、旧盔甲回原槽；Curios 装备/替换/装饰槽/卸下各播一次饰品固有音效、替换不叠播、背包满卸下不播；外观属性生效。
7. 拆分子窗口：手柄拖动 Z 线性变化与放大恢复、-/+ 加减 1 并钳制 0..总数；X/确认/拖顶/点外部关闭一并关主菜单；Z=0 确认无效；手柄/按钮始终最上层。
8. 工作站光标首次/再次/切换/关闭重开不跳中央；按钮不与槽位/标题重叠、点击不穿透。
9. 联机/伪造包：越界/负数 action 被忽略且不崩、锁槽物品 drop/split/equip 被拒；创造/旁观服务端全部操作被拒；`mc_develop` vanillaSource 未安装（精确核对需装源码包）。
10. JEI/Curios：`runClient` 确认 Mod List 出现且无 `NoSuchMethodError`、菜单出现 JEI/Curios 分组（配方/用途/收藏按状态、装备饰品/装饰饰品），点击后关主菜单或使用状态保留；无 JEI/Curios 时静默跳过。
11. dev 戒指：创造页可见、`/give @s right_menu:dev_test_ring`、按 G 见 ring 槽；移除 Curios 后静默跳过；正式环境不出现 dev 戒指与 `data/curios`。

每次结束必须更新 AGENTS.md

## 6. 属性（查看 NBT）——本会话实现（框架）

修改文件：
- `MenuGroup.java`：record 增加 `boolean alwaysLast` 字段（保留 2 参便捷构造，默认 false）；新增 `ATTRIBUTES` 组（`right_menu:attributes`，order=0，alwaysLast=true）。
- `MenuActionRegistry.java`：排序比较器首列改为 `a.group().alwaysLast()`（Boolean false&lt;true），alwaysLast 组显式置底，不靠 order 数值。
- `BuiltinMenuActions.java`：注册内置纯文本「属性」项（id `right_menu:attributes`、group=ATTRIBUTES、无快捷键、isUseAction=false、isAvailable=有物品即显示）；trigger 本地开 NBT 窗口并 closeMenu、返回 false 避免调用方 reset 清掉窗口。
- `NbtViewWindow.java`（新增）：窗口/布局常量与子区域矩形（贴边扁平 X、右下角确定、文本页、右侧滚动条轨道+上下箭头），`layout()` 随拖动偏移并钳制屏幕内，`computeLines()` 读只读 NBT 并按文本页宽折行。
- `ClientRightMenuState.java`：新增 `nbtWindow` 状态；`reset()` 清之；`openNbtWindow()` 本地打开（快照 `ItemStack.copy()`、格式化折行、closeMenu）。
- `MenuRenderer.java`：`drawOverlay` 增加 `drawNbtWindow`（黑底+深红细外框、贴边白 X、确定按钮、文本页按行绘制裁剪、滚动条预留），抬 Z=600（SUBWINDOW_Z_OFFSET）。
- `RightMenuClientEvents.java`：onMousePressed/onMouseDragged/onMouseReleased/onKeyPressed(ESC)/onRenderTooltip/onClientTick 接入 nbtWindow；新增 `handleNbtWindowPress`（命中优先级：贴边 X→确定→滚动条预留→顶部拖动→窗口内空白吞掉→窗口外关闭；右键另一有物品槽位切换主菜单）。

窗口/分组结论：
- 规则：属性组 `right_menu:attributes` 以 `alwaysLast=true` 显式强制置底，排序比较器首列即 alwaysLast、不依赖 order 数值；以后新增任何功能组都排在属性组上方，尽量放在属性组上方。跨组大分割线由既有 `layoutMenuEntries` 按 group id 变化自动插入，属性组与上方只出现一条大分割线、不重复。
- NBT 窗口纯客户端本地打开：不发 RightMenuPacket、不请求服务端、不调用 getOrCreateTag()，只读快照 ItemStack 的 NBT（含 Curios 槽/工作站槽，不限背包索引）；无 NBT 或空 CompoundTag 统一显示「无 NBT 标签」。
- 布局常量：DEFAULT 320×200、MIN 200×120、贴边 X 18×12（右/顶贴边与外框重合、不跳出）、确定 60×18（右/下边距 8）、滚动条宽 8 + 上下箭头高 8、文本页 PADDING=4、拖动条高 12。坐标全部随窗口 x/y 偏移，渲染与命中同一套 GUI 坐标。
- 命中优先级：贴边扁平 X → 右下角确定 → 预留滚动条 → 顶部边缘拖动；X 与外框重合且命中优先于拖动。
- 输入锁定：NBT 窗口打开时仅吞掉物品栏 GUI 操作（不穿透），不发取消使用包、不中断进行中的物品使用；点击空白/ESC/X/确定均 reset 关窗口并关整个右键菜单；右键另一有物品槽位切换主菜单、不留残留；创造/旁观（模式切换）立即关闭。
- 渲染层级：复用 renderOverlay（disableDepthTest）+ SUBWINDOW_Z_OFFSET=600，最上层，不被人物模型/盔甲槽/Curios 按钮/Tooltip 遮挡；Tooltip 抑制条件已加 nbtWindow。

待会话 B 细化项：
1. 文本页实际滚动：本会话仅渲染可见行并预留右侧滚动条轨道与上下箭头，未实现滚动拖动/滚轮；会话 B 需在既有轨道/箭头矩形基础上实现滚动偏移、内容钳制与命中。
2. 确定按钮悬停视觉：当前确定按钮沿用深红底（HOVER==BORDER 同色），悬停无明暗区分；如需更明显深红悬停高亮，会话 B 可补充一个更亮的悬停色常量。
3. 贴边 X 的白色叉当前为逐像素对角线，如需加粗/抗锯齿可换成字体字形或更精细线段。
4. 属性菜单项显示名当前硬编码中文「属性」（与既有内置项一致）；如需多语言可补 lang 键。
5. 超长 NBT/大标签的性能与行数上限未处理（本会话按窗口宽度折行、按高度裁剪渲染）。

## 7. 属性（查看 NBT）——会话 B 完成（滚动交互）

修改文件：
- `NbtViewWindow.java`：新增 `LINE_H=9`/`THUMB_MIN_H=8` 常量与滚动状态（`scrollOffset`、`draggingScrollbar`、滑块几何 `thumbY/thumbH`）；新增 `visibleLines()/maxScroll()/clampScroll()/scrollBy()/layoutThumb()/updateScrollFromThumb()`，`layout()` 末尾调用 `layoutThumb()` 使拖动窗口后滑块几何与命中同步。
- `ClientRightMenuState.java`：`openNbtWindow()` 在 `computeLines()` 后追加 `clampScroll()` 初始化滚动与滑块。
- `MenuRenderer.java`：`drawNbtWindow()` 文本页改用 `GuiGraphics.enableScissor/disableScissor` 裁剪到文本页矩形（finally 恢复），按 `scrollOffset + visibleLines()` 绘制可见行；滚动条画轨道（深灰）+ 深红滑块 + 上下箭头（新增 `drawScrollArrow`，白色小三角）；删除未用的 `FormattedCharSequence` import。
- `RightMenuClientEvents.java`：`handleNbtWindowPress` 命中优先级扩展为贴边 X → 确定 → 上/下箭头（`scrollBy(±1)`）→ 滑块/轨道（`draggingScrollbar` 启动 + `updateScrollFromThumb` 比例映射）→ 顶部边缘拖动；`onMouseDragged` 增加滚动条拖动分支；`onMouseReleased` 增加 `draggingScrollbar` 收尾（只清标志、不触发点外部关闭、不穿透）；新增 `onMouseScrolled`（`ScreenEvent.MouseScrolled.Pre`）。

滚动交互结论：
- 文本页只读无外框，打开时一次性 `font.split` 按 `textW` 折行缓存，之后滚动/箭头/拖动只改 `scrollOffset` 不重算；`enableScissor/disableScissor` 保证长行/多行/拖动后不溢出到滚动条/X/确定/外框。
- 滚动条占右上角 X 与右下角确定之间的中段：上下箭头在轨道两端、不与 X/确定/外框重叠；`scrollOffset` 钳制 `[0, maxScroll]`，`maxScroll = lines - visibleLines`，内容不足一页时箭头无效、滑块铺满轨道不越界，内容极多时滑块最小 8px、`updateScrollFromThumb` 与 `layoutThumb` 线性互逆不越界。
- 命中优先级：贴边扁平 X 命中优先关闭、确定命中优先关闭、滚动条/箭头命中优先滚动、文本页滚轮滚动、仅顶部 `DRAG_H` 触发窗口拖动；滚动条拖动与窗口拖动各自独立标志，拖滚动条窗口不跟跑、点 X 不误触发拖动。
- 滚轮：NBT 窗口打开时 `onMouseScrolled` 无条件 `setCanceled`（不穿透物品栏/Curios），仅鼠标在文本页/滚动条区域才 `scrollBy(±3)`；窗口关闭后恢复原版滚轮。
- 纯客户端只读不变：不改 NBT/物品、不发移动包、不打断使用中状态；创造/旁观禁用、输入锁定、点空白/ESC 关闭、渲染置顶、单行菜单项等既有行为均未退化；其余菜单项/大分割线/Curios/JEI/工作站/V 键/服务端槽位事务未改动。

## 8. 点击穿透 / 主菜单禁用拖动 / 窗口标题 / 得意黑字体（本会话）

修改文件：
- `MenuDispatcher.java`：删除主菜单顶部拖动（`handleMenuMousePressed` 不再进 `DRAG_H` 分支，左键直接命中测试）、删除 `handleDragRelease`。
- `ClientRightMenuState.java`：删除 `menuDragging/menuDragMoved/menuDragOffX/menuDragOffY` 状态与 `reset()/closeMenu()` 里的清理。
- `RightMenuClientEvents.java`：删除 `onMouseDragged/onMouseReleased/onClientTick/onMousePressed` 中的 menuDragging 分支与引用。
- `MenuRenderer.java`：新增标题色 `TITLE=0xFFF5EFE6`、NBT 内容色 `NBT_TEXT=0xFFD8D0C6`；`drawMenu` 悬停高亮在 `subWindow!=null||nbtWindow!=null` 时抑制；`drawSubWindow` 顶部加标题「拆分/丢弃」；`drawNbtWindow` 顶部加标题「NBT标签」、内容文本改 `NBT_TEXT`；关闭 X 由逐像素对角线改为得意黑字形「X」（`drawCloseX`）。
- `NbtViewWindow.java`：新增 `TITLE_H=14`；`textY/scrollUpY` 由 `y+CLOSE_H+2` 改 `y+TITLE_H+2`；`computeLines` 改用 `RightMenuFonts.smileySans(...)` 折行（含「无 NBT 标签」），移除未用的 Component import。
- `RightMenuFonts.java`（新增）：`SMILEY_SANS`/`SMILEY_SANS_STYLE`/`smileySans(String)`。
- `assets/right_menu/font/smiley_sans.json`：`type` 修正为 `"ttf"`（原 `minecraft:ttf` 会解析失败）、`file` 保持 `right_menu:SmileySans-Oblique.ttf`。

结论：
- 点击穿透：子窗口/属性窗口打开时 `onMousePressed` 已按 subWindow→nbtWindow→menuOpen 优先级路由，主菜单点击/右键切槽/快捷键本就不命中；本次补上 `drawMenu` 悬停抑制，使被盖住的主菜单不再显示悬停高亮。点击窗口外仍按既定规则 reset 关闭，不穿透到主菜单项或底层槽位。
- 主菜单禁用拖动：删除顶部拖动后左键点击任意菜单区域直接命中测试；仅属性/NBT 窗口与拆分/丢弃子窗口保留顶部拖动，关闭按钮命中优先级不变（先 X 后拖动/滚动条/按钮）。
- 标题：属性/NBT 窗口加「NBT标签」、拆分/丢弃窗口加「拆分」「丢弃」，统一 `#F5EFE6`、单行不折行不越界；NBT 内容文本 `#D8D0C6` 只读可滚动，文本页/滚动条下移腾出 `TITLE_H=14` 标题空间。
- 字体：新增 `right_menu:smiley_sans`，仅用于贴边 X、属性/NBT 标题、NBT 内容文本、拆分/丢弃标题；宽度一律按带字体 Component 测量（`font.width/split(Component)`），不用无样式 String。不全局替换游戏字体。

字体启用说明/已知边界：
- 得意黑（SmileySans-Oblique.ttf）size=11.0/oversample=2.0/shift=[0,0]/skip=""；TTF 提供器 `file` 自动解析为 `assets/<ns>/font/<path>`，故 `file` 填 `right_menu:SmileySans-Oblique.ttf`（勿再加 font/ 前缀）。
- 未实机验证（未 runClient）：若字体基线偏移/裁切/乱码，优先微调 `smiley_sans.json` 的 `size`/`shift`（CJK 字体常需 `shift:[0,1]` 或调小 size）；仍不可用则对这几处文本回退原版字体并记录此处，不能崩溃或影响其他 UI。
- NBT 内容行高仍用 `LINE_H=9`，得意黑 size=11 字形略高于行高，多行内容可能有轻微纵向重叠；需实测确认，必要时调小 size 或加大 LINE_H。
- 标题/关闭 X 的像素位置为经验值（subWindow 标题 `x+6,y+6`、NBT 标题 `x+PADDING, y+(TITLE_H-lineHeight)/2`、X 居中），得意黑字形尺寸与默认字体不同，可能需微调。

## 9. 字体显示为方块（□）修复：路径大写 + 回退提供器（本会话）

根因：
- `assets/right_menu/font/smiley_sans.json` 的 ttf 提供器 `file` 曾为 `right_menu:SmileySans-Oblique.ttf`，含大写字母 `S/S/O`。Minecraft `ResourceLocation` 路径只允许小写 `[a-z0-9/._-]`，`TrueTypeGlyphProviderDefinition` 的 `file` 字段经 `ResourceLocation.CODEC` 解析时抛 `ResourceLocationException` → 该 ttf 提供器加载失败 → `right_menu:smiley_sans` 字体集为空 → 标题/NBT 内容/关闭 X 全部字形落到「缺失字形」方块（□）；「确定」按钮用默认字体故不受影响。

修改文件：
- `assets/right_menu/font/SmileySans-Oblique.ttf` → 重命名为 `smileysans.ttf`（纯小写）。
- `assets/right_menu/font/smiley_sans.json` → 重命名为 `smileysans.json`；`file` 改为 `right_menu:smileysans.ttf`（小写、不带 `font/` 前缀），并追加回退提供器 `{"type":"reference","id":"minecraft:include/default"}` 防止缺字变方块。
- `RightMenuFonts.java`：字体 id `SMILEY_SANS` 由 `right_menu:smiley_sans` 改为 `right_menu:smileysans`（与 json 文件名一致）。

结论：
- 字体文件本身为合法 TrueType（sfnt 头 `00 01 00 00`、约 2.6MB），无需更换；问题纯在资源路径大小写。
- 字体 id 现在统一为 `right_menu:smileysans`：json 文件名 `smileysans.json`、`file`=`right_menu:smileysans.ttf`（自动解析到 `assets/right_menu/font/smileysans.ttf`）、`ResourceLocation("right_menu","smileysans")` 三者一致。
- NBT 文本渲染仍用 `NbtUtils.toPrettyComponent(tag).getString()` 折行，其内部经 `StringTag.quoteAndEscape` 已对字符串特殊字符（引号/反斜杠/换行等）正确转义，无需改动。
- 回退提供器 `minecraft:include/default` 覆盖 ASCII/拉丁/重音等字形；NBT 中的 CJK 由得意黑本体提供，若实测仍有个别 CJK 缺字再考虑把回退换成 `minecraft:default`（含 unifont）。
- 其余 UI/交互/Curios/JEI 联动未改动。

## 10. 属性/NBT 窗口视觉层次与尺寸修正（本会话）

修改文件：
- `NbtViewWindow.java`：窗口默认尺寸 320×200→280×184（MIN 240×160）；新增 `TITLE_H=16`/`BUTTONBAR_H=28`/`CONFIRM_PAD=8`/`SCROLL_W=12`/`SCROLL_THUMB_W=5`/`SCROLL_ARROW_H=10`，`LINE_H` 9→12、`THUMB_MIN_H` 8→10；新增 `empty` 空状态标志；重写 `layout()`（外框 1px 内缩，标题栏/内容区/按钮栏三分区，滚动条交互区与滑块视觉宽度分离）；`computeLines` 置 `empty`。
- `MenuRenderer.java`：新增分区配色 `WINDOW_BORDER=#6E1010`/`WINDOW_PANEL=#141010`/`WINDOW_TITLEBAR=#4A1515`/`WINDOW_CONTENT=#0A0808`/`WINDOW_BUTTONBAR=#1E1414`/`WINDOW_HIGHLIGHT=#C53030`/`SCROLL_TRACK=#241818`/`SCROLL_THUMB=#8B1A1A`；`drawNbtWindow` 重写（三分区、标题/正文/确定全部关闭 dropShadow、X/确定悬停亮红、空状态居中、仅溢出时绘制滚动条）；新增 `drawScrollbar`；`drawScrollArrow` 增加悬停态；`drawCloseX` 改为只画字形；`drawSubWindow` 统一分区/配色/悬停/无阴影（进度条/滑块手柄 #D6C7B0/加减号保持不变）。
- `ClientRightMenuState.java`：新增 `SUBWINDOW_TITLE_H=16`；`layoutSubWindow` 关闭 X 改贴边 `(x+w-18, y+1)` 18×16。
- `RightMenuClientEvents.java`：`handleSubWindowPress` 拖动区域改用 `SUBWINDOW_TITLE_H`；`handleNbtWindowPress` 滚动条/箭头仅 `maxScroll()>0` 时命中，确定/箭头点击播放原版按钮音效；`onMouseScrolled` 未溢出时不滚动（仍吞掉不穿透）；新增 `playButtonClick()`。

结论：
- 视觉分层：外框 #6E1010、面板 #141010、标题栏 #4A1515、内容区 #0A0808、按钮栏 #1E1414、交互高亮 #C53030，不再全身同一种高饱和红。
- 文字：标题 #F5EFE6、NBT 正文 #D8D0C6，标题/正文/按钮文字全部关闭 dropShadow（1.20.1 `GuiGraphics` 无 6 参 `drawCenteredString`，居中改为 `font.width` 手算后 `drawString(...,false)`）；`LINE_H` 9→12 保证得意黑 size=11 不重叠不裁切。
- 空状态：无 NBT 时正文居中、不显示滚动条/箭头。
- 滚动条：仅溢出时显示（`maxScroll()>0`），轨道窄(5px)+交互区(12px)，滑块 #8B1A1A 悬停 #C53030，上下箭头点击播放按钮音效；未溢出时滚轮吞掉不穿透。
- 拆分/丢弃窗口：仅统一分区/配色/悬停/无阴影，进度条/滑块手柄(#D6C7B0)/加减号/确认交互未改动。
- 交互优先级不变：X > 确定 > 滚动条/箭头 > 内容滚轮 > 顶部拖动；主菜单禁用拖动/点击穿透、Curios/JEI/工作站/服务端槽位事务等未改动。
- 未实机验证（未 runClient）：字体 size/shift、标题/按钮像素位置、空状态居中效果需实测微调。

## 11. NBT 文本裁切与子窗口命中顺序修复（本会话）

修改文件：
- `NbtViewWindow.java`：新增 `TEXT_CLIP_PAD=3`、`TEXT_TOP_INSET=2`，`LINE_H` 12→14；`visibleLines()` 按 `textH - TEXT_TOP_INSET + TEXT_CLIP_PAD` 计算可见行数。
- `MenuRenderer.java`：`drawNbtWindow` 裁剪矩形上下各扩 `TEXT_CLIP_PAD`（仍在内容区内），首行 Y 下移 `TEXT_TOP_INSET`，行距按 `LINE_H` 绘制。
- `assets/right_menu/font/smileysans.json`：`size` 11.0→10.0，`shift` `[0,0]`→`[0,1]`。
- `RightMenuClientEvents.java`：`onMousePressed` 命中顺序改为当前最顶层窗口优先（NBT 窗口 → 拆分/丢弃子窗口 → 开关按钮 → 主菜单）；两个窗口按下处理入口先清残留拖动标志，命中与渲染统一用实时 `x/y`。
- `ClientRightMenuState.java`：`openSubWindow`/`openNbtWindow` 互斥清理另一窗口状态，窗口打开后只保留唯一顶层窗口。

结论：
- NBT 文本完整显示：裁剪区上下留 3px 余量、首行距顶 2px、行高 14px 并配合得意黑 size=10/shift+1，首行与末行字形不再被切，内容仍限制在内容区内不溢出到滚动条/按钮栏。
- 点击层级同步：子窗口打开或拖动后，最顶层窗口优先消费鼠标事件；落在窗口矩形（含盖住的主菜单/开关按钮区域）内一律消费，不触发主菜单也不关闭；只有点击最顶层窗口外部才关闭。拖动实时更新同一 `x/y` 并刷新子区域，主菜单无拖动偏移残留。
- `.\\gradlew.bat build --offline` 通过（BUILD SUCCESSFUL）。

## 12. 主菜单悬停高亮与菜单项矩形对齐（本会话）

修改文件：
- `MenuEntry.java`：新增统一布局矩形 `entryX/entryY/entryW/entryH` 及 `setEntryRect`、`contains(mx,my)`（右边缘统一 `mx < entryX + entryW`）。
- `ClientRightMenuState.java`：`openMenu` 先算 `menuW` 再布局，坐标确定后 `applyEntryRects()` 写入每个菜单项绝对矩形；`layoutMenuEntries` 同组小分割线累计 `SMALL_DIVIDER_H`，跨组大分割线累计 `BIG_DIVIDER_H`，首尾留白用 `MENU_PADDING_Y`，菜单宽度用 `MENU_PADDING_X`。
- `MenuRenderer.java`：新增 `MENU_PADDING_X=8`、`MENU_PADDING_Y=2`、`SMALL_DIVIDER_H=1`；`drawMenu` 悬停填充严格使用菜单项矩形（左右内缩菜单内边距、高度 `entryH`），小/大分割线按各自占位高度画在菜单项矩形之外，文本按 `entryH` 与 `font.lineHeight` 垂直居中并共用 `entryX`。
- `MenuDispatcher.java`：`hitTestMenu` 改为直接遍历 `entry.contains(mx,my)`，与渲染/悬停矩形完全一致。

结论：
- 悬停深红底色、文本垂直居中、鼠标命中检测统一复用同一菜单项矩形，不再各自计算坐标；右边缘统一为 `mx < entryX + entryW`。
- 小分割线独立占 1px、大分割线占 2px（1px 空隙 + 1px 线），布局累计与渲染位置使用同一常量；分割线及内边距空白不显示高亮、不可点击。
- 悬停底色左右各缩进 8px（与菜单内边距一致）不盖住外框，高度等于单项高度且不压相邻项/分割线；仅调整主菜单布局/渲染/命中，配色、字体、窗口拖动、滚动条、子窗口与服务端逻辑未改动。
- `.\\gradlew.bat build --offline` 在配置阶段因 mavenizer `downloadLauncherManifest` 离线限制失败（既有环境问题，非代码问题），本次未获得编译验证结果。

## 13. 主菜单整行悬停高亮修正（本会话）

修改文件：
- `MenuRenderer.java`：新增 `MENU_BORDER_W=1`，`MENU_PADDING_X` 仅保留作文字左内边距与菜单宽度计算；`drawMenu` 悬停底色填充整条 `entryX/entryY/entryW/entryH`，文字仍从 `x + MENU_PADDING_X` 绘制并按 `entryH` 与 `font.lineHeight` 垂直居中。
- `ClientRightMenuState.java`：`applyEntryRects()` 的菜单项矩形改为外框内侧整行区域，`entryX = menuX + MENU_BORDER_W`、`entryW = menuW - 2 * MENU_BORDER_W`，`entryY = menuY + entry.relY()`、`entryH = ITEM_H`。

结论：
- 悬停深红高亮覆盖整个菜单项行区域（左至外框内侧、右至外框内侧、高度等于 `entryH`），类似整行高亮条，不覆盖外框；不再以字体宽度或文字高度决定高亮尺寸。
- 文字保持原有左内边距并垂直居中绘制在整行矩形内；累计 Y、悬停渲染、命中检测共用同一 `entryX/entryY/entryW/entryH`（`entryY` 来源于 `relY`），不会差 1px 错行。
- 小/大分割线占独立高度且不画高亮、不可点击；相邻菜单项与分割线区域不重叠，点击空白关闭、禁用深灰项提示、配色/字体/窗口/滚动条/子窗口/服务端逻辑与快捷键均未改动。
- `.\\gradlew.bat build --offline` 通过（BUILD SUCCESSFUL）。

## 14. 悬停覆盖层边缘贴线无空隙（本会话）

修改文件：
- `MenuRenderer.java`：`MENU_PADDING_Y` 2→1，首尾菜单项矩形直接贴合外框内缘；`BIG_DIVIDER_H` 2→1，跨组大分割线改为独立 1px 通栏占位且不保留空隙；大分割线绘制位置改为 `ey - BIG_DIVIDER_H`，与小分割线同样贴合上下相邻菜单项。

结论：
- 悬停高亮四边均与外框内缘/分割线贴合：左右到外框内侧，首项顶到外框内缘、末项底到外框内缘；菜单项只有在外框内侧开始，不覆盖外框。
- 小分割线与大分割线均占 1px 独立高度，前后相邻菜单项边缘紧贴分割线，无黑色空隙；分割线仍不显示高亮、不可点击，累计 Y、渲染与命中共用同一菜单项矩形。
- 配色、字体、窗口/滚动条/子窗口、服务端逻辑与快捷键未改动；`.\\gradlew.bat build --offline` 通过（BUILD SUCCESSFUL）。

## 15. 小分割线同样压线通栏（本会话）

修改文件：
- `MenuRenderer.java`：删除小分割线 `DIVIDER_INDENT=6` 与大分割线 `BIG_DIVIDER_INDENT=0` 两套缩进，`drawMenu` 中大小分割线统一按外框内侧 `x + MENU_BORDER_W` 到 `x + w - MENU_BORDER_W` 满宽绘制。

结论：
- 小分割线与大分割线一样压到外框内侧并占满整行宽度，左右边缘与整行悬停高亮对齐，不再在小分割线两端留下黑色空隙；仍不覆盖外框像素。
- 大小分割线仍各自独立占 1px、不画高亮、不可点击，配色 `DIVIDER`/`BORDER` 不变；累计 Y、渲染高亮、命中矩形保持一致。
- `.\\gradlew.bat build --offline` 通过（BUILD SUCCESSFUL）。

## 16. 开源前清理（本会话）

修改文件：
- `gradle.properties`：删除 `org.gradle.java.home` 本机路径，`mod_license` 改为 `MIT`，JVM 参数改为 `-Xmx4G -XX:MaxMetaspaceSize=1G`；保留 `mod_id/mod_name/mod_authors/mod_description` 的 Unicode 转义。
- `build.gradle`：`version` 1.0→1.0.0、`group` com.example→com.right.menu，保证产物为 `right_menu-1.0.0.jar`。
- `settings.gradle`：`rootProject.name` examplemod→right_menu。
- `src/main/resources/META-INF/mods.toml`：`license` 固定为 `MIT`（依赖仍为 forge/minecraft + 可选 jei/curios）。
- `.gitignore`：末尾补充 run-data/、logs/、hs_err_pid*、*.log、repo/、.DS_Store、Thumbs.db、libs/*.jar。
- 新增 `LICENSE`（MIT，2026 小小的人）与 `README.md`（中文）；删除未填写的 `LICENSE.LICENSE` 模板残留；保留 Forge MDK `LICENSE.txt`。
- `AGENTS.md` 第 1 节根目录改为相对仓库根，去除本机路径。

结论：
- 排除 build/run/.gradle/.idea 后全仓库无盘符绝对路径、本机 JDK 路径、用户名目录及临时调试配置残留；src/main/java 仅 com/right/menu。
- `libs/*.jar` 为 compileOnly 本地三方依赖，已忽略不入库，README 说明放置方法。
- 构建时仅通过命令行 `-Dorg.gradle.java.home=...` 指向本机 JDK 17 执行 `gradlew.bat build` 通过（BUILD SUCCESSFUL，仅既有弃用警告），产物 `build/libs/right_menu-1.0.0.jar` 元数据/包内容校验正常。
