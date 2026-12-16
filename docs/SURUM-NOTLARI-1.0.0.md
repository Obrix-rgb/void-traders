# Void Traders 1.0.0 — sürüm notları (16 Aralık 2026)

İlk sürüm. Sunucusuz galaktik ticaret oyunu.

## Oyun
- Kendi gezegenin: ad, renk; 5 kaynak (Cevher, Buz, Yakıt, Plazma, Kristal) + kredi.
- 6 yapı (Maden, Buz Kapanı, Yakıt Arıtıcı, Plazma Toplayıcı, Kristal Lab., Depo) 25 seviyeye kadar
  yükseltilebilir; üretim/depo/kredi geliri seviyeye bağlı.
- Geç katılan oyuncuya 30 dakikaya kadar telafi.
- **Pazar:** imzalı teklifler (10 dk), kabul → iki taraflı imzalı atomik ticaret sözleşmesi,
  çift harcama koruması.
- **İttifaklar:** çift imzalı paktlar, taraflarca bozulabilir.
- Galaksi sohbeti (imzalı mesajlar), galaksi akışı (son olaylar), servet sıralaması.

## Ağ (sunucu yok)
- **Aynı Wi‑Fi:** UDP yayını ile otomatik keşif (5–6 kişi ve daha fazlası; oyuncu sınırı yok).
- **Farklı ağlar:** `VT1.…` davet kodu / `ip:port` ile doğrudan TCP; UPnP ile dışa port eşleme.
- **Wi‑Fi Direct:** internet olmadan iki telefon arasında doğrudan bağlantı.
- TCP mesh: gossip + PEX (eşler birbirini keşfeder), el sıkışma, otomatik geçmiş senkronu,
  keepalive/kopma tespiti. Port aralığı 41888–41897, keşif UDP 41890.
- Dağıtık defter: ECDSA P-256 imzalı olaylar, deterministik (ts, id) sırası; her eş aynı duruma ulaşır.

## Arayüz
- WebView tabanlı, tek dosya (gömülü HTML/CSS/JS), harici kaynak yok, internet gerekmez.
- Canvas ile çizilen prosedürel gezegen (bantlar, halka, ay, şehir ışıkları, ticaret gemisi), yıldız alanı.
- 5 sekme: Gezegen, Pazar, Galaksi, Ağ, Sohbet; kurulum ekranı; ayarlar; toast bildirimleri.
- Uygulama simgesi: halkalı turkuaz gezegen (PIL ile üretildi).

## Güvenlik
- Arayüz `assets/vt.dat` içinde **AES-256-GCM** ile şifreli; anahtar APK imza sertifikasının
  SHA-256'sı + gömülü (karartılmış) tohumdan türetilir. Yeniden imzalanan APK'da açılmaz.
- R8 ile küçültme/karıştırma; `@JavascriptInterface` metotları korunur.
- İmzalı `update.json`: yeni `kod` gelince kapatılamaz “Yeni sürüm gerekli” kaplaması; indirme
  GitHub'a (tarayıcıya) yönlendirilir. Uygulama içi kurulum izni yoktur.

## Testler
- `TestCekirdek` 60/60 (imza, defter, ekonomi, ticaret, çift harcama, ittifak, kalıcılık)
- `TestAg` 32/32 (3–4 düğüm gerçek TCP: senkron, teklif→kabul→sözleşme, ittifak, sohbet, PEX, davet kodu, kopma)
- `ui_test.js` 94/94 (mini DOM: kurulum, 5 sekme, formlar, kaplamalar, zorunlu güncelleme)
- `TestVault` 2/2 (vt.dat çözme; yanlış imzayla red)
- `TestGuncelleme` 3/3 (imza doğrulama, gömülü açık anahtar, bozuk imza reddi)

## Bilinenler
- Cihazda elle oyun testi bu ortamda yapılamadı (derleme + JVM/ağ/arayüz testleri geçti).
- Simetrik NAT + kapalı UPnP ağında doğrudan bağlantı kurulamaz (röle/TURN yok — sunucu yok).
