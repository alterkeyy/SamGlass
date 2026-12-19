"""Verify the optimized APK can still be discovered by libxposed."""
import argparse
import subprocess
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path


def check(apk, dexdump):
    with zipfile.ZipFile(apk) as archive:
        entry = archive.read("META-INF/xposed/java_init.list").decode().strip()
        if entry != "io.github.batterSamKeyboard.VoiceHook":
            raise ValueError("Unexpected module entry: " + entry)
        if archive.read("META-INF/xposed/scope.list").splitlines() != [b"com.samsung.android.honeyboard", b"system"]:
            raise ValueError("Expected only Samsung Keyboard and system_server")
        if b"staticScope=true" not in archive.read("META-INF/xposed/module.prop").splitlines():
            raise ValueError("Missing static scope")
        if b"targetApiVersion=102" not in archive.read("META-INF/xposed/module.prop").splitlines():
            raise ValueError("Wrong LSPosed target API")
        dex = archive.getinfo("classes.dex")
        print(f"APK: {apk.stat().st_size:,} bytes; main DEX: {dex.compress_size:,} bytes")

    api = ET.fromstring(subprocess.check_output([dexdump, "-l", "xml", apk]))
    package, name = entry.rsplit(".", 1)
    hook = api.find(f"./package[@name='{package}']/class[@name='{name}']")
    if (hook is None or hook.get("visibility") != "public"
            or hook.get("extends") != "io.github.libxposed.api.XposedModule"):
        raise ValueError("R8 removed or renamed the module entry class")
    if not any(c.get("visibility") == "public" and not c.findall("parameter")
               for c in hook.findall("constructor")):
        raise ValueError("Missing public entry constructor")
    for name in ("PackageReady", "SystemServerStarting"):
        callback = hook.find(f"method[@name='on{name}'][@visibility='public'][@return='void']")
        param = f"io.github.libxposed.api.XposedModuleInterface${name}Param"
        if callback is None or [p.get("type") for p in callback.findall("parameter")] != [param]:
            raise ValueError(f"Missing or incompatible on{name} callback")
    print("Verified static scopes, module entry, constructor and both callbacks")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("dexdump", type=Path)
    args = parser.parse_args()
    check(args.apk, args.dexdump)
