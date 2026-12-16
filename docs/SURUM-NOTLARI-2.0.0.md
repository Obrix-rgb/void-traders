# Void Traders 2.0.0 — sürüm notları (16 Aralık 2026)

## Yenilikler

### 3B ve yatay
- Oyun artık **yatay** (sensorLandscape).
- **three.js** ile 3B sahneler: galaksi haritası (40 yıldız + merkez, spiral toz, sahiplik halkaları,
  uçan ordular), gezegen (prosedürel doku, halka, ay), asker sergisi (6 türün 3B modeli).
- Kamera: sürükle döndür, iki parmak yakınlaştır, yıldıza dokun seç.

### Galaksi
- Deterministik **40 yıldız** (galaksi adı tohumundan): 6 tür, her birinin sahibine bonusu, maden
  bölgesi (kaynak + zenginlik 1–3), nötr savunma, gezegen adları.
- **Galaktik Merkez**: nötr muhafız 3000; yalnız **yılın son 2 oyun gününde** saldırılabilir.
  Ele geçirene: kaynak +%25, saldırı/savunma +%15, hız +%10, “Galaktik Hükümdar”.
- **Fetih koruması 7 oyun günü** (yeni alınan yıldıza saldırılamaz).
- Yıldıza **konuşlanan ordu** maden işletir (zenginlik × ordu maden gücü).

### Ordular
- 6 birlik türü (Lejyoner, Nişancı, Muhafız, Yıkıcı, Akıncı, Komando); saldırı/savunma/hız,
  **özel güçler** (Kalkan Duvarı, İlk Vuruş, Siper, Kuşatma, Yıldırım, Baskın).
- Her türün **ayrı seviyesi** 1–10 (+%12/seviye); seviye sınırı Kışla.
- **Kışla** ve **Kale** yeni yapılar (toplam 8).
- **Yol süresi uzaklığa bağlı**: `mesafe / hız × 0,75 gün` (hız: birlik ağırlıklı ortalama × bonuslar).
- Ordu durumları: yolda → hedefte (saldırı emri bekler) → konuşlu → dönüyor.
- **Baskın**: başka oyuncunun gezegenine saldırı → kazanınca %20 ganimet (Komando %30) +
  **1 oyun günü haraç** (üretimin %20'si saldırana akar).

### Zaman
- 1 oyun günü = 10 dk, 1 oyun yılı = 24 gün (4 saat); hücum penceresi = yılın son 2 günü.
- **Çevrimdışı ilerleme**: bina üretimi, yıldız geliri, madencilik işlemeye devam eder; savaş/fetih
  yalnız çevrimiçiyken (saldırı emri verilince) olur. Hesap ve asker sayıları kalıcıdır.

### Ağ
- **UPnP kaldırıldı.** Farklı ağlar için **gömülü Tor**: uygulama açılınca başlar, kalıcı v3 `.onion`
  adresi üretir (HiddenService → yerel oyun portu), SOCKS5 127.0.0.1:9161.
- Davet kodu artık **`VT2.…`** (onion + port + galaksi). Tor hazır değilse geçici `VT1.…` (LAN).
- Aynı Wi‑Fi (UDP keşif) ve Wi‑Fi Direct (internetsiz) korunur; PEX onion adreslerini de yayar.

### Sıralamalar
- Askerî güç / servet / yıldız sıralamaları + ittifaklar + galaksi akışı tek sekmede.

### Güncelleme
- APK **uygulama içinden** indirilir (tarayıcı yok), SHA-256 doğrulanır, `ApkProvider` ile kurulum
  ekranı açılır; gerekiyorsa “bilinmeyen uygulamaları yükle” ayarına yönlendirir.
- Kurulum tamamlanınca **indirilen APK silinir** (`MY_PACKAGE_REPLACED` + açılış kontrolü).
- `REQUEST_INSTALL_PACKAGES` izni eklendi; `ApkProvider` (content://dev.obrix.voidtraders.apk/...).

### Şifreleme
- Arayüz artık three.js ile birlikte şifrelenir (`vt.dat` ~179 KB, gzip+AES-256-GCM).
- **Çözme anahtarı depoda**: `anahtar/ui-tohum.txt` + `anahtar/imza-sha256.txt` + `anahtar/Coz.java`.

## Testler
- TestCekirdek 101/101 · TestAg 32/32 · ui_test.js 66/66 · TestVault 2/2 · TestGuncelleme 3/3

## Bilinen sınırlar
- Cihazda fiziksel test yapılmadı (bu ortamda Android yok).
- Tor ilk bağlantısı 10–40 sn sürebilir.
- `libtor.so` APK'yı ~6,5 MB yapar (arm64-v8a + armeabi-v7a).
