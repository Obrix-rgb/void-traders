# Void Traders

<img src="simge-onizleme.png" width="132" align="right" alt="Void Traders simgesi">

**Sunucusuz (P2P) galaktik imparatorluk oyunu — Android, 3B, yatay.** Hesap yok, merkezî sunucu yok:
gezegenini yönetir, yıldız sistemlerini ele geçirir, madene ordu gönderir, asker üretir, rakiplerini
yağmalayıp haraca bağlar ve Galaktik Merkez için yılda bir kez açılan hücum penceresinde savaşırsın.

Oyuncu sınırı yoktur: herkes hem istemci hem sunucudur (mesh). Farklı ağlardakiler **Tor `.onion`**
üzerinden, aynı ağdakiler UDP keşfiyle, internet olmadan Wi‑Fi Direct ile bağlanır.

- Paket: `dev.obrix.voidtraders` · sürüm **2.0.0** (20000) · minSdk 26 / targetSdk 34 · **yatay**
- APK: [Releases](https://github.com/Obrix-rgb/void-traders/releases) (~6,5 MB; gömülü Tor dahil)
- Lisans: MIT (gömülü Tor ikilisi BSD-3, bkz. `app/assets/lisans-tor.txt`)

---

## 2.0'da neler var?

### 🪐 3B galaksi haritası
- **40 yıldız** + merkez: galaksi adı tohumundan deterministik üretilir (spiral kollar, farklı
  yıldız türleri, madenler, gezegenler). Her eş aynı haritayı görür.
- Sürükle = döndür, iki parmak = yakınlaştır, yıldıza dokun = seç. Yıldızların etrafında sahiplik
  halkası, yolda uçan ordular ayrı işaretlerle canlı görünür.
- **Gezegen** sekmesinde kendi gezegenin (prosedürel doku, halka, ay), **Ordu** sekmesinde asker
  türlerinin 3B modelleri döner.

### ⭐ Yıldızlar ve sistemler
| Yıldız türü | Sahibine bonusu |
|---|---|
| Kırmızı Cüce | kaynak üretimi +%6 |
| Sarı Yıldız | kredi geliri +%10 |
| Mavi Dev | saldırı gücü +%8 |
| Beyaz Cüce | savunma gücü +%8 |
| Nötron Yıldızı | ordu hızı +%12 |
| İkili Yıldız | maden üretimi +%15 |

- Her yıldızın bir **maden bölgesi** (kaynak türü + zenginlik 1–3) ve **nötr savunması** (200–500)
  vardır. Yıldızı ele geçirince: pasif kaynak geliri + bonus + oraya konuşlanan ordunla madencilik.
- **Fetih koruması: 7 oyun günü** — yeni alınan yıldıza kimse (sen dahil) saldıramaz.
- Saldırı **orduyla** yapılır; ordu **anında gitmez**: hedefin uzaklığına göre yol süresi uzar
  (hız: birliğin ağırlıklı hızı × yıldız bonusları).

### ⚔️ Ordular
| Birlik | Sal/Sav/Hız | Özel güç |
|---|---|---|
| Lejyoner | 10 / 12 / 50 | **Kalkan Duvarı** — savunmada +%15 |
| Nişancı | 18 / 5 / 45 | **İlk Vuruş** — saldırıda +%25 |
| Muhafız | 6 / 22 / 35 | **Siper** — savunmada +%20 |
| Yıkıcı | 22 / 10 / 25 | **Kuşatma** — yıldız/merkez savunmasına +%30 |
| Akıncı | 9 / 6 / 90 | **Yıldırım** — yürüyüş hızı +%35 |
| Komando | 26 / 18 / 60 | **Baskın** — ganimet +%50, kayıp −%15 |

- Her türün **kendi seviyesi** vardır (1–10; her seviye +%12 güç). Seviye sınırı **Kışla** seviyesidir;
  kışla ayrıca bazı birliklerin ön koşuludur.
- Ordu durumları: **yolda → hedefte (saldırı emri bekliyor) → konuşlu** (madencilik) / **dönüyor**.
  Saldırı emri ancak oyuncu o an çevrimiçiyken verilir (`savas` olayı) — çevrimdışıyken ele geçirme olmaz.

### 👑 Galaktik Merkez
- Galaksinin ortasında; nötr muhafız gücü **3.000**.
- **Yalnız yılın son 2 oyun gününde** (hücum penceresi) saldırılabilir; yılın kalan 22 günü korumalıdır.
- Ele geçiren: tüm kaynak üretimi +%25, saldırı +%15, savunma +%15, hız +%10 ve “Galaktik Hükümdar”
  unvanı. Fetih sonrası 7 gün koruma.

### 💰 Baskın ve haraç
- Başka oyuncunun **gezegenine** ordu yollayıp savaşı kazanırsan: kaynak ve kredisinin **%20'si**
  ganimet (Komando varsa %30) + gezegen **1 oyun günü haraca** bağlanır: ürettiğinin %20'si sana akar.
- Haracı bağlı gezegene aynı gün tekrar saldırılamaz. Müttefiklere saldırı yasaktır.

### 🕒 Zaman
- **1 oyun günü = 10 dakika**, **1 oyun yılı = 24 gün (4 saat)**.
- Yeni fetih koruması 7 gün (70 dk), haraç 1 gün (10 dk), hücum penceresi yılın son 2 günü (20 dk / 4 sa).
- **Çevrimdışıyken** bina üretimi, sahip olunan yıldız geliri ve konuşlu orduların madenciliği
  işlemeye devam eder; ele geçirme/savaş yalnız çevrimiçiyken olur. Hesap, asker sayıları ve
  seviyeler aynı cihazda kalıcıdır — çevrimdışı ilerleme çevrimiçi oyunda aynen geçerlidir.

### 🏆 Sıralamalar
Askerî güç, servet ve yıldız sayısı sıralamaları; ittifaklar; galaksi akışı (fetih, savaş, ticaret…).

---

## Bağlanma — 3 yol

| Yol | Nasıl |
|---|---|
| **Aynı Wi‑Fi** | Bir şey yapma — UDP ilanıyla otomatik keşif, TCP mesh |
| **Farklı ağlar (internet)** | **Tor** (gömülü, uygulama açılınca başlar). “Ağ” sekmesindeki **`VT2.…` davet kodunu** paylaş — kod `.onion` adresini taşır. Kimse sunucu değildir; bağlantı Tor üzerinden uçtan uca kurulur. |
| **İnternetsiz** | Ağ → Wi‑Fi Direct → “Cihazları tara” → cihazı seç → “Bağlan” |

- **UPnP kaldırıldı** (çalışmıyordu); dış ağ için tek yol Tor'dur. Tor hazır değilken davet kodu geçici
  olarak `VT1.…` (yerel IP) olur; onion adresi gelince `VT2.…`'ye döner.
- Bağlanan her eş diğer adresleri paylaşır (PEX) → C, A'ya bağlanınca B'yi de bulur (tam mesh).
- Davet kodu farklı galaksiyi de değiştirir; aynı galaksi adındakiler birbirini bulur.

---

## Oyun döngüsü (sayılar)

- Başlangıç: **3.000 ₡** + 500/500/500/300/200 kaynak, 8 yapı sv.1, **12 Lejyoner** garnizon.
- Üretim: **24 × seviye** kaynak/dk; kredi geliri: 3 + tüm bina seviyeleri (₡/dk).
- Depo: her kaynak için **600 + 300 × seviye**; **Kışla** asker üretimi/seviyesi; **Kale** savunma.
- Yükseltme (seviye `s`): `200·s^1.4` ₡ + `120·s` ana + `60·s` yan kaynak, en fazla 25.
- Asker üretimi: `Kredi[tür]` ₡ + `Malzeme[tür]` kaynak (birim başına); seviye yükseltme: `Kredi[tür]·s`
  + `Malzeme[tür]·s`.
- Yıldız geliri: sahip olunan her yıldız için `zenginlik × 2,5` kaynak/dk + `zenginlik × 1,5` ₡/dk.
- Madencilik: konuşlu ordu `Σ adet·MadenGücü·seviyeÇarpanı × zenginlik` kaynak/dk çıkarır ama
  kaynak **yıldızda birikir**: döngü süresi zenginliğe göre **5 / 10 / 20 saat** (gerçek saat).
  Döngü dolunca stok **teslim**e geçer (depoda yer oldukça gezegene akar) ve ordu **kendiliğinden
  eve döner**. Sayaç gerçek zamana bağlıdır: uygulama kapalıyken de işler.
- Yol: `süre = (mesafe / hız) × 0,75 oyun günü` (en az 4 sn). Mesafe galaktik haritadaki 3B uzaklık.

---

## Güvenlik / şifreleme

### APK içindeki arayüz verisi şifreli
Arayüz (HTML + CSS + JS + three.js) APK'ya ham girmez; tek gövdeye birleşir, gzip'lenir,
**AES-256-GCM** ile `assets/vt.dat` olarak paketlenir:

```
vt.dat = "VTUI1" | tuz(16) | nonce(12) | AES-256-GCM(gzip(html)), AAD="VTUI1"
anahtar = SHA-256( hex(tuz) + "|" + APK imza sertifikası SHA-256 + "|" + tohum + "|VT-UI-V1" )
```

- **Çözme anahtarı (tohum) bu depoda açık:** `anahtar/ui-tohum.txt` + `anahtar/imza-sha256.txt`.
  İstendiği gibi yayımlandı; **tek başına yeterli değildir** — anahtar APK'nın imza sertifikasıyla
  türetilir, imza değişirse `Vault` çözmeyi reddeder.
- Çözmek için hazır araç: `java anahtar/Coz.java vt.dat` (APK'dan `unzip -p … assets/vt.dat > vt.dat`).
- Ayrıntı ve dürüst sınır: [`anahtar/okuma.md`](anahtar/okuma.md). (Statik analizi engeller; cihaz
  üzerinde bellek dökümü yapan kararlı birine karşı mutlak koruma değildir.)

### Güncelleme — uygulama içinden, zorunlu
- `update.json` **ECDSA P-256** ile imzalı; üç adres denenir, imza doğrulanır. `kod` büyükse
  **kapatılamaz** “Yeni sürüm gerekli” ekranı açılır.
- **“İndir ve kur”**: APK **uygulamanın içinden** indirilir (tarayıcı açılmaz), **SHA-256** doğrulanır,
  kurulum ekranı açılır (izin yoksa “bilinmeyen uygulamaları yükle” ayarına yönlendirir).
- **Kurulum bitince indirilen APK silinir** (`ACTION_MY_PACKAGE_REPLACED` + açılışta kontrol) —
  gereksiz yer kaplamaz.
- `update.json` özel anahtarı depoda yoktur (yayıncı sırrı).

---

## Depo düzeni

```
app/
  assets/ui/            index.html, stil.css, uygulama.js, three.min.js  (APK'ya şifreli girer)
  assets/lisans-tor.txt
  src/main/jniLibs/     libtor.so (arm64-v8a, armeabi-v7a — Guardian Project derlemesi)
  src/dev/obrix/voidtraders/
      MainActivity.java  WebView kabuğu (yatay), Tor, güncelleme indirme/kurulum, Wi‑Fi Direct
      Kopru.java         JS ↔ Java köprüsü (VT.*)
      Dugum.java         düğüm: kimlik, defter, pazar, ağ, durum JSON'u
      Defter.java        olay defteri + tüm oyun kuralları (savaş, fetih, haraç, madencilik)
      Kurallar.java      sabitler (1 gün = 10 dk, 7 gün koruma, haraç %20, …)
      Asker.java         birlik türleri, özel güçler, maliyetler
      Galaksi.java       deterministik galaksi (40 yıldız), konum/mesafe, hücum penceresi
      Ordu.java          ordu grubu durumu
      Gezegen.java       oyuncu gezegeni durumu
      Ag.java / Socks.java / TorAg.java   TCP mesh + Tor (SOCKS5 + .onion hidden service)
      Upnp.java          (artık kullanılmıyor)
      WifiDirect.java    Wi‑Fi Direct eşleşme
      Vault.java         şifreli arayüzü imzaya bağlı çözme
      Guncelleme.java / ApkProvider.java / YenilendiAl.java   uygulama içi güncelleme + temizlik
      Pazar.java / Olay.java / Kasa.java / Kripto.java / Kimlik.java / Miktar.java / Json.java
tools/
  TestCekirdek.java     101 kontrol: ekonomi, ordu, yol, savaş, koruma, haraç, merkez, galaksi
  TestAg.java           3–4 düğüm gerçek TCP ağı (32 kontrol)
  ui_test.js            arayüz duman testi (66 kontrol, mini DOM)
  TestVault.java / TestGuncelleme.java
  build_ui.py (three.js + uygulama.js gömme) · gizli_uret.py · VaultYaz.java · guncelleme_imzala.py
anahtar/                coz.java (çözücü), ui-tohum.txt, imza-sha256.txt, guncelleme açık anahtarı, okuma.md
docs/                   MIMARI.md, GUNCELLEME.md, SURUM-NOTLARI-2.0.0.md
update.json             imzalı güncelleme bildirimi
build.sh                aapt2 + javac + R8 + zipalign + apksigner (+ libtor.so paketleme)
```

## Derleme

```sh
./build.sh          # → /home/agora/VoidTraders-<sürüm>.apk
sh tools/testleri_calistir.sh
```

Gereksinimler: JDK 17+, Android SDK platformu (android-34), `aapt2`, `zipalign`, `apksigner`,
`r8.jar`, Python 3, Node.js (arayüz testi). Gradle yoktur. `keys/` ve `Gizli.java` depoda yoktur
(imza anahtarı yedeği ayrı gizli kayıtta).

## Testler

| Test | Kapsam | Sonuç |
|---|---|---|
| `TestCekirdek` | imza, galaksi üretimi, hücum penceresi, ekonomi, binalar, asker üretimi/seviyesi, yol süresi, savaş, fetih koruması, madencilik, haraç, ittifak/ticaret, kalıcılık | 101/101 |
| `TestAg` | 3–4 düğüm gerçek TCP: senkron, teklif→sözleşme, ittifak, sohbet, PEX, davet kodu, kopma | 32/32 |
| `ui_test.js` | kurulum, 7 sekme, 3B öncesi arayüz mantığı: galaksi/merkez, yıldız seçimi, ordu gönderme/kaplama, asker üretimi, pazar, sıralama, ağ/Tor, sohbet, güncelleme kaplaması | 66/66 |
| `TestVault` | vt.dat çözme, yanlış imzayla ret | 2/2 |
| `TestGuncelleme` | update.json imza doğrulama, anahtar eşleşmesi, bozuk imza reddi | 3/3 |

## Bilinen sınırlar

- **Cihazda fiziksel oyun testi bu ortamda yapılamadı** (APK derlendi; JVM/ağ/arayüz testleri geçti).
  WebGL 3B sahne, Tor ve Wi‑Fi Direct gerçek telefonlarda ilk kez denenecek.
- Tor gecikmesi gerçek zamanlı değil, sıra tabanlı/saniyeler mertebesinde oyuna uygundur; Tor'un
  ilk bağlantısı 10–40 sn sürebilir.
- Wi‑Fi Direct eşleşmesini Android sistem ekranı yönetir; bazı üreticiler kısıtlayabilir.
- `libtor.so` ikilisi APK'yı ~6,5 MB'ye çıkarır.

## Lisans

[MIT](LICENSE). Gömülü Tor (BSD-3-Clause) lisansı: `app/assets/lisans-tor.txt`.
