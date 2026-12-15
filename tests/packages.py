"""Verify all artifacts before distribution. No game instance writes."""
from pathlib import Path
from hashlib import sha256
from zipfile import ZipFile
import json
import sys

root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root / "deploy"))
from update import catalog, validate

targets = {
    "fabric": "1.14.4 1.15.2 1.16.5 1.17.1 1.18.2 1.19.4 1.20.1 1.20.4 1.21.1 1.21.11 26.1 26.1.1 26.1.2 26.2 26.3 26.4",
    "forge": "1.7.10 1.8.9 1.12.2 1.16.5 1.18.2 1.20.1",
    "neoforge": "1.21.1 26.1.2",
    "liteloader": "1.12.2",
}
files = catalog(root / "dist")
lang_root = "assets/sac/lang"
translations = {
    code: json.loads((root / "resources" / lang_root / f"{code}.json").read_text(encoding="utf-8"))
    for code in ("en_us", "zh_cn")
}
en, zh = translations.values()
assert en.keys() == zh.keys()
for key in en:
    assert en[key] and zh[key] and en[key].count("%s") == zh[key].count("%s"), key
    assert not any("\u4e00" <= char <= "\u9fff" for char in en[key]), key


def check_languages(jar, mc):
    assert "sac/Lang.class" in jar.namelist()
    for code, strings in translations.items():
        assert json.loads(jar.read(f"{lang_root}/{code}.json")) == strings
        if mc in {"1.7.10", "1.8.9", "1.12.2"}:
            locale = code if mc == "1.12.2" else code[:3] + code[3:].upper()
            lines = jar.read(f"{lang_root}/{locale}.lang").decode("utf-8").splitlines()
            assert dict(line.split("=", 1) for line in lines) == {
                key: value.replace("\n", "\\n") for key, value in strings.items()
            }, (jar.filename, locale)


checked = []
ports_version = (root / "ports/version.txt").read_text(encoding="utf-8").strip()
releases = {}
for loader, versions in targets.items():
    for mc in versions.split():
        path = files[mc, loader]
        validate(path, path.name)
        family = mc.split(".")[0]
        release = path.name.split("+")[0].removeprefix("screenshot-and-copy-")
        releases.setdefault(family, release)
        assert releases[family] == release, path
        with ZipFile(path) as jar:
            check_languages(jar, mc)
            if family == "1":
                assert release == ports_version, path
                names = jar.read("sac.properties").decode("ascii").splitlines()
                for prop in ("remember", "i18n", "translate"):
                    assert any(line.startswith(prop + "=") for line in names), (path, prop)
                if loader == "fabric":
                    assert "sac/hooks/Translations.class" in jar.namelist(), path
                if loader == "forge" and mc == "1.12.2":
                    assert json.loads(jar.read("pack.mcmeta"))["pack"]["pack_format"] == 3
                if mc in {"1.7.10", "1.8.9", "1.12.2"}:
                    assert b"suggest" in jar.read("sacboot/Transformer.class"), path
                    assert "sac/CompletionTree.class" not in jar.namelist(), path
                else:
                    assert b"Suggestions" in jar.read("sac.mixins.json"), path
                    assert b"sac/CompletionTree" in jar.read("sac/hooks/Suggestions.class"), path
                    assert "sac/CompletionTree.class" in jar.namelist(), path
            code = jar.read("sac/Images.class")
            for extra in ("图片已复制到剪贴板", "另存为 "):
                assert extra.encode() not in code, path
            assert "sac/ClipboardImage.class" in jar.namelist()
            for name in jar.namelist():
                if name.endswith(".class"):
                    assert not name.startswith(("probe/", "sac/Probe", "net/minecraft/", "com/mojang/brigadier/")), name
                    major = int.from_bytes(jar.read(name)[6:8], "big")
                    assert major == (69 if mc.startswith("26.") else 52), (name, major)
        checked.append(path)
print("Validated",len(checked),"packages",releases)
if "--bundle" in sys.argv:
    # A backport update can leave all 26.x binaries at their previous release.
    latest = max(releases.values(), key=lambda v: tuple(map(int, v.split("-")[0].split("."))))
    version = "screenshot-and-copy-" + latest
    with ZipFile(root / (version + ".zip"), "w") as output:
        hashes = []
        for path in checked:
            output.write(path, path.name)
            hashes.append(sha256(path.read_bytes()).hexdigest()+"  "+path.name)
        output.writestr("SHA256SUMS.txt", "\n".join(hashes)+"\n")
        output.write(root / "README.md", "README.md")
