# Changelog

## CHANGELOG 就该让机器完成！所以本文件都由 Claude Code 进行维护

## 1.2.0 - beta - 20.1 (2026-12-20)

> Minecraft 1.21.1 / Fabric Loader 0.20.1 / Fabric API 0.116.19+1.21.1
> 首个功能完整的 Beta 版本。

### 新增

- **分类标签系统**
  - 新增 `SelectTag` / `SelectTags`：分类标签由稳定 ID（`Identifier`）、显示名称（`Text`）与允许存放的物品 ID 集合组成。
  - 支持标签的新建、删除、重命名、添加/移除/清空物品，以及按物品 ID / `ItemStack` 匹配。
  - 新增全局标签配置持久化：`config/simple-container-selector/selectortags.json`，标签为游戏级配置（跨存档共享），每次 CRUD 修改及显式保存时自动写回；加载时容错处理缺失/空文件/非法或重复 ID。
  - 新增游戏内标签 ID 生成规则：`simple-container-selector:<name.hashCode()><random>`（自动规范化合法路径并避免 ID 冲突）。

- **容器标签绑定**
  - 通过 Fabric Data Attachment API 为容器挂载持久化附件（随容器对象保存，不依赖坐标）：
    - `simple-container-selector:tag_mode`（Byte，标签模式开关，持久化并同步客户端）；
    - `simple-container-selector:container_tag`（String，绑定的标签 ID，持久化并同步客户端）。
  - 支持容器：箱子/陷阱箱（双箱统一归一化到主半箱读写）、木桶、潜影盒、运输矿车、箱船。
  - 新增 `ContainerTarget`，可将当前打开的 `ScreenHandler` 解析回对应的服务端方块实体/实体容器。

- **容器界面交互（左侧按钮列）**
  - 在受支持的容器界面左侧注入 5 个 14×14 图标按钮（自上而下）：
    1. 状态显示：允许标签时显示 `allow_use`（绿勾），否则显示 `deny_use`（红叉），不可点击；
    2. `allow_selector`：切换当前容器标签模式；
    3. `add_tags`：打开合体标签配置界面；
    4. `sort_by_tag`：按当前标签把背包中匹配物品通过原版 `QUICK_MOVE` 存入容器（只存不取，同帧尽快执行）；
    5. `set_the_current_as_tag`：导出当前容器内已有物品为新标签草稿。

- **合体标签配置界面（`config_table`）**
  - 使用新版 512×256（有效区 308×166）合体纹理：左栏标签名称列表（含滚动条与草稿标签行）、右栏命名框、9×5 物品主显示区、底部玩家 hotbar、右侧滚动条。
  - 纹理内烘焙 `+` / `−` / `CRLF` 三个按钮及悬停高亮与提示：
    - 指示在左栏时：`+` 按命名框名称新建标签，`−` 删除选中标签；
    - 指示在右侧时：点击物品后 `+` 加入标签、`−` 移出标签；
    - `CRLF`：保存配置、将标签分配给当前容器并落盘，自动返回容器界面。
  - 命名框直接为当前标签的 `name` 赋值；支持草稿模式（`set_the_current_as_tag` 预填容器物品种类）。
  - 物品高亮：已加入标签的物品显示半透明绿色打底，选中物品显示金色边框。

- **指令**
  - 新增 `/selecttags` 指令族（权限等级 0，所有玩家可用，无需 OP/作弊）：
    - `/selecttags -help`（列出全部子命令用法）
    - `list` / `show <id>` / `create <id> <name...>` / `delete <id>` / `rename <id> <name...>` / `additem <id> <item>` / `removeitem <id> <item>` / `clearitems <id>`
  - `<id>` 省略命名空间时自动补全为 `simple-container-selector:<id>`；`<item>` 支持物品 ID 与 Tab 补全。

- **本地化与资源**
  - 新增中英文语言文件（`zh_cn.json` 已完整设计，`en_us.json`）。
  - 新增 GUI 纹理：`config_table.png`（合体配置面板）、按钮/状态 sprite（`add_tag`、`allow_sellecttags`、`sort_by_tag`、`set_the_current_as_tag`、`allow_use`、`deny_use` 及其高亮版本）。

### 变更

- 模组统一更名为 **Simple Container Selector（简单容器分类）**，modid 为 `simple-container-selector`。
- LICENSE 更改为 **MIT License**。
- 容器界面按钮列由右侧调整至容器面板左侧，并按状态/开关/配置/存入/导出顺序排列。
- 废弃独立的 `tags_display` 界面，其功能并入合体 `config_table.png`。
- 移除 QUICK_MOVE 分 tick 限速，改为同一帧内尽快发送全部点击。
- 容器标签的分配统一由配置界面的 `CRLF` 按钮确认后写入（左栏选中标签/新建标签不再立即绑定容器）。

### 修复

- 修复从 `config_table` 退出（ESC 或 CRLF）后容器左侧按钮列消失的问题（重新显示时原版 `clearAndInit()` 会清空控件，现每次 `AFTER_INIT` 重新注入）。
- 修复返回容器界面后鼠标悬停按钮无 tooltip 的问题（Fabric 屏幕事件在每次 `Screen.init` 时重建，现同步重新注册 `afterRender` 监听器）。
- 修复 `set_the_current_as_tag` 按钮缺少悬停高亮纹理的问题。
- 统一修正 sprite 高亮文件名（`*_highlighted.png`）并更新代码引用。

### 已知限制

- 当前仅支持单人游戏 / 整合服务端环境；多人专用服务器的网络同步（C2S/S2C 包、服务端校验）尚未实现。
- 物品匹配仅支持显式物品 ID，暂不支持物品标签（`#tag`）与数据包分类。
- 删除标签时仅清理当前容器的引用，其他容器上可能残留失效 ID。
- 暂无 Forge / NeoForge 版本计划。
