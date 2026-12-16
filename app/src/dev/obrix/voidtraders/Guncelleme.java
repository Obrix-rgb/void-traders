package dev.obrix.voidtraders;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.util.Map;

/**
 * Güncelleme: GitHub'daki imzalı update.json denetlenir (gömülü ECDSA açık anahtar).
 * Yeni sürüm varsa uygulama kilitlenir; APK UYGULAMA İÇİNDEN indirilir (tarayıcı yok),
 * SHA-256 doğrulanır, kurulum ekranı açılır. Kurulum tamamlanınca (yeni sürüm ilk açılışta)
 * indirilen APK silinir. İzin yoksa "bilinmeyen uygulamaları yükle" ayarı açılır.
 */
public final class Guncelleme {
    public static final String ACIK_ANAHTAR_B64 =
            "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE0jpLOSifUdQ9juG7uZOmva2C+pIy"
                    + "QAWsbiRw5kC2lwlMKATvBAvL12v8i7s+EwHg9U9xnS0BgUTHQvcgIzSXOQ==";

    public static final String KAYNAKLAR[] = {
            "https://raw.githubusercontent.com/Obrix-rgb/void-traders/main/update.json",
            "https://github.com/Obrix-rgb/void-traders/releases/latest/download/update.json",
            "https://cdn.jsdelivr.net/gh/Obrix-rgb/void-traders@main/update.json"
    };

    public static final String SAGLAYICI = "dev.obrix.voidtraders.apk";

    public interface Ilerleme {
        void durum(String json);
    }

    private Guncelleme() {
    }

    // ---------------------------------------------------------------- imza
    public static String imzaMetni(Map<String, Object> m) {
        String notlar = Json.al(m, "notlar", "");
        return "VT-UPDATE-V1\n"
                + Json.sayi(m.get("kod"), 0) + "\n"
                + Json.al(m, "ad", "") + "\n"
                + Json.al(m, "url", "") + "\n"
                + Json.al(m, "sha256", "") + "\n"
                + (Json.alBool(m, "zorunlu", true) ? "true" : "false") + "\n"
                + Json.al(m, "yayin", "") + "\n"
                + Kripto.sha256Hex(notlar);
    }

    public static boolean dogrula(Map<String, Object> m) {
        try {
            if (m == null || Json.sayi(m.get("kod"), 0) <= 0) return false;
            String url = Json.al(m, "url", "");
            if (!url.startsWith("https://github.com/")) return false;
            PublicKey k = Kripto.acikAnahtar(ACIK_ANAHTAR_B64);
            if (k == null) return false;
            return Kripto.dogrula(k, imzaMetni(m), Json.al(m, "imza", ""));
        } catch (Exception e) {
            return false;
        }
    }

    /** Ağdan denetler (arka plan iş parçacığı). Yeni sürüm yoksa null. */
    public static Map<String, Object> kontrol(Context c, int mevcutKod) {
        for (String u : KAYNAKLAR) {
            try {
                String s = httpGet(u);
                if (s == null) continue;
                Map<String, Object> m = Json.nesneOku(s);
                if (!dogrula(m)) continue;
                if (Json.sayi(m.get("kod"), 0) > mevcutKod) {
                    new Kasa(c).guncellemeYaz(Json.yaz(m));
                    return m;
                }
                new Kasa(c).guncellemeYaz("");
                return null;
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    /** Kayıtlı (son bilinen) güncelleme — çevrimdışıyken de kaplamayı açabilmek için. */
    public static Map<String, Object> kayitli(Context c, int mevcutKod) {
        try {
            String s = new Kasa(c).guncellemeOku();
            if (s == null || s.isEmpty()) return null;
            Map<String, Object> m = Json.nesneOku(s);
            if (!dogrula(m)) return null;
            if (Json.sayi(m.get("kod"), 0) > mevcutKod) return m;
        } catch (Exception ignored) {
        }
        return null;
    }

    private static String httpGet(String url) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(7000);
            c.setReadTimeout(7000);
            c.setRequestMethod("GET");
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("Accept", "application/json");
            c.setRequestProperty("Cache-Control", "no-cache");
            int kod = c.getResponseCode();
            if (kod != 200) return null;
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int r;
            while ((r = in.read(buf)) > 0) {
                bo.write(buf, 0, r);
                if (bo.size() > 65536) return null;
            }
            in.close();
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    // ---------------------------------------------------------------- indirme
    public static File dizin(Context c) {
        File d = new File(c.getFilesDir(), "guncelleme");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static String guvenliAd(String ad) {
        String s = ad == null ? "" : ad.replaceAll("[^A-Za-z0-9._-]", "");
        if (s.isEmpty()) s = "guncelleme.apk";
        return s;
    }

    public static File apkDosyasi(Context c, String ad) {
        return new File(dizin(c), guvenliAd(ad));
    }

    /** Dosya adı şu kalıpta: VoidTraders-<sürüm>.apk */
    public static String dosyaAdi(Map<String, Object> m) {
        String ad = Json.al(m, "ad", "");
        return "VoidTraders-" + guvenliAd(ad) + ".apk";
    }

    /** Uygulama içinden APK indirir, SHA-256 doğrular. Hata metni ya da null döner. */
    public static String indir(Context c, Map<String, Object> m, Ilerleme cb) {
        HttpURLConnection h = null;
        try {
            String url = Json.al(m, "url", "");
            String sha = Json.al(m, "sha256", "").toLowerCase();
            if (!url.startsWith("https://github.com/")) return "Geçersiz indirme adresi";
            String ad = dosyaAdi(m);
            File hedef = apkDosyasi(c, ad);
            File gecici = new File(dizin(c), "indiriliyor.tmp");
            if (gecici.exists()) gecici.delete();
            h = (HttpURLConnection) new URL(url).openConnection();
            h.setInstanceFollowRedirects(true);
            h.setConnectTimeout(15000);
            h.setReadTimeout(30000);
            h.setRequestProperty("User-Agent", "VoidTraders");
            int kod = h.getResponseCode();
            if (kod != 200) return "İndirme başarısız: HTTP " + kod;
            long toplam = h.getContentLengthLong();
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            long yazilan = 0;
            long sonBildirim = 0;
            try (InputStream in = h.getInputStream(); FileOutputStream out = new FileOutputStream(gecici)) {
                byte[] b = new byte[64 * 1024];
                int r;
                while ((r = in.read(b)) > 0) {
                    out.write(b, 0, r);
                    md.update(b, 0, r);
                    yazilan += r;
                    long simdi = System.currentTimeMillis();
                    if (cb != null && simdi - sonBildirim > 300) {
                        sonBildirim = simdi;
                        cb.durum("{\"asama\":\"indiriliyor\",\"yuzde\":" + (toplam > 0 ? (yazilan * 100 / toplam) : -1) + "}");
                    }
                }
            }
            if (yazilan < 50000) {
                gecici.delete();
                return "İnen dosya çok küçük";
            }
            StringBuilder hex = new StringBuilder();
            for (byte x : md.digest()) hex.append(String.format("%02x", x));
            if (!sha.isEmpty() && !sha.equals(hex.toString())) {
                gecici.delete();
                return "SHA-256 uyuşmuyor — dosya bozuk ya da sahte";
            }
            if (hedef.exists()) hedef.delete();
            if (!gecici.renameTo(hedef)) {
                // yeniden adlandırma olmadıysa kopyala
                try (InputStream in = new java.io.FileInputStream(gecici); FileOutputStream out = new FileOutputStream(hedef)) {
                    byte[] b = new byte[65536];
                    int r;
                    while ((r = in.read(b)) > 0) out.write(b, 0, r);
                }
                gecici.delete();
            }
            new Kasa(c).ayarYaz("indirilen_ad", ad);
            new Kasa(c).ayarYaz("indirilen_kod", String.valueOf(Json.sayi(m.get("kod"), 0)));
            return null;
        } catch (Exception e) {
            return "İndirme hatası: " + e.getMessage();
        } finally {
            if (h != null) h.disconnect();
        }
    }

    /** İndirilmiş APK'dan kurulum ekranını açar (uygulama içi kurulum izni yoksa ayarlara gider). */
    public static String kur(Context c) {
        try {
            String ad = new Kasa(c).ayar("indirilen_ad", "");
            File f = apkDosyasi(c, ad);
            if (!f.exists() || f.length() < 50000) return "İndirilmiş güncelleme yok";
            if (android.os.Build.VERSION.SDK_INT >= 26
                    && !c.getPackageManager().canRequestPackageInstalls()) {
                Intent ayar = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + c.getPackageName()));
                ayar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(ayar);
                return "İzin gerekiyor: 'Bilinmeyen uygulamaları yükle' iznini aç, sonra tekrar dene";
            }
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(Uri.parse("content://" + SAGLAYICI + "/" + f.getName()),
                    "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            c.startActivity(i);
            return null;
        } catch (Exception e) {
            return "Kurulum açılamadı: " + e.getMessage();
        }
    }

    /** İndirilen güncelleme dosyalarını siler (kurulum sonrası yer kaplamasın). */
    public static void temizle(Context c) {
        try {
            File d = new File(c.getFilesDir(), "guncelleme");
            File[] f = d.listFiles();
            if (f != null) for (File x : f) x.delete();
            d.delete();
            new Kasa(c).ayarYaz("indirilen_ad", "");
            new Kasa(c).ayarYaz("indirilen_kod", "0");
        } catch (Exception ignored) {
        }
    }

    /** Açılışta: indirilen sürüm kurulduysa (ya da artık eskiyse) dosyayı sil. */
    public static void acilistaTemizle(Context c, int mevcutKod) {
        try {
            String sk = new Kasa(c).ayar("indirilen_kod", "0");
            int indirilenKod = (int) Json.sayi(sk, 0);
            if (indirilenKod > 0 && mevcutKod >= indirilenKod) temizle(c);
        } catch (Exception ignored) {
        }
    }
}
