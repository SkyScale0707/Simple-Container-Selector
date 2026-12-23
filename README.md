# Simple Container Selector（简单容器分类）

> 作者：SkyScale0707 · 适用版本：Minecraft 1.20.1 / Fabric

Simple Container Selector 是一个容器物品分类整理模组：玩家可以创建“分类标签”（标签包含显示名称和一组物品 ID），把标签绑定到容器上，再用原版 `QUICK_MOVE` 一键将背包中属于该标签的物品存入当前容器（只存不取）。容器界面左侧会注入状态与操作图标按钮。

- **模组 ID**：`simple-container-selector`
- **运行环境**：Minecraft `1.20.1`、Fabric Loader `>= 0.20.1`、Fabric API `0.92.13+1.20.1`、Java 17
- **支持容器**：箱子/陷阱箱（含大箱子，统一归并到主半箱）、木桶、潜影盒、运输矿车、箱船
- **构建**：`JAVA_HOME="D:/java_develop_kit/jdk-25-oracle" ./gradlew build --offline`

## 1.20.1 纯客户端方案

1.20.1 没有可用的 Fabric Data Attachment API，因此本移植不使用附件 API，也不向方块实体/实体 NBT 写入数据。容器状态按以下文件保存在客户端配置目录：

- `config/simple-container-selector/selectortags.json`：全局分类标签
- `config/simple-container-selector/containertags.json`：方块容器状态，键为 `dimension + "x,y,z"`
- `config/simple-container-selector/containerentitytags.json`：实体容器状态，键为 `dimension + uuid`

客户端通过 Mixin 记录右键容器交互，并在容器界面初始化时校验界面类型、行数和距离后定位当前容器。大箱子会自动归一化到原版 `FIRST`（RIGHT）主半箱。

## 已知限制

- 容器绑定保存在客户端本地；同一存档跨会话有效，但删除并重建同坐标容器可能继承旧绑定。
- 尚未实现 C2S/S2C 网络同步；专用服务器场景下 `/selecttags` 指令与客户端 GUI 各自读取本侧配置。
- 未在真实游戏客户端中进行自动化集成测试；本版本已通过 `./gradlew build --offline` 编译与打包。

## LICENSE

本项目基于 [MIT License](LICENSE) 开源，Copyright (c) 2026 SkyScale0707。