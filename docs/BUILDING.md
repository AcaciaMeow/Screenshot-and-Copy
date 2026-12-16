# 构建与移植 Screenshot and Copy

[首页](../README.md) · [测试说明](TESTING.md) · [更新测试客户端](DEPLOYMENT.md)

## 环境

- 使用 JDK 25、26 或 27 运行仓库内的 Gradle 9.9.4 Wrapper。各版本的编译目标由 `versions/<游戏版本>/gradle.properties` 中的 `java_release` 决定。
- 只有构建 1.12.2 LiteLoader 时才需要本地的 `liteloader-1.12.2-SNAPSHOT.jar`。所需文件的 SHA-256 见依赖锁中的 `lite.jar`。设置环境变量 `LITELOADER_JAR`，也可以在命令末尾加 `"-PliteLoader=完整路径"`。
- 第一次运行时，Wrapper 下载 Gradle。构建按需把游戏与依赖缓存到 `.gradle/minecraft/`。校验值来自各版本的配置和 [依赖锁](../gradle/dependencies.lock.json)。缓存齐备后可以加 `--offline`。
- 完整验证还需要 Python 3.11 或更新版本，只使用标准库。默认执行 `python`，可加 `"-Ppython=Python 解释器完整路径"`。构建普通单包不依赖 Python。

## 常用命令

在仓库根目录执行。以下使用 PowerShell，macOS 和 Linux 将 `.\gradlew.bat` 换为 `./gradlew`。使用类 Unix 系统时可以用 `export LITELOADER_JAR=/path/to/liteloader-1.12.2-SNAPSHOT.jar` 设置本地库。

```powershell
.\gradlew.bat targets                  # 列出所有目标及任务名
.\gradlew.bat test                     # 运行快速检查
.\gradlew.bat :1.20.1:buildFabric      # 只构建指定版本的 Fabric 包
.\gradlew.bat :1.20.1:build            # 构建该版本的所有加载器
.\gradlew.bat buildNeoforge            # 构建所有支持 NeoForge 的版本

$env:LITELOADER_JAR = 'D:\libs\liteloader-1.12.2-SNAPSHOT.jar'
.\gradlew.bat buildAndGather           # 全部目标与测试
.\gradlew.bat bundle                   # 另生成含说明与校验清单的 ZIP
```

单独构建的文件在 `build/versions/<游戏版本>/libs/`。完整执行 `buildAndGather` 或 `build` 后，从 `dist/` 取安装包及 `SHA256SUMS.txt`。`bundle` 的 ZIP 在 `build/gradle/distributions/`。单目标构建不会刷新 `dist/`，批量更新前请运行完整构建。

`clean` 会清理 Gradle 的工作目录，保留下载缓存、上次汇总的 `dist/` 和本地更新器备份。构建本身不会向游戏实例安装文件。

## 如何定位代码

[settings.json](../settings.json) 列出游戏版本。[settings.gradle](../settings.gradle) 为每个版本注册一个 Gradle 子项目，共用 [common.gradle](../common.gradle)。根目录的 [gradle.properties](../gradle.properties) 维护模组版本，打包名称和加载器元数据从这里读取。

| 位置 | 负责的内容 |
| --- | --- |
| [src/main](../src/main) | 全版本共享的截图格式、编码、剪贴板、命令、翻译和配置 |
| [src/compat](../src/compat) | 1.x 适配共用的客户端桥接、按键绑定和截图逻辑 |
| [src/legacy](../src/legacy) | 1.7.10、1.8.9、1.12.2 的 Forge 与 LiteLoader 入口、类转换和 LWJGL 2 窗口 |
| [src/mixin](../src/mixin) | 1.14.4 到 1.21.11 的注入、补全树、名称映射与 GLFW 窗口 |
| [src/modern](../src/modern) | 26.x 直接调用游戏 API。按加载器、窗口系统和渲染阶段选择对应代码 |
| [src/test](../src/test) | 独立 Java 检查、成品校验与 Python 更新器测试 |

## 增加游戏版本

1. 从 [versions](../versions) 复制一个相近目录，在 `settings.json` 中注册新版本。设置 `loaders`、`java_release` 和 `adapter`。例如 [1.20.1](../versions/1.20.1) 共用 Mixin 适配层，[26.1.2](../versions/26.1.2) 直接使用游戏类。
2. 对 1.x 版本，先核对 [Mixin 映射](../src/mixin/mappings) 或 [旧版映射](../src/legacy/mappings)。只在版本目录的 `fabric.properties`、`forge.properties` 等文件中写出变化的符号。值为 `-` 表示该版本取消了此符号。
3. 对 26.x，核对 Mojang 版本清单的 `downloads.client.sha1`、Fabric API、LWJGL、窗口与渲染 API。`window_api` 控制 GLFW 或 SDL，`render_api` 决定直接调整帧缓冲还是由渲染提取阶段调整。
4. 新增库时在 [依赖锁](../gradle/dependencies.lock.json) 登记实际下载 URL 和 SHA-256。构建脚本只把库放入编译或测试路径，成品不会携带游戏类或 Fabric API。
5. 先运行单版本构建，再运行 `buildAndGather`。除自动检查外，还需按[实机清单](TESTING.md) 检查 F2、倍率、窗口切换、保存消息和真实粘贴结果。

## 从旧版构建脚本迁移

原来的 `build.ps1`、`ports/build.ps1` 和 `ports/legacy.ps1` 由同一套任务替代。构建无需 `SAC_CLIENTS`、特定目录名或客户端实例。此前放在 `build/` 的 26.1 与 26.1.1 客户端也由依赖任务管理。`deploy/instances.txt` 仅供本地更新器使用。
