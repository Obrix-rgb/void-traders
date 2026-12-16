package dev.obrix.voidtraders;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dağıtık olay defteri. Olaylar imzalıdır; her eş aynı sırayla (ts, id) uygular,
 * böylece merkezî sunucu olmadan tüm gezegenler aynı duruma ulaşır.
 */
public final class Defter {
    public interface Depo {
        String oku();

        void yaz(String json);
    }

    public interface Gozlemci {
        void degisti();
    }

    private final Depo depo;
    private Gozlemci gozlemci;
    private final LinkedHashMap<String, Map<String, Object>> olaylar = new LinkedHashMap<>();
    private LinkedHashMap<String, Gezegen> gezegenler = new LinkedHashMap<>();
    private LinkedHashMap<String, Map<String, Object>> paktlar = new LinkedHashMap<>();
    private ArrayList<Map<String, Object>> akis = new ArrayList<>();

    public Defter(Depo depo) {
        this.depo = depo;
    }

    public void gozlemci(Gozlemci g) {
        this.gozlemci = g;
    }

    public synchronized int yukle() {
        String s = depo == null ? null : depo.oku();
        int n = 0;
        if (s != null && !s.isEmpty()) {
            Map<String, Object> kok = Json.nesneOku(s);
            for (Object o : Json.alDizi(kok, "olaylar")) {
                if (!(o instanceof Map)) continue;
                Map<String, Object> ev = cast(o);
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
        return "ok";
    }

    public synchronized void kaydet() {
        if (depo == null) return;
        Map<String, Object> kok = new LinkedHashMap<>();
        kok.put("surum", 1L);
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

    public synchronized List<Gezegen> gezegenler() {
        List<Gezegen> l = new ArrayList<>();
        for (Gezegen g : gezegenler.values()) l.add(g.kopya());
        return l;
    }

    public synchronized Gezegen gezegen(String id) {
        Gezegen g = gezegenler.get(id);
        return g == null ? null : g.kopya();
    }

    public synchronized List<Map<String, Object>> paktListesi() {
        List<Map<String, Object>> l = new ArrayList<>();
        for (Map<String, Object> p : paktlar.values()) l.add(new LinkedHashMap<>(p));
        return l;
    }

    public synchronized List<Map<String, Object>> akisListesi() {
        List<Map<String, Object>> l = new ArrayList<>();
        for (Map<String, Object> m : akis) l.add(new LinkedHashMap<>(m));
        return l;
    }

    /** Ticaret sözleşmesini uygulamadan önce doğrular; hata metni ya da null döner. */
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
        long ts = Json.sayi(b.get("ts"), 0);
        Gezegen ca = ga.kopya();
        Gezegen cb = gb.kopya();
        ca.otur(ts);
        cb.otur(ts);
        if (!ca.yeter(va)) return ga.ad + " tarafı yetersiz";
        if (!cb.yeter(vb)) return gb.ad + " tarafı yetersiz";
        if (!ca.aktarimUygun(va, vb)) return ga.ad + " deposu dolu";
        if (!cb.aktarimUygun(vb, va)) return gb.ad + " deposu dolu";
        return null;
    }

    /** İttifak sözleşmesini doğrular; hata metni ya da null döner. */
    public synchronized String paktHata(Map<String, Object> b) {
        String a = Json.al(b, "a", "");
        String bb = Json.al(b, "b", "");
        if (a.equals(bb)) return "Kendinle ittifak olmaz";
        if (!gezegenler.containsKey(a)) return "Gezegen bulunamadı";
        if (!gezegenler.containsKey(bb)) return "Karşı gezegen bulunamadı";
        for (Map<String, Object> p : paktlar.values()) {
            if (Boolean.TRUE.equals(p.get("bozuk"))) continue;
            boolean ayni = (a.equals(p.get("a")) && bb.equals(p.get("b")))
                    || (a.equals(p.get("b")) && bb.equals(p.get("a")));
            if (ayni) return "Bu iki gezegen zaten müttefik";
        }
        return null;
    }

    // ------------------------------------------------------------------
    private void hesapla() {
        gezegenler = new LinkedHashMap<>();
        paktlar = new LinkedHashMap<>();
        akis = new ArrayList<>();
        List<Map<String, Object>> sirali = new ArrayList<>(olaylar.values());
        Collections.sort(sirali, new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> a, Map<String, Object> b) {
                int c = Long.compare(Json.sayi(a.get("ts"), 0), Json.sayi(b.get("ts"), 0));
                if (c != 0) return c;
                return String.valueOf(a.get("id")).compareTo(String.valueOf(b.get("id")));
            }
        });
        long ilkKur = Long.MAX_VALUE;
        for (Map<String, Object> ev : sirali) {
            if ("kur".equals(ev.get("t"))) ilkKur = Math.min(ilkKur, Json.sayi(ev.get("ts"), 0));
        }
        for (Map<String, Object> ev : sirali) {
            try {
                uygula(ev, ilkKur);
            } catch (Exception ignored) {
            }
        }
        if (akis.size() > 80) akis = new ArrayList<>(akis.subList(akis.size() - 80, akis.size()));
    }

    private boolean uygula(Map<String, Object> ev, long ilkKur) {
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
            long cap = Kurallar.kapasite(1);
            for (int i = 0; i < 5; i++) yeni.kaynak[i] = Math.min(cap, Kurallar.BAS_KAYNAK[i]);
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
            akisEkle(ts, yeni.ad + " gezegene indi", "kur");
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
            if (i < 0 || i > 5) return false;
            if (g.bina[i] >= Kurallar.MAX_SEVIYE) return false;
            g.otur(ts);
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
            ga.otur(ts);
            gb.otur(ts);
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
            for (Map<String, Object> p : paktlar.values()) {
                if (Boolean.TRUE.equals(p.get("bozuk"))) continue;
                boolean ayni = (a.equals(p.get("a")) && bb.equals(p.get("b")))
                        || (a.equals(p.get("b")) && bb.equals(p.get("a")));
                if (ayni) return false;
            }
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

    private void akisEkle(long ts, String metin, String tur) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ts", ts);
        m.put("tur", tur);
        m.put("metin", metin);
        akis.add(m);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Object o) {
        return (Map<String, Object>) o;
    }
}
