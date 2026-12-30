#!/bin/bash
# Builds CallGate.apk on Ubuntu without Android Studio.
# Needs: apt install openjdk-21-jdk aapt apksigner zipalign dalvik-exchange
# FRAMEWORK is org.robolectric:android-all:10-robolectric-5803371 from Maven Central.
# KEYSTORE is the signing key and KEYSTORE_PASS its password. Neither is kept in this repository.
# Updates only install over the old app when signed with the same key.
set -euo pipefail
FRAMEWORK=$(realpath "${FRAMEWORK:?path to android-all jar}")
KEYSTORE=$(realpath "${KEYSTORE:?path to the signing key}")
export KEYSTORE_PASS=${KEYSTORE_PASS:?password for the signing key}
cd "$(dirname "$0")"
rm -rf out && mkdir -p out/classes out/test out/gen
aapt package -f -M AndroidManifest.xml -S res -I "$FRAMEWORK" -J out/gen -F out/base.apk
javac -nowarn -Xlint:-options -source 8 -target 8 -cp "$FRAMEWORK" -d out/classes $(find src out/gen -name '*.java')
javac -cp out/classes -d out/test $(find test -name '*.java')
java -cp out/classes:out/test RulesTest
java -cp out/classes:out/test com.callgate.app.StatsTest
dalvik-exchange --dex --min-sdk-version=29 --output=out/classes.dex out/classes
(cd out && aapt add base.apk classes.dex >/dev/null)
zipalign -f -p 4 out/base.apk out/aligned.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS --out CallGate.apk out/aligned.apk
apksigner verify --print-certs CallGate.apk
