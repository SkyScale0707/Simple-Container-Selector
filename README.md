# Simple Container Selector（简单容器分类）

[简体中文](README.md) | [English](README_en.md) | [MIT LICENSE](LICENSE)

## 模组简介

**Simple Container Selector（简单容器分类）** 是一个面向 **Minecraft 1.21.1 / Fabric** 的容器物品分类整理模组。

它允许玩家在游戏内自由创建"分类标签"（标签包含一个显示名称和一组允许存放的物品），把标签绑定到箱子等容器上，然后一键将背包中属于该标签的物品**存入**当前打开的容器（只存不取）。界面模仿 Inventory Management 的风格，在容器面板左侧直接注入一排小图标按钮，不另开独立窗口。

- **模组 ID**：`simple-container-selector`
- **运行环境**：Minecraft `1.21.1`、Fabric Loader `>= 0.20.1`、Fabric API、Java 21
- **当前支持范围**：单人游戏 / 整合服务端（单机存档）环境；多人专用服务器的网络同步尚在后续计划中
- **支持的容器**：箱子/陷阱箱（含双箱）、木桶、潜影盒；运输矿车、箱船

## 模组功能

### 分类标签

- 标签由 **稳定 ID**（如 `simple-container-selector:xxx`）、**显示名称**（`Text.name`）与**物品 ID 集合**组成。
- 标签支持：新建、重命名、删除、增删物品、清空物品；物品按注册名（如 `minecraft:stone`）显式匹配。
- 标签是**游戏级配置**，与存档无关，游戏通用。

### 容器标签绑定

- 每个容器可以独立保存两项状态（Fabric Data Attachment，随容器自身持久化，不依赖其所处世界坐标）：
  - **标签模式开关**：是否启用"按标签分类/存入"；
  - **绑定的标签 ID**：当前容器对应的分类标签。
- 在这里，类同原版，视大箱子为同一个容器（统一读写主半箱）；运输矿车与箱船等实体容器随实体移动/区块卸载保留标签。

### 容器界面左侧按钮列

打开受支持的容器时，容器面板**左侧**自上而下出现 5 个 14×14 图标（悬停显示提示）：

| 位置 | 图标 | 功能 |
| --- | --- | --- |
| 1 | 状态图标（`allow_use` / `deny_use`） | **状态显示**：允许标签（标签模式开启）显示绿勾，否则显示红叉；不可点击 |
| 2 | `allow_selector` | 切换当前容器的标签模式开关 |
| 3 | `add_tags` | 打开**合体标签配置界面**（标签选择 / 编辑物品） |
| 4 | `sort_by_tag` | **按标签存入**：将背包中匹配当前标签的物品以原版 `QUICK_MOVE` 移入容器（只存不取，同帧尽快执行） |
| 5 | `set_the_current_as_tag` | **导出当前容器已有物品**为草稿标签：进入配置界面并预填容器内已有物品种类，命名并确认后创建新标签 |

### 合体标签配置界面（`config_table`）

- **左栏**：现有标签名称列表（可滚动、带滚动条）；点击标签可选中并查看/编辑其包含的物品。草稿模式（由 `set_the_current_as_tag` 进入）下顶部显示一行"新标签"草稿。
- **右栏**：
  - 顶部**命名框**：输入内容即为当前标签的 `name` 赋值（草稿模式下作为新标签名称）；
  - 中部 **9×5 主显示区**：显示当前标签（或草稿）包含的物品，可滚动；
  - 底部 **9 槽 hotbar**：显示玩家当前快捷栏物品，点击可选中。
- **三个纹理内按钮**（位于面板上方）：
  - **加号 `+`**（指示在左栏时）：以命名框名称新建标签（游戏内自动生成 ID）；草稿模式下同时写入草稿物品；
  - **减号 `−`**（指示在左栏时）：删除选中的标签；
  - **CRLF（回车）**：保存配置好的标签、将标签分配给当前容器并自动落盘，然后返回容器界面。
- **物品增删**：
  - 指示在右侧（点击了 hotbar 或主显示区中的物品）时：点击 `+` 将选中物品加入当前标签/草稿，并显示到上方主显示区；点击已添加的物品后点击 `−` 将其移出；
  - 已加入标签的物品以半透明绿色标记，当前选中的物品以金色边框标记。

## 使用方法

1. 将模组 JAR 放入游戏的 `mods` 文件夹（需已安装 Fabric Loader 与 Fabric API）。
2. 进入单人世界，打开箱子、木桶、潜影盒或运输矿车/箱船等受支持容器，容器面板左侧会出现按钮列。
3. 点击第 3 个按钮（`add_tags`）进入标签配置界面：
   - 在顶部命名框输入新标签名称，点击 `+` 新建标签（或左键点击已有标签）；
   - 点击底部 hotbar 中的物品，再点击 `+` 将其加入当前标签；点击上方主显示区中的物品，再点击 `−` 将其移出；
   - 点击 **CRLF** 保存配置并把当前选中的标签分配给这个容器，自动返回容器界面。
4. 或者点击第 5 个按钮（`set_the_current_as_tag`）直接导出当前容器内已有物品：在命名框输入名称后点击 `+` 或直接点击 **CRLF** 创建并应用新标签。
5. 点击第 2 个按钮（`allow_selector`）开启标签模式，状态图标会变为 `allow_use`（绿勾）。
6. 点击第 4 个按钮（`sort_by_tag`），背包中属于当前标签的物品会被一次性快速移入容器；只存入、不取出容器内已有物品。
7. 按下 `Esc` 可从配置界面返回容器界面；左栏选中的标签/加号新建在点击 CRLF 之前不会改变容器绑定。

> 提示：按标签存入要求当前容器**已绑定标签**且**标签模式已开启**；否则会在快捷栏上方给出提示。

## 指令与外部数据存储

### 指令

所有 `/selecttags` 指令均为普通游戏内指令（**权限等级 0**，无需 OP / 非作弊也可使用）。

| 指令 | 说明 |
| --- | --- |
| `/selecttags -help` | 列出所有子命令的使用方法 |
| `/selecttags list` | 列出当前所有标签（ID、名称、物品数量） |
| `/selecttags show <id>` | 查看指定标签的详情与物品列表 |
| `/selecttags create <id> <name...>` | 创建标签 |
| `/selecttags delete <id>` | 删除标签 |
| `/selecttags rename <id> <name...>` | 修改标签名称 |
| `/selecttags additem <id> <item>` | 向标签添加允许存放的物品 |
| `/selecttags removeitem <id> <item>` | 从标签移除物品 |
| `/selecttags clearitems <id>` | 清空标签下的所有物品 |

说明：

- `<id>` 省略命名空间时自动补全为 `simple-container-selector:<id>`；需使用小写字母、数字、`_ - . /`。
- `<item>` 支持物品 ID 与 Tab 补全（如 `minecraft:stone`）。
- 通过配置界面（GUI）新建标签时，ID 由规则 `simple-container-selector:<name.hashCode()><random>` 自动生成并保证未占用；指令创建时可直接指定 `<id>`。

### 外部数据存储

模组的数据分为"全局标签配置"与"容器绑定（存档内 NBT）"两部分：

#### 1. 全局标签配置（存档外）

标签的 `id`、`name`、`items` 保存为 JSON 文件：

```
<游戏目录>/config/simple-container-selector/selectortags.json
```

开发环境即 `run/config/simple-container-selector/selectortags.json`。结构示例：

```json
{
  "tags": [
    {
      "id": "simple-container-selector:building_blocks",
      "name": "建筑方块",
      "items": [
        "minecraft:stone",
        "minecraft:oak_planks"
      ]
    }
  ]
}
```

- 每次标签 CRUD 修改以及点击配置界面的 CRLF 时都会立即写回该文件。
- 文件缺失或为空时按"无标签"处理；读取时容错跳过非法/重复 ID 条目，未安装模组的物品 ID 会保留但不参与匹配。

#### 2. 容器绑定数据（世界存档内）

容器绑定通过 Fabric Data Attachment API 保存在容器对象自身的 NBT 中：

- **方块容器**（箱子/陷阱箱、木桶、潜影盒）：方块实体 NBT；
- **实体容器**（运输矿车、箱船）：实体 NBT；
- 路径为 `fabric:attachments` 下：

| NBT 键 | 类型 | 说明 |
| --- | --- | --- |
| `simple-container-selector:tag_mode` | Byte（`1b` 开启 / `0b` 关闭；缺省视为关闭） | 是否开启按标签分类/存入模式 |
| `simple-container-selector:container_tag` | String（标签 ID） | 当前容器绑定的标签；仅在点击 CRLF 分配标签后存在 |

示例（`/data get block <x> <y> <z>`）：

```snbt
{
  fabric: {
    attachments: {
      "simple-container-selector:tag_mode": 1b,
      "simple-container-selector:container_tag": "simple-container-selector:33778090.1503683353414782"
    }
  },
  id: "minecraft:chest",
  ...
}
```

- 双箱的附件统一保存在主半箱（原版 `FIRST` / `RIGHT` 那半）上；查看另一半方块可能看不到该键。
- 实体容器可用 `/data get entity <选择器>` 查看。

## 声明

- 本项目在设计移动逻辑时借鉴了 **一键背包整理Next** 的操作逻辑；
- 本项目的 gui 设计借鉴了 **Inventory Management** 的素材；
- 本项目暂时没有向 Forge/NeoForge 端开发的准备。

## LICENSE

本项目基于 [MIT License](LICENSE) 开源，Copyright (c) 2026 SkyScale0707。
