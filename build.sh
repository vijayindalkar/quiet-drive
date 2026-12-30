#!/usr/bin/env bash
# Build the Android launcher without Gradle, network access or a connected car.
set -euo pipefail
cd "$(dirname "$0")"
project="$(pwd -P)"
private="$(cd .. && pwd -P)/.tools"
jdk="$private/toolchains/temurin-21/Contents/Home"
sdk="$private/toolchains/sdk"
if [[ ! -x "$jdk/bin/javac" ]]; then jdk="${JAVA_HOME:-}"; fi
if [[ ! -d "$sdk" ]]; then sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"; fi
export JAVA_HOME="${QD_JAVA_HOME:-$jdk}"
sdk="${QD_SDK_ROOT:-$sdk}"
bt="$sdk/build-tools/36.0.0"
android="$sdk/platforms/android-35/android.jar"
if [[ -z "$JAVA_HOME" || ! -x "$JAVA_HOME/bin/javac" || ! -f "$android" || ! -x "$bt/aapt2" ]]; then
  echo 'Missing JDK 21, Android SDK Platform 35 or Build Tools 36.0.0. See BUILD.md.' >&2
  exit 1
fi
export PATH="$JAVA_HOME/bin:$PATH"
export LC_ALL=en_US.UTF-8
export TZ=UTC
export SOURCE_DATE_EPOCH=946684800

# The manifest supplies the package, minimum API and display version.
info="$(python3 - <<'PY'
import re, xml.etree.ElementTree as ET
root = ET.parse("AndroidManifest.xml").getroot()
ns = "{http://schemas.android.com/apk/res/android}"
if root.get("package") != "in.quietdrive.home":
    raise SystemExit("Unexpected application id")
api = int(root.find("uses-sdk").attrib[ns + "minSdkVersion"])
version = root.attrib[ns + "versionName"]
if not re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9._-]*", version):
    raise SystemExit("Use a simple versionName suitable for a file name")
print(api, version)
PY
)"
read -r min_api version <<< "$info"
case "${1:-}" in
    "") suffix=""; width=544; height=306; quality=68 ;;
    --static) suffix="-Static"; width=512; height=288; quality=74 ;;
    *) echo "Usage: ./build.sh [--static]" >&2; exit 1 ;;
esac
name="QuietDrive-$version$suffix.apk"
mkdir -p build dist
work="$(mktemp -d "$project/build/apk.XXXXXX")"
trap 'python3 -c "import shutil,sys;shutil.rmtree(sys.argv[1])" "$work"' EXIT
mkdir -p "$work/generated" "$work/classes" "$work/dex"

"$bt/aapt2" compile --dir res -o "$work/resources.zip"
asset_args=()
# Desktop video/animation source frames stay outside Android. Package one small
# still per car. Native motion uses this same texture throughout its life.
mkdir -p "$work/art/garage" "$work/art/scenery"
cp assets/scenery/*.webp "$work/art/scenery/"
cp assets/{mcqueen.webp,Car-Home-LICENSE.txt,SVG-Loaders-LICENSE.txt,Manrope-OFL.txt,Manrope.ttf} "$work/art/"
for car in assets/drive.webp assets/garage/*.webp; do
    cwebp -quiet -resize "$width" "$height" -alpha_q 63 -q "$quality" -m 6 "$car" -o "$work/art/${car#assets/}"
done
asset_args+=(-A "$work/art")
manifest=AndroidManifest.xml
if [[ -n "$suffix" ]]; then
    manifest="$work/AndroidManifest.xml"
    sed 's/android:value="Animated"/android:value="Static"/' AndroidManifest.xml > "$manifest"
    grep -q 'android:value="Static"' "$manifest"
fi
"$bt/aapt2" link -I "$android" --manifest "$manifest" \
    --java "$work/generated" -o "$work/resources.apk" \
    ${asset_args[@]+"${asset_args[@]}"} "$work/resources.zip"

sources=()
while IFS= read -r -d '' file; do
  if [[ -n "$suffix" && ( "$file" == */CarMotion.java || "$file" == */CarEyes.java ) ]]; then continue; fi
  sources+=("$file")
done < <(
  find src "$work/generated" -type f -name '*.java' -print0
)
if [[ -n "$suffix" ]]; then sources+=(static/CarMotion.java); fi
# The JDK supplies the Java 8 lambda bootstrap types. R8 desugars them for API 23.
"$JAVA_HOME/bin/javac" -encoding UTF-8 -Xlint:-options --release 8 \
    -classpath "$android" -g:none -d "$work/classes" "${sources[@]}"
"$JAVA_HOME/bin/jar" cf "$work/classes.jar" -C "$work/classes" .
# Retain the classes Android instantiates by name. No reflection or JNI.
cat > "$work/rules.pro" <<'RULES'
-keep public class in.quietdrive.home.HomeActivity { public <init>(); }
-keep public class in.quietdrive.home.MediaAccess { public <init>(); }
-keep public class in.quietdrive.home.UpdateProvider { public <init>(); }
RULES
"$JAVA_HOME/bin/java" -cp "$bt/lib/d8.jar" com.android.tools.r8.R8 \
    --release --min-api "$min_api" --lib "$android" --pg-conf "$work/rules.pro" \
    --pg-map-output "$work/mapping.txt" --output "$work/dex" "$work/classes.jar"

# Preserve aapt2's compression choices, add DEX and normalize ZIP timestamps.
python3 - "$work" <<'PY'
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import sys
wd = Path(sys.argv[1])
if not (wd/"dex/classes.dex").is_file():
    raise SystemExit("R8 produced no classes.dex")
with ZipFile(wd/"resources.apk") as src, ZipFile(wd/"unaligned.apk", "w") as out:
    def add(name, data, compression):
        header = ZipInfo(name, (2000, 1, 1, 0, 0, 0))
        header.external_attr = 0o100644 << 16
        out.writestr(header, data, compress_type=compression)
    for item in src.infolist():
        add(item.filename, src.read(item), item.compress_type)
    for dex in sorted((wd/"dex").glob("classes*.dex")):
        add(dex.name, dex.read_bytes(), ZIP_DEFLATED)
PY
"$bt/zipalign" 4 "$work/unaligned.apk" "$work/aligned.apk"

# Keep the identity outside the app folder. Subsequent builds reuse it.
signing="${QD_SIGNING_DIR:-$private/quietdrive-signing}"
keystore="$signing/quietdrive.p12"
passfile="$signing/keystore.pass"
if [[ ! -e "$signing" ]]; then
  (
    umask 077
    mkdir -p "$(dirname "$signing")"
    mkdir "$signing"
    printf '*\n' > "$signing/.gitignore"
    python3 -c 'import secrets;print(secrets.token_hex(32))' > "$passfile"
    "$JAVA_HOME/bin/keytool" -genkeypair -storetype PKCS12 -alias quietdrive \
        -keystore "$keystore" -storepass:file "$passfile" -keypass:file "$passfile" \
        -keyalg RSA -keysize 3072 -validity 12000 -dname 'CN=QuietDrive Local'
  )
fi
if [[ ! -s "$passfile" || ! -s "$keystore" ]]; then
  echo 'Signing identity incomplete. Restore the original key and password file from your backup.' >&2
  exit 1
fi
"$bt/apksigner" sign --ks "$keystore" --ks-key-alias quietdrive \
    --ks-pass "file:$passfile" \
    --v4-signing-enabled false --out "$work/$name" "$work/aligned.apk"
"$bt/zipalign" -c 4 "$work/$name"
"$bt/apksigner" verify --verbose --print-certs "$work/$name"
"$bt/aapt2" dump badging "$work/$name" > "$work/badging.txt"
grep -E "^package:|^minSdkVersion:|^targetSdkVersion:|^launchable-activity:" "$work/badging.txt"
# Update outputs only after the build and signature checks have succeeded.
python3 - "$work" "$name" <<'PY'
from pathlib import Path
import hashlib, shutil, sys
wd, name = Path(sys.argv[1]), sys.argv[2]
output = Path("build/static" if name.endswith("-Static.apk") else "build")
output.mkdir(exist_ok=True)
for subdir in ("classes", "generated"):
    dst = output/subdir
    if dst.is_dir():
        shutil.rmtree(dst)
    (wd/subdir).rename(dst)
(wd/"badging.txt").replace(output/"badging.txt")
(wd/"mapping.txt").replace(output/"mapping.txt")
apk = Path("dist")/name
(wd/name).replace(apk)
digest = hashlib.sha256(apk.read_bytes()).hexdigest()
Path(str(apk)+".sha256").write_text(f"{digest}  {name}\n")
print(f"Built {apk} ({apk.stat().st_size:,} bytes)\nSHA-256 {digest}")
PY
