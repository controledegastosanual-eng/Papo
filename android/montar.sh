#!/bin/sh
# uso: sh montar.sh caminho/da/chave.jks arquivo-com-a-senha
set -e
cd "$(dirname "$0")"
J=/usr/lib/android-sdk/platforms/android-23/android.jar
T=$(mktemp -d)
javac -nowarn -source 8 -target 8 -bootclasspath $J -d $T/classes src/br/com/papo/app/Principal.java
dalvik-exchange --dex --min-sdk-version=24 --output=$T/classes.dex $T/classes
aapt package -f -0 arsc -M AndroidManifest.xml -S res -I $J -F $T/base.apk
(cd $T && aapt add base.apk classes.dex >/dev/null)
zipalign -f -p 4 $T/base.apk $T/alinhado.apk
apksigner sign --ks "$1" --ks-pass file:"$2" --out ../Papo.apk $T/alinhado.apk
rm -f ../Papo.apk.idsig
rm -rf $T
