import argparse
import json
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile


def package(original: Path, overlay: Path, output: Path, version: str) -> None:
    with ZipFile(original) as base, ZipFile(overlay) as patch, ZipFile(output, "w", ZIP_DEFLATED) as result:
        metadata = json.loads(base.read("fabric.mod.json"))
        metadata["version"] = version
        metadata["entrypoints"]["client"].append("eu.away.tab.GlowTab")
        metadata["mixins"].append({"config": "glow_tab.mixins.json", "environment": "client"})
        client_versions = {
            "eu/away/client/AwayScreen.class": 1,
            "eu/away/client/ConnectionUi.class": 2,
        } if metadata["id"] == "away" else {}
        for info in base.infolist():
            if info.filename != "fabric.mod.json":
                data = base.read(info)
                if info.filename in client_versions:
                    current = b"0.20.33"
                    updated = version.encode("ascii")
                    if len(current) != len(updated) or data.count(current) != client_versions[info.filename]:
                        raise ValueError(f"Unexpected version text in {info.filename}")
                    data = data.replace(current, updated)
                result.writestr(info, data)
        for name in patch.namelist():
            if (name.startswith("eu/away/tab/") and name.endswith(".class")) or name == "glow_tab.mixins.json":
                if name in base.namelist():
                    raise ValueError(f"{name} already exists in the source release")
                result.writestr(name, patch.read(name))
        result.writestr("fabric.mod.json", json.dumps(metadata, indent=2) + "\n")

    with ZipFile(output) as result, ZipFile(original) as base:
        assert result.testzip() is None
        for name in base.namelist():
            if name == "fabric.mod.json":
                continue
            original_data = base.read(name)
            if name in client_versions:
                original_data = original_data.replace(b"0.20.33", version.encode("ascii"))
            assert result.read(name) == original_data
        assert "eu/away/tab/GlowTab.class" in result.namelist()


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("original", type=Path)
    parser.add_argument("overlay", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("version")
    args = parser.parse_args()
    package(args.original, args.overlay, args.output, args.version)
