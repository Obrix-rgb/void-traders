import dev.obrix.voidtraders.Defter;
import dev.obrix.voidtraders.Gezegen;
import dev.obrix.voidtraders.Json;
import dev.obrix.voidtraders.Kimlik;
import dev.obrix.voidtraders.Kripto;
import dev.obrix.voidtraders.Miktar;
import dev.obrix.voidtraders.Olay;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TestCekirdek {
    static int gecen = 0, kalan = 0;

    static void ok(boolean k, String ad) {
        if (k) {
            gecen++;
            System.out.println("  gecti: " + ad);
        } else {
            kalan++;
            System.out.println("  KALDI: " + ad);
        }
    }

    static final class Bellek implements Defter.Depo {
        String s;

        public String oku() {
            return s;
        }

        public void yaz(String j) {
            s = j;
        }
    }

    static Map<String, Object> kur(Kimlik k, String ad, int renk, long ts) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("ad", ad);
        b.put("renk", renk);
        return Olay.tek("kur", b, k, ts);
    }

    static Map<String, Object> miktar(long kredi, long... r) {
        Miktar m = new Miktar();
        m.kredi = kredi;
        for (int i = 0; i < 5; i++) m.r[i] = i < r.length ? r[i] : 0;
        return m.json();
    }

    static Map<String, Object> ticaret(Kimlik a, Kimlik b, long ts, Map verA, Map verB) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("a", a.dugumId);
        body.put("b", b.dugumId);
        body.put("ts", ts);
        body.put("verA", verA);
        body.put("verB", verB);
        body.put("teklif", "t" + ts);
        String metin = Olay.ciftMetin(body);
        String sa = a.imzala(metin);
        String sb = b.imzala(metin);
        return Olay.cift("ticaret", body, a.dugumId, a.pubB64, b.dugumId, b.pubB64, sa, sb);
    }

    public static void main(String[] args) throws Exception {
        Kimlik A = Kimlik.uret();
        Kimlik B = Kimlik.uret();
        Kimlik C = Kimlik.uret();
        ok(A.dugumId.length() == 16, "dugumId 16 hex");
        ok(!A.dugumId.equals(B.dugumId), "farkli dugum kimlikleri");

        String imza = A.imzala("merhaba");
        ok(Kripto.dogrula(A.acik, "merhaba", imza), "imza dogrulandi");
        ok(!Kripto.dogrula(B.acik, "merhaba", imza), "yanlis anahtarla dogrulanmaz");
        ok(!Kripto.dogrula(A.acik, "merhaba!", imza), "degistirilmis metin reddedilir");
        ok(Kripto.dugumId(A.pubB64).equals(A.dugumId), "pubB64 -> dugumId ayni");
        ok(Kripto.hexCoz(Kripto.hex(Kripto.sha256("x"))).length == 32, "hex gidis-donus");

        Map<String, Object> m1 = new LinkedHashMap<>();
        m1.put("b", 2L);
        m1.put("a", 1L);
        Map<String, Object> m2 = new LinkedHashMap<>();
        m2.put("a", 1L);
        m2.put("b", 2L);
        ok(Json.kanon(m1).equals(Json.kanon(m2)), "kanon anahtar sirasindan bagimsiz: " + Json.kanon(m1));

        final long T0 = 1_800_000_000_000L;
        Bellek depo = new Bellek();
        Defter d = new Defter(depo);

        // --- kurulum ---
        Map<String, Object> evA = kur(A, "Aurelia", 2, T0);
        ok(Olay.dogrula(evA), "kur olayi gecerli");
        Map<String, Object> boz = new LinkedHashMap<>(evA);
        boz.put("ts", T0 + 1);
        ok(!Olay.dogrula(boz), "ts degisince imza bozulur");
        Map<String, Object> gecici = Olay.tek("yukselt", miktar(0, 0, 0, 0, 0, 0), A, T0 + 1000);
        ok(Olay.dogrula(gecici), "farkli govde gecerli imzalanabilir");

        ok("ok".equals(d.ekle(evA)), "kur eklendi");
        ok("zaten".equals(d.ekle(evA)), "ayni olay ikinci kez eklenmez");
        Gezegen g = d.gezegen(A.dugumId);
        ok(g != null && g.ad.equals("Aurelia") && g.renk == 2, "gezegen olustu");
        ok(g.kredi == 3000, "baslangic kredisi 3000 = " + g.kredi);
        ok(g.kaynak[0] == 500 && g.kaynak[3] == 300 && g.kaynak[4] == 200, "baslangic kaynaklari");
        ok(g.kap() == 900, "baslangic kapasitesi 900 = " + g.kap());
        ok(g.gelir() == 9, "baslangic kredi geliri 9/dk = " + g.gelir());

        // --- yukseltme + zamanla uretim ---
        long T1 = T0 + 60_000;
        Map<String, Object> ub = new LinkedHashMap<>();
        ub.put("b", 0L);
        Map<String, Object> evYuk = Olay.tek("yukselt", ub, A, T1);
        ok("ok".equals(d.ekle(evYuk)), "Maden yukseltme eklendi");
        g = d.gezegen(A.dugumId);
        ok(g.kredi == 3000 + 9 - 200, "kredi 2809 = " + g.kredi);
        ok(g.kaynak[0] == 500 + 24 - 120, "cevher 404 = " + g.kaynak[0]);
        ok(g.kaynak[2] == 500 + 24 - 60, "yakit 464 = " + g.kaynak[2]);
        ok(g.bina[0] == 2, "maden sv.2");
        ok(g.oran(0) == 48, "maden uretimi 48/dk = " + g.oran(0));

        // 6 kez Buz Kapani yukseltmeye calis: maliyetler artar, ilk ikisi gecer
        for (int i = 0; i < 6; i++) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("b", 1L);
            d.ekle(Olay.tek("yukselt", x, A, T1 + 1000 + i));
        }
        g = d.gezegen(A.dugumId);
        ok(g.bina[1] == 3, "buz kapani sv.3 oldu (6 denemeden 2'si gecti) = " + g.bina[1]);
        ok(g.kredi == 2081, "kredi 2081 = " + g.kredi);
        ok(g.kaynak[1] == 164, "buz 164 = " + g.kaynak[1]);
        ok(g.kaynak[0] == 224, "cevher 224 = " + g.kaynak[0]);
        ok(g.gelir() == 12, "kredi geliri 12/dk = " + g.gelir());

        // --- B gelir (gec katilim telafisi) ---
        long T2 = T0 + 120_000;
        Map<String, Object> evB = kur(B, "Borealis", 5, T2);
        ok("ok".equals(d.ekle(evB)), "B gezegeni katildi");
        Gezegen gb = d.gezegen(B.dugumId);
        ok(gb.kredi == 3300, "gec katilan telafi kredisi 3300 = " + gb.kredi);
        ok(gb.kaynak[0] == 550, "gec katilan telafi cevheri 550 = " + gb.kaynak[0]);

        // --- ticaret ---
        long T3 = T2 + 60_000;
        Map<String, Object> tr = ticaret(A, B, T3, miktar(0, 100, 0, 0, 0, 0), miktar(500, 0, 0, 0, 0, 0));
        ok(Olay.dogrula(tr), "cift imzali ticaret gecerli");
        Map<String, Object> trBoz = new LinkedHashMap<>(tr);
        trBoz.put("sa", trBoz.get("sb"));
        ok(!Olay.dogrula(trBoz), "tek tarafin imzasi kopyalaninca gecersiz");
        ok("ok".equals(d.ekle(tr)), "ticaret deftere eklendi");
        Gezegen ga2 = d.gezegen(A.dugumId);
        Gezegen gb2 = d.gezegen(B.dugumId);
        // A: son olay T1+6000; T3'e kadar 114 sn: cevher 48/dk -> +91, kredi 12/dk -> +22
        ok(ga2.kaynak[0] == 219, "A cevher 219 = " + ga2.kaynak[0]);
        ok(ga2.kredi == 2604, "A kredisi 2604 = " + ga2.kredi);
        ok(gb2.kredi == 3300 + 9 - 500, "B kredisi 2809 = " + gb2.kredi);
        ok(gb2.kaynak[0] == 550 + 24 + 100, "B cevheri 674 = " + gb2.kaynak[0]);
        ok("zaten".equals(d.ekle(tr)), "ticaret tekrar eklenmez");

        // --- cift harcama: A ayni parayi iki kisiye veremez ---
        long T4 = T3 + 1000;
        Gezegen gA3 = d.gezegen(A.dugumId);
        long krediA = gA3.kredi; // 2603
        Map<String, Object> tr2 = ticaret(A, C, T4 + 500, miktar(krediA, 0, 0, 0, 0, 0), miktar(0, 0, 0, 0, 0, 0));
        // C'yi once ekle
        long TC = T4 - 500;
        ok("ok".equals(d.ekle(kur(C, "Cygnus", 1, TC))), "C gezegeni katildi");
        Gezegen gc0 = d.gezegen(C.dugumId);
        ok(gc0.kredi == 3450, "C telafi kredisi 3450 = " + gc0.kredi);

        Map<String, Object> tr1 = ticaret(A, B, T4, miktar(krediA, 0, 0, 0, 0, 0), miktar(0, 0, 0, 0, 0, 0));
        ok("ok".equals(d.ekle(tr1)), "ilk transfer deftere eklendi");
        ok("ok".equals(d.ekle(tr2)), "ikinci transfer deftere eklendi (imza gecerli)");
        Gezegen cSon = d.gezegen(C.dugumId);
        Gezegen bSon = d.gezegen(B.dugumId);
        ok(cSon.kredi == 3450, "C ikinci transferi alamadi (cift harcama engellendi): " + cSon.kredi);
        ok(bSon.kredi == 2809 + krediA, "B ilk transferi aldi: " + bSon.kredi);

        // --- ittifak ---
        long T5 = T4 + 10_000;
        Map<String, Object> pb = new LinkedHashMap<>();
        pb.put("a", A.dugumId);
        pb.put("b", B.dugumId);
        pb.put("ad", "Yıldız Paktı");
        pb.put("renk", 3L);
        pb.put("ts", T5);
        String pmetin = Olay.ciftMetin(pb);
        Map<String, Object> pe = Olay.cift("pakt", pb, A.dugumId, A.pubB64, B.dugumId, B.pubB64,
                A.imzala(pmetin), B.imzala(pmetin));
        ok(Olay.dogrula(pe), "pakt olayi gecerli");
        ok("ok".equals(d.ekle(pe)), "pakt eklendi");
        List<Map<String, Object>> paktlar = d.paktListesi();
        ok(paktlar.size() == 1 && "Yıldız Paktı".equals(paktlar.get(0).get("ad")), "pakt listede");

        Map<String, Object> pbozBody = new LinkedHashMap<>();
        pbozBody.put("p", pe.get("id"));
        ok("ok".equals(d.ekle(Olay.tek("pakt-boz", pbozBody, B, T5 + 5000))), "pakt bozma eklendi");
        ok(Boolean.TRUE.equals(d.paktListesi().get(0).get("bozuk")), "pakt bozuk isaretlendi");

        Map<String, Object> pe2body = new LinkedHashMap<>();
        pe2body.put("a", B.dugumId);
        pe2body.put("b", C.dugumId);
        pe2body.put("ad", "İkinci Pakt");
        pe2body.put("renk", 4L);
        pe2body.put("ts", T5 + 6000);
        String m2s = Olay.ciftMetin(pe2body);
        Map<String, Object> pe2 = Olay.cift("pakt", pe2body, B.dugumId, B.pubB64, C.dugumId, C.pubB64,
                B.imzala(m2s), C.imzala(m2s));
        ok("ok".equals(d.ekle(pe2)), "ikinci pakt eklendi");
        Map<String, Object> kotu = new LinkedHashMap<>();
        kotu.put("p", pe2.get("id"));
        ok("ok".equals(d.ekle(Olay.tek("pakt-boz", kotu, A, T5 + 7000))), "ucuncu tarafin pakt-boz olayi deftere girer");
        boolean ikinciBozuk = false;
        for (Map<String, Object> p : d.paktListesi()) {
            if (pe2.get("id").equals(p.get("id"))) ikinciBozuk = Boolean.TRUE.equals(p.get("bozuk"));
        }
        ok(!ikinciBozuk, "ucuncu taraf pakti bozamaz");

        // --- kapasite asimi reddi ---
        Gezegen gB3 = d.gezegen(B.dugumId);
        ok(gB3.kap() == 900, "B kapasitesi 900");
        // B'yi tamamen doldurana kadar bekleme: 400 dk sonrasina ticaret koy
        long T6 = T5 + 1000 + 400L * 60_000;
        Map<String, Object> dolu = new LinkedHashMap<>();
        dolu.put("a", A.dugumId);
        dolu.put("b", B.dugumId);
        dolu.put("ts", T6);
        dolu.put("verA", miktar(0, 100, 0, 0, 0, 0));
        dolu.put("verB", miktar(1, 0, 0, 0, 0, 0));
        dolu.put("teklif", "dolu");
        ok(d.ticaretHata(dolu) != null, "depo dolu hatasi veriliyor: " + d.ticaretHata(dolu));
        Gezegen doluB = d.gezegen(B.dugumId).kopya();
        doluB.otur(T6);
        ok(doluB.kaynak[0] == 900, "B 400 dk sonra kapasitede durur: " + doluB.kaynak[0]);

        // --- kalicilik ---
        d.kaydet();
        Defter d2 = new Defter(depo);
        d2.yukle();
        ok(d2.olaySayisi() == d.olaySayisi(), "defter kalici: " + d2.olaySayisi() + " olay");
        Gezegen g1 = d.gezegen(A.dugumId), g2 = d2.gezegen(A.dugumId);
        ok(g1.kredi == g2.kredi && g1.kaynak[0] == g2.kaynak[0], "durum yeniden kuruldu");
        ok(d2.akisListesi().size() > 3, "akis listesi dolu: " + d2.akisListesi().size());

        System.out.println("  defter boyutu: " + depo.s.length() + " bayt, " + d.olaySayisi() + " olay");
        System.out.println();
        System.out.println("SONUC: " + gecen + " gecti, " + kalan + " kaldi");
        if (kalan > 0) System.exit(1);
    }
}
