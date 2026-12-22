#!/usr/bin/env bash
# Baut die App ohne Gradle: aapt2, javac, d8. Aufruf: app/bauen.sh <Ausgabe.apk> [Zusatz-Quellordner]
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:?}; BT=$(ls -d $SDK/build-tools/3[5-9]* | sort -V | tail -1); PL=$(ls -d $SDK/platforms/android-3[5-9] | sort -V | tail -1)/android.jar
echo "$BT $PL"
AUS=$(realpath -m "$1"); T=$(mktemp -d)
$BT/aapt2 compile --dir res -o $T/res.zip
$BT/aapt2 link -o $T/roh.apk -I $PL --manifest AndroidManifest.xml --java $T/gen --min-sdk-version 31 --target-sdk-version 35 --version-code "${VCODE:-1}" --version-name "${VNAME:-1.0}" -A assets --auto-add-overlay $T/res.zip
mkdir $T/k; javac -nowarn -encoding UTF-8 --release 17 -cp $PL -d $T/k $(find src $T/gen ${2:-} -name '*.java')
$BT/d8 --release --min-api 31 --lib $PL --output $T $(find $T/k -name '*.class')
(cd $T && zip -q roh.apk classes.dex)
$BT/zipalign -f -p 4 $T/roh.apk "$AUS"
ls -la "$AUS"
