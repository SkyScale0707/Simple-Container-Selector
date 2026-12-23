# Simple Container Selector（简单容器分类）

> 作者：SkyScale0707 · 适用版本：Minecraft 1.20.1 / Fabric

Simple Container Selector 是一个容器物品分类整理模组：玩家可以创建“分类标签”（标签包含显示名称和一组物品 ID），把标签绑定到容器上，再用原版 `QUICK_MOVE` 一键将背包中属于该标签的物品存入当前容器（只存不取）。容器界面左侧会注入状态与操作图标按钮。

- **模组 ID**：`simple-container-selector`
- **运行环境**：Minecraft `1.20.1`、Fabric Loader `>= 0.20.1`、Fabric API `0.92.13+1.20.1`、Java 17
- **支持容器**：箱子/陷阱箱（含大箱子，统一归并到主半箱）、木桶、潜影盒、运输矿车、箱船
- **构建**：`JAVA_HOME="D:/java_develop_kit/jdk-25-oracle" ./gradlew build --offline`

## 1.20.1 容器状态方案

1.20.1 没有可用的 Fabric Data Attachment API，因此本移植不使用附件 API，也不向方块实体/实体 NBT 写入数据。容器状态按以下文件保存：

- `config/simple-container-selector/selectortags.json`：全局分类标签（仍在配置目录）
- `<save>/simple-container-selector/containertags.json`：当前存档的方块容器状态，键为 `dimension + "x,y,z"`
- `<save>/simple-container-selector/containerentitytags.json`：当前存档的实体容器状态，以 `uuid` 为持久身份（`dimension` 仅记录最近位置）

打开容器界面本身不会创建空状态条目。只有用户首次将容器的 `tag_mode` 设为 `true`，或显式绑定标签时，才会创建并持久化状态；因此宝藏箱等自然生成的箱子不会因为被打开就占用状态文件。

客户端通过 Mixin 记录右键容器交互，并在容器界面初始化时校验界面类型、行数和距离后定位当前容器。大箱子会自动归一化到原版 `FIRST`（RIGHT）主半箱。

实体容器状态以 `uuid` 作为实体存在期间的持久身份：攻击、移动、离开追踪范围、区块卸载和维度变化都不会删除数据；仅在实体真正被移除（`Entity.remove` 且 `RemovalReason.shouldDestroy()`）时由服务端侧的公共 Mixin 清理对应 UUID 记录。

## 已知限制

- 容器绑定按存档保存；进入不同存档时会切换到对应存档目录下的 `simple-container-selector/` 文件。
- 尚未实现 C2S/S2C 网络同步；专用服务器场景下客户端无法访问服务器存档目录，因此无法进行远程服务器侧的持久化；`/selecttags` 指令与客户端 GUI 也各自读取本侧配置。
- 实体真正被移除时的自动清理由服务端侧的公共 Mixin 执行；专用服务器未安装本模组时，客户端无法可靠区分实体销毁与区块卸载，因此会保留旧 UUID 记录。
- 旧版放在 `config/simple-container-selector/` 下的 `containertags.json`、`containerentitytags.json` 不会自动迁移到存档目录。
- 未在真实游戏客户端中进行自动化集成测试；本版本已通过 `./gradlew build --offline` 编译与打包。

## LICENSE

本项目基于 [MIT License](LICENSE) 开源，Copyright (c) 2026 SkyScale0707。