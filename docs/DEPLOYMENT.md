# 批量更新测试客户端

[首页](../README.md) · [构建说明](BUILDING.md)

先关闭游戏，构建后双击[更新截图到剪切板.cmd](../deploy/更新截图到剪切板.cmd)。需要 Python 3.11 及以上，仅使用标准库。它只读取现成的 dist 包，不会自动构建或下载。

将 [配置模板](../deploy/instances.example.txt) 复制为 `deploy/instances.txt`，在其中设置来源、备份目录和实例。每行按游戏版本、加载器和 mods 目录匹配，行首加 # 可停用。没有对应构建时跳过。新增版本沿用 `screenshot-and-copy-0.1.7+26.3-fabric.jar` 这样的命名和包内元数据格式即可。多个构建取版本号最高的包，同版本内容变化也会更新。

更新器会备份并移走本项目的旧包（含 .jar.disabled），安装一个启用的新包。其他截图模组保持原状，如果发现 ScreenshotToClipboard，建议先在启动器中禁用它以免争用剪贴板。安装失败时自动尝试还原该实例。默认日志在 `build/sac-last-update.log`，新模板把备份放在 `deploy/backups/`。已有配置继续使用原来的 `backup` 路径。每份备份的 `original-folder.txt` 记录还原位置。

```powershell
py -3 deploy/update.py --dry-run    # 只预览，不写入
py -3 deploy/update.py              # 执行更新
py -3 -B src/test/python/test_updater.py      # 使用临时实例自测
```
