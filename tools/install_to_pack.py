"""Puts a jar of this mod into the Prism Launcher pack, in place of the version that is there.

Usage: python tools/install_to_pack.py [JAR] [--instance NAME]

Without a jar, it takes the one in build/libs for the version in gradle.properties. The same script works in every mod
project that has mod_id and mod_version there.

Waits until no game started by Prism is running, since swapping the jar of a running game can crash it.
"""
import argparse
import os
import pathlib
import shutil
import subprocess
import time
import zipfile

QUERY = ("@(Get-CimInstance Win32_Process -Filter \"Name='javaw.exe' or Name='java.exe'\" -ErrorAction Stop"
         " | Where-Object { $_.CommandLine -match 'PrismLauncher' }).Count")


def game_is_running():
    result = subprocess.run(["powershell", "-NoProfile", "-Command", QUERY], capture_output=True, text=True,
                            creationflags=subprocess.CREATE_NO_WINDOW)
    # When in doubt, wait.
    return result.stdout.strip() != "0"


parser = argparse.ArgumentParser()
parser.add_argument("jar", type=pathlib.Path, nargs="?")
parser.add_argument("--instance", default="26.3 NeoForge")
options = parser.parse_args()
project = pathlib.Path(__file__).resolve().parent.parent
properties = dict(line.split("=", 1) for line in (project / "gradle.properties").read_text(encoding="utf-8").splitlines()
                  if "=" in line and not line.lstrip().startswith("#"))
mod_id, version = properties["mod_id"].strip(), properties["mod_version"].strip()
new = options.jar or project / "build" / "libs" / f"{mod_id}-{version}.jar"
pattern = f"{mod_id}-[0-9]*.jar"
mods = pathlib.Path(os.environ["APPDATA"], "PrismLauncher", "instances", options.instance, "minecraft", "mods")
if not mods.is_dir():
    raise SystemExit(f"No such folder: {mods}")
if not new.is_file() or not new.match(pattern) or zipfile.ZipFile(new).testzip():
    raise SystemExit(f"Not a usable jar of {mod_id}: {new}")

while game_is_running():
    time.sleep(10)
old = [jar for jar in mods.glob(pattern) if jar.name != new.name]
shutil.copy2(new, mods / new.name)
for jar in old:
    jar.unlink()
print("replaced", [jar.name for jar in old], "| now in the pack:", [jar.name for jar in mods.glob(pattern)])
