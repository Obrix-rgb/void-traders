#!/bin/sh
# Tüm testleri sırayla çalıştırır: çekirdek + gerçek TCP ağ testi + arayüz + (varsa) Vault + update.json
set -e
cd "$(dirname "$0")/.."
SRC="app/src/dev/obrix/voidtraders"
mkdir -p yap/test

echo "== TestCekirdek + TestAg derle =="
javac -nowarn -encoding UTF-8 -d yap/test \
  $SRC/Json.java $SRC/Kripto.java $SRC/Kimlik.java $SRC/Kurallar.java $SRC/Miktar.java \
  $SRC/Gezegen.java $SRC/Olay.java $SRC/Asker.java $SRC/Galaksi.java $SRC/Ordu.java \
  $SRC/Defter.java $SRC/Pazar.java $SRC/Ag.java $SRC/Socks.java $SRC/Dugum.java \
  tools/TestCekirdek.java tools/TestAg.java

echo "== TestCekirdek =="
java -cp yap/test TestCekirdek | tail -2

echo "== TestAg (gerçek TCP, ~20 sn) =="
timeout 200 java -cp yap/test TestAg | tail -2

echo "== ui_test.js =="
node tools/ui_test.js | tail -1

if [ -f yap/assets/vt.dat ]; then
  echo "== TestVault =="
  javac -nowarn -d yap/tools tools/TestVault.java
  java -cp yap/tools TestVault yap/assets/vt.dat keys/gizli.txt keys/imza-sha256.txt yap/ui.html
else
  echo "(vt.dat yok — önce ./build.sh; TestVault atlandı)"
fi

echo "== TestGuncelleme =="
javac -nowarn -d yap/test $SRC/Json.java tools/TestGuncelleme.java
java -cp yap/test TestGuncelleme update.json

echo
echo "TÜM TESTLER TAMAM"
