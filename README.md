# Screenshot and Copy 0.1.7 试用版

按 F2 保存截图并复制到系统剪贴板。可单独设置截图分辨率、调整窗口，或按住倍率键临时改变尺寸。用 `/sac` 查看当前设置，`/sac help` 查看全部命令。PNG 沿用游戏的无损截图，JPG 默认使用 high (0.92)。切换格式会保留上一次选择的 JPG 画质。

这是客户端模组。截图成功时只显示游戏原有的保存消息。复制成功和 JPG 另存成功都不会再发消息。错误和设置反馈仍由 notification 控制。

| 加载器 | Minecraft | 包数 |
| --- | --- | ---: |
| Fabric | 1.14.4、1.15.2、1.16.5、1.17.1、1.18.2、1.19.4、1.20.1、1.20.4、1.21.1、1.21.11、26.1、26.1.1、26.1.2、26.2、26.3、26.4 | 16 |
| Forge | 1.7.10、1.8.9、1.12.2、1.16.5、1.18.2、1.20.1 | 6 |
| NeoForge | 1.21.1、26.1.2 | 2 |
| LiteLoader | 1.12.2 | 1 |

本机隔离测试使用原版图形设置，通过测试代码触发截图流程。测试窗口为 480×300，目标为 800×450。没有写入系统剪贴板，没有逐项测试实体按键、多人服务器、光影或第三方模组组合。

## 安装与试用

从发布压缩包或 dist 选择一个与游戏和加载器相符的文件，放入对应实例的 mods。1.12.2 纯 LiteLoader 选择 .litemod，Forge 与 LiteLoader 混用时只放 Forge 版。26.x Fabric 需要对应版本的 Fabric API。1.7.10 至 1.12.2 使用 Java 8。不要同时安装其他自动复制截图的模组，以免竞争剪贴板。

1. 在窗口模式进入世界，执行 `/sac window 1080P`，等提示后用 `/sac window current` 确认实际游戏区域是 1920×1080。用 `/sac window restore` 恢复上次窗口状态。
2. 执行 `/sac resolution 4K`。按 F2 后检查原图是否为 3840×2160，再粘贴到画图。确认窗口尺寸没有永久变化。
3. 按住左 Ctrl 再按 F2，默认目标为 7680×4320。按键设置可改绑。先在小尺寸试验，8K 和 16K 可能耗尽显存。切换尺寸时可能短暂闪烁。
4. 输入 `/sac factor 1/3` 和 `/sac resolution 1921 1082`，修饰键截图应为 640×360，有小数时向下取整。倍率 1 只禁用修饰键。
5. 输入 `/sac notification off` 后再执行 `/sac` 和截图，检查是否静音。用 `/sac notification on` 恢复。
6. 测试 `/sac disable` 时原版截图不受干预，`/sac enable` 恢复模组。
7. 在聊天框输入 `/sac copy`，再加一个空格，连续按 Tab。输入框应在 `on` 和 `off` 之间切换。按 Esc 退出即可，按 Enter 才会执行。也可以用主命令 `/screenshot-and-copy` 测试。

## 语言与聊天历史

- 语言跟随 Minecraft 的语言设置。选择简体中文（`zh_cn`）或英语（`en_us`）即可切换帮助、命令反馈、错误提示、配置文件链接和按键名称。其他语言默认使用英文。更改语言后，重新输入 `/sac help` 即可查看对应语言的帮助。
- 命令、参数和配置文件内的预设名不会翻译。切换语言后，已有命令历史、快捷键和分辨率别名可以继续使用。
- 用 Enter 提交 `/sac` 或 `/screenshot-and-copy` 后，重新打开聊天框，按 ↑ 找回命令，按 ↓ 向后浏览。关闭通知后仍会记录命令。只按 Tab 补全不写入历史。连续重复命令是否合并、退出游戏后是否保留历史都遵循对应版本的原版规则。
- 制作翻译资源包时，可覆盖 `assets/sac/lang/zh_cn.json` 或 `en_us.json` 中的条目。请保留 `%s` 占位符，并让翻译包优先于模组资源加载。1.12.2 使用 `zh_cn.lang`、`en_us.lang`，1.7.10 和 1.8.9 使用 `zh_CN.lang`、`en_US.lang`。

## 命令

主命令为 `/screenshot-and-copy`，别名为 `/sac`。以下为子命令。

| 子命令 | 效果 |
| --- | --- |
| enable / disable | 启用或完全停用截图处理，停用时保留原版提示 |
| copy on / off | 开关自动复制，开启时复制最终保存的图片 |
| notification on / off | 开关本模组消息与原版截图提示，关闭后也看不到错误和链接 |
| resolution default / 预设 / 宽 高 | 跟随游戏或按目标尺寸临时重新渲染 |
| window default / 预设 / 宽 高 | 恢复上次窗口状态或调整游戏实际像素尺寸 |
| window center / maximize / restore / current | 居中、最大化、恢复或查询 |
| factor 1/4 / 1/3 / 1/2 / 1 / 2 / 3 / 4 | 按住修饰键时宽高分别乘以该系数 |
| delay 1–60 | 默认等待 3 帧，同尺寸直接截图 |
| format default / png / jpg | 跟随来源、无损 PNG 或另存 JPG。JPG 画质默认 high |
| quality lossless / high / standard / low / 小数 | lossless 切到 PNG。其他参数设置 JPG 画质，已选 PNG 时保留 PNG |
| 直接输入 `/sac` 或 `/screenshot-and-copy` | 查看当前开关、尺寸、倍率、延迟和输出格式 |
| help / help 子命令 | 查看分类帮助或单项说明，例如 `/sac help copy` |
| reset | 恢复默认设置，保留分辨率预设 |

子命令缺少参数或参数有误时，会显示对应的用法和作用，设置保持原样。关闭通知会同时隐藏命令反馈，输入 `/sac notification on` 可重新开启。

### 保存格式、画质与剪贴板

- `/sac format default` 跟随来源。原版 F2 保存 PNG，自动复制使用游戏或截图模组保存的文件。
- `/sac format png` 使用原版无损 PNG。已有 PNG 不重写，JPG 画质对它没有影响。如果其他模组提供了不同格式的图片，才会额外转换为 PNG。
- `/sac format jpg` 保留游戏保存的原图，在同一目录另存 JPG，并从真正写入的 JPG 复制。首次使用默认为 high (0.92)。文件重名时自动加后缀，不覆盖已有文件。来源已是 JPG 或 JPEG 时直接使用，避免重复有损压缩。
- `/sac copy off` 只关闭复制，仍按当前格式保存。另存失败时保留原文件，剪贴板维持原状。

原版截图消息中的链接仍指向游戏保存的原图。若要把 JPG 作为附件发送，请选择另存的 .jpg 文件。两份文件都会占用磁盘空间。

| 命令 | 画质设置 | 适合的场景 |
| --- | --- | --- |
| `/sac quality lossless` | 无损 PNG | 保存原始像素、后续编辑 |
| `/sac quality high` | JPG 0.92（默认），优先 4:4:4 | 彩色文字、像素画和界面细节 |
| `/sac quality standard` | JPG 0.75 | 日常分享 |
| `/sac quality low` | JPG 0.50 | 文件大小优先 |

Tab 只补全上面四档。手动输入 `/sac quality 0.87` 可以指定 0 到 1（含两端）之间的 JPG 质量。使用小数点，省略百分号。即使设为 1，JPG 仍然有损。

在 default 模式下选择 JPG 画质会直接启用 JPG。用 `/sac format png` 或 `/sac quality lossless` 选择 PNG 后，切换画质只更新 JPG 设置。例如先选 PNG，再输入 `/sac quality low`，截图仍为无损 PNG。执行 `/sac format jpg` 后才会按 low 导出。直接输入 `/sac` 可查看当前格式和记住的 JPG 画质。重置后恢复跟随来源，JPG 画质恢复为 high。

JPG 质量从 0.90 起优先保留每个像素的色度信息（4:4:4），文件通常更大，后台编码也会多花一些时间。低于 0.90 时使用编码器默认采样，常见 Java 运行时为 4:2:0。编码器不支持指定采样时，模组会用相同质量及默认采样保存。质量参数控制编码过程，不能用来推算保留的细节比例或文件大小。

复制时，普通图片粘贴使用最终文件解码后的像素。文件不超过 64 MiB 且内存充足时，模组还提供该文件的 PNG 或 JPEG 原始数据。接收软件可以自行选择粘贴格式或重新编码，粘贴后的文件大小可能变化。将有损 JPG 转存为 PNG 无法恢复之前丢失的细节。

旧配置中的 `ultra`、`balanced`、`small`、`smallest` 分别按 0.98、0.82、0.65、0.45 读取，下次保存配置时写入对应小数。旧版 `lossless` 配置保留原有输出格式，JPG 画质初始化为 high。已有的 standard、自定义小数等设置会继续使用。

## 自定义预设

首次启动生成 `config/screenshot-and-copy.json`。分辨率和窗口命令的提示附有本地文件链接。在 presets 内添加或删除条目，例如将其改成下面的内容。键名就是 Tab 补全显示的别名，不区分大小写，不含空格。default 为保留项，始终存在。修改后重新输入命令即可读取预设，已选尺寸按像素值保存。

```json
{
  "720P": {"width":1280,"height":720},
  "1080P": {"width":1920,"height":1080},
  "2K": {"width":2560,"height":1440},
  "4K": {"width":3840,"height":2160},
  "8K": {"width":7680,"height":4320},
  "带鱼屏": {"width":3440,"height":1440}
}
```

## 边界

- 自定义截图和倍率结果的长边不超过 15360、短边不超过 8640。超限会取消该次截图。显卡纹理上限和 Java 内存检查不能保证显存充足。第三方独立截图不受本模组的渲染限制。
- 无图形环境的游戏 JVM 会尝试调用同一 Java 安装下的独立进程复制最终保存的图片。系统权限或桌面环境可能阻止复制。
- Fabric 可选接入 Fabrishot 保存回调，需开启文件保存，支持 ImageIO 可读图片。不接管它的高分辨率渲染。未实测 OptiFine、Fabrishot 的实际组合。旧版普通截图回调主要识别原版时间戳文件名，第三方改名可能导致漏复制。
- 1.14.4 起使用游戏原生的 Brigadier 补全菜单。1.7.10、1.8.9 和 1.12.2 由原版在聊天栏列出多个候选，同时在输入框中填入并轮换。关闭通知后补全仍然可用。老版本补全命令名时会合并服务器返回的候选，输入完整命令名和空格后，子命令及参数由客户端直接补全。
- 旧版切换窗口前请先退出全屏，1.12.2 及之前的 maximize 按可用空间估算窗口尺寸。
- 旧版按键注册失败时使用固定左 Ctrl。1.7.10 到 1.12.2 Forge 使用启动时类转换，请只安装与版本完全相符的包。
- 窗口由系统管理，缩放、边框或最小尺寸限制可能使最终尺寸不同，命令会回报实际值。

## 本地构建

中英文源文件在 `resources/assets/sac/lang/`。旧版构建会据此生成对应的 `.lang` 文件。`tests/ports.ps1` 验证命令记录、语言切换及补全，`tests/packages.py` 核对各构建的语言键、占位符和资源路径。

共享命令和图片处理位于 `src/sac`。26.x 使用 `fabric` 或 `neo` 入口与 `glfw`、`glfw262`、`sdl` 窗口适配。旧版本入口、映射与构建脚本位于 `ports`，双语资源位于 `resources/assets/sac/lang`。

使用 PowerShell 7、JDK 25 和 Python 3.11+。设置 `SAC_JDK` 为 JDK 根目录，未设置时读取 `JAVA_HOME` 或 PATH 中的 javac。设置 `SAC_CLIENTS` 为启动器实例根目录，或在本机 `deploy/instances.txt` 中设置 `root`。根目录下需有 `高版本`、`低版本`、`模组端` 三个目录，分别包含各自的 `versions` 和 `libraries`。游戏、加载器与依赖均需自行准备。

根目录的 `build.ps1 -Root` 接受单个游戏目录（Fabric 传高版本，NeoForge 传模组端）。`ports` 和 `tests` 的脚本接受包含这三个目录的父目录。脚本读取本机已有启动器实例和 libraries，不联网，不会将模组装入游戏。可传 -Root 和 -Jdk 覆盖路径。版本目录按「版本号 空格 加载器名」命名。26.1、26.1.1 使用 build 目录同名原版 JAR 和 26.1.2 实例依赖，26.2 使用服务端模组目录的客户端 JAR。tests/Check.java 和 tests/Quality.java 使用临时配置、Brigadier、ImageIO 及隔离剪贴板验证实际保存结果，不写系统剪贴板。

```powershell
./build.ps1
./build.ps1 -Neo
./ports/build.ps1
./ports/legacy.ps1
./tests/ports.ps1
py -3 -B tests/packages.py --bundle
```

## 一键更新测试客户端

先关闭游戏，构建后双击项目里的「更新截图到剪切板.cmd」。需要 Python 3.11 及以上，仅使用标准库。它只读取现成的 dist 包，不会自动构建或下载。

将 [配置模板](deploy/instances.example.txt) 复制为 `deploy/instances.txt`，在其中设置来源、备份目录和实例。每行按游戏版本、加载器和 mods 目录匹配，行首加 # 可停用。没有对应构建时跳过。新增版本沿用 `screenshot-and-copy-0.1.7+26.3-fabric.jar` 这样的命名和包内元数据格式即可。多个构建取版本号最高的包，同版本内容变化也会更新。

更新器会备份并移走本项目的旧包（含 .jar.disabled），安装一个启用的新包。其他截图模组保持原状，如果发现 ScreenshotToClipboard，建议先在启动器中禁用它以免争用剪贴板。安装失败时自动尝试还原该实例。默认日志在 `build/sac-last-update.log`，备份在 `build/SAC-backups`，每份备份内的 original-folder.txt 记录还原位置。

```powershell
py -3 deploy/update.py --dry-run    # 只预览，不写入
py -3 deploy/update.py              # 执行更新
py -3 -B tests/test_updater.py      # 使用临时实例自测
```

## 许可

本项目沿用模组元数据中的 All Rights Reserved 声明。
