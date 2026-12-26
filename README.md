# 右键菜单（right_menu）

一个面向 Minecraft 1.20.1 Forge 的右键菜单模组：在物品栏、工作台等容器界面中，右键点击物品即可弹出一个快捷操作菜单，把常用操作集中到鼠标旁边。

## 基本信息

| 项目 | 内容 |
| --- | --- |
| 模组名 | 右键菜单（`right_menu`） |
| 支持版本 | Minecraft 1.20.1 / Forge 47.4.29 / Java 17 |
| 模组 ID | `right_menu` |
| 当前版本 | 1.1 |
| 开源许可证 | MIT（同时保留 Forge MDK 自带的 `LICENSE.txt`，LGPL 2.1） |

## 功能简介

- **右键快捷菜单**：在任意容器界面（物品栏、工作站、Curios 等）中右键点击物品槽位，弹出操作菜单；点击空白或按 `ESC` 关闭。
- **常用操作**：使用、装备/替换、拆分、丢弃、打开工作站、卸下等，支持鼠标点击或快捷键触发。
- **拆分 / 丢弃确认窗口**：带数量进度条与滑块，确认后才发送操作，避免误操作。
- **属性（NBT）查看**：纯客户端只读窗口，支持滚动、拖动与长文本折行，不会修改物品数据。
- **按键开关**：按 `V` 在当前容器界面切换菜单启用状态，界面顶部提供开关按钮；所有按键均可在控制设置中重新绑定。
- **JEI 联动（可选）**：已安装 JEI 时，可在菜单中查看配方、查看用途、收藏/取消收藏物品。
- **Curios 联动（可选）**：已安装 Curios 时，可在菜单中装备、替换饰品及卸下已装备的饰品。
- **规则校验与拒绝提示**：装备、替换、卸下会按物品自身规则校验（如绑定诅咒、Curios 的 `canEquip` / `canUnequip` 与装备/卸下事件），不满足条件时弹出提示且不移动物品。
- **游戏模式限制**：仅在生存 / 冒险模式下可用，创造与旁观模式不弹出菜单。
- **可扩展 API**：提供菜单项、服务端动作与槽位卸下能力注册接口，便于附属模组扩展菜单，接入说明见 [`docs/API.md`](docs/API.md)。

## 安装方法

1. 安装 Minecraft 1.20.1 与 Forge 47.4.29。
2. 将构建得到的 `right_menu-1.1.jar` 放入游戏目录下的 `mods/` 文件夹。
3. 启动游戏即可。JEI 与 Curios 为可选软依赖，未安装时相关联动自动跳过。

## 构建方法

需要 **JDK 17**。在项目根目录执行：

```bat
.\gradlew.bat build
```

构建产物位于 `build/libs/`：发布用正式产物为 `right_menu-1.1.jar`（`*-unobfuscated.jar` 仅供开发参考，请勿作为发布包上传）。

启动开发环境客户端测试：

```bat
.\gradlew.bat runClient
```

> **提示**：如果本机 JDK 17 不在默认路径，请自行配置 Gradle JVM，或在本地用户级 Gradle 配置（如 `%USERPROFILE%\.gradle\gradle.properties`）中指定，不要把 `org.gradle.java.home` 写死在仓库里。

### 编译期可选依赖

JEI 与 Curios 仅作为编译期 `compileOnly` 依赖使用，相关 jar 不随仓库提交（已在 `.gitignore` 中忽略 `libs/*.jar`）。如需完整编译联动代码，请将以下文件放入项目根目录的 `libs/` 文件夹：

- `jei-1.20.1-forge-15.75.0.244.jar`
- `curios-forge-5.14.1+1.20.1.jar`

## 开源许可证

本项目以 [MIT License](LICENSE) 开源。

同时保留 Forge MDK 自带的 `LICENSE.txt`（Forge 的 LGPL 2.1 许可），请勿删除或覆盖。

## 问题反馈

欢迎通过 GitHub Issues 反馈问题或提出建议：

- Issues 链接：<https://github.com/wpyxxdr/right-menu/issues>

## 更新日志

### 1.1

- 新增卸下 / 替换通用规则校验：盔甲槽校验绑定诅咒与 `mayPickup`，Curios 槽位校验饰品自身 `canEquip` / `canUnequip` 并触发 / 尊重 `CurioEquipEvent` / `CurioUnequipEvent`，客户端预检与服务端权威校验共用同一套规则，不写死物品 ID 或模组名。
- 装备、替换、卸下被拒绝时（客户端预检或服务端权威拒绝）弹出「无法卸下该物品」/「无法装备该物品」/「无法替换该物品」提示，不移动、不吞、不复制物品。
- 新增 `CuriosRules` 规则助手与 `RightMenuToastPacket`（S2C 提示包）；`SlotUnequipProvider` 新增默认方法 `canUnequip`（对现有附属保持二进制兼容，`API_VERSION` 仍为 1）。
- 源码树中移除开发测试戒指及其 Curios 标签、语言键与残留调试日志，正式产物不再包含任何开发测试内容。

### 1.0.1

- 收口公开兼容 API（`com.right.menu.api`），新增 [`docs/API.md`](docs/API.md)。
- 新增离线静态验证任务 `verifyDistribution` / `verifyResources`。
- 清理旧版重复类与本机配置，构建脚本与文档去除本机路径。
- 开发测试饰品仅在开发环境加载，`data/curios/**` 不进入正式产物。
