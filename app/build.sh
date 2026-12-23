#!/usr/bin/env bash
# Compiles the source with the official Android SDK; keeps signing separate.
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
[ -n "$SDK" ] || { echo 'Define ANDROID_HOME o ANDROID_SDK_ROOT.' >&2; exit 1; }
BT="$SDK/build-tools/35.0.0"; JAR="$SDK/platforms/android-35/android.jar"
[ -f "$JAR" ] && [ -x "$BT/aapt2" ] && [ -x "$BT/d8" ] || { echo 'Instala platforms;android-35 y build-tools;35.0.0' >&2; exit 1; }
[ "$#" -le 1 ] && { [ "$#" -eq 0 ] || [ "$1" = "--unsigned" ]; } || { echo 'Uso: bash app/build.sh [--unsigned]' >&2; exit 1; }
mkdir -p build
rm -rf build/classes build/dex build/test-classes build/generated
mkdir -p build/classes build/dex build/test-classes build/generated
rm -f build/base.apk build/res.zip build/MemePulse-unsigned.apk build/MemePulse.apk
python3 tools/prepare_assets.py
python3 tools/check_localization.py
compile() {
  if [ -n "${MEMEPULSE_ECJ_JAR:-}" ]; then
    java -jar "$MEMEPULSE_ECJ_JAR" -source 8 -target 8 "$@"
  else
    javac --release 8 -encoding UTF-8 "$@"
  fi
}
PKG=src/io/github/nuanki/memepulse
mapfile -t tests < <(find tests -name '*.java' | sort)
compile -d build/test-classes "$PKG"/{PackState,Appearance,LayoutMetrics,CatalogRules,MediaChecks,StudioMath,StudioTimelineMath,StudioEncodingPlan,StudioSizeMath,AnimatedWebp}.java "${tests[@]}"
for t in PackStateTest AppearanceTest LayoutMetricsTest CatalogRulesTest StudioMathTest StudioTimelineMathTest StudioEncodingPlanTest StudioSizeMathTest; do
  java -cp build/test-classes io.github.nuanki.memepulse."$t"
done
java -cp build/test-classes io.github.nuanki.memepulse.MediaChecksTest build/assets
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk --manifest AndroidManifest.xml -I "$JAR" -A build/assets -0 webp -0 opus -0 png --java build/generated build/res.zip
mapfile -t sources < <(find src build/generated -name '*.java' | sort)
compile -classpath "$JAR" -d build/classes "${sources[@]}"
mapfile -t classes < <(find build/classes -name '*.class' | sort)
"$BT/d8" --min-api 26 --lib "$JAR" --output build/dex "${classes[@]}"
python3 - <<'PY'
import zipfile
with zipfile.ZipFile("build/base.apk","a") as z:
    z.write("build/dex/classes.dex","classes.dex",compress_type=zipfile.ZIP_DEFLATED)
PY
"$BT/zipalign" -p -f 4 build/base.apk build/MemePulse-unsigned.apk
"$BT/zipalign" -c -p 4 build/MemePulse-unsigned.apk
python3 - <<'PY'
from xml.etree import ElementTree as ET
ns="{http://schemas.android.com/apk/res/android}"
v=ET.parse("AndroidManifest.xml").getroot().get(ns+"versionName")
open("build/VERSION.txt","w").write(v+"\n")
PY
echo 'Compilación sin firma: app/build/MemePulse-unsigned.apk'
