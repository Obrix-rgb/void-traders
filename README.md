# Void Traders

<img src="simge-onizleme.png" width="132" align="right" alt="Void Traders simgesi">

**Sunucusuz (P2P) galaktik ticaret oyunu — Android.** Hesap yok, merkezî sunucu yok: her oyuncu kendi
gezegenini yönetir, kaynak üretir, yapılar yükseltir, diğer gezegenlerle **çift imzalı** ticaret
sözleşmeleri yapar, ittifak kurar ve galaksi sohbetine katılır.

Oyuncu sınırı yoktur: herkes hem istemci hem sunucudur (mesh). Birbirine bağlı her eş, kendi
bağlantılarını ve bildiği adresleri paylaşır (gossip/PEX).

- Paket: `dev.obrix.voidtraders` · sürüm **1.0.0** (10000) · minSdk 26 / targetSdk 34
- APK: [Releases](https://github.com/Obrix-rgb/void-traders/releases) (~140 KB)
- Lisans: MIT

---

## Nasıl oynanır?

1. Uygulamayı aç → **gezegen adı + renk** seç → “Gezegenine in”.
2. **Aynı Wi‑Fi ağındaki 5–6 kişi:** bir şey yapmana gerek yok. Uygulamalar UDP yayınıyla birbirini
   bulur ve TCP ile mesh kurar (aynı galaksi adındakiler).
3. **Farklı ağlardaki oyuncular:** “Ağ” sekmesindeki **davet kodunu** (`VT1.…`) paylaş ya da
   arkadaşının kodunu “Bir arkadaşına bağlan” kutusuna yapıştır. Kod, IP + port + galaksi adını taşır.
   Router'ın UPnP destekliyorsa **“Dış ağa aç (UPnP)”** düğmesi dışarıdan bağlantı için port eşlemesi açar.
4. **Internet olmadan, iki telefon (Wi‑Fi Direct):** Ağ → “Cihazları tara” → cihazı seç → “Bağlan”.
   Grup sahibi olan telefon IP'sini kullanıma açar, diğerleri otomatik bağlanır.
5. Bağlanan herkesin **davet kodu / adresleri** PEX ile diğer eşlere de yayılır; C düğümü A'ya
   bağlanınca B'yi de bulur ve üçlü (N'li) mesh oluşur. Tek merkez yoktur; herhangi bir eş çökerse
   kalanlar oynamaya devam eder.

### Oyun döngüsü

| Kaynak | Taban değer (₡) | Üretim |
|---|---|---|
| Cevher | 2 | Maden |
| Buz | 3 | Buz Kapanı |
| Yakıt | 5 | Yakıt Arıtıcı |
| Plazma | 9 | Plazma Toplayıcı |
| Kristal | 16 | Kristal Lab. |

- Başlangıç: **3.000 ₡** + 500/500/500/300/200 kaynak; her yapı 1. seviye.
- Üretim: **24 × seviye** kaynak/dk; **kredi geliri**: 3 + tüm yapı seviyelerinin toplamı (₡/dk).
- Depo (6. yapı): her kaynak için **600 + 300 × seviye** kapasite. Depo dolarsa üretim durur.
- Yükseltme maliyeti (seviye `s`): `200·s^1.4` ₡ + `120·s` ana kaynak + `60·s` yan kaynak; en fazla
  seviye 25.
- Geç katılan oyuncuya **telafi**: ilk kurulumdan itibaren geçen süre için en fazla 30 dk ×
  (+150 ₡ ve +25 her kaynak / dk).
- **Pazar:** 5 kaynak + kredi için “verdiğin / istediğin” teklifi yayınla (10 dk ömür). Biri kabul
  edince taraflar aynı sözleşme metnini imzalar, kaynaklar **tek bir atomik olayla** el değiştirir.
  Aynı kaynağı iki kişiye vermek (çift harcama) defter kuralıyla engellenir: ikinci sözleşme
  uygulanmaz.
- **İttifak:** Galaksi sekmesinde bir gezegene “İttifak” öner; karşı taraf kabul ederse anlaşma
  deftere çift imzayla girer. Taraflardan biri bozabilir — bozulma da imzalı olaydır.

---

## Mimari (kısaca)

```
┌────────────── Android (Java) ──────────────┐      ┌──── WebView arayüz ────┐
│ MainActivity ── Kopru (@JavascriptInterface)│◄────►│ HTML+CSS+JS (şifreli) │
│   │                                          │      └───────────────────────┘
│   ├─ Dugum  (kimlik, defter, pazar, ağ)      │
│   │    ├─ Defter  → imzalı olay günlüğü      │
│   │    ├─ Pazar   → teklif / kabul / sohbet  │
│   │    ├─ Ag      → TCP mesh + UDP keşif     │
│   │    └─ Upnp    → port eşleme              │
│   ├─ WifiDirect   → internetsiz eşleşme      │
│   ├─ Vault        → arayüzü imzaya bağlı çöz │
│   └─ Guncelleme   → imzalı update.json       │
└──────────────────────────────────────────────┘
```

- **Kimlik:** cihazda üretilen ECDSA P-256 anahtar çifti; düğüm kimliği = açık anahtarın SHA-256'sının
  ilk 8 baytı (16 hex). İmza = `SHA256withECDSA`.
- **Defter (dağıtık olay günlüğü):** her olay imzalıdır (`kur`, `ad`, `yukselt` tek imzalı;
  `ticaret`, `pakt` **çift imzalı**; `pakt-boz` tek imzalı). Her eş olayları `(ts, id)` sırasına göre
  deterministik uygular → merkez olmadan tüm gezegenler aynı duruma gelir.
- **Taşıma:** TCP (ilk port 41888, boş port aranır) + uzunluk önekli sıkıştırılabilir JSON çerçeve.
  El sıkışma: `merhaba` (nonce imzalı), galaksi adı eşleşmesi, adres listesi. Senkron: `ozet` (olay
  id listesi) → eksik olanlar `evt` / `iste` ile aktarılır. Yeni olaylar `evt` ile yayılır, her eş
  yalnız daha önce görmediği mesajları bir kez işler (`gorulen` kümesi).
- **Keşif:** UDP 41890 yayınına `ilan` (galaksi, port) — aynı ağdakiler otomatik bağlanır.
- **PEX:** bağlanan her eş diğer eşlerin adreslerini paylaşır.
- **Bütünlük:** tüm mesajlar kanonik JSON (`Json.kanon`) üzerinden imzalanır; metin değişirse imza
  düşer. Pazar teklif/sohbet mesajları da (teklif, kabul, iptal, sohbet, pakt-teklif) imzalıdır.

Ayrıntılı protokol: [`docs/MIMARI.md`](docs/MIMARI.md)

---

## Güvenlik / şifreleme

### 1) APK içindeki arayüz verisi şifreli

Arayüz (HTML + CSS + JS) APK'ya ham dosya olarak girmez. Derleme sırasında tek bir gövdeye birleştirilir,
gzip'lenir ve **AES-256-GCM** ile şifrelenip `assets/vt.dat` olarak paketlenir:

```
vt.dat = "VTUI1" | tuz(16) | nonce(12) | AES-256-GCM(gzip(html))
anahtar = SHA-256( hex(tuz) + "|" + APK imza sertifikası SHA-256 + "|" + tohum + "|VT-UI-V1" )
AAD = "VTUI1"
```

- `tuz`, `nonce` her derlemede rastgele üretilir; aynı girdi iki farklı şifreli dosya verir.
- Anahtar bileşenleri: **APK imza sertifikasının SHA-256'sı** (uygulama içinde `Vault.java` çalışma
  anında `PackageManager` ile okur), koda XOR ile üç diziye bölünmüş olarak gömülen **tohum**
  (üretilmiş `Gizli.java`, R8 ile karartılır) ve derleme tuzu.
- **İmza değişirse** (APK yeniden paketlenip başka anahtarla imzalanırsa) `Vault` çözmeyi reddeder,
  uygulama “Void Traders açılamadı” ekranını gösterir.
- **Açık anahtar / tohum deposu:** `anahtar/ui-tohum.txt` ve `anahtar/imza-sha256.txt` — senin
  isteğinle depoda açık duruyor; tek başına bir işe yaramaz çünkü anahtar APK imzasıyla türetilir.
- **Dürüst sınır:** Cihazda çalışan her şifreli veri, kararlı bir tersine mühendisin cihaz üzerinde
  (Frida/root bellek dökümü) çözebileceği bir sınırdır. Buradaki koruma; `strings`, `apktool`,
  `jadx` gibi **statik** analizle arayüzün okunmasını/çalınmasını engeller, kopya APK'yı işlevsiz
  bırakır. “Mutlak çözülemez” iddiası değildir.

### 2) Güncellemeler imzalı (yönlendirmeli, zorunlu)

- `update.json` depoda durur; **ECDSA P-256** özel anahtarıyla imzalanır. Doğrulama anahtarı hem
  depoda (`anahtar/guncelleme-acik-anahtar.txt`) hem uygulamada gömülüdür (`Guncelleme.ACIK_ANAHTAR_B64`).
- Uygulama açılışta `main/update.json` → `releases/latest/download/update.json` → jsDelivr sırasıyla
  dener, imzayı doğrular; `kod` (versionCode) mevcut sürümden büyükse **zorunlu güncelleme kaplaması**
  açılır: kapatma düğmesi yoktur, geri tuşu kaplamayı kapatmaz, eski sürümle oyuna girilemez.
- Tek düğme **“GitHub'dan indir”**: `ACTION_VIEW` ile tarayıcıyı açar — APK GitHub Release adresinden
  tarayıcıyla indirilir, uygulama içi kurulum yapılmaz (Play Protect engeli yok, `REQUEST_INSTALL_PACKAGES`
  izni de yok).
- `update.json` alanları: `kod`, `ad`, `url` (https://github.com/…), `sha256`, `zorunlu`, `yayin`,
  `notlar`, `imza`. İmza metni ayrıntısı: [`docs/GUNCELLEME.md`](docs/GUNCELLEME.md).

> **Özel anahtar (guncelleme-ozel.pem) depoda/tarayıcıda DEĞİLDİR.** Yayıncı olarak sende kalır; yoksa
> herkes sahte “zorunlu güncelleme” imzalayabilirdi.

---

## Depo düzeni

```
app/                       Android uygulaması
  AndroidManifest.xml
  res/                     simgeler, tema
  assets/ui/               ham arayüz (index.html, stil.css, uygulama.js) — APK'ya şifrelenip girer
  src/dev/obrix/voidtraders/
      MainActivity.java    WebView kabuğu, izinler, UPnP/Wi-Fi Direct bağlama
      Kopru.java           JS ↔ Java köprüsü (VT.*)
      Dugum.java           düğüm mantığı: kimlik, defter, pazar, ağ
      Defter.java          dağıtık olay defteri ve durum makinesi
      Olay.java            imzalı olay zarfı (tek / çift imza)
      Pazar.java           teklif, kabul, sohbet mesajları (imzalı)
      Ag.java              TCP mesh, çerçeveleme, UDP keşif, PEX
      Upnp.java            UPnP IGD port eşleme (SSDP + SOAP)
      WifiDirect.java      Wi-Fi Direct eşleşme
      Vault.java           şifreli arayüzü çözme
      Guncelleme.java      imzalı update.json doğrulama
      Kasa.java            kalıcılık (SharedPreferences + defter.json)
      Kripto.java / Kimlik.java / Kurallar.java / Miktar.java / Gezegen.java / Json.java
tools/
  TestCekirdek.java        defter/ekonomi/imza testleri (JVM)
  TestAg.java              üç düğümlü gerçek TCP ağ testi (JVM)
  TestVault.java           vt.dat çözme + yanlış imza reddi (JVM)
  ui_test.js               arayüz duman testi (mini DOM, node)
  simge.py                 uygulama simgesi (PIL)
  gizli_uret.py            Gizli.java üretir (tohum + imza özeti, karartılmış diziler)
  build_ui.py              index.html+stil.css+uygulama.js → tek HTML
  VaultYaz.java            vt.dat şifreleme aracı
  guncelleme_imzala.py     update.json imzalama
anahtar/                   (isteğinle açık) ui-tohum.txt, imza-sha256.txt, guncelleme açık anahtarı
docs/                      MIMARI.md, GUNCELLEME.md, SURUM-NOTLARI-1.0.0.md
update.json                imzalı güncelleme bildirimi
build.sh                   aapt2 + javac + R8 + zipalign + apksigner
```

## Derleme

Gereksinimler: JDK 17+, Android SDK platformu (`android-34`), `aapt2`, `zipalign`, `apksigner`,
`r8.jar` (AGP'den), Python 3. Gradle yoktur.

```sh
# ilk kez: imza keystore'u (depoda YOK)
keytool -genkeypair -keystore keys/voidtraders.jks -storepass voidtraders2026 \
  -keypass voidtraders2026 -alias voidtraders -keyalg RSA -keysize 2048 -validity 10950 \
  -dname "CN=VoidTraders, OU=VoidTraders, O=Obrix, L=Adana, C=TR"
openssl pkey -in keys/guncelleme-ozel.pem -pubout -out keys/guncelleme-acik.pem
keytool -exportcert -alias voidtraders -keystore keys/voidtraders.jks -storepass voidtraders2026 \
  | sha256sum | cut -d' ' -f1 > keys/imza-sha256.txt

./build.sh                # → /home/agora/VoidTraders-1.0.0.apk
node tools/ui_test.js     # 94/94
```

`build.sh` sıradan işler: `Gizli.java` üret → arayüzü birleştir+şifrele → aapt2 → javac → **R8**
(küçültme + karıştırma; `@JavascriptInterface` metotları korunur) → zipalign → apksigner.
APK'da `assets/vt.dat` dışında ham arayüz dosyası bulunmamalıdır (derleme kapısı).

## Testler

| Test | Kapsam | Sonuç |
|---|---|---|
| `TestCekirdek` | imza, kanonik JSON, defter, üretim, yükseltme, ticaret, çift harcama, ittifak, kalıcılık | 60/60 |
| `TestAg` | 3–4 düğüm gerçek TCP, senkron, teklif→kabul→sözleşme, ittifak, sohbet, PEX, davet kodu, kopma | 32/32 |
| `ui_test.js` | arayüz duman testi: kurulum, 5 sekme, teklif formu, kabul/iptal, ittifak, ağ, wifi, sohbet, ayarlar, zorunlu güncelleme kaplaması | 94/94 |
| `TestVault` | vt.dat çözme, yanlış imzayla red | 2/2 |
| `TestGuncelleme` | update.json imza doğrulama, gömülü açık anahtar eşleşmesi, bozuk imza reddi | 3/3 |

## Bilinen sınırlar

- Yapay zekâ/protokol sunucusuz; ama **farklı ağlar** için router'da UPnP açık olmalı ya da en az bir
  tarafın erişilebilir adresi bulunmalıdır. Symmetric NAT + UPnP kapalıysa doğrudan TCP bağlantısı
  kurulamaz (TURN/röle yoktur — sunucu olmadığı için). Wi‑Fi Direct ve aynı ağ her zaman çalışır.
- Wi‑Fi Direct eşleşmesini Android sistem ekranı yönetir; bazı üreticiler “Wi‑Fi Direct” iznini
  kısıtlayabilir.
- Cihazda fiziksel oyun testi bu ortamda yapılamadı (APK derlendi, JVM/ağ/arayüz testleri geçti).

## Lisans

[MIT](LICENSE) — istediğin gibi kullan, değiştir, dağıt.
