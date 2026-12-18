package dev.obrix.voidtraders;

import java.nio.charset.StandardCharsets;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Sunucusuz düğüm: kimlik + defter + ağ + pazar. Tüm oyun mantığı burada toplanır;
 * Android katmanı yalnız köprü, kalıcılık ve izinleri sağlar.
 */
public final class Dugum implements Ag.Dinleyici {
    public interface Arayuz {
        void durumDegisti();

        void bilgi(String seviye, String metin);

        void profilDegisti();
    }

    public static final class Profil {
        public boolean kurulu;
        public String ad = "";
        public String galaksi = "";
        public int renk;
        public String surum = "2.0.1";
        public int kod = 20001;
    }

    private final Kimlik kimlik;
    private final Profil profil;
    private final Defter defter;
    private final Pazar pazar = new Pazar();
    private volatile Arayuz arayuz;
    private Ag ag;
    private int port;
    private volatile String disAdres;
    private volatile String onion = "";
    private final LinkedHashMap<String, List<String>> bilinenAdresler = new LinkedHashMap<>();
    private final LinkedHashMap<String, Map<String, Object>> bekleyenKabul = new LinkedHashMap<>();
    private final LinkedHashMap<String, Map<String, Object>> imzaBekleyen = new LinkedHashMap<>();
    private final LinkedHashMap<String, Map<String, Object>> paktBekleyen = new LinkedHashMap<>();
    private final LinkedHashMap<String, Long> gorulen = new LinkedHashMap<>();
    private final ScheduledExecutorService zamanlayici = Executors.newSingleThreadScheduledExecutor();
    private volatile boolean calisiyor;

    public Dugum(Kimlik kimlik, Profil profil, Defter.Depo depo, Arayuz arayuz) {
        this.kimlik = kimlik;
        this.profil = profil;
        this.arayuz = arayuz;
        this.defter = new Defter(depo);
        this.defter.galaksiAta(profil.galaksi);
        this.defter.gozlemci(new Defter.Gozlemci() {
            @Override
            public void degisti() {
                Dugum.this.degisti();
            }
        });
    }

    public void arayuzAta(Arayuz a) {
        this.arayuz = a;
    }

    public Kimlik kimlik() {
        return kimlik;
    }

    public Profil profil() {
        return profil;
    }

    public Defter defter() {
        return defter;
    }

    public int port() {
        return port;
    }

    // ------------------------------------------------------------------ yaşam döngüsü
    public synchronized void baslat() {
        if (calisiyor) return;
        defter.galaksiAta(profil.galaksi);
        defter.yukle();
        defter.ilerlet(System.currentTimeMillis());
        if (profil.kurulu && defter.gezegen(kimlik.dugumId) == null) {
            kurOlayiEkle(System.currentTimeMillis());
        }
        if (port == 0) port = Ag.bosPort(Ag.ILK_PORT, Ag.PORT_ADEDI);
        if (port == 0) {
            if (arayuz != null) arayuz.bilgi("hata", "Boş TCP portu bulunamadı (41888-41897 dolu)");
            return;
        }
        ag = new Ag(kimlik.dugumId, port, this);
        ag.baslat();
        calisiyor = true;
        zamanlayici.scheduleAtFixedRate(new Runnable() {
            @Override
            public void run() {
                periyodik();
            }
        }, 3, 3, TimeUnit.SECONDS);
        degisti();
    }

    public synchronized void durdur() {
        calisiyor = false;
        if (ag != null) ag.durdur();
        zamanlayici.shutdownNow();
        defter.kaydet();
    }

    private void periyodik() {
        try {
            defter.ilerlet(System.currentTimeMillis());
            degisti();
            long simdi = System.currentTimeMillis();
            synchronized (bilinenAdresler) {
                for (Map.Entry<String, List<String>> e : bilinenAdresler.entrySet()) {
                    if (ag == null || ag.esBul(e.getKey()) != null) continue;
                    for (String a : e.getValue()) {
                        int i = a.lastIndexOf(':');
                        if (i > 0) ag.adresEkle(a.substring(0, i), (int) Json.sayi(a.substring(i + 1), 0));
                    }
                }
            }
            boolean t = bayatTemizle(bekleyenKabul, simdi, 90000);
            t |= bayatTemizle(imzaBekleyen, simdi, 90000);
            t |= bayatTemizle(paktBekleyen, simdi, 180000);
            if (t) degisti();
        } catch (Exception ignored) {
        }
    }

    private boolean bayatTemizle(LinkedHashMap<String, Map<String, Object>> m, long simdi, long omur) {
        boolean t = false;
        Iterator<Map.Entry<String, Map<String, Object>>> it = m.entrySet().iterator();
        while (it.hasNext()) {
            Map<String, Object> e = it.next().getValue();
            if (simdi - Json.sayi(e.get("yerelTs"), simdi) > omur) {
                it.remove();
                t = true;
            }
        }
        return t;
    }

    private void degisti() {
        if (arayuz != null) arayuz.durumDegisti();
    }

    // ------------------------------------------------------------------ yerel işlemler
    public synchronized String kur(String ad, int renk) {
        ad = Kurallar.kisalt(ad == null ? "" : ad, 22);
        if (ad.isEmpty()) return "Gezegen adı gerekli";
        profil.ad = ad;
        profil.renk = Math.max(0, Math.min(7, renk));
        profil.kurulu = true;
        if (profil.galaksi == null || profil.galaksi.isEmpty()) {
            profil.galaksi = "Nebula-" + (1000 + new Random().nextInt(9000));
        }
        defter.galaksiAta(profil.galaksi);
        if (arayuz != null) arayuz.profilDegisti();
        if (defter.gezegen(kimlik.dugumId) == null) kurOlayiEkle(System.currentTimeMillis());
        degisti();
        return null;
    }

    private void kurOlayiEkle(long ts) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("ad", profil.ad);
        b.put("renk", (long) profil.renk);
        Map<String, Object> ev = Olay.tek("kur", b, kimlik, ts);
        if ("ok".equals(defter.ekle(ev))) evtYayinla(ev);
    }

    public synchronized String adDegistir(String yeni) {
        yeni = Kurallar.kisalt(yeni == null ? "" : yeni, 22);
        if (yeni.isEmpty()) return "Ad boş olamaz";
        if (yeni.equals(profil.ad)) return null;
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("ad", yeni);
        Map<String, Object> ev = Olay.tek("ad", b, kimlik, System.currentTimeMillis());
        String r = defter.ekle(ev);
        if (!"ok".equals(r)) return "Ad değiştirilemedi";
        profil.ad = yeni;
        if (arayuz != null) arayuz.profilDegisti();
        evtYayinla(ev);
        return null;
    }

    public synchronized String galaksiDegistir(String g) {
        g = Kurallar.kisalt(g == null ? "" : g, 24);
        if (g.isEmpty()) return "Galaksi adı boş olamaz";
        if (g.equals(profil.galaksi)) return null;
        profil.galaksi = g;
        defter.galaksiAta(g);
        if (ag != null) ag.tumunuKapat();
        synchronized (bilinenAdresler) {
            bilinenAdresler.clear();
        }
        if (arayuz != null) arayuz.profilDegisti();
        degisti();
        return null;
    }

    // ------------------------------------------------------------------ ekonomi
    public synchronized String yukselt(int b) {
        if (b < 0 || b >= Kurallar.BINA_SAYISI) return "Geçersiz bina";
        defter.ilerlet(System.currentTimeMillis());
        Gezegen g = defter.gezegen(kimlik.dugumId);
        if (g == null) return "Önce gezegenini kur";
        int sv = g.bina[b];
        if (sv >= Kurallar.MAX_SEVIYE) return "En üst seviyeye ulaştı";
        if (g.kredi < Kurallar.krediMaliyet(sv)) return "Yetersiz kredi";
        int ai = Kurallar.ANA[b];
        int yi = Kurallar.YAN[b];
        if (g.kaynak[ai] < Kurallar.anaMaliyet(sv)) return "Yetersiz " + Kurallar.KAYNAK_AD[ai];
        if (g.kaynak[yi] < Kurallar.yanMaliyet(sv)) return "Yetersiz " + Kurallar.KAYNAK_AD[yi];
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("b", (long) b);
        Map<String, Object> ev = Olay.tek("yukselt", body, kimlik, System.currentTimeMillis());
        if (!"ok".equals(defter.ekle(ev))) return "Yükseltme uygulanamadı";
        evtYayinla(ev);
        return null;
    }

    public synchronized String askerUret(String tipAd, int adet) {
        int tip = Asker.tip(tipAd);
        if (tip < 0) return "Geçersiz asker türü";
        if (adet <= 0) return "Adet en az 1 olmalı";
        if (adet > 100000) adet = 100000;
        defter.ilerlet(System.currentTimeMillis());
        Gezegen g = defter.gezegen(kimlik.dugumId);
        if (g == null) return "Önce gezegenini kur";
        if (g.bina[Kurallar.Kisla] < Asker.KISLA_GEREK[tip]) {
            return "Kışla seviyesi " + Asker.KISLA_GEREK[tip] + " gerekli";
        }
        long kredi = Asker.uretimKredi(tip, adet);
        long[] r = Asker.uretimKaynak(tip, adet);
        if (g.kredi < kredi) return "Yetersiz kredi (" + kredi + " ₡ gerekli)";
        for (int i = 0; i < 5; i++) {
            if (g.kaynak[i] < r[i]) return "Yetersiz " + Kurallar.KAYNAK_AD[i];
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("tip", tipAd);
        body.put("adet", (long) adet);
        Map<String, Object> ev = Olay.tek("asker-uret", body, kimlik, System.currentTimeMillis());
        if (!"ok".equals(defter.ekle(ev))) return "Üretim uygulanamadı";
        evtYayinla(ev);
        return null;
    }

    public synchronized String askerYukselt(String tipAd) {
        int tip = Asker.tip(tipAd);
        if (tip < 0) return "Geçersiz asker türü";
        defter.ilerlet(System.currentTimeMillis());
        Gezegen g = defter.gezegen(kimlik.dugumId);
        if (g == null) return "Önce gezegenini kur";
        int sv = g.askerSv[tip];
        if (sv >= Asker.MAX_SV) return "En üst seviyeye ulaştı";
        if (sv >= g.bina[Kurallar.Kisla]) return "Kışla seviyesi " + (sv + 1) + " gerekli";
        long kredi = Asker.yukseltKredi(tip, sv);
        long[] r = Asker.yukseltKaynak(tip, sv);
        if (g.kredi < kredi) return "Yetersiz kredi";
        for (int i = 0; i < 5; i++) if (g.kaynak[i] < r[i]) return "Yetersiz " + Kurallar.KAYNAK_AD[i];
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("tip", tipAd);
        Map<String, Object> ev = Olay.tek("asker-yukselt", body, kimlik, System.currentTimeMillis());
        if (!"ok".equals(defter.ekle(ev))) return "Yükseltme uygulanamadı";
        evtYayinla(ev);
        return null;
    }

    public synchronized String orduYolla(String gorev, String hedef, String adetJson) {
        long[] adet = adetOku(adetJson);
        if (adet == null) return "Geçersiz birlik listesi";
        if (Asker.toplam(adet) <= 0) return "En az bir birlik seç";
        defter.ilerlet(System.currentTimeMillis());
        Gezegen g = defter.gezegen(kimlik.dugumId);
        if (g == null) return "Önce gezegenini kur";
        for (int i = 0; i < Asker.ID.length; i++) {
            if (adet[i] < 0) return "Geçersiz adet";
            if (adet[i] > g.asker[i]) return "Yeterli " + Asker.AD[i] + " yok";
        }
        long ts = System.currentTimeMillis();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", Kripto.rastgeleHex(6));
        body.put("gorev", gorev);
        int yi = -1;
        String oyuncu = "";
        if ("yildiz".equals(gorev)) {
            yi = (int) Json.sayi(hedef, -1);
            if (yi < 0 || yi >= Galaksi.YILDIZ_SAYISI) return "Geçersiz yıldız";
            if (defter.yildizKoruma(yi) > ts) return "Bu yıldız koruma altında — saldırılamaz";
        } else if ("merkez".equals(gorev)) {
            yi = -1;
        } else if ("gezegen".equals(gorev)) {
            oyuncu = hedef == null ? "" : hedef;
            if (!defter.oyuncuVar(oyuncu)) return "Hedef gezegen bulunamadı";
            if (oyuncu.equals(kimlik.dugumId)) return "Kendine saldıramazsın";
            if (defter.paktVar(kimlik.dugumId, oyuncu)) return "Müttefikine saldıramazsın";
        } else {
            return "Geçersiz görev";
        }
        body.put("y", (long) yi);
        body.put("oyuncu", oyuncu);
        body.put("adet", adet);
        Map<String, Object> ev = Olay.tek("ordu-yolla", body, kimlik, ts);
        String r = defter.ekle(ev);
        if (!"ok".equals(r)) return "Ordu yola çıkarılamadı (" + r + ")";
        evtYayinla(ev);
        return null;
    }

    public synchronized String orduGeri(String id) {
        defter.ilerlet(System.currentTimeMillis());
        Ordu o = defter.ordu(id);
        if (o == null || !kimlik.dugumId.equals(o.sahip)) return "Ordu bulunamadı";
        if ("donuyor".equals(o.durum)) return "Ordu zaten dönüyor";
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", id);
        Map<String, Object> ev = Olay.tek("ordu-geri", body, kimlik, System.currentTimeMillis());
        if (!"ok".equals(defter.ekle(ev))) return "Geri çağırma uygulanamadı";
        evtYayinla(ev);
        return null;
    }

    public synchronized String savas(String id) {
        long ts = System.currentTimeMillis();
        defter.ilerlet(ts);
        Ordu o = defter.ordu(id);
        if (o == null || !kimlik.dugumId.equals(o.sahip)) return "Ordu bulunamadı";
        if (!"bekliyor".equals(o.durum)) return "Ordu henüz hedefte değil";
        if (ts < o.varisTs) return "Ordu yolda";
        if ("yildiz".equals(o.gorev)) {
            int yi = o.yildiz;
            if (defter.yildizKoruma(yi) > ts) return "Hedef koruma altında";
        } else if ("merkez".equals(o.gorev)) {
            if (defter.merkezKoruma() > ts) return "Galaktik Merkez koruma altında";
            if (!Galaksi.hucumGunu(ts, defter.ilkKur())) return "Hücum penceresi kapalı — yılın son günlerini bekle";
        } else if ("gezegen".equals(o.gorev)) {
            Gezegen h = defter.gezegen(o.hedef);
            if (h == null) return "Hedef bulunamadı";
            if (defter.paktVar(kimlik.dugumId, o.hedef)) return "Müttefikine saldıramazsın";
            if (kimlik.dugumId.equals(h.haracAlan) && ts < h.haracBitis) return "Bu gezegen zaten haraca bağlı";
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", id);
        Map<String, Object> ev = Olay.tek("savas", body, kimlik, ts);
        String r = defter.ekle(ev);
        if (!"ok".equals(r)) return "Savaş uygulanamadı (" + r + ")";
        evtYayinla(ev);
        return null;
    }

    private static long[] adetOku(String json) {
        try {
            Object o = Json.ayristir(json);
            if (!(o instanceof Iterable)) return null;
            long[] r = new long[Asker.ID.length];
            int i = 0;
            for (Object v : (Iterable<?>) o) {
                if (i >= r.length) break;
                r[i++] = Json.sayi(v, 0);
            }
            return r;
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ pazar / ittifak / sohbet
    public synchronized String teklifVer(Map<String, Object> verMap, Map<String, Object> alMap) {
        Miktar ver = Miktar.oku(verMap);
        Miktar al = Miktar.oku(alMap);
        if (ver == null || al == null || !ver.gecerli() || !al.gecerli() || (ver.bos() && al.bos())) {
            return "Geçersiz miktar";
        }
        defter.ilerlet(System.currentTimeMillis());
        Gezegen g = defter.gezegen(kimlik.dugumId);
        if (g == null) return "Önce gezegenini kur";
        if (!g.yeter(ver)) return "Teklif için yeterli kaynağın yok";
        Map<String, Object> m = Pazar.teklifOlustur(kimlik, profil.ad, ver, al, System.currentTimeMillis());
        pazar.teklifEkle(m);
        yayinla(m, null);
        degisti();
        return null;
    }

    public synchronized String teklifIptal(String oid) {
        Map<String, Object> o = pazar.teklif(oid);
        if (o == null) return "Teklif bulunamadı";
        if (!kimlik.dugumId.equals(Json.al(o, "n", ""))) return "Sadece kendi teklifini iptal edebilirsin";
        pazar.teklifSil(oid);
        long ts = System.currentTimeMillis();
        Map<String, Object> g = new LinkedHashMap<>();
        g.put("id", Kripto.rastgeleHex(8));
        g.put("ts", ts);
        g.put("oid", oid);
        g.put("n", kimlik.dugumId);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("t", "iptal");
        m.putAll(g);
        m.put("p", kimlik.pubB64);
        m.put("s", kimlik.imzala("VT1|CANCEL|" + Json.kanon(g)));
        yayinla(m, null);
        degisti();
        return null;
    }

    public synchronized String teklifKabul(String oid) {
        Map<String, Object> o = pazar.teklif(oid);
        if (o == null) return "Teklif bulunamadı";
        if (kimlik.dugumId.equals(Json.al(o, "n", ""))) return "Kendi teklifini kabul edemezsin";
        if (Json.sayi(o.get("bitis"), 0) <= System.currentTimeMillis()) return "Teklifin süresi doldu";
        long ts = System.currentTimeMillis();
        Map<String, Object> k = Pazar.kabulOlustur(kimlik, oid, ts);
        String id = Json.al(k, "id", "");
        Map<String, Object> be = new LinkedHashMap<>();
        be.put("id", id);
        be.put("oid", oid);
        be.put("hedef", Json.al(o, "n", ""));
        be.put("hedefAd", Json.al(o, "ad", ""));
        be.put("yerelTs", ts);
        bekleyenKabul.put(id, be);
        yayinla(k, null);
        degisti();
        return null;
    }

    public synchronized String sohbetGonder(String metin) {
        metin = Kurallar.kisalt(metin == null ? "" : metin, 400);
        if (metin.isEmpty()) return "Boş mesaj";
        Map<String, Object> m = Pazar.sohbetOlustur(kimlik, profil.ad, metin, System.currentTimeMillis());
        if (pazar.sohbetEkle(m)) {
            yayinla(m, null);
            degisti();
        }
        return null;
    }

    public synchronized String paktOner(String hedef, String ad) {
        if (hedef == null || hedef.isEmpty() || hedef.equals(kimlik.dugumId)) return "Geçersiz hedef";
        ad = Kurallar.kisalt(ad == null ? "" : ad, 24);
        if (ad.isEmpty()) ad = "İttifak";
        long ts = System.currentTimeMillis();
        byte[] r = Kripto.rastgele(1);
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("a", kimlik.dugumId);
        b.put("b", hedef);
        b.put("ad", ad);
        b.put("renk", (long) (r[0] & 7));
        b.put("ts", ts);
        String hata = defter.paktHata(b);
        if (hata != null) return hata;
        String sa = kimlik.imzala(Olay.ciftMetin(b));
        String id = Kripto.rastgeleHex(8);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("t", "pakt-teklif");
        m.put("id", id);
        m.put("ts", ts);
        m.put("b", b);
        m.put("p", kimlik.pubB64);
        m.put("sa", sa);
        Map<String, Object> be = new LinkedHashMap<>();
        be.put("id", id);
        be.put("yon", "giden");
        be.put("karsi", hedef);
        be.put("ad", ad);
        be.put("yerelTs", ts);
        be.put("b", b);
        be.put("p", kimlik.pubB64);
        be.put("sa", sa);
        paktBekleyen.put(id, be);
        yayinla(m, null);
        degisti();
        return null;
    }

    public synchronized String paktKabul(String id) {
        Map<String, Object> be = paktBekleyen.get(id);
        if (be == null) return "Öneri bulunamadı";
        if (!"gelen".equals(Json.al(be, "yon", ""))) return "Bu öneri sana ait değil";
        Map<String, Object> b = cast(be.get("b"));
        String hata = defter.paktHata(b);
        paktBekleyen.remove(id);
        if (hata != null) {
            retGonder(Json.al(b, "a", ""), id, hata);
            degisti();
            return hata;
        }
        String aId = Json.al(b, "a", "");
        String aPub = Json.al(be, "p", "");
        String sa = Json.al(be, "sa", "");
        String sb = kimlik.imzala(Olay.ciftMetin(b));
        Map<String, Object> ev = Olay.cift("pakt", b, aId, aPub, kimlik.dugumId, kimlik.pubB64, sa, sb);
        String r = defter.ekle(ev);
        degisti();
        if ("ok".equals(r)) {
            evtYayinla(ev);
            return null;
        }
        return "İttifak kurulamadı";
    }

    public synchronized String paktRet(String id) {
        Map<String, Object> be = paktBekleyen.remove(id);
        if (be == null) return "Öneri bulunamadı";
        if ("gelen".equals(Json.al(be, "yon", ""))) {
            Map<String, Object> b = cast(be.get("b"));
            retGonder(Json.al(b, "a", ""), id, "İttifak önerisi reddedildi");
        }
        degisti();
        return null;
    }

    public synchronized String paktBoz(String paktId) {
        boolean var = false;
        for (Map<String, Object> p : defter.paktListesi()) {
            if (paktId.equals(p.get("id")) && !Boolean.TRUE.equals(p.get("bozuk"))) {
                if (kimlik.dugumId.equals(p.get("a")) || kimlik.dugumId.equals(p.get("b"))) var = true;
            }
        }
        if (!var) return "İttifak bulunamadı";
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("p", paktId);
        Map<String, Object> ev = Olay.tek("pakt-boz", b, kimlik, System.currentTimeMillis());
        if (!"ok".equals(defter.ekle(ev))) return "İttifak bozulamadı";
        evtYayinla(ev);
        return null;
    }

    // ------------------------------------------------------------------ ağ / Tor
    public synchronized String baglan(String hedef) {
        if (hedef == null || hedef.trim().isEmpty()) return "Adres boş";
        hedef = hedef.trim();
        String ip;
        int p = Ag.ILK_PORT;
        if (hedef.startsWith("VT2.")) {
            try {
                String j = new String(Base64.getUrlDecoder().decode(hedef.substring(4).trim()), StandardCharsets.UTF_8);
                Map<String, Object> m = Json.nesneOku(j);
                ip = Json.al(m, "o", "");
                p = (int) Json.sayi(m.get("p"), Ag.ILK_PORT);
                String g = Json.al(m, "g", "");
                if (!g.isEmpty() && !g.equalsIgnoreCase(profil.galaksi == null ? "" : profil.galaksi)) {
                    galaksiDegistir(g);
                }
                if (ip.isEmpty()) return "Davet kodunda adres yok";
                if (onion.isEmpty() && arayuz != null) {
                    arayuz.bilgi("bilgi", "Tor başlatılıyor… ilk bağlantı 30 saniyeye kadar sürebilir");
                }
            } catch (Exception e) {
                return "Davet kodu okunamadı";
            }
        } else if (hedef.startsWith("VT1.")) {
            try {
                String j = new String(Base64.getUrlDecoder().decode(hedef.substring(4).trim()), StandardCharsets.UTF_8);
                Map<String, Object> m = Json.nesneOku(j);
                ip = Json.al(m, "ip", "");
                p = (int) Json.sayi(m.get("port"), Ag.ILK_PORT);
                String g = Json.al(m, "g", "");
                if (!g.isEmpty() && !g.equalsIgnoreCase(profil.galaksi == null ? "" : profil.galaksi)) {
                    galaksiDegistir(g);
                }
            } catch (Exception e) {
                return "Davet kodu okunamadı";
            }
        } else {
            int i = hedef.lastIndexOf(':');
            if (i > 0) {
                ip = hedef.substring(0, i).trim();
                p = (int) Json.sayi(hedef.substring(i + 1).trim(), Ag.ILK_PORT);
                if (p <= 0) p = Ag.ILK_PORT;
            } else {
                ip = hedef;
            }
        }
        if (ip == null || ip.isEmpty()) return "Adres anlaşılamadı";
        if (ag != null) ag.adresEkle(ip, p);
        if (arayuz != null) arayuz.bilgi("bilgi", "Bağlantı deneniyor: " + (ip.length() > 20 ? ip.substring(0, 12) + "…onion" : ip) + ":" + p);
        return null;
    }

    public synchronized void wifiDogrudan(String ip) {
        if (ag == null) return;
        for (int p = Ag.ILK_PORT; p < Ag.ILK_PORT + Ag.PORT_ADEDI; p++) ag.adresEkle(ip, p);
    }

    public synchronized void disAdresAyarla(String ip, int p) {
        disAdres = (ip == null || ip.isEmpty()) ? null : (ip + ":" + p);
        degisti();
    }

    public synchronized void onionAyarla(String adres) {
        onion = adres == null ? "" : adres.trim();
        degisti();
    }

    public String onion() {
        return onion;
    }

    // ------------------------------------------------------------------ Ağ geri bildirimleri
    @Override
    public Map<String, Object> merhaba() {
        String nonce = Kripto.rastgeleHex(8);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("t", "merhaba");
        m.put("v", 2L);
        m.put("n", kimlik.dugumId);
        m.put("p", kimlik.pubB64);
        m.put("ad", profil.ad);
        m.put("g", profil.galaksi == null ? "" : profil.galaksi);
        m.put("port", (long) port);
        m.put("surum", profil.surum);
        m.put("nonce", nonce);
        m.put("s", kimlik.imzala("VT1|HELLO|" + nonce + "|" + kimlik.dugumId));
        List<Object> adr = new ArrayList<>();
        for (String ip : Ag.yerelAdresler()) adr.add(adresNesnesi(ip, port));
        if (disAdres != null) {
            int i = disAdres.lastIndexOf(':');
            if (i > 0) adr.add(adresNesnesi(disAdres.substring(0, i), (int) Json.sayi(disAdres.substring(i + 1), port)));
        }
        if (!onion.isEmpty()) adr.add(adresNesnesi(onion, port));
        m.put("adresler", adr);
        return m;
    }

    private static Map<String, Object> adresNesnesi(String ip, int p) {
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("ip", ip);
        a.put("port", (long) p);
        return a;
    }

    @Override
    public boolean merhabaKabul(Map<String, Object> m) {
        try {
            long v = Json.sayi(m.get("v"), 0);
            if (v != 2) return false;   // 2.0.0 öncesi sürümlerle karışık deftere izin yok
            String n = Json.al(m, "n", "");
            String p = Json.al(m, "p", "");
            PublicKey acik = Kripto.acikAnahtar(p);
            if (acik == null || !Kripto.dugumId(acik).equals(n)) return false;
            if (n.equals(kimlik.dugumId)) return false;
            String g = Json.al(m, "g", "");
            if (!g.equalsIgnoreCase(profil.galaksi == null ? "" : profil.galaksi)) return false;
            String nonce = Json.al(m, "nonce", "");
            if (!Kripto.dogrula(acik, "VT1|HELLO|" + nonce + "|" + n, Json.al(m, "s", ""))) return false;
            Object adr = m.get("adresler");
            if (adr instanceof List) {
                synchronized (bilinenAdresler) {
                    List<String> l = bilinenAdresler.get(n);
                    if (l == null) {
                        l = new ArrayList<>();
                        bilinenAdresler.put(n, l);
                    }
                    for (Object o : (List<?>) adr) {
                        if (!(o instanceof Map)) continue;
                        Map<?, ?> am = (Map<?, ?>) o;
                        int pp = (int) Json.sayi(am.get("port"), 0);
                        String ip = String.valueOf(am.get("ip"));
                        if (pp <= 0 || ip.isEmpty()) continue;
                        String k = ip + ":" + pp;
                        if (!l.contains(k)) l.add(k);
                    }
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void esEklendi(Ag.Es es) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("t", "ozet");
        o.put("idler", defter.olayIdleri());
        es.gonder(o);
        for (Map<String, Object> t : pazar.tumTeklifler()) es.gonder(t);
        for (Map<String, Object> s : pazar.sonSohbetler(40)) es.gonder(s);
        List<Object> pex = new ArrayList<>();
        if (ag != null) {
            for (Ag.Es e : ag.esler()) {
                if (e == es) continue;
                for (Object a : e.adresler) {
                    if (!(a instanceof Map)) continue;
                    Map<?, ?> am = (Map<?, ?>) a;
                    Map<String, Object> x = new LinkedHashMap<>();
                    x.put("n", e.nodeId);
                    x.put("ip", am.get("ip"));
                    x.put("port", am.get("port"));
                    pex.add(x);
                }
            }
        }
        if (!pex.isEmpty()) {
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("t", "adres");
            pm.put("l", pex);
            es.gonder(pm);
        }
        if (arayuz != null) arayuz.bilgi("bilgi", (es.ad == null || es.ad.isEmpty() ? es.ip() : es.ad) + " bağlandı");
        degisti();
    }

    @Override
    public void esGitti(Ag.Es es) {
        degisti();
    }

    @Override
    public void bilgi(String s) {
        if (arayuz != null) arayuz.bilgi("uyari", s);
    }

    @Override
    public Map<String, Object> ilan() {
        if (!profil.kurulu) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("t", "ilan");
        m.put("v", 2L);
        m.put("n", kimlik.dugumId);
        m.put("ad", profil.ad);
        m.put("g", profil.galaksi);
        m.put("port", (long) port);
        return m;
    }

    @Override
    public void ilanGeldi(String ip, Map<String, Object> m) {
        if (!profil.kurulu) return;
        if (!profil.galaksi.equalsIgnoreCase(Json.al(m, "g", ""))) return;
        int p = (int) Json.sayi(m.get("port"), 0);
        if (p > 0 && ag != null) ag.adresEkle(ip, p);
    }

    @Override
    public void mesaj(Ag.Es es, Map<String, Object> m) {
        String t = Json.al(m, "t", "");
        if ("ozet".equals(t)) {
            ozetAl(es, m);
        } else if ("evt".equals(t)) {
            evtAl(es, m);
        } else if ("iste".equals(t)) {
            isteAl(es, m);
        } else if ("adres".equals(t)) {
            adresAl(m);
        } else if ("teklif".equals(t)) {
            String id = Json.al(m, "id", "");
            if (!yeniMi("t:" + id)) return;
            if (pazar.teklifEkle(m)) {
                yayinla(m, es);
                degisti();
            }
        } else if ("sohbet".equals(t)) {
            String id = Json.al(m, "id", "");
            if (!yeniMi("s:" + id)) return;
            if (pazar.sohbetEkle(m)) {
                yayinla(m, es);
                degisti();
            }
        } else if ("iptal".equals(t)) {
            String id = Json.al(m, "id", "");
            if (!yeniMi("c:" + id)) return;
            if (iptalDogrula(m)) {
                pazar.teklifSil(Json.al(m, "oid", ""));
                yayinla(m, es);
                degisti();
            }
        } else if ("kabul".equals(t)) {
            String id = Json.al(m, "id", "");
            if (!yeniMi("k:" + id)) return;
            if (!Pazar.kabulDogrula(m)) return;
            yayinla(m, es);
            kabulIsle(m);
        } else if ("imza".equals(t)) {
            String id = Json.al(m, "id", "");
            if (!yeniMi("i:" + id)) return;
            yayinla(m, es);
            imzaIsle(m);
        } else if ("ret".equals(t)) {
            String id = Json.al(m, "id", "");
            if (!yeniMi("r:" + id)) return;
            yayinla(m, es);
            retIsle(m);
        } else if ("pakt-teklif".equals(t)) {
            String id = Json.al(m, "id", "");
            if (!yeniMi("p:" + id)) return;
            yayinla(m, es);
            paktTeklifIsle(m);
        }
    }

    private static boolean iptalDogrula(Map<String, Object> m) {
        String p = Json.al(m, "p", "");
        PublicKey a = Kripto.acikAnahtar(p);
        if (a == null || !Kripto.dugumId(a).equals(Json.al(m, "n", ""))) return false;
        Map<String, Object> g = new LinkedHashMap<>();
        g.put("id", m.get("id"));
        g.put("ts", m.get("ts"));
        g.put("oid", m.get("oid"));
        g.put("n", m.get("n"));
        return Kripto.dogrula(a, "VT1|CANCEL|" + Json.kanon(g), Json.al(m, "s", ""));
    }

    private boolean yeniMi(String anahtar) {
        synchronized (gorulen) {
            if (gorulen.containsKey(anahtar)) return false;
            gorulen.put(anahtar, System.currentTimeMillis());
            if (gorulen.size() > 4000) {
                Iterator<Map.Entry<String, Long>> it = gorulen.entrySet().iterator();
                for (int i = 0; i < 1000 && it.hasNext(); i++) {
                    it.next();
                    it.remove();
                }
            }
            return true;
        }
    }

    private void yayinla(Map<String, Object> m, Ag.Es haric) {
        if (ag != null) ag.herkeseGonder(m, haric);
    }

    private void evtYayinla(Map<String, Object> ev) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("t", "evt");
        List<Object> l = new ArrayList<>();
        l.add(ev);
        m.put("l", l);
        yayinla(m, null);
    }

    private void ozetAl(Ag.Es es, Map<String, Object> m) {
        Set<String> onlar = new HashSet<>();
        Object lo = m.get("idler");
        if (lo instanceof List) {
            for (Object o : (List<?>) lo) onlar.add(String.valueOf(o));
        }
        List<String> bizim = defter.olayIdleri();
        Set<String> bizimSet = new HashSet<>(bizim);
        List<Map<String, Object>> gonder = new ArrayList<>();
        for (String id : bizim) {
            if (!onlar.contains(id)) {
                Map<String, Object> ev = defter.olay(id);
                if (ev != null) gonder.add(ev);
            }
        }
        evtGonder(es, gonder);
        List<Object> iste = new ArrayList<>();
        for (String id : onlar) {
            if (!bizimSet.contains(id)) iste.add(id);
        }
        if (!iste.isEmpty()) {
            Map<String, Object> is = new LinkedHashMap<>();
            is.put("t", "iste");
            is.put("idler", iste);
            es.gonder(is);
        }
    }

    private void evtGonder(Ag.Es es, List<Map<String, Object>> evler) {
        int i = 0;
        while (i < evler.size()) {
            int son = Math.min(i + 40, evler.size());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("t", "evt");
            m.put("l", new ArrayList<Object>(evler.subList(i, son)));
            es.gonder(m);
            i = son;
        }
    }

    private void evtAl(Ag.Es es, Map<String, Object> m) {
        Object l = m.get("l");
        if (!(l instanceof List)) return;
        List<Object> eklenecek = new ArrayList<>();
        long simdi = System.currentTimeMillis();
        for (Object o : (List<?>) l) {
            if (!(o instanceof Map)) continue;
            Map<String, Object> ev = cast(o);
            long ts = Json.sayi(ev.get("ts"), 0);
            if (ts > simdi + 6L * 3600_000L) continue;
            String r = defter.ekle(ev);
            if ("ok".equals(r)) {
                teklifKapat(ev);
                paktKapat(ev);
                eklenecek.add(ev);
            }
        }
        if (!eklenecek.isEmpty()) {
            Map<String, Object> y = new LinkedHashMap<>();
            y.put("t", "evt");
            y.put("l", eklenecek);
            yayinla(y, es);
            degisti();
        }
    }

    private void isteAl(Ag.Es es, Map<String, Object> m) {
        Object l = m.get("idler");
        if (!(l instanceof List)) return;
        List<Map<String, Object>> gonder = new ArrayList<>();
        int sayac = 0;
        for (Object o : (List<?>) l) {
            if (++sayac > 500) break;
            Map<String, Object> ev = defter.olay(String.valueOf(o));
            if (ev != null) gonder.add(ev);
        }
        evtGonder(es, gonder);
    }

    private void adresAl(Map<String, Object> m) {
        Object l = m.get("l");
        if (!(l instanceof List)) return;
        for (Object o : (List<?>) l) {
            if (!(o instanceof Map)) continue;
            Map<?, ?> a = (Map<?, ?>) o;
            String n = String.valueOf(a.get("n"));
            String ip = String.valueOf(a.get("ip"));
            int p = (int) Json.sayi(a.get("port"), 0);
            if (p <= 0 || n.equals(kimlik.dugumId) || ip.isEmpty()) continue;
            synchronized (bilinenAdresler) {
                List<String> l2 = bilinenAdresler.get(n);
                if (l2 == null) {
                    l2 = new ArrayList<>();
                    bilinenAdresler.put(n, l2);
                }
                String k = ip + ":" + p;
                if (!l2.contains(k)) l2.add(k);
            }
            if (ag != null) ag.adresEkle(ip, p);
        }
    }

    // ------------------------------------------------------------------ teklif → sözleşme akışı
    private void kabulIsle(Map<String, Object> k) {
        String oid = Json.al(k, "oid", "");
        String kabulEden = Json.al(k, "n", "");
        Map<String, Object> o = pazar.teklif(oid);
        if (o == null) return;
        if (!kimlik.dugumId.equals(Json.al(o, "n", ""))) return;
        if (Json.sayi(o.get("bitis"), 0) < System.currentTimeMillis()) {
            pazar.teklifSil(oid);
            degisti();
            return;
        }
        if (defter.gezegen(kabulEden) == null) {
            retGonder(kabulEden, Json.al(k, "id", ""), "Gezegen bulunamadı");
            return;
        }
        long ts = System.currentTimeMillis();
        defter.ilerlet(ts);
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("a", kimlik.dugumId);
        b.put("b", kabulEden);
        b.put("ts", ts);
        b.put("verA", o.get("ver"));
        b.put("verB", o.get("al"));
        b.put("teklif", oid);
        String hata = defter.ticaretHata(b);
        if (hata != null) {
            retGonder(kabulEden, Json.al(k, "id", ""), hata);
            return;
        }
        String sa = kimlik.imzala(Olay.ciftMetin(b));
        String mid = Kripto.rastgeleHex(8);
        Map<String, Object> im = new LinkedHashMap<>();
        im.put("t", "imza");
        im.put("id", mid);
        im.put("ts", ts);
        im.put("from", kimlik.dugumId);
        im.put("to", kabulEden);
        im.put("p", kimlik.pubB64);
        im.put("b", b);
        im.put("sa", sa);
        Map<String, Object> be = new LinkedHashMap<>();
        be.put("id", mid);
        be.put("oid", oid);
        be.put("hedef", kabulEden);
        be.put("hedefAd", defter.gezegen(kabulEden) == null ? Json.al(o, "n", "") : defter.gezegen(kabulEden).ad);
        be.put("yerelTs", ts);
        imzaBekleyen.put(mid, be);
        yayinla(im, null);
        if (arayuz != null) arayuz.bilgi("bilgi", "Teklif kabul edildi — karşı tarafın imzası bekleniyor");
        degisti();
    }

    private void imzaIsle(Map<String, Object> m) {
        String to = Json.al(m, "to", "");
        if (!kimlik.dugumId.equals(to)) return;
        String from = Json.al(m, "from", "");
        String p = Json.al(m, "p", "");
        PublicKey ap = Kripto.acikAnahtar(p);
        if (ap == null || !Kripto.dugumId(ap).equals(from)) return;
        Object bo = m.get("b");
        if (!(bo instanceof Map)) return;
        Map<String, Object> b = cast(bo);
        if (!from.equals(Json.al(b, "a", "")) || !kimlik.dugumId.equals(Json.al(b, "b", ""))) return;
        String sa = Json.al(m, "sa", "");
        if (!Kripto.dogrula(ap, Olay.ciftMetin(b), sa)) return;
        long tsb = Json.sayi(b.get("ts"), 0);
        if (Math.abs(System.currentTimeMillis() - tsb) > 10L * 60_000L) return;
        defter.ilerlet(System.currentTimeMillis());
        String hata = defter.ticaretHata(b);
        if (hata != null) {
            retGonder(from, Json.al(m, "id", ""), hata);
            return;
        }
        String sb = kimlik.imzala(Olay.ciftMetin(b));
        Map<String, Object> ev = Olay.cift("ticaret", b, from, p, kimlik.dugumId, kimlik.pubB64, sa, sb);
        String r = defter.ekle(ev);
        if ("ok".equals(r)) {
            teklifKapat(ev);
            evtYayinla(ev);
            Miktar va = Miktar.oku(b.get("verA"));
            Miktar vb = Miktar.oku(b.get("verB"));
            if (arayuz != null) arayuz.bilgi("iyi", "Ticaret tamamlandı: " + (va == null ? "" : va.metin()) + " ↔ " + (vb == null ? "" : vb.metin()));
            degisti();
        } else if (!"zaten".equals(r)) {
            retGonder(from, Json.al(m, "id", ""), "Sözleşme doğrulanamadı");
        }
    }

    private void paktTeklifIsle(Map<String, Object> m) {
        Object bo = m.get("b");
        if (!(bo instanceof Map)) return;
        Map<String, Object> b = cast(bo);
        if (!kimlik.dugumId.equals(Json.al(b, "b", ""))) return;
        String aId = Json.al(b, "a", "");
        String p = Json.al(m, "p", "");
        PublicKey ap = Kripto.acikAnahtar(p);
        if (ap == null || !Kripto.dugumId(ap).equals(aId)) return;
        String sa = Json.al(m, "sa", "");
        if (!Kripto.dogrula(ap, Olay.ciftMetin(b), sa)) return;
        String id = Json.al(m, "id", "");
        String hata = defter.paktHata(b);
        if (hata != null) {
            retGonder(aId, id, hata);
            return;
        }
        Map<String, Object> be = new LinkedHashMap<>();
        be.put("id", id);
        be.put("yon", "gelen");
        be.put("karsi", aId);
        be.put("ad", Json.al(b, "ad", "İttifak"));
        be.put("yerelTs", System.currentTimeMillis());
        be.put("b", b);
        be.put("p", p);
        be.put("sa", sa);
        paktBekleyen.put(id, be);
        if (arayuz != null) arayuz.bilgi("bilgi", gezegenAdi(aId) + " sana ittifak önerdi");
        degisti();
    }

    private void retGonder(String to, String kId, String sebep) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("t", "ret");
        r.put("id", Kripto.rastgeleHex(8));
        r.put("ts", System.currentTimeMillis());
        r.put("to", to);
        r.put("k", kId == null ? "" : kId);
        r.put("sebep", sebep == null ? "" : sebep);
        yayinla(r, null);
    }

    private void retIsle(Map<String, Object> m) {
        if (!kimlik.dugumId.equals(Json.al(m, "to", ""))) return;
        String k = Json.al(m, "k", "");
        boolean t = false;
        if (!k.isEmpty()) {
            t |= bekleyenKabul.remove(k) != null;
            t |= imzaBekleyen.remove(k) != null;
            t |= paktBekleyen.remove(k) != null;
        }
        String sebep = Json.al(m, "sebep", "");
        if (!sebep.isEmpty() && arayuz != null) arayuz.bilgi("uyari", "Reddedildi: " + sebep);
        if (t) degisti();
    }

    private void teklifKapat(Map<String, Object> ev) {
        if (!"ticaret".equals(ev.get("t"))) return;
        Object b = ev.get("b");
        if (!(b instanceof Map)) return;
        String oid = Json.al(cast(b), "teklif", "");
        if (oid.isEmpty()) return;
        pazar.teklifSil(oid);
        Iterator<Map.Entry<String, Map<String, Object>>> it = bekleyenKabul.entrySet().iterator();
        while (it.hasNext()) {
            if (oid.equals(Json.al(it.next().getValue(), "oid", ""))) it.remove();
        }
        it = imzaBekleyen.entrySet().iterator();
        while (it.hasNext()) {
            if (oid.equals(Json.al(it.next().getValue(), "oid", ""))) it.remove();
        }
    }

    private void paktKapat(Map<String, Object> ev) {
        if (!"pakt".equals(ev.get("t"))) return;
        Object b = ev.get("b");
        if (!(b instanceof Map)) return;
        String kanon = Json.kanon(b);
        Iterator<Map.Entry<String, Map<String, Object>>> it = paktBekleyen.entrySet().iterator();
        while (it.hasNext()) {
            Object bb = it.next().getValue().get("b");
            if (bb instanceof Map && kanon.equals(Json.kanon(bb))) it.remove();
        }
    }

    private String gezegenAdi(String id) {
        Gezegen g = defter.gezegen(id);
        return g == null ? id : g.ad;
    }

    // ------------------------------------------------------------------ görünüm (UI'ya giden JSON)
    public synchronized String durumJson() {
        long simdi = System.currentTimeMillis();
        defter.ilerlet(simdi);
        Map<String, Object> d = new LinkedHashMap<>();
        Map<String, Object> ben = new LinkedHashMap<>();
        ben.put("id", kimlik.dugumId);
        ben.put("ad", profil.ad);
        ben.put("galaksi", profil.galaksi == null ? "" : profil.galaksi);
        ben.put("renk", (long) profil.renk);
        ben.put("port", (long) port);
        ben.put("dis", disAdres);
        ben.put("onion", onion);
        ben.put("davet", davetKodu());
        ben.put("surum", profil.surum);
        ben.put("kod", (long) profil.kod);
        ben.put("kurulu", profil.kurulu);
        List<Object> yerel = new ArrayList<>();
        for (String ip : Ag.yerelAdresler()) yerel.add(ip + ":" + port);
        ben.put("yerel", yerel);
        d.put("ben", ben);

        List<Map<String, Object>> paktlar = defter.paktListesi();
        List<Map<String, Object>> oyuncular = new ArrayList<>();
        for (Gezegen g : defter.gezegenler()) {
            Map<String, Object> j = g.json();
            boolean cevrimici = g.id.equals(kimlik.dugumId) || (ag != null && ag.esBul(g.id) != null);
            j.put("cevrimici", cevrimici);
            j.put("ben", g.id.equals(kimlik.dugumId));
            j.put("guc", Math.round(defter.askeriGuc(g.id)));
            j.put("yildizSayisi", (long) defter.oyuncuYildizSayisi(g.id));
            double[] konum = Galaksi.anaGezegen(g.id);
            j.put("x", konum[0]);
            j.put("y", konum[1]);
            j.put("z", konum[2]);
            Defter.Bonus bn = defter.bonus(g.id);
            Map<String, Object> bj = new LinkedHashMap<>();
            bj.put("kaynak", bn.kaynak);
            bj.put("kredi", bn.kredi);
            bj.put("saldiri", bn.saldiri);
            bj.put("savunma", bn.savunma);
            bj.put("hiz", bn.hiz);
            bj.put("maden", bn.maden);
            j.put("bonus", bj);
            j.put("merkez", g.id.equals(defter.merkezSahip()));
            List<Object> adlar = new ArrayList<>();
            for (Map<String, Object> p : paktlar) {
                if (Boolean.TRUE.equals(p.get("bozuk"))) continue;
                if (g.id.equals(p.get("a")) || g.id.equals(p.get("b"))) adlar.add(p.get("ad"));
            }
            j.put("paktlar", adlar);
            oyuncular.add(j);
        }
        d.put("oyuncular", oyuncular);

        // ---- yıldızlar ve merkez ----
        Galaksi.Yildiz[] ys = Galaksi.uret(profil.galaksi);
        List<Map<String, Object>> yildizlar = new ArrayList<>();
        for (Galaksi.Yildiz y : ys) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("i", (long) y.i);
            m.put("ad", y.ad);
            m.put("sistem", y.sistem);
            m.put("x", y.x);
            m.put("y", y.y);
            m.put("z", y.z);
            m.put("tur", (long) y.tur);
            m.put("maden", (long) y.maden);
            m.put("zenginlik", (long) y.zenginlik);
            m.put("savunma", (long) y.savunma);
            String sahip = defter.yildizSahip(y.i);
            m.put("sahip", sahip);
            m.put("korumaBitis", defter.yildizKoruma(y.i));
            m.put("benim", kimlik.dugumId.equals(sahip));
            m.put("gezegenler", y.gezegenler);
            m.put("stok", defter.yildizStok(y.i));
            m.put("teslim", defter.yildizTeslim(y.i));
            m.put("donguBas", defter.yildizDonguBas(y.i));
            m.put("donguMs", Kurallar.donguMs(y.zenginlik));
            yildizlar.add(m);
        }
        d.put("yildizlar", yildizlar);
        Map<String, Object> merkez = new LinkedHashMap<>();
        merkez.put("ad", Galaksi.MERKEZ_AD);
        merkez.put("sahip", defter.merkezSahip());
        merkez.put("korumaBitis", defter.merkezKoruma());
        merkez.put("fetihTs", defter.merkezFetihTs());
        merkez.put("savunma", (long) Galaksi.MERKEZ_SAVUNMA);
        merkez.put("benim", kimlik.dugumId.equals(defter.merkezSahip()));
        d.put("merkez", merkez);

        // ---- ordular ----
        List<Map<String, Object>> ordular = new ArrayList<>();
        for (Ordu o : defter.ordular()) {
            Map<String, Object> j = o.json();
            Gezegen sg = defter.gezegen(o.sahip);
            j.put("sahipAd", sg == null ? "" : sg.ad);
            j.put("hedefAd", hedefAdi(o));
            j.put("toplam", o.toplam());
            j.put("benim", kimlik.dugumId.equals(o.sahip));
            ordular.add(j);
        }
        d.put("ordular", ordular);

        // ---- zaman ----
        long ilk = defter.ilkKur();
        Map<String, Object> zaman = new LinkedHashMap<>();
        zaman.put("ilkKur", ilk);
        zaman.put("simdi", simdi);
        zaman.put("gun", Galaksi.gunIndex(simdi, ilk) + 1);
        zaman.put("yil", (long) Galaksi.yilNo(simdi, ilk));
        zaman.put("yilGun", (long) (Galaksi.yilGun(simdi, ilk) + 1));
        zaman.put("hucumAcik", Galaksi.hucumGunu(simdi, ilk));
        zaman.put("hucumSonraki", Galaksi.hucumSonraki(simdi, ilk));
        d.put("zaman", zaman);

        d.put("paktlar", paktlar);
        d.put("teklifler", pazar.teklifListesi(simdi));
        d.put("sohbet", pazar.sohbetListesi());
        d.put("esler", esListesi());
        d.put("bekleyen", bekleyenJson());
        d.put("akis", defter.akisListesi());
        d.put("olaySayisi", (long) defter.olaySayisi());
        d.put("saat", simdi);
        d.put("sabitler", sabitlerJson());
        return Json.yaz(d);
    }

    private String hedefAdi(Ordu o) {
        if ("merkez".equals(o.gorev)) return Galaksi.MERKEZ_AD;
        if ("yildiz".equals(o.gorev)) {
            Galaksi.Yildiz z = Galaksi.yildiz(profil.galaksi, o.yildiz);
            return z == null ? "Yıldız #" + o.yildiz : z.ad;
        }
        Gezegen g = defter.gezegen(o.hedef);
        return g == null ? "Gezegen" : g.ad;
    }

    private Map<String, Object> sabitlerJson() {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("gunMs", Kurallar.GUN_MS);
        s.put("yilGun", (long) Kurallar.YIL_GUN);
        s.put("korumaGun", (long) Kurallar.KORUMA_GUN);
        s.put("haracGun", (long) Kurallar.HARAC_GUN);
        s.put("haracOran", Kurallar.HARAC_ORAN);
        s.put("hucumSonGun", (long) Kurallar.HUCUM_SON_GUN);
        s.put("maxSeviye", (long) Kurallar.MAX_SEVIYE);
        s.put("kaynakAd", Kurallar.KAYNAK_AD);
        s.put("binaAd", Kurallar.BINA_AD);
        s.put("binaAna", Kurallar.ANA);
        s.put("binaYan", Kurallar.YAN);
        s.put("tabanFiyat", Kurallar.TABAN_FIYAT);
        s.put("askerId", Asker.ID);
        s.put("askerAd", Asker.AD);
        s.put("askerKisa", Asker.KISA);
        s.put("askerOzelAd", Asker.OZEL_AD);
        s.put("askerOzel", Asker.OZEL);
        s.put("askerSal", Asker.SAL);
        s.put("askerSav", Asker.SAV);
        s.put("askerHiz", Asker.HIZ);
        s.put("askerKredi", Asker.KREDI);
        s.put("askerMalzeme", Asker.MALZEME);
        s.put("askerKisla", Asker.KISLA_GEREK);
        s.put("askerMaden", Asker.MADEN_GUC);
        s.put("askerMaxSv", (long) Asker.MAX_SV);
        s.put("turAd", Galaksi.TUR_AD);
        s.put("turKisa", Galaksi.TUR_KISA);
        s.put("turBonus", Galaksi.TUR_BONUS);
        s.put("turDeger", Galaksi.TUR_DEGER);
        s.put("turRenk", Galaksi.TUR_RENK);
        s.put("merkezBonus", Galaksi.MERKEZ_BONUS);
        s.put("yildizSayisi", (long) Galaksi.YILDIZ_SAYISI);
        s.put("donguSaat", Kurallar.DONGU_SAAT);
        return s;
    }

    private List<Map<String, Object>> esListesi() {
        List<Map<String, Object>> l = new ArrayList<>();
        if (ag == null) return l;
        for (Ag.Es e : ag.esler()) {
            if (e.kapali) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("n", e.nodeId);
            m.put("ad", e.ad);
            m.put("ip", e.ip());
            m.put("port", (long) e.port);
            m.put("yon", e.baslatti ? "giden" : "gelen");
            m.put("tor", e.ip().endsWith(".onion"));
            m.put("son", e.sonGorulme);
            l.add(m);
        }
        return l;
    }

    private Map<String, Object> bekleyenJson() {
        Map<String, Object> b = new LinkedHashMap<>();
        List<Map<String, Object>> kab = new ArrayList<>();
        for (Map<String, Object> e : bekleyenKabul.values()) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("id", e.get("id"));
            x.put("oid", e.get("oid"));
            x.put("hedef", e.get("hedef"));
            x.put("ad", e.get("hedefAd"));
            x.put("ts", e.get("yerelTs"));
            kab.add(x);
        }
        b.put("kabuller", kab);
        List<Map<String, Object>> imz = new ArrayList<>();
        for (Map<String, Object> e : imzaBekleyen.values()) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("id", e.get("id"));
            x.put("hedef", e.get("hedef"));
            x.put("ad", e.get("hedefAd"));
            x.put("ts", e.get("yerelTs"));
            imz.add(x);
        }
        b.put("imzalar", imz);
        List<Map<String, Object>> pak = new ArrayList<>();
        for (Map<String, Object> e : paktBekleyen.values()) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("id", e.get("id"));
            x.put("yon", e.get("yon"));
            x.put("karsi", e.get("karsi"));
            x.put("karsiAd", gezegenAdi(Json.al(e, "karsi", "")));
            x.put("ad", e.get("ad"));
            x.put("ts", e.get("yerelTs"));
            pak.add(x);
        }
        b.put("paktlar", pak);
        return b;
    }

    public synchronized String davetKodu() {
        if (!onion.isEmpty()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("o", onion);
            m.put("p", (long) port);
            m.put("g", profil.galaksi == null ? "" : profil.galaksi);
            m.put("n", kimlik.dugumId.substring(0, 6));
            return "VT2." + Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(Json.yaz(m).getBytes(StandardCharsets.UTF_8));
        }
        String ip = null;
        int p = port;
        if (disAdres != null) {
            int i = disAdres.lastIndexOf(':');
            if (i > 0) {
                ip = disAdres.substring(0, i);
                p = (int) Json.sayi(disAdres.substring(i + 1), port);
            }
        }
        if (ip == null) {
            List<String> y = Ag.yerelAdresler();
            if (!y.isEmpty()) ip = y.get(0);
        }
        if (ip == null) return "";
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ip", ip);
        m.put("port", (long) p);
        m.put("g", profil.galaksi == null ? "" : profil.galaksi);
        m.put("n", kimlik.dugumId.substring(0, 6));
        return "VT1." + Base64.getUrlEncoder().withoutPadding()
                .encodeToString(Json.yaz(m).getBytes(StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Object o) {
        return (Map<String, Object>) o;
    }
}
