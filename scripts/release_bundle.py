"""Validate the four tested packages and record immutable inputs for the protected publisher."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
from zipfile import ZipFile

from prepare_dependencies import ROOT, TARGETS


def manifest(root, revision):
    versions = re.findall(r"^mod_version=(\S+)$", (root / "gradle.properties").read_text(), re.M)
    if len(versions) != 1 or not re.fullmatch(r"\d+\.\d+\.\d+", versions[0]):
        raise ValueError("Expected one release version")
    version = versions[0]
    notes = (root / f"changelog/{version}.md").read_text(encoding="utf-8").strip()
    if not notes:
        raise ValueError("Missing release notes")
    files = []
    for target in TARGETS:
        jar = root / target / "build/libs" / f"building-gadgets-extra-{target}-{version}.jar"
        with ZipFile(jar) as package:
            metadata = "META-INF/" + ("neoforge." if target.startswith("neo") else "") + "mods.toml"
            if package.testzip() or not package.read(metadata):
                raise ValueError(f"Bad package: {target}")
        files.append(dict(target=target, name=jar.name, sha256=hashlib.sha256(jar.read_bytes()).hexdigest()))
    return dict(project=1614988, revision=revision, version=version, changelog=notes, files=files,
                required=["building-gadgets", "packetweave", "openui-mc"])


if __name__ == "__main__":
    sha = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    report = manifest(ROOT, sha)
    (ROOT / "build").mkdir(exist_ok=True)
    (ROOT / "build/release.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
