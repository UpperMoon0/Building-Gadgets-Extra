"""Validate the four tested packages and record immutable inputs for the protected publisher."""
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
from string import Template
import tomllib
from zipfile import ZipFile

from prepare_dependencies import ROOT, TARGETS


def expected_metadata(root, target, metadata):
    # Gradle expands these keys from the root and the selected loader properties.
    values = {}
    for folder in (root, root / target):
        for line in (folder / 'gradle.properties').read_text(encoding="utf-8").splitlines():
            key, _, value = line.partition('=')
            values[key] = value
    base = "templates" if target.startswith("neo") else "resources"
    source = root / target / "src/main" / base / metadata
    return tomllib.loads(Template(source.read_text(encoding="utf-8")).substitute(values))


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
            if package.testzip() or package.namelist().count(metadata) != 1:
                raise ValueError(f"Bad package: {target}")
            actual = tomllib.loads(package.read(metadata).decode("utf-8"))
            if actual != expected_metadata(root, target, metadata):
                raise ValueError(f"Metadata mismatch: {target}")
        files.append(dict(target=target, name=jar.name, sha256=hashlib.sha256(jar.read_bytes()).hexdigest()))
    return dict(project=1614988, revision=revision, version=version, changelog=notes, files=files,
                required=["building-gadgets", "packetweave", "openui-mc"])


if __name__ == "__main__":
    sha = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    report = manifest(ROOT, sha)
    output = ROOT / "release-output"
    output.mkdir()
    for entry in report["files"]:
        shutil.copyfile(ROOT / entry["target"] / "build/libs" / entry["name"], output / entry["name"])
    (output / "manifest.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
