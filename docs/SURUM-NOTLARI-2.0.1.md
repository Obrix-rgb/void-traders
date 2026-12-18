# Void Traders 2.0.1 — sürüm notları (18 Aralık 2026)

## 🐞 Düzeltme: açılışta çökme (2.0.0)

2.0.0'da uygulama **açılır açılmaz kapanıyordu**:

```
RuntimeException: Unable to get provider dev.obrix.voidtraders.ApkProvider
Caused by: ClassNotFoundException: Didn't find class "dev.obrix.voidtraders.ApkProvider"
```

**Sebep:** `ApkProvider` ve `YenilendiAl` yalnızca `AndroidManifest.xml`'den çağrılır; Java kodunda
hiç geçmez. R8 (kod küçültme) bu sınıfları "kullanılmıyor" sanıp dex'ten tamamen sildi. Manifest'te
kayıtlı bir ContentProvider olmadığı için Android `Application.onCreate`'ten önce çöküyordu.

**Çözüm:**
- `build.sh` içindeki `r8.pro`'ya `-keep class …ApkProvider { *; }` ve `-keep class …YenilendiAl { *; }`
  kuralları eklendi.
- **Yeni derleme kapısı:** manifest'teki bütün `android:name=".Sınıf"` bileşenlerinin `classes.dex`
  içinde bulunduğu kontrol edilir; biri eksikse derleme durur (`!! R8 bileşeni silmiş: …`).
  Böylece bu sınıf hata bir daha yayınlanamaz.

## ⛏️ Yeni: maden stoğu + otomatik eve dönüş

Yıldıza gönderilen ordu artık kaynağı doğrudan gezegene yazmaz:

1. Ordu **yıldıza konuşlanır** ve maden çıkarır → kaynak **yıldızda birikir** (stok).
2. **Döngü süresi zenginliğe bağlıdır** (gerçek saat): zenginlik 1 → **5 saat**, 2 → **10 saat**,
   3 → **20 saat**.
3. Döngü dolunca stok **teslim**e geçer (yıldızda "teslim bekliyor" olarak görünür) ve depoda yer
   oldukça otomatik olarak gezegene akar.
4. Aynı anda ordu **kendiliğinden eve döner** (dönüş süresi uzaklığa bağlı) ve garnizona katılır.
   İsteğe bağlı: "Geri çağır" ile erken dönüş (o ana kadarki stok yine teslime geçer).

- **Sayaç gerçek zamana bağlıdır:** uygulama kapalıyken de işler. Uygulama bir gün sonra açıldığında
  `ilerlet(şimdi)` geçmiş aralığı hesaplar: ordu yalnızca kalış penceresi (`konuşlanma → konuşlanma+döngü`)
  boyunca maden çıkarmış sayılır, döngü tamamlanmışsa stok teslime geçer, ordu eve dönmüş olur.
- Arayüz: yıldız kartında "Maden stoğu … — teslime kalan süre", "Teslim bekliyor … (depoda yer açılınca
  eve gelir)", yıldız listesinde `stok N` / `teslim N` rozetleri, Ordu sekmesinde "eve dönüş" sayacı.
- Merkez'e konuşlanan ordular süresiz kalır (savunma); merkezde maden çıkmaz.

### Kural özeti (kod)
- `Kurallar.DONGU_SAAT = {5, 10, 20}`, `Kurallar.donguMs(zenginlik)`.
- `Ordu.konuslBitis` (yıldızdaki kalış bitişi), `Defter.yildizStok / yildizTeslim / yildizDonguBas`.
- `oturHepsi(ts)`: madencilik `[konuslTs, konuslBitis] ∩ (sonTs, ts]` kesişimi kadar stok dizisine eklenir;
  döngü dolunca stok teslime taşınır; teslim, depo boşluğu kadar gezegene aktarılır.
- `vadeleriIsle(ts)`: `konuslBitis` gelen yıldız ordusu `donuyor` yapar (`varisTs = ts + dönüş süresi`).
- `ordu-geri`: kalış penceresi `konuslBitis = ts` ile kesilir, stok teslime geçer.

## Testler

| Test | Sonuç |
|---|---|
| TestCekirdek (döngü, stok, teslim, otomatik dönüş, offline atlama dahil) | 115/115 |
| TestAg | 32/32 |
| ui_test.js (stok/teslim/sayaç arayüzü dahil) | 72/72 |
| TestVault | 2/2 |
| TestGuncelleme | 3/3 |

## Sürüm
- `versionCode` 20001, `versionName` 2.0.1, paket `dev.obrix.voidtraders`
- 2.0.0 kullanıcıları: uygulama açılmadığı için güncelleme ekranı görünmez → **APK'yı elle kur**
  (Release v2.0.1). Sonraki sürümlerde uygulama içi güncelleme çalışır.
