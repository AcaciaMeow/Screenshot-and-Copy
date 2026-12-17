# SPDX-License-Identifier: MPL-2.0

"""Verify the entire release matrix without reading or modifying a game instance."""
import json
import tomllib
from hashlib import sha256
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[3]
DIST = ROOT / "dist"
LANG = "assets/sac/lang"


def properties(path):
    rows = path.read_text(encoding="utf-8").splitlines()
    return dict(line.split("=", 1) for line in rows if line and not line.startswith("#"))


def check_metadata(jar, mc, loader, project, family):
    """Validate exactly the loader and game version selected by the build matrix."""
    version = project["mod_version"]
    url = project["source_url"]
    if loader == "fabric":
        meta = json.loads(jar.read("fabric.mod.json"))
        assert meta["contact"]["sources"] == url, jar.filename
        assert meta["id"] == "sac" and meta["version"] == f"{version}+{mc}", jar.filename
        assert meta["depends"]["minecraft"] == mc, jar.filename
    elif loader == "liteloader":
        meta = json.loads(jar.read("litemod.json"))
        assert meta["url"] == url, jar.filename
        assert meta["name"] == "screenshotandcopy", jar.filename
        assert meta["version"] == version and meta["mcversion"] == mc, jar.filename
    elif family == "legacy":
        meta, = json.loads(jar.read("mcmod.info"))
        assert meta["url"] == url, jar.filename
        assert meta["modid"] == "sac" and meta["version"] == version, jar.filename
        assert meta["mcversion"] == mc, jar.filename
    else:
        file = "neoforge.mods.toml" if loader == "neoforge" else "mods.toml"
        meta = tomllib.loads(jar.read("META-INF/" + file).decode("utf-8-sig"))
        assert any(m["modId"] == "sac" and m["version"] == version and m["displayURL"] == url
                   for m in meta["mods"]), jar.filename
        assert any(d["modId"] == "minecraft" and d["versionRange"] == f"[{mc}]"
                   for d in meta["dependencies"]["sac"]), jar.filename
    assert meta["license"] == "MPL-2.0", jar.filename


def load_translations():
    translations = {
        f.stem: json.loads(f.read_text(encoding="utf-8"))
        for f in (ROOT / "src/main/resources" / LANG).glob("*.json")
    }
    en = translations["en_us"]
    assert "zh_cn" in translations
    for code, strings in translations.items():
        assert strings.keys() == en.keys(), code
        for key, text in strings.items():
            assert text and text.count("%s") == en[key].count("%s"), (code, key)
            assert not any("\u4e00" <= char <= "\u9fff" for char in en[key]), key
    return translations


def check_languages(jar, mc, legacy, translations):
    assert "sac/Lang.class" in jar.namelist()
    for code, strings in translations.items():
        assert json.loads(jar.read(f"{LANG}/{code}.json")) == strings
        if legacy:
            locale = code if mc == "1.12.2" else code[:3] + code[3:].upper()
            lines = jar.read(f"{LANG}/{locale}.lang").decode("utf-8").splitlines()
            assert dict(line.split("=", 1) for line in lines) == {
                key: value.replace("\n", "\\n") for key, value in strings.items()
            }, (jar.filename, locale)


def check_adapter(jar, mc, loader, config):
    family = config["adapter"]
    if family != "modern":
        lines = jar.read("sac.properties").decode("ascii").splitlines()
        names = dict(line.split("=", 1) for line in lines)
        assert all(names[key] for key in ("remember", "i18n", "translate"))
        assert jar.filename.endswith(names["suffix"]), jar.filename
    if loader in ("forge", "neoforge") and "pack_format" in config:
        pack = json.loads(jar.read("pack.mcmeta"))["pack"]
        assert pack["pack_format"] == int(config["pack_format"])
        if "data_pack_format" in config:
            assert pack["forge:data_pack_format"] == int(config["data_pack_format"])
            assert pack["forge:resource_pack_format"] == pack["pack_format"]
    if family == "legacy":
        assert b"suggest" in jar.read("sacboot/Transformer.class")
        assert "sac/CompletionTree.class" not in jar.namelist()
        if loader == "forge":
            assert b"FMLCorePlugin: sacboot.Plugin" in jar.read("META-INF/MANIFEST.MF")
        return

    mixins = json.loads(jar.read("sac.mixins.json"))
    for name in mixins["client"]:
        assert mixins["package"].replace(".", "/") + "/" + name + ".class" in jar.namelist()
    if family == "mixin":
        assert "Suggestions" in mixins["client"]
        assert b"sac/CompletionTree" in jar.read("sac/hooks/Suggestions.class")
        assert "sac/CompletionTree.class" in jar.namelist()
        if loader == "fabric":
            assert "Translations" in mixins["client"]
    else:
        assert sorted(mixins["client"]) == (["Grab"] if loader == "neoforge" else ["Chat", "Frame", "Grab"])
        assert "sac/Platform.class" in jar.namelist() and "sac/Renderer.class" in jar.namelist()
        assert "sac.properties" not in jar.namelist()


def check_classes(jar, release):
    tests = {p.stem for p in (ROOT / "src/test/java/sac").glob("*.java")}
    assert "sac/ClipboardImage.class" in jar.namelist()
    code = jar.read("sac/Images.class")
    for unwanted in ("图片已复制到剪贴板", "另存为 "):
        assert unwanted.encode() not in code, jar.filename
    for name in jar.namelist():
        assert not name.endswith((".java", ".bin", ".jar", ".in")), name
        if name.endswith(".class"):
            assert name.startswith(("sac/", "sacboot/")), name
            assert Path(name).stem.partition("$")[0] not in tests | {"Probe"}, name
            assert int.from_bytes(jar.read(name)[6:8], "big") == release + 44, name


def main():
    if not __debug__:
        raise RuntimeError("Run verification without Python -O")
    translations = load_translations()
    project = properties(ROOT / "gradle.properties")
    version = project["mod_version"]
    prefix = project["archives_base_name"] + "-"
    notices = {name: (ROOT / name).read_bytes() for name in ("LICENSE", "NOTICE")}
    checked = {}
    versions = json.loads((ROOT / "settings.json").read_text(encoding="utf-8"))["versions"]
    for mc in versions:
        config = properties(ROOT / "versions" / mc / "gradle.properties")
        for loader in map(str.strip, config["loaders"].split(",")):
            ext = "litemod" if loader == "liteloader" else "jar"
            path = DIST / f"{prefix}{version}+{mc}-{loader}.{ext}"
            with ZipFile(path) as jar:
                assert jar.testzip() is None, path
                for name, expected in notices.items():
                    assert jar.read(name) == expected, (path, name)
                check_metadata(jar, mc, loader, project, config["adapter"])
                check_languages(jar, mc, config["adapter"] == "legacy", translations)
                check_adapter(jar, mc, loader, config)
                check_classes(jar, int(config["java_release"]))
            checked[path.name] = sha256(path.read_bytes()).hexdigest()

    manifest = (DIST / "SHA256SUMS.txt").read_text(encoding="utf-8").splitlines()
    expected = [f"{checked[name]}  {name}" for name in sorted(checked)]
    assert manifest == expected, "Incorrect checksum manifest"
    actual = {p.name for p in DIST.iterdir()
              if p.name.startswith(prefix) and p.suffix in {".jar", ".litemod"}}
    assert actual == set(checked), "Unexpected release artifacts"
    print(f"Validated {len(checked)} packages of Screenshot and Copy {version}")


if __name__ == "__main__":
    main()
