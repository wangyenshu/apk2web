#!/bin/bash
# Builds tests/jnitest/jnitest.apk: the JNI conformance test app for apk2web.
#   tests/jnitest/build.sh [android.jar] [build-tools dir] [org.apache.http.legacy.jar]
# Needs a JDK, clang with the ARM target and lld, and the Android build tools (aapt2, d8).
set -euo pipefail
cd "$(dirname "$0")"
AJ=${1:-${ANDROID_JAR:?pass android.jar or set ANDROID_JAR}}
BT=${2:-${BUILD_TOOLS:?pass the build-tools directory or set BUILD_TOOLS}}
# the Apache HTTP client (out of android.jar since API 23): the SDK's optional/org.apache.http.legacy.jar
LEGACY=${3:-${HTTP_LEGACY_JAR:-$(dirname "$AJ")/optional/org.apache.http.legacy.jar}}
[ -f "$LEGACY" ] || { echo "no $LEGACY: pass org.apache.http.legacy.jar (any platform's optional/ folder) or set HTTP_LEGACY_JAR" >&2; exit 1; }
JH=${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}
B=build
rm -rf "$B" && mkdir -p "$B/classes" "$B/apk/lib/armeabi"
clang --target=armv5te-linux-androideabi -marm -mfloat-abi=soft -O2 -fPIC -shared -nostdlib -fuse-ld=lld \
  -nostdlibinc -isystem jni/include -I"$JH/include" -I"$JH/include/linux" -Wl,-soname,libjnitest.so -o "$B/apk/lib/armeabi/libjnitest.so" jni/jnitest.c
# another app's APK for the package checks (assets other.apk, APK Signature Scheme v2 and v3 and JAR, and other-v1.apk,
# JAR only), signed with a throwaway key made here
mkdir -p "$B/other-assets"
"$BT/aapt2" compile --dir other/res -o "$B/other-res.zip"
"$BT/aapt2" link -I "$AJ" --manifest other/AndroidManifest.xml -o "$B/other-unsigned.apk" "$B/other-res.zip"
keytool -genkeypair -keystore "$B/other.jks" -storetype PKCS12 -storepass a2wtest -keypass a2wtest -alias other -keyalg EC \
  -groupname secp256r1 -dname "CN=a2w other" -validity 3650 >/dev/null 2>&1
"$BT/apksigner" sign --ks "$B/other.jks" --ks-pass pass:a2wtest --ks-key-alias other --v1-signing-enabled true \
  --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false --out "$B/other-assets/other.apk" "$B/other-unsigned.apk"
"$BT/apksigner" sign --ks "$B/other.jks" --ks-pass pass:a2wtest --ks-key-alias other --v1-signing-enabled true \
  --v2-signing-enabled false --v3-signing-enabled false --out "$B/other-assets/other-v1.apk" "$B/other-unsigned.apk"
# a signed multi-release JAR for the zip and jar checks (jarsigner, the same throwaway key), and a copy with an
# entry changed after signing
mkdir -p "$B/jar/META-INF/versions/11" "$B/jar-assets" "$B/tamper"
printf 'Manifest-Version: 1.0\nMulti-Release: true\n\n' > "$B/jar-manifest.txt"
printf 'hello from the jar\n' > "$B/jar/hello.txt"
printf 'base\n' > "$B/jar/v.txt"
printf 'v11\n' > "$B/jar/META-INF/versions/11/v.txt"
jar --create --file "$B/jar-assets/signed.jar" --manifest "$B/jar-manifest.txt" -C "$B/jar" .
jarsigner -keystore "$B/other.jks" -storepass a2wtest -keypass a2wtest "$B/jar-assets/signed.jar" other >/dev/null 2>&1
cp "$B/jar-assets/signed.jar" "$B/jar-assets/tampered.jar"
printf 'changed after signing\n' > "$B/tamper/hello.txt"
(cd "$B/tamper" && zip -q ../jar-assets/tampered.jar hello.txt)
"$BT/aapt2" compile --dir res -o "$B/res.zip"
"$BT/aapt2" link --no-version-vectors --no-auto-version -I "$AJ" --manifest AndroidManifest.xml --java "$B/gen" -A assets \
  -A "$B/other-assets" -A "$B/jar-assets" -o "$B/base.apk" "$B/res.zip"
# JUnit 3 and android.test (out of android.jar since API 28): the SDK's optional/android.test.base.jar,
# android.test.runner.jar and android.test.mock.jar
TESTBASE=$(dirname "$AJ")/optional/android.test.base.jar:$(dirname "$AJ")/optional/android.test.runner.jar
TESTMOCK=$(dirname "$AJ")/optional/android.test.mock.jar
[ -f "${TESTBASE%%:*}" ] || { echo "no ${TESTBASE%%:*}: the SDK platform's optional/ folder has it" >&2; exit 1; }
mapfile -t SRC < <(find src "$B/gen" -name '*.java' ! -name 'PolyChecks.java' ! -name 'OddsChecks.java' ! -name 'NioChecks.java' ! -name 'ZipChecks.java' ! -name 'JdkLateChecks.java')
javac -nowarn -Xlint:-options --release 8 -cp "$AJ:$LEGACY:$TESTBASE:$TESTMOCK" -d "$B/classes" "${SRC[@]}"
# the method handle checks use invoke-polymorphic (Android 8.0 and up): their own javac release and classes2.dex
javac -nowarn -Xlint:-options --release 11 -cp "$AJ:$B/classes" -d "$B/classes" src/com/a2w/jnitest/PolyChecks.java
# java.nio.channels with Java 11's Selector.select(Consumer), and java.util.zip's Java 9 and 11 members: also in
# classes2.dex
javac -nowarn -Xlint:-options --release 11 -cp "$AJ:$B/classes" -d "$B/classes" src/com/a2w/jnitest/NioChecks.java \
  src/com/a2w/jnitest/ZipChecks.java
# java.lang.runtime (Java 16 and 21 API) for the odds-and-ends checks: also in classes2.dex
javac -nowarn -Xlint:-options --release 21 -cp "$AJ:$B/classes" -d "$B/classes" src/com/a2w/jnitest/OddsChecks.java \
  src/com/a2w/jnitest/JdkLateChecks.java
mapfile -t CLS < <(find "$B/classes" -name '*.class' ! -name 'PolyChecks*.class' ! -name 'OddsChecks*.class' ! -name 'NioChecks*.class' ! -name 'ZipChecks*.class' ! -name 'JdkLateChecks*.class')
mapfile -t POLY < <(find "$B/classes" -name 'PolyChecks*.class' -o -name 'OddsChecks*.class' -o -name 'NioChecks*.class' -o -name 'ZipChecks*.class' -o -name 'JdkLateChecks*.class')
"$BT/d8" --min-api 14 --lib "$AJ" --lib "$LEGACY" --lib "${TESTBASE%%:*}" --lib "${TESTBASE##*:}" --lib "$TESTMOCK" --output "$B/apk" "${CLS[@]}"
mkdir -p "$B/poly"
"$BT/d8" --min-api 26 --lib "$AJ" --classpath "$B/classes" --output "$B/poly" "${POLY[@]}"
cp "$B/poly/classes.dex" "$B/apk/classes2.dex"
cp "$B/base.apk" jnitest.apk
(cd "$B/apk" && zip -q -r ../../jnitest.apk classes.dex classes2.dex lib)
# Java resources at the root of the APK (what the class loader finds: ResourceBundle .properties files)
(cd javares && zip -q -r ../jnitest.apk .)
ls -la jnitest.apk
