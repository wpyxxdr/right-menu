# right_menu 公开兼容 API

其他模组可以主动兼容 `right_menu`：只依赖 `com.right.menu.api` 包，不需要、也不要引用 `ClientRightMenuState`、`MenuRenderer`、`MenuDispatcher` 等内部实现类。

## 1. 编译期接入（compileOnly）

本地/离线接入时，把 `right_menu` 的正式产物（或用于开发的 `-unobfuscated` 参考产物）加入编译期依赖即可，**不要**打包进自己的模组：

```groovy
dependencies {
    compileOnly files('libs/right_menu-1.0.1.jar')
}
```

如使用 Maven 发布坐标，同样使用 `compileOnly`，不要使用 `implementation`/`runtimeOnly`。运行时由玩家环境提供 `right_menu`；未安装时本模组的兼容代码不得被加载（见下文客户端注册守卫）。

## 2. 声明可选依赖（mods.toml）

在接入方自己的 `META-INF/mods.toml` 中把 `right_menu` 声明为**可选**依赖，并排在它之后加载：

```toml
[[dependencies.yourmodid]]
    modId="right_menu"
    mandatory=false
    versionRange="[1.0.1,)"
    ordering="AFTER"
    side="BOTH"
```

- `mandatory=false`：未安装 `right_menu` 时接入方仍正常加载；
- `ordering="AFTER"`：保证 `right_menu` 先初始化；
- 纯客户端只读联动可用 `side="CLIENT"`，包含服务端处理器时必须使用 `side="BOTH"`（或 `SERVER`/`BOTH`，按实际生效侧保证两端都加载）。

## 3. 公开 API 一览（`com.right.menu.api`）

| 类型 | 作用 |
| --- | --- |
| `RightMenuApi` | 唯一入口：`API_VERSION`、`registerMenuGroup`、`registerMenuAction`、`registerServerAction`、`sendRequest` |
| `MenuAction` | 客户端菜单项：`id/group/order/displayName/shortcut/isAvailable/isEnabled/isUseAction/trigger` |
| `MenuActionContext` | 菜单项只读上下文：`screen/slot/stack/player`、`isUsing()`、`isSlotLocked()`、`slotIndex()`、`containerSlotIndex()` |
| `MenuGroup` | 功能组 `(id, order, alwaysLast)`；内置 `CORE`、`ATTRIBUTES` |
| `ServerActionHandler` | 服务端处理器 `handle(player, slotIndex, amount, extra)`，默认 `requiresSlot()=true`、`requiresItem()=true` |

- `API_VERSION`：当前为 `1`；接入方可在注册前校验。
- `registerMenuGroup`：相同定义的重复注册幂等；同 id 不同定义会抛 `IllegalArgumentException`。
- `registerMenuAction`：客户端注册；重复 action id 抛 `IllegalArgumentException`；未显式注册的 group 会自动登记。
- `registerServerAction`：双端安全；重复 action id 抛 `IllegalArgumentException`。
- `sendRequest(actionId, slotIndex, amount[, extra])`：客户端向服务端发送通用请求；仅在客户端有效，服务端调用为空操作。

## 4. 注册示例

以下示例展示一个“使用/移动物品”的服务端权威动作和一个纯客户端只读动作。实际模组中请按客户端/专用服务端分离加载。

```java
// 客户端：注册菜单组与菜单项
public final class ExampleClientCompat {
    public static final MenuGroup GROUP =
            new MenuGroup(new ResourceLocation("examplemod", "right_menu_compat"), 300);
    public static final ResourceLocation DO_THING = new ResourceLocation("examplemod", "do_thing");
    public static final ResourceLocation VIEW_INFO = new ResourceLocation("examplemod", "view_info");

    public static void register() {
        if (RightMenuApi.API_VERSION < 1) {
            return;
        }
        RightMenuApi.registerMenuGroup(GROUP);

        RightMenuApi.registerMenuAction(new MenuAction() {
            @Override
            public ResourceLocation id() {
                return DO_THING;
            }

            @Override
            public MenuGroup group() {
                return GROUP;
            }

            @Override
            public int order() {
                return 10;
            }

            @Override
            public Component displayName(MenuActionContext ctx) {
                return Component.literal("执行示例操作");
            }

            @Override
            public boolean isAvailable(MenuActionContext ctx) {
                return !ctx.stack().isEmpty() && !ctx.isSlotLocked();
            }

            @Override
            public boolean trigger(MenuActionContext ctx) {
                CompoundTag extra = new CompoundTag();
                extra.putString("mode", "default");
                RightMenuApi.sendRequest(DO_THING, ctx.slotIndex(), 1, extra);
                return true; // 关闭主菜单
            }
        });

        RightMenuApi.registerMenuAction(new MenuAction() {
            @Override
            public ResourceLocation id() {
                return VIEW_INFO;
            }

            @Override
            public MenuGroup group() {
                return GROUP;
            }

            @Override
            public int order() {
                return 20;
            }

            @Override
            public Component displayName(MenuActionContext ctx) {
                return Component.literal("查看本地信息");
            }

            @Override
            public boolean trigger(MenuActionContext ctx) {
                // 纯客户端只读：本地执行，不发包、不注册服务端处理器
                return true;
            }
        });
    }
}

// 服务端（commonSetup 或服务端初始化阶段）：注册同 id 的权威处理器
RightMenuApi.registerServerAction(DO_THING, (player, slotIndex, amount, extra) -> {
    // 分发前已统一校验：游戏模式、槽位越界、锁定槽拒绝、非空槽、非负 amount
    // 这里仍需做业务校验（物品类型、容器归属、数量上限等），确保不吞不复制
    if (slotIndex < 0 || slotIndex >= player.containerMenu.slots.size()) {
        return;
    }
    var slot = player.containerMenu.getSlot(slotIndex);
    if (!slot.hasItem() || slot.container != player.getInventory()) {
        return;
    }
    int count = Math.min(amount, slot.getItem().getCount());
    if (count <= 0) {
        return;
    }
    // 执行自己的服务端权威逻辑，例如安全移动/消耗并 broadcastChanges()
});
```

客户端注册必须在物理客户端执行（例如 `FMLClientSetupEvent` 或带 `Dist.CLIENT` 的 `@Mod.EventBusSubscriber`），不要从专用服务端触达任何客户端类。

## 5. 客户端 / 服务端职责

- **纯客户端只读动作**：如本地窗口、配方查询、书签切换等，直接在 `MenuAction#trigger` 内完成，**不要**调用 `sendRequest`，也**不需要**注册 `registerServerAction`。
- **涉及移动 / 消耗 / 改变物品或服务端状态的动作**：必须服务端权威执行。
  - 客户端只负责在 `trigger` 中调用 `RightMenuApi.sendRequest(...)`；
  - 服务端必须注册同 id 的 `RightMenuApi.registerServerAction(...)`，并在处理器内完成业务校验与实际修改；
  - 不得只靠客户端判断成功与否，客户端显示/可用性不能替代服务端校验。
- **请求包**：`RightMenuPacket` 保留 `actionId + slotIndex + amount`，新增可选 `CompoundTag extra`（默认空 `CompoundTag`）；解码兼容不含 `extra` 的旧格式包。`slotIndex` 是当前容器菜单槽位下标（`slot.index`，即 `MenuActionContext#slotIndex()`），不是玩家背包索引。
- **服务端统一校验**：分发到 `ServerActionHandler` 之前，服务端统一做游戏模式限制（仅 `SURVIVAL`/`ADVENTURE`）、未知 id 忽略、槽位越界、使用中锁定槽拒绝、默认空槽拒绝与 `amount < 0` 拒绝等防吞/防复制基础校验；处理器默认 `requiresSlot()=true`、`requiresItem()=true`，只有在动作确实不依赖槽位时才应重写为 `false`（例如内置的取消使用）。
- **处理器内仍需二次校验**：例如 `slot.container == player.getInventory()`、目标物品类型、堆叠数上限、背包能否容纳旧物品等，避免把容器槽位误当背包、避免覆盖/吞物品/复制物品。

## 6. 分组、单行显示与快捷键规则

- **分组**：
  - 每个接入方使用自己的 `MenuGroup`（id 使用自己的模组命名空间，不要复用 `right_menu:*`），不同组之间自动显示大分割线，同组内显示小分割线；
  - 第三方组必须保持 `alwaysLast=false`（使用 `new MenuGroup(id, order)` 或 `MenuGroup.of(namespace, path, order)`），只通过 `order` 调整自己与其他普通组的相对顺序；
  - `right_menu:attributes`（`MenuGroup.ATTRIBUTES`，`alwaysLast=true`）始终强制置底，**任何第三方组都排在属性组上方**，不要尝试绕过或复用该组。
- **单行显示**：
  - `displayName(ctx)` 返回的名称必须保持单行纯文本/组件，不要包含换行或超长多行文本；
  - 不要把快捷键文字硬编码进标签（内置项由框架拼接当前绑定键；第三方新增项建议纯功能名）。
- **不加默认快捷键**：
  - 新增第三方菜单项不要注册默认快捷键，`shortcut()` 保持默认 `null`；
  - 需要触发的操作让玩家通过右键菜单点击即可，避免与其他模组/原版按键冲突；也不要依赖内部按键注册工具类。
- **不修改 UI/交互**：第三方只通过 `MenuAction` 提供名称、显示条件、启用条件与触发回调，不要自行绘制或修改菜单、字体、滚动条、子窗口、NBT 窗口逻辑。
