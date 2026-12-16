# Void Traders — anahtar açıklaması

Bu klasör, uygulamanın bütünlük/şifreleme zincirinde kullanılan **açık** bileşenleri içerir.

| Dosya | Nedir | Kim görür |
|---|---|---|
| `ui-tohum.txt` | Arayüz şifreleme anahtarının tohumu (base64, 32 bayt) | Açık (bu depo). Tek başına yetmez. |
| `imza-sha256.txt` | APK'yı imzalayan sertifikanın SHA-256'sı | Açık. Sertifika APK'nın içinde de vardır. |
| `guncelleme-acik-anahtar.txt` | `update.json` imzalarını doğrulayan ECDSA P-256 **açık** anahtarı (PEM) | Açık; `Guncelleme.ACIK_ANAHTAR_B64` ile birebir aynıdır. |
| `Coz.java` | `assets/vt.dat` şifresini yukarıdaki değerlerle çözen hazır araç | Açık (bu depo). |

## Çözme (tek komut)

```sh
unzip -p VoidTraders-2.0.0.apk assets/vt.dat > vt.dat
java anahtar/Coz.java vt.dat anahtar/ui-tohum.txt anahtar/imza-sha256.txt vt.html
```

`vt.html` = arayüzün tamamı (HTML + CSS + JS + three.js). Anahtar **bu depoda açıktır** (istenen
buydu): tohum + imza özeti yukarıdaki iki dosyada. Yine de bir APK'yı değiştirip başka bir imzayla
imzalarsanız `imza-sha256.txt` o APK'yı anlatmaz; uygulamanın içindeki `Vault` da imzayı kontrol
ettiği için kopya APK açılmaz.

## Arayüz şifrelemesi nasıl türetiliyor?

```
anahtar = SHA-256( hex(tuz) + "|" + imza-sha256 + "|" + ui-tohum + "|VT-UI-V1" )
vt.dat  = "VTUI1" | tuz(16 rastgele) | nonce(12 rastgele) | AES-256-GCM(gzip(html), AAD="VTUI1")
```

- `tuz` ve `nonce` her `build.sh` çalıştırmasında rastgele üretilir → aynı kaynak iki kez derlenince
  `vt.dat` farklı olur (imza sertifikası aynı kaldıkça ikisi de çözülür).
- Uygulama içindeki `Gizli.java` bu tohumu ve imza özetini **XOR ile üç ayrı int dizisine bölünmüş**
  hâlde taşır (üretilmiş dosya, depoya konmaz). R8 sınıf/metot adlarını değiştirir.
- `Vault.ac()` önce `PackageManager`'dan **kurulu APK'nın imza sertifikasını** okur; `imza-sha256.txt`
  ile karşılaştırır. Uymazsa çözme yapılmaz (uygulama açılmaz). Yani APK'yı değiştirip başka
  anahtarla imzalamak yeterli değildir; imza da tutmazsa `vt.dat` çözülemez.

## Ne değildir?

Bu, cihaz üzerinde çalışan bir içerik korumasıdır: `strings`/`apktool`/`jadx` gibi statik analizle
arayüzü (HTML/CSS/JS) ve verileri ortaya çıkarmaz, APK'nın kopyalanıp değiştirilmesini işlevsiz bırakır.
Ancak **indirilebilen her istemci** kendi içeriğini çözebilmek zorundadır; root'lu cihazda bellek
dökümüyle uğraşan kararlı bir kişi içeriğe ulaşabilir. Buradaki iddia “matematiksel olarak imkânsız”
değil, “pratikte / statik analizde çözülemez”dir.

## Güncelleme imzası

`update.json` **ECDSA P-256 + SHA-256** özel anahtarıyla imzalanır; doğrulayan açık anahtar
`guncelleme-acik-anahtar.txt`'dedir. **Özel anahtar (`guncelleme-ozel.pem`) bu depoda yoktur**, yalnız
yayıncıda durur. Kaybedilirse yeni anahtar yalnız yeni bir uygulama paketiyle (yeni sürüm + yeni
imzayı gömülü taşıyan) dağıtılabilir.
