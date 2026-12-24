#!/usr/bin/env bash
# Monta o app sem Gradle, só com as ferramentas do SDK do Android.
# Uso: ./construir.sh normal   (o app de verdade)   ou   ./construir.sh teste   (o que roda no tablet virtual)
set -euo pipefail
tipo=$1
versao=$(sed -n 's/.*VERSAO = "\(.*\)";/\1/p' java/io/github/jeremiasbarros508/muve/Painel.java)
codigo=$(awk -F. '{ print $1 * 100 + $2 }' <<< "$versao")
F=$ANDROID_HOME/build-tools/36.0.0 A=$ANDROID_HOME/platforms/android-36/android.jar S=saida/$tipo
JAVAC=${JAVA_HOME_17_X64:+$JAVA_HOME_17_X64/bin/}javac
rm -rf "$S"; mkdir -p "$S/classes" "$S/gen"
extra=(); [ "$tipo" = teste ] && extra=(--debug-mode)
"$F/aapt2" compile --dir res -o "$S/res.zip"
"$F/aapt2" link -o "$S/base.apk" --manifest AndroidManifest.xml -I "$A" -A assets --java "$S/gen" \
  --min-sdk-version 26 --target-sdk-version 34 --version-code "$codigo" --version-name "$versao" "${extra[@]}" "$S/res.zip"
"$JAVAC" -Xlint:all,-options -source 11 -target 11 -encoding UTF-8 -classpath "$A" -d "$S/classes" $(find java "$tipo" "$S/gen" -name '*.java')
"$F/d8" --release --min-api 26 --lib "$A" --output "$S" $(find "$S/classes" -name '*.class')
(cd "$S" && zip -q base.apk classes.dex)
"$F/zipalign" -p -f 4 "$S/base.apk" "$S/painel-do-muve.apk"
echo "$tipo $versao ($codigo): $(stat -c %s "$S/painel-do-muve.apk") bytes, sem assinatura"
