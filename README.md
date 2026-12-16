# Screenshot and Copy

按 **F2** 保存 Minecraft 截图，同时把图片复制到系统剪贴板。可以单独指定截图分辨率，也可以按住倍率键临时放大或缩小。游戏窗口和最终图片可以使用不同尺寸。

[使用手册](docs/USAGE.md) · [多版本构建](docs/BUILDING.md) · [测试说明](docs/TESTING.md) · [批量更新](docs/DEPLOYMENT.md)

## 快速上手

| 想做什么 | 操作 |
| --- | --- |
| 用当前分辨率截图 | 按 **F2**，在画图或聊天软件中粘贴 |
| 查看设置和帮助 | `/sac` · `/sac help` |
| 设置 4K 截图 | `/sac resolution 4K` |
| 恢复跟随游戏分辨率 | `/sac resolution default` |
| 在保存原图的同时另存 JPG | `/sac format jpg` |
| 只保存，关闭复制 | `/sac copy off` |
| 调整窗口并恢复 | `/sac window 1080P` · `/sac window restore` |

默认按住**左 Ctrl** 再按 **F2**，宽高各放大两倍。建议先用较小尺寸试拍，4K 放大两倍就是 8K。分辨率、按键、JPG 画质与自定义预设见[使用手册](docs/USAGE.md)。

## 安装

从发布压缩包或本地构建的 `dist/` 中选一个与**游戏版本和加载器同时匹配**的文件，放进客户端实例的 `mods/`。26.x Fabric 还需要对应版本的 Fabric API。1.12.2 纯 LiteLoader 使用 `.litemod`，同时安装 Forge 时只选 Forge 版。

| 加载器 | Minecraft |
| --- | --- |
| Fabric | 1.14.4、1.15.2、1.16.5、1.17.1、1.18.2、1.19.4、1.20.1、1.20.4、1.21.1、1.21.11、26.1、26.1.1、26.1.2、26.2、26.3、26.4 |
| Forge | 1.7.10、1.8.9、1.12.2、1.16.5、1.18.2、1.20.1 |
| NeoForge | 1.21.1、26.1.2 |
| LiteLoader | 1.12.2 |

## 开发

[命令、图片与配置](src/main/java/sac) 由所有版本共享。按游戏版本选择 [旧版](src/legacy)、[Mixin 版](src/mixin) 或 [26.x](src/modern) 入口。具体设置见 [versions](versions)。

使用 JDK 25–27。Windows 上将 `./gradlew` 换成 `.\gradlew.bat`。

```sh
./gradlew test
./gradlew :1.20.1:buildFabric
```

完整构建覆盖 19 个游戏版本、25 个目标，另需 Python 3.11+ 和 LiteLoader 本地开发库。详见[构建说明](docs/BUILDING.md)。

## 许可

沿用模组元数据中的 All Rights Reserved 声明。
