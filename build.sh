#!/bin/bash
# Build do APK NATIVO "Anota Ai, Muse" — Java, sem Gradle/PWA (WebView so na consulta completa SEFAZ).
# Requer ~/jdk17 e ~/android-sdk. Endpoint/token do Worker isolado (Cloudflare)
# vêm de backend/.config.json (fora do Git); sem ele, o app roda local/offline.
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="${JAVA_HOME:-$HOME/jdk17}"; export PATH="$JAVA_HOME/bin:$PATH"
SDK="$HOME/android-sdk"; BT="$SDK/build-tools/34.0.0"; ANDROID_JAR="$SDK/platforms/android-34/android.jar"
SRC="app/src/main"; WORK="build"; OUT="anota-ai-claude.apk"; KEYSTORE="anota-ai-claude.keystore"
rm -rf "$WORK"; mkdir -p "$WORK/classes" "$WORK/dex-out" "$WORK/gen/com/mercadodasu/app"
python3 - <<'PY'
import json,os
endpoint=token=direto=""
if os.path.exists("backend/.config.json"):
    c=json.load(open("backend/.config.json")); endpoint=c.get("endpoint",""); token=c.get("token",""); direto=c.get("endpointDireto","")
open("build/gen/com/mercadodasu/app/Config.java","w").write(
 'package com.mercadodasu.app;\nfinal class Config{\n'
 f' static final String ENDPOINT="{endpoint}";\n static final String ENDPOINT_DIRETO="{direto}";\n static final String TOKEN="{token}";\n'
 ' private Config(){}\n}\n')
print("endpoint configurado" if endpoint else "SEM endpoint: build local/offline (sincronizacao aguardando Cloudflare)")
PY
"$BT/aapt2" compile --dir "$SRC/res" -o "$WORK/compiled-res.zip"
"$BT/aapt2" link -o "$WORK/app-unsigned.apk" --manifest "$SRC/AndroidManifest.xml" \
  -I "$ANDROID_JAR" --auto-add-overlay --java "$WORK/gen" -R "$WORK/compiled-res.zip" \
  -A vendor/tesseract/assets \
  --version-code 125 --version-name 2.48
javac -encoding UTF-8 --release 8 -cp "$ANDROID_JAR:vendor/zxing-core-3.5.3.jar:vendor/tesseract/classes.jar" -d "$WORK/classes" \
  $(find "$SRC/java" -name '*.java') $(find "$WORK/gen" -name '*.java')
"$BT/d8" --release --lib "$ANDROID_JAR" --output "$WORK/dex-out" $(find "$WORK/classes" -name '*.class') vendor/zxing-core-3.5.3.jar vendor/tesseract/classes.jar
python3 - "$WORK/app-unsigned.apk" "$WORK/dex-out/classes.dex" <<'PY'
import sys,zipfile,glob,os
with zipfile.ZipFile(sys.argv[1],'a',zipfile.ZIP_DEFLATED) as z:
    z.write(sys.argv[2],'classes.dex')
    # OCR da chave (Tesseract arm64, so carrega quando ela pede)
    for so in sorted(glob.glob('vendor/tesseract/lib/arm64-v8a/*.so')):
        z.write(so,'lib/arm64-v8a/'+os.path.basename(so),
                compress_type=zipfile.ZIP_STORED)
PY
"$BT/zipalign" -f -p 4 "$WORK/app-unsigned.apk" "$WORK/app-aligned.apk"
# senha da keystore vem do ambiente (nunca no Git): export KS_PASS='...'
: "${KS_PASS:?defina KS_PASS (senha da keystore) antes de rodar o build}"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-key-alias mercado \
  --ks-pass env:KS_PASS --key-pass env:KS_PASS \
  --min-sdk-version 26 --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true \
  --out "$OUT" "$WORK/app-aligned.apk"
echo "=== apksigner verify ==="; "$BT/apksigner" verify -v "$OUT" | head -5
echo "=== badging ==="; "$BT/aapt" dump badging "$OUT" | head -4
if strings "$WORK/dex-out/classes.dex" | grep -qiE "supabase|script.google"; then echo "ERRO: referencia proibida no dex"; exit 1; fi
echo "ok: sem Supabase, sem Apps Script (WebView so na consulta completa SEFAZ c/ reCAPTCHA)"
sha256sum "$OUT"; ls -lh "$OUT"
