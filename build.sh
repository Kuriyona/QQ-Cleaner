#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"

# Pin the SDK components here; change these two to move to newer ones.
PLATFORM="android-37.0"
BUILD_TOOLS="36.0.0"

# Keystore passwords; override with env vars to keep them out of forks.
STORE_PASS="${QQLC_STORE_PASS:-qqcleaner123}"
KEY_PASS="${QQLC_KEY_PASS:-qqcleaner123}"

# ---------- SDK discovery: ANDROID_HOME -> ANDROID_SDK_ROOT -> local.properties ----------
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ] && [ -f local.properties ]; then
  # Java .properties escapes Windows paths as C\:\\Users\\..., so unescape them.
  SDK="$(sed -n 's/^[[:space:]]*sdk\.dir[[:space:]]*=[[:space:]]*//p' local.properties \
    | tail -n 1 | tr -d '\r' | sed -e 's|\\\\|/|g' -e 's|\\:|:|g')"
fi
if [ -z "$SDK" ]; then
  # Standard install locations: %LOCALAPPDATA%\Android\Sdk and ~/Android/Sdk.
  for candidate in "${LOCALAPPDATA:-}/Android/Sdk" "${HOME:-}/Android/Sdk"; do
    if [ -n "$candidate" ] && [ -d "$candidate" ]; then
      SDK="$candidate"
      break
    fi
  done
fi
if [ -z "$SDK" ] || [ ! -d "$SDK" ]; then
  echo "找不到 Android SDK：设置 ANDROID_HOME / ANDROID_SDK_ROOT，或在 local.properties 中写 sdk.dir=" >&2
  exit 1
fi

AJ="$SDK/platforms/$PLATFORM/android.jar"
BT="$SDK/build-tools/$BUILD_TOOLS"
if [ ! -f "$AJ" ]; then
  echo "缺少 $AJ：请安装 platform $PLATFORM" >&2
  exit 1
fi
if [ ! -f "$BT/aapt2" ] && [ ! -f "$BT/aapt2.exe" ]; then
  echo "缺少 $BT/aapt2：请安装 build-tools $BUILD_TOOLS" >&2
  exit 1
fi

# ---------- host tools: Windows gets .exe/.bat and ';' classpaths ----------
case "$(uname -s)" in
  *MINGW*|*MSYS*|*CYGWIN*|*Windows*) EXE=".exe"; BAT=".bat"; CP_SEP=";" ;;
  *) EXE=""; BAT=""; CP_SEP=":" ;;
esac
AAPT2="$BT/aapt2$EXE"
D8="$BT/d8$BAT"
ZIPALIGN="$BT/zipalign$EXE"
APKSIGNER="$BT/apksigner$BAT"

# ---------- JDK discovery: JAVA_HOME -> SDK-adjacent jbr -> PATH ----------
JAVA_BIN=""
for candidate in "${JAVA_HOME:-}/bin" "$SDK/../jbr/bin"; do
  [ -n "$candidate" ] || continue
  if [ -f "$candidate/javac$EXE" ] && [ -f "$candidate/jar$EXE" ]; then
    JAVA_BIN="$candidate"
    break
  fi
done
if [ -z "$JAVA_BIN" ] && ! command -v javac >/dev/null 2>&1; then
  echo "找不到 JDK：设置 JAVA_HOME 或把 JDK 加入 PATH" >&2
  exit 1
fi
JAVAC="${JAVA_BIN:+$JAVA_BIN/}javac$EXE"
JAR_TOOL="${JAVA_BIN:+$JAVA_BIN/}jar$EXE"
KEYTOOL="${JAVA_BIN:+$JAVA_BIN/}keytool$EXE"
# d8.bat / apksigner.bat pick java.exe from JAVA_HOME; expose the one we found.
if [ -z "${JAVA_HOME:-}" ] && [ -n "$JAVA_BIN" ]; then
  JAVA_HOME="${JAVA_BIN%/bin}"
  if command -v cygpath >/dev/null 2>&1; then
    JAVA_HOME="$(cygpath -w "$JAVA_HOME")"
  fi
  export JAVA_HOME
fi

LIBS="libs/shizuku-aar/classes.jar${CP_SEP}libs/shizuku-provider/classes.jar${CP_SEP}libs/shizuku-aidl/classes.jar"
JARS=(libs/shizuku-aar/classes.jar libs/shizuku-provider/classes.jar libs/shizuku-aidl/classes.jar)

rm -rf build && mkdir -p build/res build/classes build/dex build/apk build/gen

echo "[1/5] resources"
"$AAPT2" compile --dir res -o build/res.zip
"$AAPT2" link -o build/base.apk -I "$AJ" \
  --manifest AndroidManifest.xml \
  --java build/gen --min-sdk-version 26 --target-sdk-version 34 build/res.zip

echo "[2/5] sources"
mapfile -t SOURCES < <(find src build/gen -name '*.java')
"$JAVAC" --release 11 -nowarn -cp "$AJ$CP_SEP$LIBS" -d build/classes "${SOURCES[@]}"

echo "[3/5] dex"
mapfile -t CLASSES < <(find build/classes -name '*.class')
"$D8" --release --lib "$AJ" --min-api 26 --output build/dex "${CLASSES[@]}" "${JARS[@]}"
cp build/dex/classes.dex build/apk/classes.dex

echo "[4/5] package"
(cd build/apk && "$JAR_TOOL" uf ../base.apk classes.dex)
cp build/base.apk build/unsigned.apk
"$ZIPALIGN" -f 4 build/unsigned.apk build/aligned.apk

echo "[5/5] sign"
if [ ! -f ks.jks ]; then
  "$KEYTOOL" -genkeypair -keystore ks.jks -alias qqcleaner -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$STORE_PASS" -keypass "$KEY_PASS" -dname "CN=QQCleaner" >/dev/null 2>&1
fi
"$APKSIGNER" sign --ks ks.jks --ks-pass "pass:$STORE_PASS" --key-pass "pass:$KEY_PASS" \
  --out qqcleaner.apk build/aligned.apk
"$APKSIGNER" verify qqcleaner.apk
ls -l qqcleaner.apk
