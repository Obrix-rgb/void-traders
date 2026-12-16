import dev.obrix.voidtraders.Ag;
import dev.obrix.voidtraders.Defter;
import dev.obrix.voidtraders.Dugum;
import dev.obrix.voidtraders.Gezegen;
import dev.obrix.voidtraders.Json;
import dev.obrix.voidtraders.Kimlik;
import dev.obrix.voidtraders.Miktar;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** İki/üç düğümü localhost'ta gerçek TCP ile bağlayıp tüm akışı dener. */
public final class TestAg {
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

    interface Kosul {
        boolean test() throws Exception;
    }

    static boolean bekle(Kosul k, long ms) {
        long son = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < son) {
            try {
                if (k.test()) return true;
            } catch (Exception ignored) {
            }
            try {
                Thread.sleep(120);
            } catch (InterruptedException e) {
                break;
            }
        }
        return false;
    }

    static final class Bellek implements Defter.Depo {
        volatile String s;

        public String oku() {
            return s;
        }

        public void yaz(String j) {
            s = j;
        }
    }

    static final class Sessiz implements Dugum.Arayuz {
        final List<String> bilgiler = new ArrayList<>();

        public void durumDegisti() {
        }

        public void bilgi(String seviye, String metin) {
            synchronized (bilgiler) {
                bilgiler.add(seviye + ": " + metin);
            }
        }

        public void profilDegisti() {
        }
    }

    static Dugum dugum(String ad, int renk, String galaksi, Bellek dep) {
        Dugum.Profil p = new Dugum.Profil();
        p.kurulu = true;
        p.ad = ad;
        p.galaksi = galaksi;
        p.renk = renk;
        p.surum = "test";
        p.kod = 1;
        Dugum d = new Dugum(Kimlik.uret(), p, dep, new Sessiz());
        d.baslat();
        return d;
    }

    static Map<String, Object> dunya(Dugum d) {
        return Json.nesneOku(d.durumJson());
    }

    static List<Object> dizi(Map<String, Object> m, String k) {
        return Json.alDizi(m, k);
    }

    static Map<String, Object> gezegen(Map<String, Object> dunya, String id) {
        for (Object o : dizi(dunya, "oyuncular")) {
            Map<String, Object> g = cast(o);
            if (id.equals(g.get("id"))) return g;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> cast(Object o) {
        return (Map<String, Object>) o;
    }

    static long sayi(Object o) {
        return Json.sayi(o, 0);
    }

    static long kaynak(Map<String, Object> g, int i) {
        Object o = g.get("kaynak");
        if (o instanceof List) return sayi(((List<?>) o).get(i));
        if (o instanceof long[]) return ((long[]) o)[i];
        if (o instanceof int[]) return ((int[]) o)[i];
        return -1;
    }

    public static void main(String[] args) throws Exception {
        String galaksi = "Test-Galaksi";
        Bellek depA = new Bellek(), depB = new Bellek(), depC = new Bellek();
        Dugum A = dugum("Aurelia", 1, galaksi, depA);
        Dugum B = dugum("Borealis", 2, galaksi, depB);
        Dugum C = dugum("Cygnus", 3, galaksi, depC);
        String idA = A.kimlik().dugumId, idB = B.kimlik().dugumId, idC = C.kimlik().dugumId;
        ok(A.port() > 0 && B.port() > 0 && C.port() > 0, "düğümler port dinliyor: " + A.port() + "," + B.port() + "," + C.port());
        ok(A.port() != B.port() && B.port() != C.port(), "portlar farklı");

        // --- bağlanma + senkron ---
        A.baglan("127.0.0.1:" + B.port());
        ok(bekle(new Kosul() {
            public boolean test() {
                return dunya(A).get("esler") instanceof List && dizi(dunya(A), "esler").size() >= 1
                        && dizi(dunya(B), "esler").size() >= 1;
            }
        }, 8000), "A ve B TCP ile bağlandı");

        ok(bekle(new Kosul() {
            public boolean test() {
                return B.defter().gezegen(idA) != null && A.defter().gezegen(idB) != null;
            }
        }, 8000), "defterler karşılıklı senkron oldu");

        // yükseltme yayılıyor
        ok(A.yukselt(0) == null, "A Maden yükseltti");
        ok(bekle(new Kosul() {
            public boolean test() {
                return B.defter().gezegen(idA) != null && B.defter().gezegen(idA).bina[0] == 2;
            }
        }, 8000), "yükseltme B'ye yayıldı");

        // --- teklif → kabul → sözleşme ---
        Miktar ver = new Miktar();
        ver.r[0] = 50;
        Miktar al = new Miktar();
        al.kredi = 200;
        ok(A.teklifVer(ver.json(), al.json()) == null, "A teklif verdi");
        final String[] oidKutu = new String[1];
        ok(bekle(new Kosul() {
            public boolean test() {
                List<Object> t = dizi(dunya(B), "teklifler");
                if (t.isEmpty()) return false;
                Map<String, Object> o = cast(t.get(0));
                oidKutu[0] = Json.al(o, "id", "");
                return !oidKutu[0].isEmpty();
            }
        }, 8000), "teklif B'ye ulaştı");
        ok(B.teklifKabul(oidKutu[0]) == null, "B teklifi kabul etti");
        ok(bekle(new Kosul() {
            public boolean test() {
                Map<String, Object> ga = gezegen(dunya(A), idA);
                Map<String, Object> gb = gezegen(dunya(B), idB);
                // A 500 cevherden 50 verdi, zamanla üretim de eklendi; B 3300 krediden 200 verdi
                return ga != null && gb != null && kaynak(ga, 0) < 380 && sayi(gb.get("kredi")) < 3000;
            }
        }, 10000), "ticaret sözleşmesi uygulandı (A cevher verdi, B kredi verdi)");

        ok(bekle(new Kosul() {
            public boolean test() {
                return dizi(dunya(A), "teklifler").isEmpty() && dizi(dunya(B), "teklifler").isEmpty();
            }
        }, 8000), "teklif ticaretten sonra kapandı");
        ok(bekle(new Kosul() {
            public boolean test() {
                Map<String, Object> bkA = cast(dunya(A).get("bekleyen"));
                Map<String, Object> bkB = cast(dunya(B).get("bekleyen"));
                return Json.alDizi(bkA, "imzalar").isEmpty() && Json.alDizi(bkB, "kabuller").isEmpty();
            }
        }, 6000), "ticaret sonrası bekleyen imza/kabul kartları temizlendi");

        // --- pakt ---
        ok(A.paktOner(idB, "Test Paktı") == null, "A ittifak önerdi");
        final String[] pid = new String[1];
        ok(bekle(new Kosul() {
            public boolean test() {
                Map<String, Object> bk = cast(dunya(B).get("bekleyen"));
                for (Object o : Json.alDizi(bk, "paktlar")) {
                    Map<String, Object> p = cast(o);
                    if ("gelen".equals(p.get("yon")) && idA.equals(p.get("karsi"))) {
                        pid[0] = Json.al(p, "id", "");
                        return !pid[0].isEmpty();
                    }
                }
                return false;
            }
        }, 8000), "ittifak önerisi B'ye ulaştı");
        ok(B.paktKabul(pid[0]) == null, "B ittifakı kabul etti");
        ok(bekle(new Kosul() {
            public boolean test() {
                for (Object o : dizi(dunya(A), "paktlar")) {
                    Map<String, Object> p = cast(o);
                    if ("Test Paktı".equals(p.get("ad")) && !Boolean.TRUE.equals(p.get("bozuk"))) return true;
                }
                return false;
            }
        }, 8000), "ittifak A'da görünüyor");
        ok(bekle(new Kosul() {
            public boolean test() {
                Map<String, Object> bkA = cast(dunya(A).get("bekleyen"));
                return Json.alDizi(bkA, "paktlar").isEmpty() && Json.alDizi(cast(dunya(B).get("bekleyen")), "paktlar").isEmpty();
            }
        }, 6000), "ittifak kurulunca bekleyen öneriler temizlendi");

        // --- sohbet ---
        ok(A.sohbetGonder("merhaba dünya") == null, "sohbet gönderildi");
        ok(bekle(new Kosul() {
            public boolean test() {
                for (Object o : dizi(dunya(B), "sohbet")) {
                    if ("merhaba dünya".equals(cast(o).get("m"))) return true;
                }
                return false;
            }
        }, 8000), "sohbet B'ye ulaştı");

        // --- C katılır (A'ya bağlanır; PEX ile B'yi de bulmalı) ---
        C.baglan("127.0.0.1:" + A.port());
        ok(bekle(new Kosul() {
            public boolean test() {
                return C.defter().gezegen(idA) != null && C.defter().gezegen(idB) != null;
            }
        }, 10000), "C tüm geçmişi senkronladı (A+B gezegenleri)");
        ok(bekle(new Kosul() {
            public boolean test() {
                return A.defter().olaySayisi() == C.defter().olaySayisi()
                        && B.defter().olaySayisi() == C.defter().olaySayisi();
            }
        }, 10000), "üç düğümün defteri aynı: " + A.defter().olaySayisi() + " olay");
        ok(bekle(new Kosul() {
            public boolean test() {
                boolean bC = false, cB = false;
                for (Object o : dizi(dunya(B), "esler")) if (idC.equals(cast(o).get("n"))) bC = true;
                for (Object o : dizi(dunya(C), "esler")) if (idB.equals(cast(o).get("n"))) cB = true;
                return bC && cB;
            }
        }, 20000), "PEX: B ile C birbirini buldu (tam ağ)");

        // --- ittifak bozma + ad değiştirme ---
        String paktId = null;
        for (Object o : dizi(dunya(B), "paktlar")) {
            Map<String, Object> p = cast(o);
            if ("Test Paktı".equals(p.get("ad"))) paktId = Json.al(p, "id", "");
        }
        ok(paktId != null && B.paktBoz(paktId) == null, "B ittifakı bozdu");
        ok(bekle(new Kosul() {
            public boolean test() {
                for (Object o : dizi(dunya(C), "paktlar")) {
                    Map<String, Object> p = cast(o);
                    if ("Test Paktı".equals(p.get("ad")) && Boolean.TRUE.equals(p.get("bozuk"))) return true;
                }
                return false;
            }
        }, 8000), "ittifak bozulması C'ye yayıldı");

        ok(A.adDegistir("Aurelia-2") == null, "A adını değiştirdi");
        ok(bekle(new Kosul() {
            public boolean test() {
                Gezegen g = C.defter().gezegen(idA);
                return g != null && "Aurelia-2".equals(g.ad);
            }
        }, 8000), "ad değişikliği C'ye yayıldı");

        // --- davet kodu ---
        String davet = A.davetKodu();
        ok(davet.startsWith("VT1."), "davet kodu VT1. ile başlıyor: " + davet);
        Bellek depD = new Bellek();
        Dugum D = dugum("Draco", 4, "Başka-Galaksi", depD);
        ok(D.baglan(davet) == null, "D davet koduyla bağlanmayı denedi");
        ok(bekle(new Kosul() {
            public boolean test() {
                return galaksi.equals(D.profil().galaksi);
            }
        }, 5000), "D davet kodundaki galaksiye geçti");
        ok(bekle(new Kosul() {
            public boolean test() {
                return D.defter().gezegen(idA) != null && A.defter().gezegen(D.kimlik().dugumId) != null;
            }
        }, 12000), "D davet koduyla ağa katıldı");

        // --- kalıcılık ---
        Defter d2 = new Defter(depA);
        d2.yukle();
        ok(d2.olaySayisi() == A.defter().olaySayisi(), "A defteri diskten aynı olay sayısıyla yüklendi: " + d2.olaySayisi());

        // --- kopma ---
        B.durdur();
        ok(bekle(new Kosul() {
            public boolean test() {
                for (Object o : dizi(dunya(A), "esler")) if (idB.equals(cast(o).get("n"))) return false;
                return true;
            }
        }, 15000), "B kapatılınca A eş listesinden düştü");

        A.durdur();
        C.durdur();
        D.durdur();

        System.out.println();
        System.out.println("SONUC: " + gecen + " gecti, " + kalan + " kaldi");
        if (kalan > 0) System.exit(1);
    }
}
