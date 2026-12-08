#!/usr/bin/env bash
# 在 Ubuntu/Debian（含 arm64）上直接打包 APK，不依赖 Gradle / Android Studio。
# 依赖：apt install aapt apksigner zipalign default-jdk android-sdk-platform-23
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

SDK="${ANDROID_SDK:-/usr/lib/android-sdk}"
AJ="${ANDROID_JAR:-$SDK/platforms/android-23/android.jar}"
AAPT="${AAPT:-aapt}"
DX="${DX:-$SDK/build-tools/debian/dx}"
ZIPALIGN="${ZIPALIGN:-zipalign}"
APKSIGNER="${APKSIGNER:-apksigner}"

BUILD="$ROOT/build"
KS="${KEYSTORE:-$BUILD/todo.keystore}"
OUT="$ROOT/dist/待办清单.apk"

for bin in "$AAPT" "$DX" "$ZIPALIGN" "$APKSIGNER" java javac; do
  command -v "$bin" >/dev/null 2>&1 || { echo "缺少 $bin，请参考 README 安装依赖"; exit 1; }
done
[ -f "$AJ" ] || { echo "缺 android.jar：$AJ"; exit 1; }

rm -rf "$BUILD/gen" "$BUILD/obj" "$BUILD/classes.dex" "$BUILD/base.apk" "$BUILD/unsigned.apk" "$BUILD/aligned.apk"
mkdir -p "$BUILD/gen" "$BUILD/obj" "$(dirname "$OUT")"

echo "==> 编译资源"
"$AAPT" package -f -m -J "$BUILD/gen" -M AndroidManifest.xml -S res -A assets -I "$AJ" -F "$BUILD/base.apk"

echo "==> 编译 Java"
javac -source 8 -target 8 -bootclasspath "$AJ" -d "$BUILD/obj" \
  "$BUILD/gen/com/dsh/todo/R.java" src/com/dsh/todo/*.java 2>&1 | grep -v -i 'bootstrap class path' || true

echo "==> 生成 dex"
"$DX" --dex --output="$BUILD/classes.dex" "$BUILD/obj"

cp "$BUILD/base.apk" "$BUILD/unsigned.apk"
python3 - "$BUILD/unsigned.apk" "$BUILD/classes.dex" <<'PY'
import sys, zipfile
apk, dex = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(apk, 'a', zipfile.ZIP_DEFLATED) as z:
    z.write(dex, 'classes.dex')
PY

if [ ! -f "$KS" ]; then
  echo "==> 生成签名密钥（仅首次）"
  mkdir -p "$(dirname "$KS")"
  keytool -genkeypair -keystore "$KS" -alias todo -keyalg RSA -keysize 2048 \
    -validity 10000 -storepass android -keypass android \
    -dname "CN=Todo App, O=DSH, C=CN" >/dev/null 2>&1
fi

"$ZIPALIGN" -f 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"
"$APKSIGNER" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out "$BUILD/signed.apk" "$BUILD/aligned.apk"
"$APKSIGNER" verify "$BUILD/signed.apk"
cp "$BUILD/signed.apk" "$OUT"
echo "==> 完成：$OUT"
