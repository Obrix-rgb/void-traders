# Void Traders — Mimari ve Protokol

## 1. Düğüm kavramı

Her uygulama bir **düğüm**dür: hem istemci hem sunucu. Sunucu yoktur. Düğüm = kimlik + defter + ağ + pazar.

```
Kimlik  : ECDSA P-256 anahtar çifti (cihazda bir kez üretilir, saklanır)
dugumId : hex( SHA-256( açık anahtar X.509 ) )[0:16]
İmza    : SHA256withECDSA (Java imzası DER, base64)
```

Kimlik ve profil `Kasa` (SharedPreferences) içinde; olay defteri `files/defter.json` içinde tutulur.

## 2. Olay modeli (dağıtık defter)

Tek imzalı zarf:

```json
{ "id": "16 hex", "t": "yukselt", "ts": 1765900000000,
  "n": "dugumId", "p": "açık anahtar (b64)", "b": { ... gövde ... }, "s": "imza (b64)" }
```

- İmza metni: `"VT1|EVENT|" + t + "|" + ts + "|" + n + "|" + p + "|" + Json.kanon(b)`
- `id` = `SHA-256(imza metni)[0:16]` (içerik adresi).

Çift imzalı zarf (`ticaret`, `pakt`):

```json
{ "id": "...", "t": "ticaret", "ts": 1765900000000,
  "n": "A", "p": "A açık anahtarı", "bp": "B açık anahtarı",
  "b": { "a": "A", "b": "B", "ts": ..., "verA": {...}, "verB": {...}, "teklif": "..." },
  "sa": "A imzası", "sb": "B imzası" }
```

- İmza metni: `"VT1|BILATERAL|" + Json.kanon(b)`
- Her iki taraf da aynı metni imzalar. Doğrulama iki imzayı, kimlikleri ve `id`'yi kontrol eder.
- Sözleşme iki tarafın imzası olmadan deftere giremez; biri imzalayıp gönderir (imza akışı), diğeri
  doğrulayıp ikinci imzayı ekler ve olayı yayınlar.

Olay türleri:

| t | gövde `b` | kural |
|---|---|---|
| `kur` | `{ad, renk}` | Aynı düğüm için ikinci kez uygulanmaz. Geç katılana telafi (max 30 dk). |
| `ad` | `{ad}` | Yalnız kendi gezegeni. |
| `yukselt` | `{b: 0..5}` | Bakiye + kapasite kontrolü; maliyetler düşülür; seviye +1 (max 25). |
| `ticaret` | `{a, b, ts, verA, verB, teklif}` | Çift imza, `ts` zarf `ts`'siyle aynı, bakiye/kapasite uygun, a≠b. |
| `pakt` | `{a, b, ad, renk, ts}` | Çift imza, ikisi arasında aktif pakt yok. |
| `pakt-boz` | `{p: paktId}` | Yalnız paktın tarafları; paktı "bozuk" işaretler. |

**Deterministik uygulama:** tüm olaylar `(ts, id)` sırasına dizilir, her eş aynı `Defter.hesapla()`
kodunu çalıştırır → durum her eşte aynı olur. Geçersiz/eski olaylar atlanır ama defterde kalır
(idempotent: aynı `id` ikinci kez eklenmez).

Üretim, `Gezegen.otur(ts)` ile olay zamanına kadar ilerletilir, sonra maliyet/aktarım uygulanır.
Böylece geçmişe dönük olaylar da (senkron sırasında) doğru sırayla işlenir.

**Çift harcama koruması:** Aynı kaynağı iki ayrı sözleşmeyle vermek isteyen oyuncunun iki sözleşmesi
de imza olarak geçerlidir; defter birincisini uygular, ikincisinde bakiye artık yetmediği için
reddeder.

## 3. Ağ katmanı (Ag.java)

### 3.1 Çerçeve

```
[ 4 bayt uzunluk (BE) | 1 bayt bayrak (bit0 = gzip) | gövde (UTF-8 JSON) ]
```

- 2 KB'tan büyük gövde gzip'lenir. Üst sınır: 6 MB sıkıştırılmış, 12 MB açık.

### 3.2 El sıkışma

Her bağlantının ilk mesajı `merhaba`:

```json
{ "t": "merhaba", "v": 1, "n": dugumId, "p": pubB64, "ad": "Aurelia", "g": "Nebula-1234",
  "port": 41888, "surum": "1.0.0", "nonce": "16 hex",
  "s": imza("VT1|HELLO|" + nonce + "|" + dugumId),
  "adresler": [ {"ip": "192.168.1.10", "port": 41888}, ... ] }
```

Kontrol: `v==1`, açık anahtar→dugumId eşleşmesi, kendi kimliği değil, **galaksi adı eşit**, nonce imzası.
İki taraf da merhaba gönderir (pasif taraf, kabulden sonra cevaben).

**Aynı eşe iki bağlantı olursa** (ikisi de birbirine bağlanmışsa) deterministik kural seçer:
`dugumId` küçük olan tarafın başlattığı bağlantı kazanır; diğeri kapatılır.

### 3.3 Senkron

Bağlantı kurulunca her iki taraf `ozet` yollar: `{ "t": "ozet", "idler": [olay id'leri] }`.

- Alıcı, kendinde olmayan id'ler için `iste` → diğer taraf `evt` (40'lık gruplar) ile gönderir.
- Kendinde olup karşıda olmayanı `evt` ile gönderir.
- Yeni olaylar geldikçe `evt` ile yayılır (gossip): her eş, aldığı yeni olayı kendi eşlerine iletir.
- Yeni eşe ayrıca pazar teklifleri, son 40 sohbet mesajı ve `adres` (PEX) listesi gönderilir.

`gorulen` kümesi her mesajı bir kez işlemeyi garantiler (teklif `t:<id>`, sohbet `s:<id>`, global
`evt` defterde zaten id ile tekrar engellenir).

### 3.4 PEX (eş değişimi)

```
{ "t": "adres", "l": [ {"n": dugumId, "ip": "...", "port": 41888}, ... ] }
```

Alıcı bilmediği adresleri `bilinenAdresler`e ekler ve bağlanmayı dener (`adresEkle`; 15 sn debounce,
bağlantı yoksa 3 sn'de bir yeniden dener).

### 3.5 UDP keşfi

- Soket: UDP **41890** (SO_REUSEADDR), 2,5 sn'de bir `255.255.255.255` + tüm arayüz yayın adreslerine:

```json
{ "t": "ilan", "v": 1, "n": dugumId, "ad": "Aurelia", "g": "Nebula-1234", "port": 41888 }
```

- Aynı galaksi ve farklı kimlik ise gönderenin IP'siyle `port`a bağlanılır.

### 3.6 TCP portu

İlk 10 boş port taranır: **41888…41897**; ilk boş olan dinlenir. Port, davet kodunda taşınır.

### 3.7 Canlılık

- 8 sn'de bir `{ "t": "canli" }` (keepalive); 45 sn sessizlik → bağlantı kapatılır, eş listeden düşer.
- Soket `TCP_NODELAY`.

### 3.8 Davet kodu

```
VT1. + base64url( json { "ip": "88.10.20.30", "port": 41888, "g": "Nebula-1234", "n": "abc123" } )
```

`baglan(hedef)` girdisi davet kodu (`VT1.…`) ya da `ip:port` olabilir. Davet kodundaki galaksi adı
farklıysa oyuncunun galaksisi o ada çevrilir (mevcut bağlantılar kapanır), sonra bağlanılır.
Davet kodundaki IP **dış adres** (UPnP ile öğrenilen) varsa dışarıdaki arkadaş kullanır; yoksa yerel IP
yazılır (aynı ağ için).

### 3.9 UPnP (Upnp.java)

SSDP `M-SEARCH` → IGD `LOCATION` → servis (`WANIPConnection`/`WANPPPConnection`) → `AddPortMapping`
(TCP, port, `NewLeaseDuration=0`) → `GetExternalIPAddress` → `dugum.disAdresAyarla(disIp, port)`.
Davet kodu artık dış adresi taşır. Router UPnP'yi desteklemiyorsa yerel IP ile devam edilir.

### 3.10 Wi‑Fi Direct (WifiDirect.java)

`WifiP2pManager` ile: `discoverPeers` → cihaz listesi (ad + MAC) → `connect`. Bağlantı kurulunca
`requestConnectionInfo` → **grup sahibinin IP'si** alınır; istemci tarafı bu IP'ye 41888–41897
portlarına otomatik bağlanmayı dener (`Dugum.wifiDogrudan(ip)`). Grup sahibi de aynı ağı dinler.
İnternet gerekmez; iki telefon arasında doğrudan Wi‑Fi bağlantısı kurulur.

## 4. Pazar (Pazar.java) — defter dışı imzalı mesajlar

| t | İmza metni | Notlar |
|---|---|---|
| `teklif` | `VT1|OFFER|kanon(gövde)` | `{id, ts, n, ad, ver, al, bitis}`, 10 dk geçerli |
| `kabul` | `VT1|ACCEPT|kanon(gövde)` | `{id, oid, n, ts}`: tıklaman "kabul ediyorum" demek |
| `imza` | `sa = ECDSA_A( VT1|BILATERAL|kanon(b) )` | A → B: sözleşme gövdesi + A imzası |
| `iptal` | `VT1|CANCEL|kanon(gövde)` | Teklif sahibi iptal ederse yayılır |
| `sohbet` | `VT1|CHAT|kanon(gövde)` | `{id, ts, n, ad, m}` |
| `pakt-teklif` | `sa = ECDSA_A( VT1|BILATERAL|kanon(b) )` | İttifak önerisi (b gövdesi `pakt` ile aynı) |
| `ret` | — | `{to, k, sebep}`: hata/ret bildirimi (imzasız, iyiniyet) |

### Ticaret akışı

```
A: teklif yayınlar (ver/al)
B: teklifi görür → kabul eder → {t:"kabul", oid, n:B, ts, imza_B}
A: kabulü görür → ticaretHata(b) kontrol → b gövdesi + sa = imza_A → {t:"imza", from:A, to:B, b, sa}
B: imzayı görür → b, a/b yönü, sa doğru mu, ts tazeliği (±10 dk), ticaretHata(b) → sb = imza_B
   → Olay.cift("ticaret", ...) → defter.ekle → evt olarak yayınlar
Tümü: olayı (ts,id) sırasıyla uygular → kaynaklar herkeste aynı şekilde el değiştirir
```

Her iki taraf da aynı `ticaretHata` kontrollerini yapar; hata olursa `ret` gönderilir ve UI'da uyarı
toastı çıkar. Ticaret uygulanınca teklif pazarından düşer (kapanış `evt` alındığında da olur).

### İttifak akışı

```
A → B: pakt-teklif {b: {a:A, b:B, ad, renk, ts}, sa}
B: defter.paktHata(b) → kabul ederse sb=imza_B → Olay.cift("pakt", ...) → defter.ekle → yayın
B reddederse → "ret"
```

## 5. Arayüz (WebView)

- `MainActivity` → `WebView` → `Vault.ac()` ile çözülen tek HTML (şifreli `assets/vt.dat`).
- `WebView.addJavascriptInterface(kopru, "VT")` → JS `VT.durum()`, `VT.yukselt(b)`, `VT.teklifVer(...)`, ...
- Java → JS: `window.__vt.olay(tur, veri)` (`evaluateJavascript`), `tur`:
  `dunya` (tam durum JSON'u, ~150 ms debounce), `bilgi` (toast), `guncelleme`, `wifiDurum`, `wifiListe`.
- `window.__vt.geri()` Android geri tuşunu karşılar (kaplamaları kapatır, sekme değiştirir, yoksa `false`).
- Çizim: `gezegen-kanvas` (requestAnimationFrame; sekme değişince durur), arka plan yıldızları statik
  canvas, tüm ikonlar gömülü `<symbol>` SVG.
- Kalıcı olmayan form girdileri: teklif formu, sohbet girdisi vb. statik HTML'de durur; 3 sn'lik
  `dunya` güncellemeleri yalnız liste kaplarının `innerHTML`ini yeniler, girdilere dokunmaz.

## 6. Güncelleme

`Guncelleme.kontrol()` üç adresi sırayla dener (raw.githubusercontent, releases/latest, jsDelivr),
`Guncelleme.dogrula()` imzayı gömülü açık anahtarla doğrular, `kod > mevcutKod` ise manifesti
`Kasa`ya yazar ve UI'ya `guncelleme` olayı gönderir. UI tam ekran, kapatılamaz kaplama açar; düğme
`ACTION_VIEW` ile `url`'i tarayıcıda açar.

## 7. Dosya haritası (Java)

| Sınıf | Görev |
|---|---|
| `MainActivity` | WebView, `Vault.ac`, izinler, UPnP/güncelleme işleri, Wi‑Fi Direct köprüsü |
| `Kopru` | `@JavascriptInterface` metotları; `Dugum.Arayuz` uygulaması |
| `Dugum` | kimlik+profil, defter, pazar, ağ, mesaj işleme, durum JSON'u |
| `Defter` | olay doğrulama, sıralama, hesaplama, kalıcılık |
| `Olay` | tek/çift imzalı zarf üretimi ve doğrulaması |
| `Pazar` | teklif/kabul/iptal/sohbet/pakt-teklif doğrulaması ve listeleri |
| `Ag` | TCP sunucu/istemci, çerçeve, UDP keşif, PEX, keepalive |
| `Upnp` | SSDP + SOAP port eşleme |
| `WifiDirect` | Wi‑Fi Direct tarama/bağlanma |
| `Vault` | `vt.dat` çözme (imza bağlı anahtar) |
| `Guncelleme` | imzalı `update.json` denetimi, tarayıcıya yönlendirme |
| `Kasa` | SharedPreferences + defter dosyası |
| `Kripto`, `Kimlik` | ECDSA, SHA-256, hex/base64 |
| `Kurallar`, `Gezegen`, `Miktar` | ekonomi ve durum |
| `Json` | bağımlılıksız JSON oku/yaz + `kanon()` |
