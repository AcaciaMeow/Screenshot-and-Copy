"""Install local Screenshot and Copy builds into explicitly configured Minecraft clients."""
import argparse
import hashlib
import json
import re
import shutil
import sys
import tempfile
import tomllib
import zipfile
from datetime import datetime
from pathlib import Path

DEFAULT = Path(__file__).resolve().with_name("instances.txt")
MC = r"[0-9]+(?:\.[0-9]+){1,2}"
LOADERS = {"fabric", "forge", "neoforge", "liteloader"}
PACKAGE = re.compile(
    rf"screenshot-and-copy-(?P<release>[0-9]+\.[0-9]+\.[0-9]+"
    rf"(?:-(?P<stage>alpha|beta|rc)\.?(?P<num>[0-9]+))?)"
    rf"\+(?P<mc>{MC})-(?P<loader>fabric|neoforge|forge|liteloader)\.(?P<ext>jar|litemod)", re.I
)
OTHER = re.compile(r"screenshot-?to-?clipboard", re.I)


def read_config(config):
    settings, rows = {}, []
    for number, line in enumerate(config.read_text("utf-8-sig").splitlines(), 1):
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        if "|" in line:
            fields = [field.strip() for field in line.split("|")]
            if len(fields) == 3:
                mc, loader, folder = fields
                if re.fullmatch(MC, mc) and loader.lower() in LOADERS and folder:
                    rows.append((mc, loader.lower(), folder))
                    continue
        else:
            key, _, value = map(str.strip, line.partition("="))
            if key in {"root", "source", "backup"} and key not in settings and value:
                settings[key] = (config.parent / value).resolve()
                continue
        raise ValueError(f"配置第 {number} 行有误  {line}")
    if len(settings) != 3 or not rows:
        raise ValueError("请配置 root、source、backup 以及至少一个实例")
    source, backup = settings["source"], settings["backup"]
    targets = {}
    for mc, loader, folder in rows:
        mods = (settings["root"] / folder).resolve()
        if (mods.name.lower() != "mods" or mods in targets
                or source.is_relative_to(mods) or backup.is_relative_to(mods)
                or mods.is_relative_to(backup) or mods.is_relative_to(source)):
            raise ValueError(f"mods 路径不正确、重复或与来源/备份目录重叠  {mods}")
        targets[mods] = (mc, loader)
    return source, backup, targets


def catalog(source):
    latest = {}
    for path in source.iterdir():
        match = PACKAGE.fullmatch(path.name)
        if not match:
            continue
        key = match["mc"], match["loader"].lower()
        version = tuple(map(int, match["release"].split("-")[0].split(".")))
        stage = ("alpha", "beta", "rc", "").index((match["stage"] or "").lower())
        rank = version, stage, int(match["num"] or 0)
        if key not in latest or rank > latest[key][0]:
            latest[key] = rank, path
        elif rank == latest[key][0]:
            raise ValueError(f"有多个相同版本的构建  {latest[key][1].name} 和 {path.name}")
    if not latest:
        raise ValueError(f"未找到 Screenshot and Copy 构建，请先构建  {source}")
    return {key: path for key, (_, path) in latest.items()}


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").digest()


def validate(path, filename):
    """Check the archive itself, not just its filename. build.ps1 has no checksum manifest."""
    match = PACKAGE.fullmatch(filename)
    mc, loader, release = match["mc"], match["loader"].lower(), match["release"]
    with zipfile.ZipFile(path) as jar:
        if jar.testzip() or not any(name.endswith(".class") for name in jar.namelist()):
            raise ValueError(f"损坏或不完整的构建  {filename}")
        if (loader == "liteloader") != (match["ext"].lower() == "litemod"):
            raise ValueError(f"扩展名与加载器不符  {filename}")
        if loader == "liteloader":
            meta = json.loads(jar.read("litemod.json"))
            valid = (meta["name"] == "screenshotandcopy" and meta["version"] == release
                     and meta["mcversion"] == mc)
        elif loader == "forge" and mc in {"1.7.10", "1.8.9", "1.12.2"}:
            valid = any(m["modid"] == "sac" and m["version"] == release and m["mcversion"] == mc
                        for m in json.loads(jar.read("mcmod.info")))
        elif loader == "fabric":
            meta = json.loads(jar.read("fabric.mod.json"))
            valid = (meta["id"] == "sac" and meta["version"] == f"{release}+{mc}"
                     and meta["depends"]["minecraft"] == mc)
        else:
            name = "neoforge.mods.toml" if loader == "neoforge" else "mods.toml"
            meta = tomllib.loads(jar.read("META-INF/" + name).decode("utf-8-sig"))
            valid = (any(mod["modId"] == "sac" and mod["version"] == release
                         for mod in meta["mods"])
                     and any(dep["modId"] == "minecraft" and dep["versionRange"] == f"[{mc}]"
                             for dep in meta["dependencies"]["sac"]))
        if not valid:
            raise ValueError(f"包内模组 ID 或版本与文件名不符  {filename}")


def verified_copy(src, dst, expected):
    shutil.copy2(src, dst)
    if digest(dst) != expected:
        raise OSError(f"复制校验失败  {dst}")


def install(mods, package, expected, old, save):
    # Keep a verified backup even if the source, backup and game are on different drives.
    with tempfile.TemporaryDirectory(prefix=".sac-", dir=mods) as work:
        staged = Path(work) / "update.tmp"
        verified_copy(package, staged, expected)
        originals = {}
        if old:
            save.mkdir(parents=True)
            (save / "original-folder.txt").write_text(str(mods), encoding="utf-8")
            for path in old:
                originals[path] = digest(path)
                verified_copy(path, save / path.name, originals[path])

        removed = []
        try:
            for path in old:
                if digest(path) != originals[path]:
                    raise OSError(f"更新期间文件被修改  {path}")
                path.unlink()
                removed.append(path)
            destination = mods / package.name
            if destination.exists():
                raise FileExistsError(destination)
            staged.rename(destination)
        except Exception as error:
            failed = []
            for path in removed:
                try:
                    restore = Path(work) / "restore.tmp"
                    verified_copy(save / path.name, restore, originals[path])
                    if path.exists():
                        raise FileExistsError(path)
                    restore.rename(path)
                except OSError:
                    failed.append(path.name)
            if failed:
                raise OSError(f"{error}。请从 {save} 手动恢复 {', '.join(failed)}") from error
            raise


def update(config, dry, say):
    source, backup, targets = read_config(config)
    packages = catalog(source)
    run = None
    changed = same = skipped = errors = 0
    say(f"构建目录  {source}")
    for key, package in packages.items():
        if key not in targets.values():
            say(f"[未配置实例] {package.name}")
    for index, (mods, key) in enumerate(targets.items(), 1):
        package = packages.get(key)
        if not package:
            skipped += 1
            continue
        label = mods.parent.name
        try:
            if not mods.is_dir():
                raise FileNotFoundError(f"未找到目录  {mods}")
            if package.is_symlink() or not package.is_file():
                raise ValueError(f"构建不是普通文件  {package}")
            expected = digest(package)
            validate(package, package.name)
            old = []
            for path in mods.iterdir():
                name = path.name.lower()
                if PACKAGE.fullmatch(name.removesuffix(".disabled")):
                    if path.is_symlink() or not path.is_file():
                        raise ValueError(f"请检查非常规文件  {path}")
                    old.append(path)
                elif name.endswith(".jar") and OTHER.search(name):
                    say(f"[提醒] {label}  另有 {path.name}，可能争用剪贴板，已保留")
            if old == [mods / package.name] and digest(old[0]) == expected:
                say(f"[已是最新] {label}")
                same += 1
                continue
            if not dry:
                if old and run is None:
                    # Consecutive runs may see the same Windows clock tick.
                    backup.mkdir(parents=True, exist_ok=True)
                    stamp = datetime.now().strftime("%Y%m%d-%H%M%S-%f")
                    run = Path(tempfile.mkdtemp(prefix=stamp + "-", dir=backup))
                install(mods, package, expected, old, run / f"{index:02}-{label}" if old else None)
            before = ", ".join(p.name for p in old) or "首次安装"
            say(f"[{'预览' if dry else '已更新'}] {label}  {before} -> {package.name}")
            changed += 1
        except Exception as error:
            say(f"[失败] {label}  {package.name}  {error}")
            errors += 1
    say(f"\n{'待更新' if dry else '已更新'} {changed}    已是最新 {same}    尚无构建 {skipped}    失败 {errors}")
    if run is not None and any(run.iterdir()):
        say(f"旧包备份  {run}")
    if skipped == len(targets):
        raise ValueError("所有实例都缺少匹配的构建，请检查配置和文件名")
    return int(errors > 0)


def main():
    parser = argparse.ArgumentParser(description="截图到剪切板 · 一键更新")
    parser.add_argument("--config", type=Path, default=DEFAULT, help="指定实例配置文件")
    parser.add_argument("--dry-run", action="store_true", help="只预览，不写入文件")
    args = parser.parse_args()
    config = args.config.resolve()
    try:
        if args.dry_run:
            return update(config, True, print)
        logs = config.parent.parent / "build" if config == DEFAULT else config.parent
        logs.mkdir(parents=True, exist_ok=True)
        # On Windows, the lock is released automatically when the file closes.
        with (logs / "sac-update.lock").open("a+b") as lock:
            if sys.platform == "win32":
                import msvcrt
                lock.seek(0)
                try:
                    msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
                except OSError as error:
                    raise OSError("另一个更新程序正在运行或锁文件不可用") from error
            with (logs / "sac-last-update.log").open("w", encoding="utf-8") as log:
                def say(message):
                    print(message)
                    print(message, file=log, flush=True)
                say(f"截图到剪切板 · 一键更新  {datetime.now():%Y-%m-%d %H:%M:%S}\n配置  {config}")
                return update(config, False, say)
    except Exception as error:
        print(f"更新中止  {error}")
        return 1


if __name__ == "__main__":
    sys.exit(main())
