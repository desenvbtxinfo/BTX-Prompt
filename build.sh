#!/bin/sh
# Compila o APK no Ubuntu 24.04:
#   apt install aapt apksigner zipalign dalvik-exchange android-sdk-platform-23 openjdk-21-jdk zip
set -e
cd "$(dirname "$0")"
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf out && mkdir -p out/classes out/gen
aapt package -f -m -M AndroidManifest.xml -S res -I "$JAR" -J out/gen
javac --release 8 -Xlint:-options -encoding UTF-8 -cp "$JAR" -d out/classes src/br/com/btx/prompt/*.java out/gen/br/com/btx/prompt/R.java
dalvik-exchange --dex --min-sdk-version=24 --output=out/classes.dex out/classes
aapt package -f -M AndroidManifest.xml -S res -I "$JAR" -F out/unsigned.apk
(cd out && zip -q unsigned.apk classes.dex)
zipalign -f 4 out/unsigned.apk out/aligned.apk
# Com btx.keystore, informe a senha em BTX_KS_PASS.
# Sem ele, é criada uma chave temporária, apenas para testes.
KS=btx.keystore
if [ -f "$KS" ]; then
  : "${BTX_KS_PASS:?defina BTX_KS_PASS com a senha da chave}"
else
  echo "AVISO: btx.keystore não encontrado; usando chave temporária. O Play Protect tratará o APK como app desconhecido." >&2
  KS=out/teste.keystore
  BTX_KS_PASS=$(od -An -N16 -tx1 /dev/urandom | tr -d ' \n')
  keytool -genkeypair -keystore "$KS" -storepass "$BTX_KS_PASS" -keypass "$BTX_KS_PASS" \
    -alias btx -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=BTX Prompt Teste"
fi
export BTX_KS_PASS
apksigner sign --ks "$KS" --ks-pass env:BTX_KS_PASS --out out/BTX-Prompt.apk out/aligned.apk
apksigner verify --verbose out/BTX-Prompt.apk
