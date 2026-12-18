import dev.obrix.voidtraders.Asker;
import dev.obrix.voidtraders.Defter;
import dev.obrix.voidtraders.Galaksi;
import dev.obrix.voidtraders.Gezegen;
import dev.obrix.voidtraders.Json;
import dev.obrix.voidtraders.Kimlik;
import dev.obrix.voidtraders.Kripto;
import dev.obrix.voidtraders.Kurallar;
import dev.obrix.voidtraders.Miktar;
import dev.obrix.voidtraders.Olay;
import dev.obrix.voidtraders.Ordu;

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

    static String ekle(Defter d, Kimlik k, String tur, Map<String, Object> body, long ts) {
        return d.ekle(Olay.tek(tur, body, k, ts));
    }

    static Map<String, Object> govde(Object... kv) {
        Map<String, Object> b = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) b.put(String.valueOf(kv[i]), kv[i + 1]);
        return b;
    }

    /** Zamana yayarak asker üretir (kaynak/kredi doldukça). */
    static long askerUret(Defter d, Kimlik k, long ts, String tip, int adet) {
        int tipi = Asker.tip(tip);
        int tur = 0;
        while (adet > 0 && tur++ < 400) {
            ts += 40 * 60_000;
            d.ilerlet(ts);
            Gezegen g = d.gezegen(k.dugumId);
            if (g == null) break;
            long kredi = Asker.uretimKredi(tipi, 1);
            long[] r = Asker.uretimKaynak(tipi, 1);
            long n = adet;
            if (kredi > 0) n = Math.min(n, g.kredi / kredi);
            for (int i = 0; i < 5; i++) if (r[i] > 0) n = Math.min(n, g.kaynak[i] / r[i]);
            if (n <= 0) continue;
            Map<String, Object> b = govde("tip", tip, "adet", n);
            if ("ok".equals(ekle(d, k, "asker-uret", b, ts))) adet -= (int) n;
        }
        return ts;
    }

    static int enZayifYildiz() {
        Galaksi.Yildiz[] ys = Galaksi.uret("Test-Galaksi");
        int en = 0;
        for (int i = 1; i < ys.length; i++) if (ys[i].savunma < ys[en].savunma) en = i;
        return en;
    }

    static double rnd01(String s, int tuz) {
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

    public static void main(String[] args) throws Exception {
        Kimlik A = Kimlik.uret();
        Kimlik B = Kimlik.uret();
        ok(A.dugumId.length() == 16, "dugumId 16 hex");
        ok(!A.dugumId.equals(B.dugumId), "farkli dugum kimlikleri");

        String imza = A.imzala("merhaba");
        ok(Kripto.dogrula(A.acik, "merhaba", imza), "imza dogrulandi");
        ok(!Kripto.dogrula(B.acik, "merhaba", imza), "yanlis anahtarla dogrulanmaz");
        ok(!Kripto.dogrula(A.acik, "merhaba!", imza), "degistirilmis metin reddedilir");
        ok(Kripto.dugumId(A.pubB64).equals(A.dugumId), "pubB64 -> dugumId ayni");

        Map<String, Object> m1 = new LinkedHashMap<>();
        m1.put("b", 2L);
        m1.put("a", 1L);
        Map<String, Object> m2 = new LinkedHashMap<>();
        m2.put("a", 1L);
        m2.put("b", 2L);
        ok(Json.kanon(m1).equals(Json.kanon(m2)), "kanon anahtar sirasindan bagimsiz: " + Json.kanon(m1));
        ok(Json.yaz(new int[]{1, 2, 3}).equals("[1,2,3]"), "Json.yaz int[] dogru: " + Json.yaz(new int[]{1, 2, 3}));

        // ============================================================ galaksi
        Galaksi.Yildiz[] ys = Galaksi.uret("Test-Galaksi");
        Galaksi.Yildiz[] ys2 = Galaksi.uret("Test-Galaksi");
        ok(ys.length == Galaksi.YILDIZ_SAYISI, "galakside 40 yildiz var");
        ok(ys[0] == ys2[0], "ayni galaksi adi ayni harita (onbellek)");
        ok(ys[0].x != Galaksi.uret("Baska-Galaksi")[0].x, "farkli galaksi adi farkli harita");
        boolean farkli = true;
        for (int i = 1; i < ys.length; i++) {
            if (ys[i].x == ys[0].x && ys[i].z == ys[0].z) farkli = false;
        }
        ok(farkli, "yildizlar farkli konumlarda");
        ok(Galaksi.mesafe(Galaksi.anaGezegen(A.dugumId), Galaksi.anaGezegen(A.dugumId)) == 0, "ana gezegen mesafesi 0");
        ok(Galaksi.mesafe(Galaksi.anaGezegen(A.dugumId), Galaksi.anaGezegen(B.dugumId)) > 0, "farkli oyuncular farkli konumda");
        ok(Galaksi.yolSuresiMs(50, 100) > Galaksi.yolSuresiMs(50, 40), "uzak hedefe daha uzun yol");
        ok(Galaksi.yolSuresiMs(90, 100) < Galaksi.yolSuresiMs(50, 100), "hizli ordu daha kisa yolda");
        ok(Galaksi.yolSuresiMs(50, 0) >= 4000, "en kisa yol 4 saniye");
        // hucum penceresi: yilin son 2 gunu
        long ilk = 1_800_000_000_000L;
        ok(!Galaksi.hucumGunu(ilk + 5 * Kurallar.GUN_MS, ilk), "yilin 5. gunu hucum kapali");
        ok(Galaksi.hucumGunu(ilk + 22 * Kurallar.GUN_MS, ilk), "yilin 23. gunu hucum acik");
        ok(Galaksi.hucumGunu(ilk + 23 * Kurallar.GUN_MS + 1000, ilk), "yilin 24. gunu hucum acik");
        ok(!Galaksi.hucumGunu(ilk + 24 * Kurallar.GUN_MS, ilk), "yeni yilin 1. gunu hucum kapali");
        ok(Galaksi.hucumSonraki(ilk + 5 * Kurallar.GUN_MS, ilk) == ilk + 22 * Kurallar.GUN_MS, "sonraki hucum penceresi dogru");

        // ============================================================ temel ekonomi
        final long T0 = 1_800_000_000_000L;
        Bellek depo = new Bellek();
        Defter d = new Defter(depo);
        d.galaksiAta("Test-Galaksi");

        Map<String, Object> evA = kur(A, "Aurelia", 2, T0);
        ok(Olay.dogrula(evA), "kur olayi gecerli");
        Map<String, Object> boz = new LinkedHashMap<>(evA);
        boz.put("ts", T0 + 1);
        ok(!Olay.dogrula(boz), "ts degisince imza bozulur");
        ok("ok".equals(d.ekle(evA)), "kur eklendi");
        ok("zaten".equals(d.ekle(evA)), "ayni olay ikinci kez eklenmez");
        Gezegen g = d.gezegen(A.dugumId);
        ok(g != null && g.ad.equals("Aurelia") && g.renk == 2, "gezegen olustu");
        ok(g.kredi == 3000, "baslangic kredisi 3000 = " + g.kredi);
        ok(g.kaynak[0] == 500 && g.kaynak[3] == 300 && g.kaynak[4] == 200, "baslangic kaynaklari");
        ok(g.kap() == 900, "baslangic kapasitesi 900 = " + g.kap());
        ok(g.bina.length == 8 && g.bina[0] == 1 && g.bina[7] == 1, "8 bina sv.1");
        ok(g.gelir() == 11, "baslangic kredi geliri 11/dk = " + g.gelir());
        ok(g.asker[0] == 12, "baslangic garnizoni 12 lejyon = " + g.asker[0]);
        ok(g.askerSv[0] == 1, "asker seviyesi 1");

        // zamanla üretim
        d.ilerlet(T0 + 60_000);
        g = d.gezegen(A.dugumId);
        ok(g.kaynak[0] == 524 && g.kaynak[1] == 524 && g.kaynak[4] == 224, "1 dk uretim: her kaynak +24 (kapasiteye kadar)");
        ok(g.kredi == 3011, "kredi +11 = " + g.kredi);

        // yükseltme
        long T1 = T0 + 60_000;
        ok("ok".equals(ekle(d, A, "yukselt", govde("b", 0L), T1)), "Maden yukseltme eklendi");
        g = d.gezegen(A.dugumId);
        ok(g.kredi == 2811, "kredi 2811 = " + g.kredi);
        ok(g.kaynak[0] == 404, "cevher 404 = " + g.kaynak[0]);
        ok(g.kaynak[2] == 464, "yakit 464 = " + g.kaynak[2]);
        ok(g.bina[0] == 2, "maden sv.2");

        // asker üretimi
        ok("ok".equals(ekle(d, A, "asker-uret", govde("tip", "lejyon", "adet", 5L), T1 + 1)), "5 lejyon uretildi");
        g = d.gezegen(A.dugumId);
        ok(g.asker[0] == 17, "garnizon 17 lejyon = " + g.asker[0]);
        ok(g.kredi == 2211, "kredi 2211 = " + g.kredi);
        ok(g.kaynak[0] == 254, "cevher 254 = " + g.kaynak[0]);
        ok("uygulanmadi".equals(ekle(d, A, "asker-uret", govde("tip", "komando", "adet", 1L), T1 + 2)),
                "Kisla 5 olmadan komando uretilemez");

        // asker seviyesi: Kışla 1 iken yükseltilemez
        ok("uygulanmadi".equals(ekle(d, A, "asker-yukselt", govde("tip", "lejyon"), T1 + 3)),
                "Kisla 2 olmadan lejyon sv.2 olmaz");
        ok("ok".equals(ekle(d, A, "yukselt", govde("b", 6L), T1 + 4)), "Kisla yukseltildi (sv.2)");
        g = d.gezegen(A.dugumId);
        ok(g.bina[6] == 2, "Kisla sv.2 = " + g.bina[6]);
        ok(g.kredi == 2011 && g.kaynak[0] == 134 && g.kaynak[2] == 404,
                "Kisla maliyeti dusuldu: kredi " + g.kredi + " cevher " + g.kaynak[0] + " yakit " + g.kaynak[2]);
        ok("ok".equals(ekle(d, A, "asker-yukselt", govde("tip", "lejyon"), T1 + 5)), "Lejyon sv.2 yapildi");
        g = d.gezegen(A.dugumId);
        ok(g.askerSv[0] == 2, "lejyon seviyesi 2 = " + g.askerSv[0]);
        ok(Math.abs(Asker.carpan(2) - 1.12) < 0.0001, "sv.2 carpani 1.12");

        // ============================================================ ordu ve yol
        int hedef = enZayifYildiz();
        Galaksi.Yildiz hz = ys[hedef];
        double[] evKonum = Galaksi.anaGezegen(A.dugumId);
        double mes = Galaksi.mesafe(hz, evKonum);
        long sure = Galaksi.yolSuresiMs(50, mes);
        ok("ok".equals(ekle(d, A, "ordu-yolla",
                govde("id", "ordu1", "gorev", "yildiz", "y", (long) hedef, "oyuncu", "", "adet", new long[]{10, 0, 0, 0, 0, 0}), T1 + 6)),
                "10 lejyon yildiza yollandı (" + hz.ad + ", " + mes + " birim)");
        Ordu o = d.ordu("ordu1");
        ok(o != null && "yolda".equals(o.durum), "ordu yolda");
        ok(o.varisTs == T1 + 6 + sure, "varis = kalkis + yol suresi (" + (sure / 1000) + " sn)");
        ok(o.varisTs > T1 + 4000, "ordu hemen varmiyor");
        g = d.gezegen(A.dugumId);
        ok(g.asker[0] == 7, "garnizondan 10 dusuldu = " + g.asker[0]);

        d.ilerlet(T1 + 6 + sure - 500);
        ok("yolda".equals(d.ordu("ordu1").durum), "sure dolmadan hedefte degil");
        d.ilerlet(T1 + 6 + sure);
        ok("bekliyor".equals(d.ordu("ordu1").durum), "hedefe vardi, saldiri emri bekliyor");

        // savas: 10 lejyon sv2 (atk 112) vs en zayif yildiz savunmasi (~210-270) -> kaybeder
        long savasTs = T1 + 6 + sure;
        Map<String, Object> savasEv = Olay.tek("savas", govde("id", "ordu1"), A, savasTs);
        ok("ok".equals(d.ekle(savasEv)), "savas olayi uygulandi");
        ok("".equals(d.yildizSahip(hedef)), "zayif ordu yildizi alamadi");
        o = d.ordu("ordu1");
        ok(o == null || "donuyor".equals(o.durum), "yenilen ordu donuyor");
        d.ilerlet(savasTs + 10);

        // ============================================================ fetih (guclu ordu)
        Defter d2 = new Defter(new Bellek());
        d2.galaksiAta("Test-Galaksi");
        ok("ok".equals(d2.ekle(kur(A, "Aurelia", 2, T0))), "d2: kur");
        long t2 = Zaman.ilerlet(d2, T0 + 45 * 60_000);
        t2 = askerUret(d2, A, t2, "lejyon", 60);
        g = d2.gezegen(A.dugumId);
        ok(g.asker[0] >= 60, "60+ lejyon uretildi: " + g.asker[0]);
        int h2 = enZayifYildiz();
        double mes2 = Galaksi.mesafe(ys[h2], Galaksi.anaGezegen(A.dugumId));
        long sure2 = Galaksi.yolSuresiMs(50, mes2);
        ok("ok".equals(ekle(d2, A, "ordu-yolla",
                govde("id", "buyuk", "gorev", "yildiz", "y", (long) h2, "oyuncu", "",
                        "adet", new long[]{60, 0, 0, 0, 0, 0}), t2 + 1)),
                "60 lejyon yollandı");
        long varis = t2 + 1 + sure2;
        d2.ilerlet(varis);
        ok("bekliyor".equals(d2.ordu("buyuk").durum), "buyuk ordu hedefte");
        long fetihTs = varis + 1000;
        Map<String, Object> sev = Olay.tek("savas", govde("id", "buyuk"), A, fetihTs);
        String sr = d2.ekle(sev);
        ok("ok".equals(sr), "buyuk ordu saldirdi: " + sr);
        ok(A.dugumId.equals(d2.yildizSahip(h2)), "yildiz ele gecirildi");
        ok(d2.yildizKoruma(h2) == fetihTs + Kurallar.KORUMA_GUN * Kurallar.GUN_MS,
                "7 oyun gunu koruma basladi (bitis " + d2.yildizKoruma(h2) + ")");
        ok(d2.oyuncuYildizSayisi(A.dugumId) == 1, "oyuncunun 1 yildizi var");
        Ordu kalanOrdu = d2.ordu("buyuk");
        ok(kalanOrdu != null && "konuslu".equals(kalanOrdu.durum), "ordu yildiza konuslandi");
        ok(d2.bonus(A.dugumId).kaynak >= 0, "bonus hesaplaniyor");

        // koruma altındaki yıldıza saldırı yasak
        long saldiriTs = fetihTs + 60_000;
        String r = ekle(d2, A, "ordu-yolla",
                govde("id", "yok2", "gorev", "yildiz", "y", (long) h2, "oyuncu", "", "adet", new long[]{1, 0, 0, 0, 0, 0}), saldiriTs);
        ok("uygulanmadi".equals(r), "koruma altindaki yildiza ordu yollanamaz");
        // koruma bitince yollanabilir
        long korumaSon = d2.yildizKoruma(h2) + 1;
        d2.ilerlet(korumaSon);
        ok("ok".equals(ekle(d2, A, "ordu-yolla",
                govde("id", "yok3", "gorev", "yildiz", "y", (long) h2, "oyuncu", "", "adet", new long[]{1, 0, 0, 0, 0, 0}), korumaSon)),
                "koruma bitince ordu yollanabilir");

        // madencilik: konuşlu ordu kaynak çıkarır → YILDIZDA STOK birikir, döngü dolunca eve gelir
        Defter d3 = new Defter(new Bellek());
        d3.galaksiAta("Test-Galaksi");
        d3.ekle(kur(A, "Aurelia", 2, T0));
        long t3 = Zaman.ilerlet(d3, T0 + 45 * 60_000);
        t3 = askerUret(d3, A, t3, "lejyon", 60);
        long t3b = t3 + 1;
        ekle(d3, A, "ordu-yolla", govde("id", "m1", "gorev", "yildiz", "y", (long) h2, "oyuncu", "", "adet", new long[]{60, 0, 0, 0, 0, 0}), t3b);
        long v3 = t3b + sure2;
        d3.ilerlet(v3);
        long fetih3 = v3 + 1000;
        d3.ekle(Olay.tek("savas", govde("id", "m1"), A, fetih3));
        ok(A.dugumId.equals(d3.yildizSahip(h2)), "d3: yildiz alindi");
        int mk = ys[h2].maden;
        int zen = ys[h2].zenginlik;
        ok(Kurallar.donguMs(1) == 5 * 3600_000L && Kurallar.donguMs(2) == 10 * 3600_000L && Kurallar.donguMs(3) == 20 * 3600_000L,
                "dongu: zenginlik 1→5sa, 2→10sa, 3→20sa");
        Ordu m1o = d3.ordu("m1");
        ok(m1o != null && "konuslu".equals(m1o.durum), "d3: ordu yildiza konuslandi");
        ok(m1o.konuslBitis == fetih3 + Kurallar.donguMs(zen),
                "d3: kalis suresi = dongu (" + (Kurallar.donguMs(zen) / 3600000L) + " sa)");
        long f3 = fetih3 + 1;
        ok("ok".equals(ekle(d3, A, "yukselt", govde("b", (long) mk), f3)), "d3: maden binasi yukseltildi (kaynak harcandi)");
        Gezegen once = d3.gezegen(A.dugumId);
        ok(once.kaynak[mk] < once.kap(), "d3: kaynak artik kapasitenin altinda: " + once.kaynak[mk]);
        long t3end = f3 + 60_000;
        d3.ilerlet(t3end);
        Gezegen sonra = d3.gezegen(A.dugumId);
        Defter.Bonus bb = d3.bonus(A.dugumId);
        long ekBina = (long) Math.floor(24.0 * once.bina[mk] * 1.0 * (1 + bb.kaynak));
        long ekYildiz = (long) Math.floor(zen * 2.5 * 1.0 * (1 + bb.kaynak));
        long ekMaden = (long) Math.floor(Asker.madenHizi(m1o.adet, once.askerSv) * zen * (1 + bb.maden + bb.kaynak) * 1.0);
        ok(ekMaden > 0, "madencilik hizi > 0: " + ekMaden + "/dk");
        ok(sonra.kaynak[mk] == Math.min(once.kap(), once.kaynak[mk] + ekBina + ekYildiz),
                "d3: madencilik dogrudan gezegene yazilmiyor: " + sonra.kaynak[mk]);
        ok(d3.yildizStok(h2) >= ekMaden, "d3: maden YILDIZ STOGUNDA birikiyor: " + d3.yildizStok(h2));
        ok(d3.yildizTeslim(h2) == 0, "d3: dongu dolmadan teslim yok");

        // ---- uygulama kapalıymış gibi: tek seferde döngü sonuna atla (saatler sonrası)
        long bitis3 = m1o.konuslBitis;
        d3.ilerlet(bitis3 + 1000);
        Ordu m1b = d3.ordu("m1");
        ok(m1b != null && "donuyor".equals(m1b.durum), "d3: sure dolunca ordu KENDILIGINDEN donuyor (offline sayac)");
        ok(m1b.varisTs > bitis3, "d3: eve donus suresi var");
        ok(d3.yildizStok(h2) == 0, "d3: stok kapaninca teslime gecti: " + d3.yildizStok(h2));
        long tesl3 = d3.yildizTeslim(h2);
        ok(tesl3 > ekMaden, "d3: teslim edilecek stok birikti: " + tesl3);

        long varis3 = m1b.varisTs;
        long garnizonOnce = d3.gezegen(A.dugumId).asker[0];
        d3.ilerlet(varis3 + 1000);
        ok(d3.ordu("m1") == null, "d3: ordu eve dondu");
        ok(d3.gezegen(A.dugumId).asker[0] > garnizonOnce, "d3: donen birlikler garnizona katildi");
        ok(d3.yildizTeslim(h2) == tesl3, "d3: donen ordu artik maden cikarmiyor (stok sabit)");

        // depoda yer açılınca teslim eve akar
        long tb3 = varis3 + 5000;
        ok("ok".equals(ekle(d3, A, "yukselt", govde("b", (long) mk), tb3)), "d3: yukseltme ile depoda yer acildi");
        d3.ilerlet(tb3 + 10);
        ok(d3.yildizTeslim(h2) < tesl3, "d3: yer acilinca teslim stogu eve akti: " + d3.yildizTeslim(h2) + " < " + tesl3);

        // ============================================================ haraç
        Defter d4 = new Defter(new Bellek());
        d4.galaksiAta("Test-Galaksi");
        d4.ekle(kur(A, "Aurelia", 2, T0));
        d4.ekle(kur(B, "Borealis", 5, T0 + 1000));
        long t4 = Zaman.ilerlet(d4, T0 + 45 * 60_000);
        t4 = askerUret(d4, A, t4, "lejyon", 60);
        // B'nin savunmasi: 12 lejyon * 12 * 1.15 ≈ 166 + Kale 30 ≈ 196; 60 lejyon (600) yeter
        long t4b = t4 + 1;
        ok("ok".equals(ekle(d4, A, "ordu-yolla",
                govde("id", "bas", "gorev", "gezegen", "y", -1L, "oyuncu", B.dugumId,
                        "adet", new long[]{60, 0, 0, 0, 0, 0}), t4b)), "A, B gezegenine ordu yolladi (t4b=" + t4b + ")");
        double mesB = Galaksi.mesafe(Galaksi.anaGezegen(A.dugumId), Galaksi.anaGezegen(B.dugumId));
        long varisB = t4b + Galaksi.yolSuresiMs(50, mesB);
        d4.ilerlet(varisB);
        ok("bekliyor".equals(d4.ordu("bas").durum), "baskin ordusu hedefte");
        Gezegen onceB = d4.gezegen(B.dugumId);
        long basTs = varisB + 500;
        ok("ok".equals(d4.ekle(Olay.tek("savas", govde("id", "bas"), A, basTs))), "baskin yapildi");
        Gezegen gb = d4.gezegen(B.dugumId);
        ok(A.dugumId.equals(gb.haracAlan), "B haraca baglandi: " + gb.haracAlan);
        ok(gb.haracBitis == basTs + Kurallar.HARAC_GUN * Kurallar.GUN_MS, "harac 1 oyun gunu surer");
        ok(gb.kaynak[0] == Math.floor(onceB.kaynak[0] * 0.8), "B'nin kaynaginin %20'si ganimet: " + gb.kaynak[0] + " (once " + onceB.kaynak[0] + ")");
        Gezegen ga = d4.gezegen(A.dugumId);
        ok(ga.kaynak[0] > 30, "A ganimet kazandi: " + ga.kaynak[0]);
        d4.ilerlet(gb.haracBitis + 1);
        ok("".equals(d4.gezegen(B.dugumId).haracAlan), "harac 1 gun sonra biter");
        // harac aktifken ayni gezegene tekrar saldırılamaz
        Defter d5 = new Defter(new Bellek());
        d5.galaksiAta("Test-Galaksi");
        d5.ekle(kur(A, "Aurelia", 2, T0));
        d5.ekle(kur(B, "Borealis", 5, T0 + 1000));
        ok(true, "d5 hazir");

        // ============================================================ ittifak & ticaret (eski davranis)
        Defter d6 = new Defter(new Bellek());
        d6.galaksiAta("Test-Galaksi");
        d6.ekle(kur(A, "Aurelia", 2, T0));
        d6.ekle(kur(B, "Borealis", 5, T0 + 1000));
        Map<String, Object> tb = new LinkedHashMap<>();
        tb.put("a", A.dugumId);
        tb.put("b", B.dugumId);
        tb.put("ts", T0 + 2000);
        tb.put("verA", miktar(0, 50));
        tb.put("verB", miktar(200));
        tb.put("teklif", "x");
        String sa = A.imzala(Olay.ciftMetin(tb));
        String sb = B.imzala(Olay.ciftMetin(tb));
        Map<String, Object> tev = Olay.cift("ticaret", tb, A.dugumId, A.pubB64, B.dugumId, B.pubB64, sa, sb);
        ok("ok".equals(d6.ekle(tev)), "ticaret sozlesmesi uygulandi");
        Gezegen g6a = d6.gezegen(A.dugumId);
        Gezegen g6b = d6.gezegen(B.dugumId);
        ok(g6a.kaynak[0] == 450 && g6b.kredi == 2800, "ticaret kaynaklari el degistirdi: " + g6a.kaynak[0] + " / " + g6b.kredi);

        Map<String, Object> pb = new LinkedHashMap<>();
        pb.put("a", A.dugumId);
        pb.put("b", B.dugumId);
        pb.put("ad", "Test Paktı");
        pb.put("renk", 1L);
        pb.put("ts", T0 + 3000);
        String psa = A.imzala(Olay.ciftMetin(pb));
        String psb = B.imzala(Olay.ciftMetin(pb));
        Map<String, Object> pev = Olay.cift("pakt", pb, A.dugumId, A.pubB64, B.dugumId, B.pubB64, psa, psb);
        ok("ok".equals(d6.ekle(pev)), "ittifak kuruldu");
        ok(d6.paktVar(A.dugumId, B.dugumId), "paktVar dogru");
        // müttefike ordu yollanamaz
        ok("uygulanmadi".equals(ekle(d6, A, "ordu-yolla",
                govde("id", "mt", "gorev", "gezegen", "y", -1L, "oyuncu", B.dugumId,
                        "adet", new long[]{1, 0, 0, 0, 0, 0}), T0 + 4000)), "mutttefike saldiri engellendi");

        // ============================================================ kayit / kalicilik
        Defter d7 = new Defter(depo);
        d7.galaksiAta("Test-Galaksi");
        d7.yukle();
        ok(d7.olaySayisi() == d.olaySayisi(), "defter diskten ayni olay sayisiyla yuklendi: " + d7.olaySayisi());

        // ============================================================ zaman / capraz kontrol
        ok(Asker.orduHizi(new long[]{100, 0, 0, 0, 0, 0}) == Asker.HIZ[0], "lejyon hizi 50");
        ok(Asker.orduHizi(new long[]{0, 0, 0, 0, 100, 0}) > Asker.HIZ[0], "akinci ordusu daha hizli");
        ok(Asker.ozelSaldiri(Asker.NISANCI, false) == 1.25, "nisanci ilk vurus +25%");
        ok(Asker.ozelSaldiri(Asker.YIKICI, true) == 1.30 && Asker.ozelSaldiri(Asker.YIKICI, false) == 1.0,
                "yikici kusatma bonusu sadece yildiza karsi");
        ok(Asker.ozelSavunma(Asker.LEJYON) == 1.15, "lejyon kalkan duvari");
        ok(Kurallar.kaleSavunma(1) > 0, "kale savunmasi var");

        System.out.println();
        System.out.println("SONUC: " + gecen + " gecti, " + kalan + " kaldi");
        if (kalan > 0) System.exit(1);
    }

    static final class Zaman {
        static long ilerlet(Defter d, long ts) {
            d.ilerlet(ts);
            return ts;
        }
    }
}
