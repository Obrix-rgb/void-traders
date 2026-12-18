package dev.obrix.voidtraders;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dağıtık olay defteri (v2). Olaylar imzalıdır; her eş aynı sırayla (ts, id) uygular,
 * böylece merkezî sunucu olmadan tüm oyuncular aynı duruma ulaşır.
 *
 * v2: asker türleri (ayrı seviyeleriyle), ordular ve yol süreleri, yıldız sistemleri,
 * madencilik, kuşatma/savunma savaşı, fetih koruması (7 oyun günü), haraç (1 oyun günü),
 * Galaktik Merkez ve yıllık hücum penceresi.
 */
public final class Defter {
    public interface Depo {
        String oku();

        void yaz(String json);
    }

    public interface Gozlemci {
        void degisti();
    }

    /** Oyuncunun yıldız/merkez sahipliğinden gelen çarpanları. */
    public static final class Bonus {
        public double kaynak;
        public double kredi;
        public double saldiri;
        public double savunma;
        public double hiz;
        public double maden;
    }

    private final Depo depo;
    private Gozlemci gozlemci;
    private final LinkedHashMap<String, Map<String, Object>> olaylar = new LinkedHashMap<>();

    // ---------------------------------------------------------------- türetilmiş durum
    private LinkedHashMap<String, Gezegen> gezegenler = new LinkedHashMap<>();
    private LinkedHashMap<String, Ordu> ordular = new LinkedHashMap<>();
    private LinkedHashMap<String, Map<String, Object>> paktlar = new LinkedHashMap<>();
    private ArrayList<Map<String, Object>> akis = new ArrayList<>();
    private String[] yildizSahip = new String[Galaksi.YILDIZ_SAYISI];
    private long[] yildizKoruma = new long[Galaksi.YILDIZ_SAYISI];
    private long[] yildizFetihTs = new long[Galaksi.YILDIZ_SAYISI];
    /** Yıldızda ordu tarafından çıkarılıp biriken, henüz eve gelmemiş maden (tek kaynak türü). */
    private long[] yildizStok = new long[Galaksi.YILDIZ_SAYISI];
    /** Döngüsü dolup teslime hazırlanmış stok (depoda yer açıldıkça gezegene akar). */
    private long[] yildizTeslim = new long[Galaksi.YILDIZ_SAYISI];
    /** Yıldızdaki stok döngüsünün başlangıcı (0 = çalışan döngü yok). */
    private long[] yildizDonguBas = new long[Galaksi.YILDIZ_SAYISI];
    private String merkezSahip = "";
    private long merkezFetihTs;
    private long merkezKoruma;
    private long ilkKur = Long.MAX_VALUE;
    private HashSet<String> uygulanan = new HashSet<>();
    private String galaksi = "";

    public Defter(Depo depo) {
        this.depo = depo;
    }

    public void gozlemci(Gozlemci g) {
        this.gozlemci = g;
    }

    /** Galaksi adı (yıldız haritasını türetmek için). Tüm eşlerde aynıdır. */
    public synchronized void galaksiAta(String g) {
        this.galaksi = g == null ? "" : g;
    }

    public synchronized String galaksi() {
        return galaksi;
    }

    // ---------------------------------------------------------------- kalıcılık
    public synchronized int yukle() {
        String s = depo == null ? null : depo.oku();
        int n = 0;
        if (s != null && !s.isEmpty()) {
            Map<String, Object> kok = Json.nesneOku(s);
            for (Object o : Json.alDizi(kok, "olaylar")) {
                if (!(o instanceof Map)) continue;
                @SuppressWarnings("unchecked") Map<String, Object> ev = (Map<String, Object>) o;
                if (!Olay.dogrula(ev)) continue;
                String id = Json.al(ev, "id", "");
                if (id.isEmpty() || olaylar.containsKey(id)) continue;
                olaylar.put(id, ev);
                n++;
            }
        }
        hesapla();
        return n;
    }

    public synchronized String ekle(Map<String, Object> ev) {
        if (!Olay.dogrula(ev)) return "gecersiz";
        String id = Json.al(ev, "id", "");
        if (olaylar.containsKey(id)) return "zaten";
        olaylar.put(id, ev);
        hesapla();
        kaydet();
        Gozlemci g = gozlemci;
        if (g != null) g.degisti();
        return uygulanan.contains(id) ? "ok" : "uygulanmadi";
    }

    public synchronized void kaydet() {
        if (depo == null) return;
        Map<String, Object> kok = new LinkedHashMap<>();
        kok.put("surum", 2L);
        kok.put("olaylar", new ArrayList<>(olaylar.values()));
        depo.yaz(Json.yaz(kok));
    }

    public synchronized int olaySayisi() {
        return olaylar.size();
    }

    public synchronized List<String> olayIdleri() {
        return new ArrayList<>(olaylar.keySet());
    }

    public synchronized Map<String, Object> olay(String id) {
        return olaylar.get(id);
    }

    public synchronized List<Map<String, Object>> olaylar() {
        return new ArrayList<>(olaylar.values());
    }

    // ---------------------------------------------------------------- durum okuma (kopya)
    public synchronized List<Gezegen> gezegenler() {
        List<Gezegen> l = new ArrayList<>();
        for (Gezegen g : gezegenler.values()) l.add(g.kopya());
        return l;
    }

    public synchronized Gezegen gezegen(String id) {
        Gezegen g = gezegenler.get(id);
        return g == null ? null : g.kopya();
    }

    public synchronized boolean oyuncuVar(String id) {
        return id != null && gezegenler.containsKey(id);
    }

    public synchronized List<Ordu> ordular() {
        List<Ordu> l = new ArrayList<>();
        for (Ordu o : ordular.values()) l.add(o.kopya());
        return l;
    }

    public synchronized Ordu ordu(String id) {
        Ordu o = ordular.get(id);
        return o == null ? null : o.kopya();
    }

    public synchronized String yildizSahip(int i) {
        if (i < 0 || i >= yildizSahip.length) return "";
        return yildizSahip[i] == null ? "" : yildizSahip[i];
    }

    public synchronized long yildizKoruma(int i) {
        if (i < 0 || i >= yildizKoruma.length) return 0;
        return yildizKoruma[i];
    }

    public synchronized long yildizFetihTs(int i) {
        if (i < 0 || i >= yildizFetihTs.length) return 0;
        return yildizFetihTs[i];
    }

    public synchronized String merkezSahip() {
        return merkezSahip;
    }

    public synchronized long merkezFetihTs() {
        return merkezFetihTs;
    }

    public synchronized long merkezKoruma() {
        return merkezKoruma;
    }

    public synchronized long yildizStok(int i) {
        if (i < 0 || i >= yildizStok.length) return 0;
        return yildizStok[i];
    }

    public synchronized long yildizTeslim(int i) {
        if (i < 0 || i >= yildizTeslim.length) return 0;
        return yildizTeslim[i];
    }

    public synchronized long yildizDonguBas(int i) {
        if (i < 0 || i >= yildizDonguBas.length) return 0;
        return yildizDonguBas[i];
    }

    public synchronized long ilkKur() {
        return ilkKur == Long.MAX_VALUE ? 0 : ilkKur;
    }

    public synchronized int oyuncuYildizSayisi(String id) {
        int s = 0;
        for (int i = 0; i < yildizSahip.length; i++) if (id.equals(yildizSahip[i])) s++;
        return s;
    }

    public synchronized List<Map<String, Object>> paktListesi() {
        List<Map<String, Object>> l = new ArrayList<>();
        for (Map<String, Object> p : paktlar.values()) l.add(new LinkedHashMap<>(p));
        return l;
    }

    public synchronized boolean paktVar(String a, String b) {
        if (a == null || b == null) return false;
        for (Map<String, Object> p : paktlar.values()) {
            if (Boolean.TRUE.equals(p.get("bozuk"))) continue;
            if ((a.equals(p.get("a")) && b.equals(p.get("b")))
                    || (a.equals(p.get("b")) && b.equals(p.get("a")))) return true;
        }
        return false;
    }

    public synchronized List<Map<String, Object>> akisListesi() {
        List<Map<String, Object>> l = new ArrayList<>();
        for (Map<String, Object> m : akis) l.add(new LinkedHashMap<>(m));
        return l;
    }

    // ---------------------------------------------------------------- bonuslar
    public synchronized Bonus bonus(String oyuncu) {
        Bonus b = new Bonus();
        if (oyuncu == null || oyuncu.isEmpty()) return b;
        Galaksi.Yildiz[] ys = Galaksi.uret(galaksi);
        for (int i = 0; i < yildizSahip.length; i++) {
            if (!oyuncu.equals(yildizSahip[i])) continue;
            switch (ys[i].tur) {
                case 0: b.kaynak += Galaksi.TUR_DEGER[0]; break;
                case 1: b.kredi += Galaksi.TUR_DEGER[1]; break;
                case 2: b.saldiri += Galaksi.TUR_DEGER[2]; break;
                case 3: b.savunma += Galaksi.TUR_DEGER[3]; break;
                case 4: b.hiz += Galaksi.TUR_DEGER[4]; break;
                default: b.maden += Galaksi.TUR_DEGER[5]; break;
            }
        }
        if (oyuncu.equals(merkezSahip)) {
            b.kaynak += 0.25;
            b.saldiri += 0.15;
            b.savunma += 0.15;
            b.hiz += 0.10;
        }
        return b;
    }

    /** Oyuncunun toplam askerî gücü: ev garnizonu + tüm ordular. */
    public synchronized double askeriGuc(String oyuncu) {
        double s = 0;
        Gezegen g = gezegenler.get(oyuncu);
        if (g != null) s += g.askeriGuc();
        for (Ordu o : ordular.values()) {
            if (!oyuncu.equals(o.sahip)) continue;
            int[] sv = g == null ? new int[]{1, 1, 1, 1, 1, 1} : g.askerSv;
            for (int i = 0; i < Asker.ID.length; i++) {
                if (o.adet[i] <= 0) continue;
                s += (Asker.SAL[i] + Asker.SAV[i]) * Asker.carpan(sv[i]) * o.adet[i];
            }
        }
        return s;
    }

    // ---------------------------------------------------------------- ilerletme (canlı)
    /** Durumu şu ana taşır: gelen ordular, konuşlanmalar, üretim, madencilik, haraç. */
    public synchronized void ilerlet(long ts) {
        if (ts <= 0) return;
        vadeleriIsle(ts);
        oturHepsi(ts);
        vadeleriIsle(ts);
    }

    // ---------------------------------------------------------------- ticaret / pakt doğrulama
    public synchronized String ticaretHata(Map<String, Object> b) {
        String a = Json.al(b, "a", "");
        String bb = Json.al(b, "b", "");
        if (a.equals(bb)) return "Kendinle ticaret yapamazsın";
        Gezegen ga = gezegenler.get(a);
        Gezegen gb = gezegenler.get(bb);
        if (ga == null) return "Karşı gezegen bulunamadı";
        if (gb == null) return "Senin gezegenin bulunamadı";
        Miktar va = Miktar.oku(b.get("verA"));
        Miktar vb = Miktar.oku(b.get("verB"));
        if (va == null || vb == null || !va.gecerli() || !vb.gecerli() || (va.bos() && vb.bos())) {
            return "Geçersiz miktar";
        }
        if (!ga.yeter(va)) return ga.ad + " tarafı yetersiz";
        if (!gb.yeter(vb)) return gb.ad + " tarafı yetersiz";
        if (!ga.aktarimUygun(va, vb)) return ga.ad + " deposu dolu";
        if (!gb.aktarimUygun(vb, va)) return gb.ad + " deposu dolu";
        return null;
    }

    public synchronized String paktHata(Map<String, Object> b) {
        String a = Json.al(b, "a", "");
        String bb = Json.al(b, "b", "");
        if (a.equals(bb)) return "Kendinle ittifak olmaz";
        if (!gezegenler.containsKey(a)) return "Gezegen bulunamadı";
        if (!gezegenler.containsKey(bb)) return "Karşı gezegen bulunamadı";
        if (paktVar(a, bb)) return "Bu iki gezegen zaten müttefik";
        return null;
    }

    // ================================================================ HESAPLAMA
    private void hesapla() {
        gezegenler = new LinkedHashMap<>();
        ordular = new LinkedHashMap<>();
        paktlar = new LinkedHashMap<>();
        akis = new ArrayList<>();
        yildizSahip = new String[Galaksi.YILDIZ_SAYISI];
        yildizKoruma = new long[Galaksi.YILDIZ_SAYISI];
        yildizFetihTs = new long[Galaksi.YILDIZ_SAYISI];
        yildizStok = new long[Galaksi.YILDIZ_SAYISI];
        yildizTeslim = new long[Galaksi.YILDIZ_SAYISI];
        yildizDonguBas = new long[Galaksi.YILDIZ_SAYISI];
        merkezSahip = "";
        merkezFetihTs = 0;
        merkezKoruma = 0;
        uygulanan = new HashSet<>();
        ilkKur = Long.MAX_VALUE;

        List<Map<String, Object>> sirali = new ArrayList<>(olaylar.values());
        Collections.sort(sirali, new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                int c = Long.compare(Json.sayi(a.get("ts"), 0), Json.sayi(b.get("ts"), 0));
                if (c != 0) return c;
                return String.valueOf(a.get("id")).compareTo(String.valueOf(b.get("id")));
            }
        });
        for (Map<String, Object> ev : sirali) {
            if ("kur".equals(ev.get("t"))) ilkKur = Math.min(ilkKur, Json.sayi(ev.get("ts"), 0));
        }
        for (Map<String, Object> ev : sirali) {
            long ts = Json.sayi(ev.get("ts"), 0);
            try {
                vadeleriIsle(ts);
                oturHepsi(ts);
                if (uygula(ev)) uygulanan.add(String.valueOf(ev.get("id")));
            } catch (Exception ignored) {
            }
        }
        if (akis.size() > 120) akis = new ArrayList<>(akis.subList(akis.size() - 120, akis.size()));
    }

    /** Zamanı gelmiş ordu geçişleri: varış, konuşlanma, eve dönüş. */
    private void vadeleriIsle(long ts) {
        List<String> sil = null;
        for (Ordu o : ordular.values()) {
            if ("yolda".equals(o.durum) && ts >= o.varisTs) {
                if ("yildiz".equals(o.gorev)) {
                    String sahip = o.yildiz >= 0 && o.yildiz < yildizSahip.length ? yildizSahip[o.yildiz] : null;
                    if (o.sahip.equals(sahip)) {
                        o.durum = "konuslu";
                        o.konuslTs = o.varisTs;
                        int yi = o.yildiz;
                        o.konuslBitis = o.varisTs + donguSuresi(yi);
                        if (yildizDonguBas[yi] == 0) yildizDonguBas[yi] = o.varisTs;
                    } else {
                        o.durum = "bekliyor";
                    }
                } else {
                    o.durum = "bekliyor";
                }
            }
            // Kalış süresi dolan yıldız ordusu kendiliğinden eve döner (maden stoğu da o an teslime hazırlanır).
            if ("konuslu".equals(o.durum) && "yildiz".equals(o.gorev) && o.konuslBitis > 0 && ts >= o.konuslBitis) {
                int yi = o.yildiz;
                o.durum = "donuyor";
                o.kalkisTs = o.konuslBitis;
                o.varisTs = ts + donusSuresi(o);
                stokBosalt(yi);
            }
            if ("donuyor".equals(o.durum) && ts >= o.varisTs) {
                Gezegen g = gezegenler.get(o.sahip);
                if (g != null) {
                    for (int i = 0; i < Asker.ID.length; i++) g.asker[i] += o.adet[i];
                }
                if (sil == null) sil = new ArrayList<>();
                sil.add(o.id);
            }
        }
        if (sil != null) for (String id : sil) ordular.remove(id);
    }

    /** Tüm gezegenlerin pasif gelirini ts anına kadar ilerletir. */
    private void oturHepsi(long ts) {
        if (gezegenler.isEmpty()) return;
        Map<String, long[]> transfer = null;
        for (Gezegen g : gezegenler.values()) {
            long delta = ts - g.sonTs;
            if (delta <= 0) continue;
            double dk = delta / 60000.0;
            Bonus b = bonus(g.id);
            long cap = g.kap();
            long[] ek = new long[5];
            for (int i = 0; i < 5; i++) {
                ek[i] = (long) Math.floor(Kurallar.oran(g.bina[i]) * dk * (1.0 + b.kaynak));
            }
            long krediEk = (long) Math.floor(g.gelir() * dk * (1.0 + b.kredi));

            Galaksi.Yildiz[] ys = Galaksi.uret(galaksi);
            for (int i = 0; i < yildizSahip.length; i++) {
                if (!g.id.equals(yildizSahip[i])) continue;
                Galaksi.Yildiz y = ys[i];
                ek[y.maden] += (long) Math.floor(y.zenginlik * 2.5 * dk * (1.0 + b.kaynak));
                krediEk += (long) Math.floor(y.zenginlik * 1.5 * dk * (1.0 + b.kredi));
            }
            // Madencilik: kaynak gezegene değil YILDIZDAKİ STOĞA birikir (döngü dolunca eve gelir).
            // Ordunun konuşlu olduğu zaman aralığı [konuslTs, konuslBitis] ile (sonTs, ts] kesişimi sayılır.
            for (Ordu o : ordular.values()) {
                if (!"yildiz".equals(o.gorev) || o.konuslTs <= 0) continue;
                int yi = o.yildiz;
                if (yi < 0 || yi >= yildizSahip.length) continue;
                if (!g.id.equals(yildizSahip[yi])) continue;
                long bas = Math.max(g.sonTs, o.konuslTs);
                long bit = Math.min(ts, o.konuslBitis > 0 ? o.konuslBitis : ts);
                if (bit <= bas) continue;
                Galaksi.Yildiz y = ys[yi];
                double hiz = Asker.madenHizi(o.adet, g.askerSv) * y.zenginlik * (1.0 + b.maden + b.kaynak);
                long ekS = (long) Math.floor(hiz * (bit - bas) / 60000.0);
                if (ekS > 0) yildizStok[yi] += ekS;
            }
            if (g.haracAlan != null && !g.haracAlan.isEmpty()) {
                if (ts >= g.haracBitis) {
                    g.haracAlan = "";
                    g.haracBitis = 0;
                } else {
                    if (transfer == null) transfer = new LinkedHashMap<>();
                    long[] t = transfer.get(g.haracAlan);
                    if (t == null) {
                        t = new long[5];
                        transfer.put(g.haracAlan, t);
                    }
                    for (int i = 0; i < 5; i++) {
                        long h = (long) Math.floor(ek[i] * Kurallar.HARAC_ORAN);
                        ek[i] -= h;
                        t[i] += h;
                    }
                }
            }
            for (int i = 0; i < 5; i++) g.kaynak[i] = Math.min(cap, g.kaynak[i] + ek[i]);
            g.kredi += krediEk;
            g.sonTs = ts;
        }
        if (transfer != null) {
            for (Map.Entry<String, long[]> e : transfer.entrySet()) {
                Gezegen a = gezegenler.get(e.getKey());
                if (a == null) continue;
                long cap = a.kap();
                for (int i = 0; i < 5; i++) a.kaynak[i] = Math.min(cap, a.kaynak[i] + e.getValue()[i]);
            }
        }
        // ---- yıldız maden stokları: döngü dolunca "teslim"e geçer, depoda yer oldukça eve akar
        Galaksi.Yildiz[] ysS = Galaksi.uret(galaksi);
        for (int i = 0; i < yildizStok.length; i++) {
            String sahip = yildizSahip[i] == null ? "" : yildizSahip[i];
            if (sahip.isEmpty()) continue;
            Gezegen g2 = gezegenler.get(sahip);
            if (g2 == null) continue;
            long dongu = Kurallar.donguMs(ysS[i].zenginlik);
            if (yildizStok[i] > 0) {
                // döngü süresi dolduysa YA DA konuşlu ordu kalmadıysa (çalışan döngü yok) stok teslime geçer
                boolean bitti = yildizDonguBas[i] > 0 ? ts >= yildizDonguBas[i] + dongu : !konusluVar(i);
                if (bitti) {
                    yildizTeslim[i] += yildizStok[i];
                    yildizStok[i] = 0;
                    yildizDonguBas[i] = konusluVar(i) ? ts : 0;
                }
            }
            if (yildizTeslim[i] > 0) {
                int mk = ysS[i].maden;
                long bosluk = Math.max(0, g2.kap() - g2.kaynak[mk]);
                long teslim = Math.min(yildizTeslim[i], bosluk);
                if (teslim > 0) {
                    g2.kaynak[mk] += teslim;
                    yildizTeslim[i] -= teslim;
                }
            }
        }
    }

    /** Yıldızda konuşlu ordu var mı? */
    private boolean konusluVar(int yi) {
        for (Ordu o : ordular.values()) {
            if ("konuslu".equals(o.durum) && "yildiz".equals(o.gorev) && o.yildiz == yi) return true;
        }
        return false;
    }

    /** Yıldızda konuşlu ordu kalmadıysa biriken stok teslime hazırlanır, döngü sıfırlanır. */
    private void stokBosalt(int yi) {
        if (yi < 0 || yi >= yildizStok.length) return;
        if (konusluVar(yi)) return;
        if (yildizStok[yi] > 0) {
            yildizTeslim[yi] += yildizStok[yi];
            yildizStok[yi] = 0;
        }
        yildizDonguBas[yi] = 0;
    }

    /** Yıldızın maden döngüsü: zenginlik 1 → 5 sa, 2 → 10 sa, 3 → 20 sa. */
    private long donguSuresi(int yi) {
        Galaksi.Yildiz z = Galaksi.yildiz(galaksi, yi);
        return Kurallar.donguMs(z == null ? 1 : z.zenginlik);
    }

    // ================================================================ OLAYLAR
    private boolean uygula(Map<String, Object> ev) {
        String t = String.valueOf(ev.get("t"));
        String n = String.valueOf(ev.get("n"));
        long ts = Json.sayi(ev.get("ts"), 0);
        Object bo = ev.get("b");
        if (!(bo instanceof Map)) return false;
        Map<String, Object> b = cast(bo);
        Gezegen g = gezegenler.get(n);

        if ("kur".equals(t)) {
            if (g != null) return false;
            Gezegen yeni = new Gezegen();
            yeni.id = n;
            yeni.ad = Kurallar.kisalt(Json.al(b, "ad", "Gezegen"), 22);
            if (yeni.ad.isEmpty()) yeni.ad = "Gezegen";
            yeni.renk = (int) Math.max(0, Math.min(7, Json.sayi(b.get("renk"), 0)));
            yeni.sonTs = ts;
            yeni.kredi = Kurallar.BAS_KREDI;
            long cap = yeni.kap();
            for (int i = 0; i < 5; i++) yeni.kaynak[i] = Math.min(cap, Kurallar.BAS_KAYNAK[i]);
            yeni.asker[Asker.LEJYON] = 12;
            if (ilkKur < Long.MAX_VALUE && ts > ilkKur) {
                long dk = Math.min(Kurallar.TELAFI_DAKIKA, (ts - ilkKur) / 60000);
                if (dk > 0) {
                    yeni.kredi += 150 * dk;
                    for (int i = 0; i < 5; i++) {
                        yeni.kaynak[i] = Math.min(cap, yeni.kaynak[i] + 25 * dk);
                    }
                }
            }
            gezegenler.put(n, yeni);
            akisEkle(ts, yeni.ad + " galaksiye indi", "kur");
            return true;
        }

        if ("ad".equals(t)) {
            if (g == null) return false;
            String y = Kurallar.kisalt(Json.al(b, "ad", ""), 22);
            if (y.isEmpty()) return false;
            g.ad = y;
            akisEkle(ts, y + " adını değiştirdi", "ad");
            return true;
        }

        if ("yukselt".equals(t)) {
            if (g == null) return false;
            int i = (int) Json.sayi(b.get("b"), -1);
            if (i < 0 || i >= Kurallar.BINA_SAYISI) return false;
            if (g.bina[i] >= Kurallar.MAX_SEVIYE) return false;
            int sv = g.bina[i];
            long km = Kurallar.krediMaliyet(sv);
            long am = Kurallar.anaMaliyet(sv);
            long ym = Kurallar.yanMaliyet(sv);
            int ai = Kurallar.ANA[i];
            int yi = Kurallar.YAN[i];
            if (g.kredi < km || g.kaynak[ai] < am || g.kaynak[yi] < ym) return false;
            g.kredi -= km;
            g.kaynak[ai] -= am;
            g.kaynak[yi] -= ym;
            g.bina[i]++;
            akisEkle(ts, g.ad + " · " + Kurallar.BINA_AD[i] + " sv. " + g.bina[i], "yukselt");
            return true;
        }

        if ("asker-uret".equals(t)) {
            if (g == null) return false;
            int tip = Asker.tip(Json.al(b, "tip", ""));
            long adet = Json.sayi(b.get("adet"), 0);
            if (tip < 0 || adet <= 0 || adet > 1_000_000) return false;
            if (g.bina[Kurallar.Kisla] < Asker.KISLA_GEREK[tip]) return false;
            long kredi = Asker.uretimKredi(tip, adet);
            long[] r = Asker.uretimKaynak(tip, adet);
            if (g.kredi < kredi) return false;
            for (int i = 0; i < 5; i++) if (g.kaynak[i] < r[i]) return false;
            g.kredi -= kredi;
            for (int i = 0; i < 5; i++) g.kaynak[i] -= r[i];
            g.asker[tip] += adet;
            akisEkle(ts, g.ad + " · " + adet + " " + Asker.AD[tip] + " üretti", "asker");
            return true;
        }

        if ("asker-yukselt".equals(t)) {
            if (g == null) return false;
            int tip = Asker.tip(Json.al(b, "tip", ""));
            if (tip < 0) return false;
            int sv = g.askerSv[tip];
            if (sv >= Asker.MAX_SV) return false;
            if (sv >= g.bina[Kurallar.Kisla]) return false;
            long kredi = Asker.yukseltKredi(tip, sv);
            long[] r = Asker.yukseltKaynak(tip, sv);
            if (g.kredi < kredi) return false;
            for (int i = 0; i < 5; i++) if (g.kaynak[i] < r[i]) return false;
            g.kredi -= kredi;
            for (int i = 0; i < 5; i++) g.kaynak[i] -= r[i];
            g.askerSv[tip] = sv + 1;
            akisEkle(ts, g.ad + " · " + Asker.AD[tip] + " seviyesi " + (sv + 1), "asker");
            return true;
        }

        if ("ordu-yolla".equals(t)) {
            if (g == null) return false;
            String id = Json.al(b, "id", "");
            if (id.isEmpty() || id.length() > 24 || ordular.containsKey(id)) return false;
            String gorev = Json.al(b, "gorev", "");
            long[] adet = diziOku(b.get("adet"), Asker.ID.length);
            if (adet == null || Asker.toplam(adet) <= 0) return false;
            for (int i = 0; i < Asker.ID.length; i++) {
                if (adet[i] < 0 || adet[i] > g.asker[i]) return false;
            }
            int y = (int) Json.sayi(b.get("y"), -1);
            String hedef = Json.al(b, "oyuncu", "");
            double mesafe;
            if ("yildiz".equals(gorev)) {
                if (y < 0 || y >= yildizSahip.length) return false;
                if (yildizKoruma[y] > ts) return false;
                Galaksi.Yildiz z = Galaksi.yildiz(galaksi, y);
                if (z == null) return false;
                mesafe = Galaksi.mesafe(z, Galaksi.anaGezegen(n));
            } else if ("merkez".equals(gorev)) {
                mesafe = Galaksi.merkezMesafe(Galaksi.anaGezegen(n));
            } else if ("gezegen".equals(gorev)) {
                if (!gezegenler.containsKey(hedef) || hedef.equals(n)) return false;
                if (paktVar(n, hedef)) return false;
                mesafe = Galaksi.mesafe(Galaksi.anaGezegen(n), Galaksi.anaGezegen(hedef));
            } else {
                return false;
            }
            double hiz = Asker.orduHizi(adet) * (1.0 + bonus(n).hiz);
            long sure = Galaksi.yolSuresiMs(hiz, mesafe);
            for (int i = 0; i < Asker.ID.length; i++) g.asker[i] -= adet[i];
            Ordu o = new Ordu();
            o.id = id;
            o.sahip = n;
            System.arraycopy(adet, 0, o.adet, 0, Asker.ID.length);
            o.gorev = gorev;
            o.yildiz = y;
            o.hedef = hedef;
            o.kalkisTs = ts;
            o.varisTs = ts + sure;
            o.durum = "yolda";
            ordular.put(id, o);
            akisEkle(ts, g.ad + " ordu yolladı: " + orduHedefAdi(o), "ordu");
            return true;
        }

        if ("ordu-geri".equals(t)) {
            Ordu o = ordular.get(Json.al(b, "id", ""));
            if (o == null || !n.equals(o.sahip)) return false;
            if ("donuyor".equals(o.durum)) return false;
            long sure;
            if ("yolda".equals(o.durum)) {
                sure = Math.max(4000L, ts - o.kalkisTs);
            } else {
                sure = geriSuresi(o, ts);
            }
            boolean konusluydu = "konuslu".equals(o.durum) && "yildiz".equals(o.gorev);
            o.durum = "donuyor";
            o.kalkisTs = ts;
            o.varisTs = ts + sure;
            if (konusluydu) {
                if (o.konuslBitis <= 0 || o.konuslBitis > ts) o.konuslBitis = ts;
                stokBosalt(o.yildiz);
            }
            akisEkle(ts, g == null ? n : g.ad + " ordusunu geri çağırdı", "ordu");
            return true;
        }

        if ("savas".equals(t)) {
            Ordu o = ordular.get(Json.al(b, "id", ""));
            if (o == null || !n.equals(o.sahip)) return false;
            if (!"bekliyor".equals(o.durum)) return false;
            if (ts < o.varisTs) return false;
            if ("gezegen".equals(o.gorev)) return savasGezegen(o, ev, ts);
            if ("merkez".equals(o.gorev)) return savasMerkez(o, ev, ts);
            if ("yildiz".equals(o.gorev)) return savasYildiz(o, ev, ts);
            return false;
        }

        if ("ticaret".equals(t)) {
            String a = Json.al(b, "a", "");
            String bb = Json.al(b, "b", "");
            Gezegen ga = gezegenler.get(a);
            Gezegen gb = gezegenler.get(bb);
            if (ga == null || gb == null || a.equals(bb)) return false;
            if (Json.sayi(b.get("ts"), -1) != ts) return false;
            Miktar va = Miktar.oku(b.get("verA"));
            Miktar vb = Miktar.oku(b.get("verB"));
            if (va == null || vb == null || !va.gecerli() || !vb.gecerli() || (va.bos() && vb.bos())) return false;
            if (!ga.yeter(va) || !gb.yeter(vb)) return false;
            if (!ga.aktarimUygun(va, vb) || !gb.aktarimUygun(vb, va)) return false;
            ga.uygulaAktarim(va, vb);
            gb.uygulaAktarim(vb, va);
            akisEkle(ts, ga.ad + " ↔ " + gb.ad + ": " + va.metin() + " ↔ " + vb.metin(), "ticaret");
            return true;
        }

        if ("pakt".equals(t)) {
            String a = Json.al(b, "a", "");
            String bb = Json.al(b, "b", "");
            Gezegen ga = gezegenler.get(a);
            Gezegen gb = gezegenler.get(bb);
            if (ga == null || gb == null || a.equals(bb)) return false;
            if (Json.sayi(b.get("ts"), -1) != ts) return false;
            if (paktVar(a, bb)) return false;
            String pad = Kurallar.kisalt(Json.al(b, "ad", "İttifak"), 24);
            if (pad.isEmpty()) pad = "İttifak";
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("id", String.valueOf(ev.get("id")));
            p.put("a", a);
            p.put("b", bb);
            p.put("ad", pad);
            p.put("renk", (int) Math.max(0, Math.min(7, Json.sayi(b.get("renk"), 0))));
            p.put("ts", ts);
            p.put("bozuk", false);
            p.put("bozTs", 0L);
            paktlar.put(String.valueOf(ev.get("id")), p);
            akisEkle(ts, ga.ad + " ⇄ " + gb.ad + " ittifak: «" + pad + "»", "pakt");
            return true;
        }

        if ("pakt-boz".equals(t)) {
            String pid = Json.al(b, "p", "");
            Map<String, Object> p = paktlar.get(pid);
            if (p == null || Boolean.TRUE.equals(p.get("bozuk"))) return false;
            String a = String.valueOf(p.get("a"));
            String bb = String.valueOf(p.get("b"));
            if (!n.equals(a) && !n.equals(bb)) return false;
            p.put("bozuk", true);
            p.put("bozTs", ts);
            akisEkle(ts, (g == null ? n : g.ad) + ", «" + p.get("ad") + "» ittifakını bozdu", "pakt");
            return true;
        }

        return false;
    }

    // ================================================================ SAVAŞ
    private boolean savasYildiz(Ordu o, Map<String, Object> ev, long ts) {
        int yi = o.yildiz;
        Galaksi.Yildiz z = Galaksi.yildiz(galaksi, yi);
        if (z == null) return false;
        String mevcut = yildizSahip[yi] == null ? "" : yildizSahip[yi];
        if (o.sahip.equals(mevcut)) return false;
        if (yildizKoruma[yi] > ts) return false;
        Gezegen saldiran = gezegenler.get(o.sahip);
        if (saldiran == null) return false;

        double A = saldiriPuani(o, saldiran, true);
        double D;
        if (mevcut.isEmpty()) {
            D = z.savunma;
        } else {
            D = yildizGarnizonPuani(mevcut, yi) * (1.0 + bonus(mevcut).savunma);
        }
        String evId = String.valueOf(ev.get("id"));
        double Ap = A * (0.9 + 0.2 * rnd01(evId, 1));
        double Dp = D * (0.9 + 0.2 * rnd01(evId, 2));

        if (Ap > Dp) {
            double oran = Ap + Dp > 0 ? Dp / (Ap + Dp) : 0;
            double kayip = Math.min(0.80, 0.25 + 0.5 * oran);
            if (komandoVar(o)) kayip *= 0.85;
            kayipUygula(o, kayip);
            if (!mevcut.isEmpty()) yildizGarnizonTemizle(yi, mevcut);
            yildizSahip[yi] = o.sahip;
            yildizKoruma[yi] = ts + Kurallar.KORUMA_GUN * Kurallar.GUN_MS;
            yildizFetihTs[yi] = ts;
            o.durum = "konuslu";
            o.konuslTs = ts;
            o.konuslBitis = ts + donguSuresi(yi);
            if (yildizDonguBas[yi] == 0) yildizDonguBas[yi] = ts;
            o.savasOldu = true;
            o.kazandi = true;
            if (o.toplam() <= 0) ordular.remove(o.id);
            akisEkle(ts, saldiran.ad + " · " + z.ad + " yıldızını ele geçirdi (" + Kurallar.KORUMA_GUN + " gün koruma)", "fetih");
        } else {
            double oran = Ap + Dp > 0 ? Ap / (Ap + Dp) : 0;
            double kayip = Math.min(0.95, 0.55 + 0.35 * oran);
            kayipUygula(o, kayip);
            if (!mevcut.isEmpty()) yildizGarnizonKayip(yi, mevcut, 0.15 + 0.25 * oran);
            o.savasOldu = true;
            o.kazandi = false;
            if (o.toplam() <= 0) {
                ordular.remove(o.id);
            } else {
                o.durum = "donuyor";
                o.kalkisTs = ts;
                o.varisTs = ts + donusSuresi(o);
            }
            akisEkle(ts, saldiran.ad + " · " + z.ad + " saldırısı püskürtüldü", "savas");
        }
        return true;
    }

    private boolean savasMerkez(Ordu o, Map<String, Object> ev, long ts) {
        if (!Galaksi.hucumGunu(ts, ilkKur == Long.MAX_VALUE ? 0 : ilkKur)) return false;
        String mevcut = merkezSahip == null ? "" : merkezSahip;
        if (o.sahip.equals(mevcut)) return false;
        if (merkezKoruma > ts) return false;
        Gezegen saldiran = gezegenler.get(o.sahip);
        if (saldiran == null) return false;

        double A = saldiriPuani(o, saldiran, true);
        double D;
        if (mevcut.isEmpty()) {
            D = Galaksi.MERKEZ_SAVUNMA;
        } else {
            D = (merkezGarnizonPuani(mevcut) + 800.0) * (1.0 + bonus(mevcut).savunma);
        }
        String evId = String.valueOf(ev.get("id"));
        double Ap = A * (0.9 + 0.2 * rnd01(evId, 3));
        double Dp = D * (0.9 + 0.2 * rnd01(evId, 4));

        if (Ap > Dp) {
            double oran = Ap + Dp > 0 ? Dp / (Ap + Dp) : 0;
            double kayip = Math.min(0.80, 0.25 + 0.5 * oran);
            if (komandoVar(o)) kayip *= 0.85;
            kayipUygula(o, kayip);
            if (!mevcut.isEmpty()) merkezGarnizonTemizle(mevcut);
            merkezSahip = o.sahip;
            merkezFetihTs = ts;
            merkezKoruma = ts + Kurallar.KORUMA_GUN * Kurallar.GUN_MS;
            o.durum = "konuslu";
            o.konuslTs = ts;
            o.savasOldu = true;
            o.kazandi = true;
            if (o.toplam() <= 0) ordular.remove(o.id);
            akisEkle(ts, "★ " + saldiran.ad + " GALAKTİK MERKEZ'İ ELE GEÇİRDİ ★", "merkez");
        } else {
            double oran = Ap + Dp > 0 ? Ap / (Ap + Dp) : 0;
            double kayip = Math.min(0.95, 0.55 + 0.35 * oran);
            kayipUygula(o, kayip);
            if (!mevcut.isEmpty()) merkezGarnizonKayip(mevcut, 0.15 + 0.25 * oran);
            o.savasOldu = true;
            o.kazandi = false;
            if (o.toplam() <= 0) {
                ordular.remove(o.id);
            } else {
                o.durum = "donuyor";
                o.kalkisTs = ts;
                o.varisTs = ts + donusSuresi(o);
            }
            akisEkle(ts, saldiran.ad + " · Galaktik Merkez saldırısı püskürtüldü", "savas");
        }
        return true;
    }

    private boolean savasGezegen(Ordu o, Map<String, Object> ev, long ts) {
        Gezegen dg = gezegenler.get(o.hedef);
        Gezegen saldiran = gezegenler.get(o.sahip);
        if (dg == null || saldiran == null || o.hedef.equals(o.sahip)) return false;
        if (paktVar(o.sahip, o.hedef)) return false;
        if (o.sahip.equals(dg.haracAlan) && ts < dg.haracBitis) return false;

        double A = saldiriPuani(o, saldiran, false);
        double D = dg.garnizonSavunma() * (1.0 + bonus(dg.id).savunma)
                + Kurallar.kaleSavunma(dg.bina[Kurallar.Kale]);
        String evId = String.valueOf(ev.get("id"));
        double Ap = A * (0.9 + 0.2 * rnd01(evId, 5));
        double Dp = D * (0.9 + 0.2 * rnd01(evId, 6));

        if (Ap > Dp) {
            double oran = Ap + Dp > 0 ? Dp / (Ap + Dp) : 0;
            double kayip = Math.min(0.80, 0.25 + 0.5 * oran);
            if (komandoVar(o)) kayip *= 0.85;
            kayipUygula(o, kayip);
            double pay = komandoVar(o) ? 0.30 : 0.20;
            long cap = saldiran.kap();
            for (int i = 0; i < 5; i++) {
                long al = (long) Math.floor(dg.kaynak[i] * pay);
                dg.kaynak[i] -= al;
                saldiran.kaynak[i] = Math.min(cap, saldiran.kaynak[i] + al);
            }
            long alK = (long) Math.floor(dg.kredi * pay);
            dg.kredi -= alK;
            saldiran.kredi += alK;
            for (int i = 0; i < Asker.ID.length; i++) dg.asker[i] -= (long) Math.floor(dg.asker[i] * 0.30);
            dg.haracAlan = o.sahip;
            dg.haracBitis = ts + Kurallar.HARAC_GUN * Kurallar.GUN_MS;
            o.savasOldu = true;
            o.kazandi = true;
            if (o.toplam() <= 0) {
                ordular.remove(o.id);
            } else {
                o.durum = "donuyor";
                o.kalkisTs = ts;
                o.varisTs = ts + donusSuresi(o);
            }
            akisEkle(ts, saldiran.ad + " · " + dg.ad + " gezegenini yağmaladı, haraç bağladı (1 gün)", "savas");
        } else {
            double oran = Ap + Dp > 0 ? Ap / (Ap + Dp) : 0;
            double kayip = Math.min(0.95, 0.55 + 0.35 * oran);
            kayipUygula(o, kayip);
            double dkay = 0.15 + 0.25 * oran;
            for (int i = 0; i < Asker.ID.length; i++) dg.asker[i] -= (long) Math.floor(dg.asker[i] * dkay);
            o.savasOldu = true;
            o.kazandi = false;
            if (o.toplam() <= 0) {
                ordular.remove(o.id);
            } else {
                o.durum = "donuyor";
                o.kalkisTs = ts;
                o.varisTs = ts + donusSuresi(o);
            }
            akisEkle(ts, saldiran.ad + " · " + dg.ad + " saldırısı püskürtüldü", "savas");
        }
        return true;
    }

    // ---------------------------------------------------------------- savaş yardımcıları
    private double saldiriPuani(Ordu o, Gezegen saldiran, boolean yildizSavunmasi) {
        double atk = 0;
        for (int i = 0; i < Asker.ID.length; i++) {
            if (o.adet[i] <= 0) continue;
            atk += Asker.saldiriGuc(i, o.adet[i], saldiran.askerSv[i]) * Asker.ozelSaldiri(i, yildizSavunmasi);
        }
        return atk * (1.0 + bonus(o.sahip).saldiri);
    }

    private static boolean komandoVar(Ordu o) {
        return o.adet[Asker.KOMANDO] > 0;
    }

    private static void kayipUygula(Ordu o, double oran) {
        if (oran < 0) oran = 0;
        if (oran > 0.99) oran = 0.99;
        long once = o.toplam();
        for (int i = 0; i < Asker.ID.length; i++) {
            o.adet[i] = (long) Math.floor(o.adet[i] * (1.0 - oran));
        }
        if (once > 0 && o.toplam() == 0) {
            // tamamen yok olmasın: bir birlik kalır
            int en = 0;
            for (int i = 1; i < Asker.ID.length; i++) if (o.adet[i] > o.adet[en]) en = i;
            o.adet[en] = 1;
        }
    }

    private double hiz(Ordu o, Gezegen g) {
        int[] sv = g == null ? new int[]{1, 1, 1, 1, 1, 1} : g.askerSv;
        double[] ad = new double[Asker.ID.length];
        for (int i = 0; i < Asker.ID.length; i++) ad[i] = o.adet[i];
        double h = 0, t = 0;
        for (int i = 0; i < Asker.ID.length; i++) {
            if (ad[i] <= 0) continue;
            double hi = Asker.HIZ[i] * (i == Asker.AKINCI ? 1.35 : 1.0);
            h += hi * ad[i];
            t += ad[i];
        }
        return (t > 0 ? h / t : Asker.HIZ[0]) * (1.0 + bonus(o.sahip).hiz);
    }

    private long donusSuresi(Ordu o) {
        Gezegen g = gezegenler.get(o.sahip);
        double[] ev = Galaksi.anaGezegen(o.sahip);
        double mesafe;
        if ("yildiz".equals(o.gorev)) {
            Galaksi.Yildiz z = Galaksi.yildiz(galaksi, o.yildiz);
            mesafe = z == null ? 0 : Galaksi.mesafe(z, ev);
        } else if ("merkez".equals(o.gorev)) {
            mesafe = Galaksi.merkezMesafe(ev);
        } else {
            mesafe = Galaksi.mesafe(ev, Galaksi.anaGezegen(o.hedef));
        }
        return Galaksi.yolSuresiMs(hiz(o, g), mesafe);
    }

    private long geriSuresi(Ordu o, long ts) {
        return donusSuresi(o);
    }

    /** Yıldıza konuşlu orduların savunma puanı (zenginlik tabanı dahil). */
    private double yildizGarnizonPuani(String sahip, int yi) {
        Gezegen g = gezegenler.get(sahip);
        if (g == null) return 0;
        double s = 0;
        for (Ordu o : ordular.values()) {
            if (!sahip.equals(o.sahip) || !"konuslu".equals(o.durum)) continue;
            if (!"yildiz".equals(o.gorev) || o.yildiz != yi) continue;
            for (int i = 0; i < Asker.ID.length; i++) {
                if (o.adet[i] <= 0) continue;
                s += Asker.savunmaGuc(i, o.adet[i], g.askerSv[i]) * Asker.ozelSavunma(i);
            }
        }
        Galaksi.Yildiz z = Galaksi.yildiz(galaksi, yi);
        if (z != null) s += z.zenginlik * 60;
        return s;
    }

    private void yildizGarnizonTemizle(int yi, String sahip) {
        List<String> sil = null;
        for (Ordu o : ordular.values()) {
            if (!sahip.equals(o.sahip) || !"konuslu".equals(o.durum)) continue;
            if (!"yildiz".equals(o.gorev) || o.yildiz != yi) continue;
            if (sil == null) sil = new ArrayList<>();
            sil.add(o.id);
        }
        if (sil != null) for (String id : sil) ordular.remove(id);
    }

    private void yildizGarnizonKayip(int yi, String sahip, double oran) {
        List<String> sil = null;
        for (Ordu o : ordular.values()) {
            if (!sahip.equals(o.sahip) || !"konuslu".equals(o.durum)) continue;
            if (!"yildiz".equals(o.gorev) || o.yildiz != yi) continue;
            kayipUygula(o, oran);
            if (o.toplam() <= 0) {
                if (sil == null) sil = new ArrayList<>();
                sil.add(o.id);
            }
        }
        if (sil != null) for (String id : sil) ordular.remove(id);
    }

    private double merkezGarnizonPuani(String sahip) {
        Gezegen g = gezegenler.get(sahip);
        if (g == null) return 0;
        double s = 0;
        for (Ordu o : ordular.values()) {
            if (!sahip.equals(o.sahip) || !"konuslu".equals(o.durum)) continue;
            if (!"merkez".equals(o.gorev)) continue;
            for (int i = 0; i < Asker.ID.length; i++) {
                if (o.adet[i] <= 0) continue;
                s += Asker.savunmaGuc(i, o.adet[i], g.askerSv[i]) * Asker.ozelSavunma(i);
            }
        }
        return s;
    }

    private void merkezGarnizonTemizle(String sahip) {
        List<String> sil = null;
        for (Ordu o : ordular.values()) {
            if (!sahip.equals(o.sahip) || !"konuslu".equals(o.durum)) continue;
            if (!"merkez".equals(o.gorev)) continue;
            if (sil == null) sil = new ArrayList<>();
            sil.add(o.id);
        }
        if (sil != null) for (String id : sil) ordular.remove(id);
    }

    private void merkezGarnizonKayip(String sahip, double oran) {
        List<String> sil = null;
        for (Ordu o : ordular.values()) {
            if (!sahip.equals(o.sahip) || !"konuslu".equals(o.durum)) continue;
            if (!"merkez".equals(o.gorev)) continue;
            kayipUygula(o, oran);
            if (o.toplam() <= 0) {
                if (sil == null) sil = new ArrayList<>();
                sil.add(o.id);
            }
        }
        if (sil != null) for (String id : sil) ordular.remove(id);
    }

    private static double rnd01(String s, int tuz) {
        int h = 0x811c9dc5 ^ tuz;
        for (int i = 0; i < s.length(); i++) {
            h ^= s.charAt(i);
            h *= 0x01000193;
        }
        h ^= h >>> 16;
        h *= 0x7feb352d;
        h ^= h >>> 15;
        h *= 0x846ca68b;
        h ^= h >>> 16;
        return (h & 0xffffffffL) / 4294967296.0;
    }

    private String orduHedefAdi(Ordu o) {
        if ("merkez".equals(o.gorev)) return Galaksi.MERKEZ_AD;
        if ("yildiz".equals(o.gorev)) {
            Galaksi.Yildiz z = Galaksi.yildiz(galaksi, o.yildiz);
            return z == null ? ("yıldız #" + o.yildiz) : z.ad;
        }
        Gezegen g = gezegenler.get(o.hedef);
        return g == null ? "gezegen" : g.ad;
    }

    private void akisEkle(long ts, String metin, String tur) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ts", ts);
        m.put("tur", tur);
        m.put("metin", metin);
        akis.add(m);
    }

    private static long[] diziOku(Object o, int n) {
        if (!(o instanceof Iterable)) {
            if (o instanceof long[]) {
                long[] a = (long[]) o;
                long[] r = new long[n];
                for (int i = 0; i < n && i < a.length; i++) r[i] = a[i];
                return r;
            }
            if (o instanceof int[]) {
                int[] a = (int[]) o;
                long[] r = new long[n];
                for (int i = 0; i < n && i < a.length; i++) r[i] = a[i];
                return r;
            }
            return null;
        }
        long[] r = new long[n];
        int i = 0;
        for (Object v : (Iterable<?>) o) {
            if (i >= n) break;
            r[i++] = Json.sayi(v, 0);
        }
        return r;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Object o) {
        return (Map<String, Object>) o;
    }
}
