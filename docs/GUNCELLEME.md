# Güncelleme yayınlama (zorunlu güncelleme akışı)

Uygulama her açılışta imzalı `update.json` dosyasını üç adresten dener:

1. `https://raw.githubusercontent.com/Obrix-rgb/void-traders/main/update.json`
2. `https://github.com/Obrix-rgb/void-traders/releases/latest/download/update.json`
3. `https://cdn.jsdelivr.net/gh/Obrix-rgb/void-traders@main/update.json`

`kod` (versionCode) mevcut uygulamanınkinden büyükse **zorunlu güncelleme kaplaması** açılır.
Kaplama kapatılamaz; tek düğme `url`'i Android tarayıcısında açar (GitHub Release'ten APK indirilir,
kullanıcı kurulumu onaylar). Uygulama içi APK kurma/izin isteme yoktur.

## update.json biçimi

```json
{
  "surum": 1,
  "kod": 10001,
  "ad": "1.0.1",
  "url": "https://github.com/Obrix-rgb/void-traders/releases/download/v1.0.1/VoidTraders-1.0.1.apk",
  "sha256": "APK'nın sha256'sı (hex)",
  "zorunlu": true,
  "yayin": "2026-12-20",
  "notlar": "• madde 1\n• madde 2",
  "imza": "base64(ECDSA P-256 / SHA-256)"
}
```

İmza metni (`Guncelleme.imzaMetni` ve `tools/guncelleme_imzala.py` birebir aynı):

```
VT-UPDATE-V1
<kod>
<ad>
<url>
<sha256>
<true|false>
<yayin>
<sha256Hex(notlar)>
```

- `url` **https://github.com/** ile başlamak zorundadır.
- Doğrulama anahtarı: `anahtar/guncelleme-acik-anahtar.txt` (uygulamada
  `Guncelleme.ACIK_ANAHTAR_B64` olarak gömülü).
- **Özel anahtar:** `keys/guncelleme-ozel.pem` (bu depoda YOK; yalnız yayıncıda / güvenli yerde).

## Yeni sürüm adımları

1. `app/AndroidManifest.xml`: `android:versionCode` ve `android:versionName` büyüt (ör. 10001 / 1.0.1).
2. Değişiklikleri test et (`node tools/ui_test.js`, `TestCekirdek`, `TestAg`).
3. Derle: `./build.sh` → `/home/agora/VoidTraders-1.0.1.apk`. Testleri çalıştır (`node tools/ui_test.js`, JVM testleri).
4. Release oluştur ve APK'yı yükle: `gh`/API ile `releases` → `assets?name=VoidTraders-1.0.1.apk`.
5. `shasum -a 256` al → `taslak.json` yaz (alanlar yukarıdaki gibi; `url` yeni sürümün Release asset adresi).
6. İmzala:

   ```sh
   python3 tools/guncelleme_imzala.py taslak.json keys/guncelleme-ozel.pem update.json
   ```

7. `update.json`'ı depoya koy (`git commit && git push`). Ham adres biraz sonra güncellenir;
   jsDelivr birkaç dakika gecikebilir. Eski uygulamalar ilk fırsatta kaplamayı görür.
8. Doğrula: `curl -s https://raw.githubusercontent.com/Obrix-rgb/void-traders/main/update.json | head`
   ve `java -cp yap/test TestGuncelleme update.json` (aşağıya bkz.).

İsteğe bağlı: `update.json`'ın bir kopyasını Release'e de ekle (`releases/latest/download/update.json`
yolu buradan okunur).

## Doğrulama testi

`tools/TestGuncelleme.java`, `update.json` dosyasını JVM'de (Android'siz) aynı metinle imza
denetler ve gömülü açık anahtarın depodaki PEM ile aynı olduğunu doğrular:

```sh
javac -d yap/test tools/TestGuncelleme.java
java -cp yap/test TestGuncelleme update.json
```

## Neden özel anahtar depoda değil?

`update.json` imzalanabilseydi herkes sahte bir “zorunlu güncelleme” yayınlayabilirdi. Açık anahtar
doğrulama içindir; özel anahtar yalnızca yayıncıda kalır. Kaybedilirse yeni bir anahtarla **yeni bir
uygulama sürümü** yayınlanır (uygulamanın içindeki gömülü açık anahtar da değişir); bu sürüm bir kez
elle kurulduktan sonraki güncellemeler yeni anahtarla imzalanır.
