"""Select one RT build and verify the JAR before it leaves the build job."""

import json
import os
import re
import shutil
import sys
import tomllib
from pathlib import Path
from zipfile import ZipFile


def properties(path):
    # Each module uses simple key=value lines in gradle.properties.
    return dict(line.strip().split("=", 1) for line in path.read_text(encoding="utf-8").splitlines()
                if "=" in line and not line.lstrip().startswith(("#", "!")))


def select(module, tag):
    if bool(module) == bool(tag):
        raise ValueError("Specify exactly one CI module or release tag")

    for target in ("forge-1-20-1", "neoforge-1-21-1", "neoforge-26-1-2"):
        if module and module != target:
            continue
        loader = target.split("-")[0]
        path = Path(target) / "gradle.properties"
        props = properties(path)
        mc = props["minecraft_version"]
        if tag and not tag.removeprefix("v").startswith(f"{mc}-"):
            continue
        base = props["mod_version"]
        if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:-[A-Za-z0-9.-]+)?", base):
            raise ValueError(f"Invalid mod_version in {path}")
        if base.split(".")[0] != props["ae2_version"].split(".")[0]:
            raise ValueError(f"RT and AE2 major versions must match in {path}")
        version = base
        if tag:
            match = re.fullmatch(r"v?" + re.escape(f"{mc}-{base}") + r"(-hotfix[0-9]*)?", tag)
            if not match:
                raise ValueError(f"Expected [v]{mc}-{base}[-hotfixN] for {target}")
            version += match[1] or ""
            if "SNAPSHOT" in base.upper() or "SNAPSHOT" in props["myotus_version"].upper():
                raise ValueError("RT and Myotus must both use published versions for a release")

        return dict(module=target, minecraft=mc, loader=loader, java=props["java_version"],
                    mod_version=version, version=f"{mc}-{version}", jar=f"ReverseTerminal-{mc}-{version}.jar")
    raise ValueError("Unknown module or Minecraft version in release tag")


def release_notes(target, event):
    release = event.get("release")
    if event.get("action") != "published" or not release:
        raise ValueError("Publishing requires a published GitHub Release")
    body = (release.get("body") or "").strip()
    if body:
        return body

    # Minecraft-specific notes can override the shared RT changelog.
    for path in (Path("docs/releases") / f"{target['version']}.md",
                 Path("docs/releases") / f"{target['mod_version']}.md", Path("CHANGELOG.md")):
        if path.is_file():
            notes = path.read_text(encoding="utf-8").strip()
            if notes:
                return notes
    raise ValueError("Provide a GitHub Release description or a non-empty changelog")


def stage(target, tag):
    module = Path(target["module"])
    props = properties(module / "gradle.properties")
    jar = module / "build/libs" / target["jar"]
    manifest = "mods.toml" if target["loader"] == "forge" else "neoforge.mods.toml"
    with ZipFile(jar) as archive:
        meta = tomllib.loads(archive.read("META-INF/" + manifest).decode())
        mods = [(mod["modId"], mod["version"]) for mod in meta["mods"]]
        if mods != [("reverseterminal", target["mod_version"])]:
            raise ValueError(f"Unexpected mod ID or version in {jar}: {mods}")
        archive.getinfo("me/myogoo/reverseterminal/ReverseTerminal.class")
        deps = {d["modId"]: d for d in meta["dependencies"]["reverseterminal"]}
        expected = {
            "minecraft": f"[{target['minecraft']}]",
            target["loader"]: props["platform_range"],
            "ae2": props["ae2_range"],
            "myotus": f"[{props['myotus_version']},)",
        }
        for name, constraint in expected.items():
            dep = deps[name]
            required = dep.get("mandatory") if target["loader"] == "forge" else dep.get("type") == "required"
            if not required or dep["versionRange"] != constraint:
                raise ValueError(f"{jar} must require {name} {constraint}")
        wireless = deps["ae2wtlib"]
        optional = (wireless.get("mandatory") is False if target["loader"] == "forge"
                    else wireless.get("type") == "optional")
        if not optional or not wireless["versionRange"].startswith(f"[{props['ae2wtlib_version']},"):
            raise ValueError(f"{jar} must declare AE2WTLib as an optional dependency")

    dist = Path("dist")
    dist.mkdir(exist_ok=True)
    if tag:
        event = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text(encoding="utf-8"))
        notes = release_notes(target, event)
        (dist / "release-notes.md").write_text(notes + "\n", encoding="utf-8")
    shutil.copyfile(jar, dist / jar.name)


if __name__ == "__main__":
    release_tag = os.environ.get("RT_TAG", "")
    selected = select(os.environ.get("RT_MODULE", ""), release_tag)
    if sys.argv[1:] == ["select"]:
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
            for key, value in selected.items():
                print(f"{key}={value}", file=output)
        print(f"Selected {selected['module']} → {selected['jar']}")
    elif sys.argv[1:] == ["stage"]:
        stage(selected, release_tag)
    else:
        raise SystemExit("Usage: artifact.py select|stage")
