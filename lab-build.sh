#!/usr/bin/env bash
# Build a separate test app without taking over Home or replacing the user's launcher.
set -euo pipefail
cd "$(dirname "$0")"
project="$PWD"
mkdir -p build dist
stage=$(mktemp -d "$project/build/lab.XXXXXXXX")
trap 'python3 -c "import shutil,sys; shutil.rmtree(sys.argv[1])" "$stage"' EXIT
cp -R build.sh AndroidManifest.xml assets src res "$stage/"
python3 - "$stage" <<'PY'
import sys, xml.etree.ElementTree as ET
from pathlib import Path
stage=Path(sys.argv[1])
ET.register_namespace('android','http://schemas.android.com/apk/res/android')
a='{http://schemas.android.com/apk/res/android}'
tree=ET.parse(stage/'AndroidManifest.xml')
root=tree.getroot()
root.set('package','in.quietdrive.lab')
root.set(a+'versionName','3.0-lab1')
root.set(a+'versionCode','1')
app=root.find('application')
app.set(a+'label','Quiet Drive Lab')
app.remove(app.find('provider'))
app.remove(app.find('service'))
for f in list(app.find('activity').findall('intent-filter')):
    if any(c.get(a+'name')=='android.intent.category.HOME' for c in f.findall('category')):
        app.find('activity').remove(f)
app.find('activity').set(a+'name','in.quietdrive.home.HomeActivity')
for p in list(root.findall('uses-permission')):
    if p.get(a+'name') in ('android.permission.INTERNET','android.permission.REQUEST_INSTALL_PACKAGES','android.permission.READ_CONTACTS','android.permission.READ_CALL_LOG'):
        root.remove(p)
root.insert(3,ET.Element('uses-permission',{a+'name':'android.permission.SYSTEM_ALERT_WINDOW',a+'maxSdkVersion':'28'}))
tree.write(stage/'AndroidManifest.xml',encoding='utf-8',xml_declaration=True)
script=stage/'build.sh'
s=script.read_text().replace('!= "in.quietdrive.home"', '!= "in.quietdrive.lab"').replace('--java "$work/generated"', '--custom-package in.quietdrive.home --java "$work/generated"')
script.write_text(s)
PY
export QD_SIGNING_DIR="${QD_SIGNING_DIR:-$project/../.tools/quietdrive-lab-signing}"
if [[ -d "$project/../.tools/toolchains/sdk" ]]; then
    export QD_SDK_ROOT="${QD_SDK_ROOT:-$project/../.tools/toolchains/sdk}"
fi
if [[ -d "$project/../.tools/toolchains/temurin-21/Contents/Home" ]]; then
    export QD_JAVA_HOME="${QD_JAVA_HOME:-$project/../.tools/toolchains/temurin-21/Contents/Home}"
fi
cd "$stage"
bash build.sh
cp dist/* "$project/dist/"
mkdir -p "$project/build/lab"
cp AndroidManifest.xml build/badging.txt "$project/build/lab/"
rm -rf "$project/build/lab/classes"
cp -R build/classes "$project/build/lab/"
