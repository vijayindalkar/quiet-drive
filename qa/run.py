#!/usr/bin/env python3
"""After ./build.sh, run python3 qa/run.py [--offline]. First run caches ~145 MB."""
import argparse
import hashlib
import os
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET
import zipfile

HERE = Path(__file__).resolve().parent
APP = HERE.parent
TOOLS = APP.parent / ".tools"
CACHE = TOOLS / "qa"
SDK = TOOLS / "toolchains" / "sdk"
JDK = TOOLS / "toolchains" / "temurin-21" / "Contents" / "Home"
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"
GOOGLE = "https://dl.google.com/dl/android/maven2/"
CENTRAL = "https://repo.maven.apache.org/maven2/"
MIRROR = "https://maven-central.storage-download.googleapis.com/maven2/"


def digest(file):
    result = hashlib.sha256()
    with file.open("rb") as src:
        for chunk in iter(lambda: src.read(1024 * 1024), b""):
            result.update(chunk)
    return result.hexdigest()


def dependency(coordinate, expected, offline):
    group, name, version, kind = coordinate.split(":")
    file = CACHE / ("sdks" if name == "android-all-instrumented" else "lib") / f"{name}-{version}.{kind}"
    if not file.is_file() or digest(file) != expected:
        if offline:
            raise SystemExit(f"Missing or invalid cached file: {file}")
        file.parent.mkdir(parents=True, exist_ok=True)
        path = f"{group.replace('.', '/')}/{name}/{version}/{file.name}"
        print(f"Fetching {file.name}", flush=True)
        with tempfile.TemporaryDirectory(dir=file.parent) as work:
            download = Path(work) / file.name
            for host in ([GOOGLE] if group.startswith("androidx.") else [CENTRAL, MIRROR]):
                result = subprocess.run(["curl", "--proto", "=https", "--proto-redir", "=https",
                                         "-fsSL", "--connect-timeout", "15", "-o", download, host + path])
                if result.returncode == 0:
                    if digest(download) != expected:
                        raise SystemExit(f"Invalid SHA-256 for {file.name}")
                    download.replace(file)
                    break
            else:
                raise SystemExit(f"Could not fetch {file.name}")
    if kind == "aar":
        with zipfile.ZipFile(file) as archive:
            file = file.with_suffix(".jar")
            file.write_bytes(archive.read("classes.jar"))
    return file


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--offline", action="store_true", help="Use only verified cached artifacts")
    parser.add_argument("--lab", action="store_true", help="Test the separate build from lab-build.sh")
    args = parser.parse_args()
    jdk = JDK if JDK.is_dir() else os.getenv("JAVA_HOME", "")
    java = Path(os.getenv("QD_JAVA_HOME") or jdk).resolve() / "bin"
    local_sdk = SDK if SDK.is_dir() else os.getenv("ANDROID_HOME") or os.getenv("ANDROID_SDK_ROOT", "")
    sdk = Path(os.getenv("QD_SDK_ROOT") or local_sdk).resolve()
    android = sdk / "platforms/android-35/android.jar"
    manifest = APP / "AndroidManifest.xml"
    if args.lab:
        manifest = APP / "build" / "lab" / "AndroidManifest.xml"
    version = ET.parse(manifest).getroot().get(ANDROID_NS + "versionName")
    apk = APP / "dist" / f"QuietDrive-{version}.apk"
    app_classes = APP / "build" / "classes"
    if args.lab:
        app_classes = manifest.parent / "classes"
    for path in [java / "javac", android, apk, app_classes / "in/quietdrive/home/HomeActivity.class"]:
        if not path.is_file():
            raise SystemExit(f"Missing {path}. See BUILD.md and run ./build.sh first.")
    libs = []
    for row in (HERE / "dependencies.lock").read_text().splitlines():
        coordinate, expected = row.split()
        file = dependency(coordinate, expected, args.offline)
        if coordinate.startswith("org.robolectric:android-all-instrumented:"):
            runtime = file
            runtime_id = coordinate.rsplit(":", 1)[0]
        else:
            libs.append(file)
    with tempfile.TemporaryDirectory(dir=CACHE) as folder:
        work = Path(folder)
        config = work / "com/android/tools/test_config.properties"
        config.parent.mkdir(parents=True)
        config.write_text(f"android_resource_apk={apk}\nandroid_merged_manifest={manifest}\n"
                          f"android_merged_assets={APP}/assets\nandroid_merged_resources={APP}/res\n"
                          "android_custom_package=in.quietdrive.home\n")
        # API 28 executes the app. API 35 only supplies compile-time resources.
        deps = work / "robolectric-deps.properties"
        compile_id = "org.robolectric:android-all-instrumented:15-robolectric-12650502-i7"
        deps.write_text("".join(key.replace(":", r"\:") + "=" + str(value) + "\n"
                               for key, value in [(runtime_id, runtime), (compile_id, android)]))
        classpath = os.pathsep.join(map(str, [work, app_classes, *libs, android]))
        tests = sorted(HERE.glob("*Test.java"))
        if args.lab or manifest == APP / "build" / "lab" / "AndroidManifest.xml":
            suites = ("AppleMediaData", "AppleMediaProbe", "FactoryTabs", "StereoHardware", "ReturnButton", "StereoLab")
            tests = [HERE / (name + "Test.java") for name in suites]
        else:
            tests = [t for t in tests if t.name != "StereoLabTest.java"]
        subprocess.run([java / "javac", "-proc:none", "-encoding", "UTF-8", "-cp", classpath,
                        "-d", work, *tests], check=True)
        result = subprocess.run([java / "java", "-Djava.awt.headless=true", f"-Duser.home={work}",
                                 f"-Djava.io.tmpdir={work}", f"-Drobolectric-deps.properties={deps}",
                                 "-Drobolectric.offline=true", "-cp", classpath, "org.junit.runner.JUnitCore",
                                 *["in.quietdrive.home."+p.stem for p in tests]], cwd=work)
        raise SystemExit(result.returncode)


if __name__ == "__main__":
    main()
