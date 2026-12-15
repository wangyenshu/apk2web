#!/bin/bash
# Builds tests/gmstest/gmstest.aab: an app bundle (a base module and an on-demand asset pack, padpack) of an app that
# uses Google Play services and the Play Store's services through Google's own client libraries (play-services-base,
# -basement, -tasks, -location; Play's review, app-update, integrity, feature-delivery, asset-delivery, core-common,
# installreferrer; AndroidX collection: from Google's Maven repository at pinned versions, checked by SHA-256 and
# cached in .cache/gmstest), signed with a throwaway key made here; bundletool (pinned as apk2web.py pins it) builds
# the bundle.
#   tests/gmstest/build.sh [android.jar] [build-tools dir]
set -euo pipefail
cd "$(dirname "$0")"
AJ=${1:-${ANDROID_JAR:?pass android.jar or set ANDROID_JAR}}
BT=${2:-${BUILD_TOOLS:?pass the build-tools directory or set BUILD_TOOLS}}
B=build
LIBS=../../.cache/gmstest
M=https://dl.google.com/dl/android/maven2
# name  url  sha256
PINS="play-services-basement-18.12.1.aar $M/com/google/android/gms/play-services-basement/18.12.1/play-services-basement-18.12.1.aar 2ba3e16000fb304824f0a04c7084a375108842bbf00bdf29038a3a87dd0a18ae
play-services-base-18.11.1.aar $M/com/google/android/gms/play-services-base/18.11.1/play-services-base-18.11.1.aar 07f3a7cc24ecaed8b59b5f9ee909a7d7ced547984554ef31e84ac6efeb26b3ad
play-services-tasks-18.4.1.aar $M/com/google/android/gms/play-services-tasks/18.4.1/play-services-tasks-18.4.1.aar e8e3a012e50209f80ce2d988ad3b31927d20fee155d0b6538859bc0d903673d2
play-services-location-21.4.0.aar $M/com/google/android/gms/play-services-location/21.4.0/play-services-location-21.4.0.aar d01c5cbb18c46309b1980535acd7b9d49062537a0c666ab2946c9aabc6b4dcbd
collection-1.0.0.jar $M/androidx/collection/collection/1.0.0/collection-1.0.0.jar 9c8d117b5c2bc120a1cdfeb857e05b495b16c36013570372a708f7827e3ac9f9
core-common-2.0.4.aar $M/com/google/android/play/core-common/2.0.4/core-common-2.0.4.aar 36400824014fc61d9379b13dd1ab13f6514847fb04347c0fdfe618bace78f3ed
review-2.0.2.aar $M/com/google/android/play/review/2.0.2/review-2.0.2.aar 1602026678231dba0f7482d1244e45ff83d9ff22fc8b6d6be8961228ac7a32dd
app-update-2.1.0.aar $M/com/google/android/play/app-update/2.1.0/app-update-2.1.0.aar 1565e9ef014f7cb7193f0462e4d817480aff4b333fc7f7e0052bb932cc28820d
integrity-1.6.0.aar $M/com/google/android/play/integrity/1.6.0/integrity-1.6.0.aar e6a0a877245b1f8c59aeccfa6c2b9bc07a7e44b551e3a372ce091533976b5188
feature-delivery-2.1.0.aar $M/com/google/android/play/feature-delivery/2.1.0/feature-delivery-2.1.0.aar 085bd4632ccf96ceafcbfb10219ae57d604c5f680a2ea3bf860fe2b289afe5ad
asset-delivery-2.2.2.aar $M/com/google/android/play/asset-delivery/2.2.2/asset-delivery-2.2.2.aar 23a60c530cb9bab676a4535c207cb31d3256fab8847c796b607310457835bc72
installreferrer-2.2.aar $M/com/android/installreferrer/installreferrer/2.2/installreferrer-2.2.aar 7112e592c429949787c168c5ac62721144a73b649050684557fdbdba5dd3b66a
bundletool-all-1.18.1.jar https://github.com/google/bundletool/releases/download/1.18.1/bundletool-all-1.18.1.jar 675786493983787ffa11550bdb7c0715679a44e1643f3ff980a529e9c822595c"
mkdir -p "$LIBS"
while read -r name url sum; do
  if [ ! -f "$LIBS/$name" ]; then curl -sfL -o "$LIBS/$name.part" "$url" && mv "$LIBS/$name.part" "$LIBS/$name"; fi
  echo "$sum  $LIBS/$name" | sha256sum -c --quiet - || { echo "checksum mismatch: $LIBS/$name" >&2; exit 1; }
done <<< "$PINS"
rm -rf "$B" && mkdir -p "$B/aar" "$B/classes" "$B/gen" "$B/res/values" "$B/apk"
# the libraries: their classes, resources (compiled for the app, as Gradle does) and packages (their R classes)
JARS=("$LIBS/collection-1.0.0.jar")
RES=()
PKGS=()
for a in play-services-basement-18.12.1 play-services-base-18.11.1 play-services-tasks-18.4.1 play-services-location-21.4.0 core-common-2.0.4 \
    review-2.0.2 app-update-2.1.0 integrity-1.6.0 feature-delivery-2.1.0 asset-delivery-2.2.2 installreferrer-2.2; do
  mkdir -p "$B/aar/$a" && (cd "$B/aar/$a" && unzip -q "../../../$LIBS/$a.aar")
  JARS+=("$B/aar/$a/classes.jar")
  PKGS+=("$(sed -n 's/.*package="\([^"]*\)".*/\1/p' "$B/aar/$a/AndroidManifest.xml" | head -1)")
  if [ -d "$B/aar/$a/res" ]; then "$BT/aapt2" compile --dir "$B/aar/$a/res" -o "$B/$a-res.zip"; RES+=("$B/$a-res.zip"); fi
done
# the throwaway key, and its certificate's SHA-256 for the app's own signature check
keytool -genkeypair -keystore "$B/test.jks" -storetype PKCS12 -storepass gmstest -keypass gmstest -alias gmstest -keyalg EC \
  -groupname secp256r1 -dname "CN=a2w gmstest" -validity 3650 >/dev/null 2>&1
CERT=$(keytool -exportcert -keystore "$B/test.jks" -storepass gmstest -alias gmstest 2>/dev/null | sha256sum | cut -d' ' -f1)
printf '<resources><string name="expected_cert" translatable="false">%s</string></resources>\n' "$CERT" > "$B/res/values/cert.xml"
"$BT/aapt2" compile --dir "$B/res" -o "$B/app-res.zip"
# the base module's resources in the proto format bundletool takes
"$BT/aapt2" link --proto-format -I "$AJ" --manifest AndroidManifest.xml --java "$B/gen" --auto-add-overlay \
  --extra-packages "$(IFS=:; echo "${PKGS[*]}")" -o "$B/base-proto.zip" "${RES[@]}" "$B/app-res.zip"
CP="$AJ:$(IFS=:; echo "${JARS[*]}")"
mapfile -t SRC < <(find src "$B/gen" -name '*.java')
javac -nowarn -Xlint:-options --release 8 -cp "$CP" -d "$B/classes" "${SRC[@]}"
mapfile -t CLS < <(find "$B/classes" -name '*.class')
"$BT/d8" --min-api 24 --lib "$AJ" --output "$B/apk" "${CLS[@]}" "${JARS[@]}"
# the modules: base (manifest/, dex/, res/, resources.pb) and the asset pack (its manifest, assets/)
mkdir -p "$B/base/manifest" "$B/base/dex" "$B/padpack/manifest" "$B/padpack/assets"
(cd "$B/base" && unzip -q ../base-proto.zip && mv AndroidManifest.xml manifest/)
cp "$B"/apk/classes*.dex "$B/base/dex/"
"$BT/aapt2" link --proto-format -I "$AJ" --manifest padpack/AndroidManifest.xml -o "$B/padpack-proto.zip"
(cd "$B/padpack" && unzip -q ../padpack-proto.zip AndroidManifest.xml && mv AndroidManifest.xml manifest/)
cp padpack/assets/* "$B/padpack/assets/"
(cd "$B/base" && zip -q -r ../base.zip .) && (cd "$B/padpack" && zip -q -r ../padpack.zip manifest assets)
rm -f gmstest.aab
java -jar "$LIBS/bundletool-all-1.18.1.jar" build-bundle --modules="$B/base.zip,$B/padpack.zip" --output=gmstest.aab
jarsigner -keystore "$B/test.jks" -storetype PKCS12 -storepass gmstest gmstest.aab gmstest >/dev/null
ls -la gmstest.aab
