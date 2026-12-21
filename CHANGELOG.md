# Changelog

## CHANGELOG 就该让机器完成！所以本文件都由 Claude Code 进行维护

## 1.21.2 - 适配版 (2026-12-21)

> Minecraft 1.21.2 / Yarn `1.21.2+build.1` / Fabric Loader 0.20.1 / Fabric API 0.106.1+1.21.2
> 作者：SkyScale0707
> 将现有 1.21.1 功能完整适配到 Minecraft 1.21.2，保持既有功能与单人/整合服支持范围。

### 适配

- **构建与映射**
  - Minecraft `1.21.2`、Yarn `1.21.2+build.1`、Fabric API `0.106.1+1.21.2`。
  - 保持 Fabric Loom `fabric-loom-remap`、Gradle `9.9.4`、Java 21 编译目标与 Mixin `JAVA_21`。
- **Data Attachment（`ContainerTags`）**
  - Fabric API 0.106.1 不再提供 `AttachmentSyncPredicate` 与 `syncWith`；改用 `AttachmentRegistry.createPersistent(Identifier, Codec)` 注册持久化附件。
  - 1.21.2 中持久化附件不向客户端同步；告示牌按钮通过 `ClientContainerBridge.queryServerBlockEntity` 切到集成服务端线程查询容器附件，再切回客户端线程注入界面。
  - 修复告示牌 `inject_text` 按钮不出现：`World.getBlockEntity` 对服务端世界在非服务端线程调用会直接返回 `null`，且 Attachment 使用非线程安全的 `IdentityHashMap`，不能在渲染线程同步读取。
- **GUI 渲染（`DrawContext`）**
  - `ConfigTableScreen` 与 `IconButton` 的 `drawTexture` 调用增加 `RenderLayer::getGuiTextured`。
  - `ConfigTableScreen` 按 1.21.2 新参数顺序传入 `(u, v, width, height, regionWidth, regionHeight, textureWidth, textureHeight)`，保持 512×256 画布中 `(97,39)` 起 308×166 有效区的原有显示效果。
- **元数据与文档**
  - `README.md`、`README_en.md` 与 `CHANGELOG.md` 更新为 Minecraft 1.21.2 / Fabric API 0.106.1+1.21.2。
  - `fabric.mod.json` 以 1.21.1 项目为固定蓝本：保留原 `description`、`authors`（`SkyScale0707`）、`contact.homepage`、`license` 等非版本字段，仅将 `depends.minecraft` 更新为 `~1.21.2`；不追加 `contact.sources`。
  - 作者与仓库主页沿用 **SkyScale0707**：`https://github.com/SkyScale0707/Simple-Container-Selector`。

### 验证

- `./gradlew clean build --offline` 通过，生成 `simple-container-selector-1.2.1-beta-20.1.jar`。
- 18 个 assets 与 1.21.1 权威资源逐文件哈希一致；13 个 GUI 纹理引用和翻译键全部存在。
- 已按 1.21.2 实际源码核对 Mixin 目标：`DoubleInventory.first/second`、`HandledScreen.x/y/backgroundWidth/backgroundHeight`、`AbstractSignEditScreen` 的告示牌编辑字段与 `setCurrentRowMessage`。

### 已知限制

- 当前仍仅支持单人游戏 / 整合服务端环境；多人专用服务器网络同步尚未实现。
- 尚未在 `runClient` 中进行游戏内交互实测。

## 1.2.1 - beta - 20.1 (2026-12-20)

> Minecraft 1.21.1 / Fabric Loader 0.20.1 / Fabric API 0.116.19+1.21.1
> 新增容器与告示牌之间的标签命名联动（注入 / 读取）。

### 新增

- **告示牌注入标签名称（`inject_text`）**
  - 打开立式或墙式告示牌编辑界面（`SignEditScreen`，**忽略悬挂式**）时，若告示牌依附的方块容器已绑定标签，则在编辑界面左侧显示 `inject_text` 按钮。
  - 依附容器支持：箱子、陷阱箱（同属 `ChestBlockEntity`）、木桶、潜影盒；墙式告示牌取其背面相邻方块，立式告示牌取其下方方块。
  - 点击按钮后读取标签的纯文本名称（不含颜色/样式），按告示牌单行宽度上限（原版 `getMaxTextWidth()`，立式/墙式为 90px）逐码点截断，仅写入**第二行**（行索引 1，覆盖原内容），其余行保持不变；编辑光标移至第二行末尾，按原版方式完成编辑后自动保存。
  - 新增客户端 Mixin `AbstractSignEditScreenAccessor`，用于访问告示牌编辑界面的方块实体、文本数组、当前行与选区管理器。
  - 新增纹理 `textures/gui/sprites/inject_text.png` 与语言键 `gui.simple-container-selector.sign_edit.inject_tooltip`（中/英文）。

- **`set_the_current_as_tag` 读取告示牌命名**
  - 点击 `set_the_current_as_tag` 时（仅点击时扫描一次，避免额外性能开销）反向查找依附在当前容器上的立式/墙式告示牌，读取其第二行文本（优先正面，空白时回退背面）。
  - 支持双箱（同时扫描主/副半箱）与多块告示牌；读取到的文本作为草稿模式 `config_table` 命名框的初始内容，供玩家继续编辑后再通过 `+` / `CRLF` 创建标签。
  - 该联动仅为命名便利，**不是硬性绑定**，不会自动回写告示牌或随标签改名同步。

### 变更

- 新增 `SignTagText` 工具类提供告示牌命名读取方法 `getAttachedSignName(World, BlockPos)`。
- `ConfigTableScreen` 草稿模式构造器支持传入初始命名文本（`draftName`），预填到命名框与草稿行。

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
