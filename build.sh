#!/usr/bin/env bash
# Build Keyboard.apk without Gradle, using Android build-tools directly.
# Signing key: keyboard-release.p12 + signing.properties in this folder
# (kept OUT of the source zip; reuse for future versions so updates install
# over the previous version keeping projects).
set -euo pipefail
cd "$(dirname "$0")"

if [ -z "${ANDROID_HOME:-}" ]; then
  if [ -d "$HOME/workspace/android-toolchain/sdk" ]; then
    ANDROID_HOME="$HOME/workspace/android-toolchain/sdk"
  else
    ANDROID_HOME=/opt/android-sdk
  fi
fi
if [ -x "$HOME/workspace/android-toolchain/jdk/bin/java" ]; then
  export JAVA_HOME="$HOME/workspace/android-toolchain/jdk"
  export PATH="$JAVA_HOME/bin:$PATH"
fi
BT="$ANDROID_HOME/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_HOME/platforms/android-34/android.jar"
OUT="${1:-$HOME/workspace/goals/goal-5/files/Keyboard-v4.6.apk}"
VERSION_CODE="${VERSION_CODE:-12}"
VERSION_NAME="${VERSION_NAME:-4.6}"

mkdir -p build/classes build/gen build/dex "$(dirname "$OUT")"
rm -rf build/classes build/dex
mkdir -p build/classes build/dex

echo "==> Compiling resources"
"$BT/aapt2" compile --dir res -o build/res.zip

echo "==> Linking APK"
"$BT/aapt2" link -o build/unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --java build/gen \
  --min-sdk-version 26 \
  --target-sdk-version 34 \
  --version-code "$VERSION_CODE" \
  --version-name "$VERSION_NAME" \
  build/res.zip

echo "==> Compiling Java"
find src build/gen -name '*.java' > build/sources.txt
javac -encoding UTF-8 -source 8 -target 8 \
  -classpath "$ANDROID_JAR" \
  -d build/classes @build/sources.txt

echo "==> Dexing"
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output build/dex \
  $(find build/classes -name '*.class')

echo "==> Adding dex"
python3 - <<'PY'
import zipfile, shutil, glob, os
shutil.copy('build/unsigned.apk', 'build/with-dex.apk')
with zipfile.ZipFile('build/with-dex.apk', 'a', zipfile.ZIP_DEFLATED) as z:
    for dex in sorted(glob.glob('build/dex/classes*.dex')):
        z.write(dex, os.path.basename(dex))
PY

echo "==> Aligning"
"$BT/zipalign" -f 4 build/with-dex.apk build/aligned.apk

if [ ! -f signing.properties ]; then
  echo "==> Generating signing password (signing.properties, keep private)"
  python3 - <<'PY'
import secrets
with open('signing.properties', 'w') as f:
    f.write('storepass=' + secrets.token_urlsafe(24) + '\n')
    f.write('alias=keyboardy\n')
PY
  chmod 600 signing.properties
fi
STOREPASS=$(grep '^storepass=' signing.properties | cut -d= -f2-)
ALIAS=$(grep '^alias=' signing.properties | cut -d= -f2-)

if [ ! -f keyboard-release.p12 ]; then
  echo "==> Generating release keystore"
  keytool -genkeypair -keystore keyboard-release.p12 -storetype PKCS12 \
    -storepass "$STOREPASS" -keypass "$STOREPASS" -alias "$ALIAS" \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Keyboardy,O=defha,C=YE"
  chmod 600 keyboard-release.p12
fi

echo "==> Signing"
"$BT/apksigner" sign --ks keyboard-release.p12 \
  --ks-pass "pass:$STOREPASS" --key-pass "pass:$STOREPASS" \
  --ks-key-alias "$ALIAS" \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled true \
  --v4-signing-enabled false \
  --out "$OUT" build/aligned.apk

"$BT/apksigner" verify --verbose "$OUT"
echo "APK ready: $OUT"
ls -lh "$OUT"
