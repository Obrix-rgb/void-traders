#!/bin/sh
# Void Traders derleme hattı — Gradle yok: aapt2 + javac + R8 + zipalign + apksigner.
# Arayüz (HTML/CSS/JS) AES-256-GCM ile şifrelenip APK'ya tek dosya (assets/vt.dat) olarak girer.
set -e
cd "$(dirname "$0")"

ANDROID_JAR=${ANDROID_JAR_PATH:-/opt/sdk/platforms/android-34-ext12/android.jar}
R8_JAR=${R8_JAR:-/opt/and/r8.jar}
AAPT2=$(command -v aapt2)
ZIPALIGN=$(command -v zipalign)
APKSIGNER=$(command -v apksigner)

SURUM=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' app/AndroidManifest.xml | head -1)
KOD=$(sed -n 's/.*android:versionCode="\([^"]*\)".*/\1/p' app/AndroidManifest.xml | head -1)
CIKTI=${1:-/home/agora/VoidTraders-$SURUM.apk}

rm -rf yap
mkdir -p yap/compiled yap/gen yap/classes yap/dex yap/assets yap/tools yap/stage

echo "==> Gizli.java (gömülü tohum + imza özeti, karartılmış diziler)"
python3 tools/gizli_uret.py keys/gizli.txt keys/imza-sha256.txt app/src/dev/obrix/voidtraders/Gizli.java

cp app/assets/lisans-tor.txt yap/assets/lisans-tor.txt

echo "==> arayüzü birleştir ve şifrele"
python3 tools/build_ui.py app/assets/ui yap/ui.html
javac -nowarn -d yap/tools tools/VaultYaz.java
java -cp yap/tools VaultYaz yap/ui.html keys/gizli.txt keys/imza-sha256.txt yap/assets/vt.dat

echo "==> aapt2 compile"
"$AAPT2" compile --dir app/res -o yap/compiled/res.zip

echo "==> aapt2 link"
"$AAPT2" link \
  -o yap/base.apk \
  -I "$ANDROID_JAR" \
  --manifest app/AndroidManifest.xml \
  -A yap/assets \
  --java yap/gen \
  --min-sdk-version 26 \
  --target-sdk-version 34 \
  --version-code "$KOD" \
  --version-name "$SURUM" \
  --auto-add-overlay \
  yap/compiled/res.zip

echo "==> javac"
find app/src yap/gen -name '*.java' > yap/kaynaklar.txt
set +e
javac -nowarn -encoding UTF-8 -source 17 -target 17 \
  -classpath "$ANDROID_JAR" \
  -d yap/classes @yap/kaynaklar.txt > yap/javac.log 2>&1
JAVAC_KOD=$?
set -e
grep -v "^Note:" yap/javac.log | head -40 || true
if [ "$JAVAC_KOD" -ne 0 ]; then
  echo "!! javac başarısız (kod $JAVAC_KOD) — yap/javac.log"
  exit 1
fi
for c in MainActivity Kopru Vault Dugum Defter Ag Pazar Kasa Guncelleme WifiDirect Upnp Kimlik Kripto Olay Kurallar Miktar Gezegen Json Gizli Asker Galaksi Ordu Socks TorAg ApkProvider YenilendiAl; do
  if [ ! -f "yap/classes/dev/obrix/voidtraders/$c.class" ]; then
    echo "!! eksik sınıf: $c"
    exit 1
  fi
done

echo "==> R8 (küçültme + karıştırma)"
cat > yap/r8.pro <<'EOF'
-keepattributes Exceptions,InnerClasses,Signature,EnclosingMethod,*Annotation*
-keep class dev.obrix.voidtraders.MainActivity { *; }
-keep class dev.obrix.voidtraders.Kopru { *; }
# Manifest'ten çağrılan sınıflar kodda hiç geçmez → R8 bunları "kullanılmıyor" sanıp siler.
# (2.0.0'da ApkProvider böyle silindi → açılışta ClassNotFoundException çökmesi.)
-keep class dev.obrix.voidtraders.ApkProvider { *; }
-keep class dev.obrix.voidtraders.YenilendiAl { *; }
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
-dontwarn android.**
EOF
find yap/classes -name '*.class' > yap/siniflar.txt
java -cp "$R8_JAR" com.android.tools.r8.R8 \
  --release --min-api 26 --lib "$ANDROID_JAR" \
  --pg-conf yap/r8.pro --pg-map-output yap/mapping.txt \
  --output yap/dex @yap/siniflar.txt
ls -la yap/dex/classes.dex

# --- kapı: manifest'teki bütün bileşen sınıfları dex'te olmalı (R8 silmiş olamaz) ---
BILESENLER=$(sed -n 's/.*android:name="\.\([A-Za-z0-9_]*\)".*/\1/p' app/AndroidManifest.xml | sort -u)
if [ -z "$BILESENLER" ]; then
  echo "!! manifest'ten bileşen adı okunamadı"
  exit 1
fi
for c in $BILESENLER; do
  if ! grep -a -q "Ldev/obrix/voidtraders/$c;" yap/dex/classes.dex; then
    echo "!! R8 bileşeni silmiş: $c (manifest'te var, dex'te yok) — r8.pro keep kuralı eksik"
    exit 1
  fi
  echo "   bileşen dex'te: $c"
done

echo "==> paketle"
cp yap/base.apk yap/unsigned.apk
( cd yap/dex && zip -q -X ../unsigned.apk classes.dex )

# gömülü Tor (PIE) — native kütüphane dizininden çalıştırılır (extractNativeLibs=true)
for abi in arm64-v8a armeabi-v7a; do
  if [ -f "app/src/main/jniLibs/$abi/libtor.so" ]; then
    mkdir -p "yap/stage/lib/$abi"
    cp "app/src/main/jniLibs/$abi/libtor.so" "yap/stage/lib/$abi/"
  fi
done
if [ -d yap/stage/lib ]; then
  ( cd yap/stage && zip -q -X -r ../unsigned.apk lib )
fi

# --- kapı: APK'da ham arayüz dosyası olmamalı ---
if unzip -l yap/unsigned.apk | grep -Eq 'assets/(ui|.*\.(html|css|js))'; then
  echo "!! ham arayüz dosyası APK'ya sızmış"
  exit 1
fi
if ! unzip -l yap/unsigned.apk | grep -q 'assets/vt.dat'; then
  echo "!! assets/vt.dat eksik"
  exit 1
fi

"$ZIPALIGN" -p -f 4 yap/unsigned.apk yap/aligned.apk

echo "==> imzala"
if [ ! -f keys/voidtraders.jks ]; then
  keytool -genkeypair -keystore keys/voidtraders.jks \
    -storepass voidtraders2026 -keypass voidtraders2026 -alias voidtraders \
    -keyalg RSA -keysize 2048 -validity 10950 \
    -dname "CN=VoidTraders, OU=VoidTraders, O=Obrix, L=Adana, C=TR" 2>&1 | tail -3
fi

"$APKSIGNER" sign --ks keys/voidtraders.jks --ks-pass pass:voidtraders2026 \
  --key-pass pass:voidtraders2026 --ks-key-alias voidtraders \
  --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --out "$CIKTI" yap/aligned.apk

"$APKSIGNER" verify --print-certs "$CIKTI" | head -4
echo
echo "APK: $CIKTI ($(stat -c%s "$CIKTI") bayt) sürüm $SURUM ($KOD)"
