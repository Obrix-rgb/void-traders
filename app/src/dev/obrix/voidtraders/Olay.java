package dev.obrix.voidtraders;

import java.security.PublicKey;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * İmzalı olay zarfı.
 * Tek imzalı:  {id, t, ts, n, p, b, s}      — imza metni: VT1|EVENT|t|ts|n|p|kanon(b)
 * Çift imzalı: {id, t, ts, n, p, bp, b, sa, sb} — imza metni: VT1|BILATERAL|kanon(b)
 */
public final class Olay {
    private Olay() {
    }

    public static String tekMetin(String t, long ts, String n, String p, Object b) {
        return "VT1|EVENT|" + t + "|" + ts + "|" + n + "|" + p + "|" + Json.kanon(b);
    }

    public static String ciftMetin(Object b) {
        return "VT1|BILATERAL|" + Json.kanon(b);
    }

    public static String kimlik(String metin) {
        return Kripto.sha256Hex(metin).substring(0, 16);
    }

    public static Map<String, Object> tek(String t, Object b, Kimlik k, long ts) {
        String metin = tekMetin(t, ts, k.dugumId, k.pubB64, b);
        Map<String, Object> ev = new LinkedHashMap<>();
        ev.put("id", kimlik(metin));
        ev.put("t", t);
        ev.put("ts", ts);
        ev.put("n", k.dugumId);
        ev.put("p", k.pubB64);
        ev.put("b", b);
        ev.put("s", Kripto.imzala(k.ozel, metin));
        return ev;
    }

    public static Map<String, Object> cift(String t, Object b,
                                          String aId, String aPub, String bId, String bPub,
                                          String sa, String sb) {
        String metin = ciftMetin(b);
        Map<String, Object> ev = new LinkedHashMap<>();
        ev.put("id", kimlik(metin));
        ev.put("t", t);
        ev.put("ts", Json.sayi(((Map<?, ?>) b).get("ts"), 0));
        ev.put("n", aId);
        ev.put("p", aPub);
        ev.put("bp", bPub);
        ev.put("b", b);
        ev.put("sa", sa);
        ev.put("sb", sb);
        return ev;
    }

    public static boolean ciftMi(String t) {
        return "ticaret".equals(t) || "pakt".equals(t);
    }

    public static boolean dogrula(Map<String, Object> ev) {
        try {
            if (ev == null) return false;
            Object to = ev.get("t");
            Object tso = ev.get("ts");
            Object no = ev.get("n");
            Object po = ev.get("p");
            Object bo = ev.get("b");
            Object ido = ev.get("id");
            if (!(to instanceof String) || !(bo instanceof Map) || !(no instanceof String)
                    || !(po instanceof String) || !(ido instanceof String) || !(tso instanceof Number)) {
                return false;
            }
            long ts = ((Number) tso).longValue();
            String t = (String) to;
            String n = (String) no;
            String p = (String) po;
            String id = (String) ido;
            PublicKey ap = Kripto.acikAnahtar(p);
            if (ap == null || !Kripto.dugumId(ap).equals(n)) return false;

            if (ciftMi(t)) {
                Object bpo = ev.get("bp");
                Object sao = ev.get("sa");
                Object sbo = ev.get("sb");
                if (!(bpo instanceof String) || !(sao instanceof String) || !(sbo instanceof String)) return false;
                PublicKey bp = Kripto.acikAnahtar((String) bpo);
                if (bp == null) return false;
                String bId = Kripto.dugumId(bp);
                Map<?, ?> b = (Map<?, ?>) bo;
                if (!n.equals(b.get("a")) || !bId.equals(b.get("b"))) return false;
                String metin = ciftMetin(b);
                if (!id.equals(kimlik(metin))) return false;
                return Kripto.dogrula(ap, metin, (String) sao) && Kripto.dogrula(bp, metin, (String) sbo);
            }

            Object so = ev.get("s");
            if (!(so instanceof String)) return false;
            String metin = tekMetin(t, ts, n, p, bo);
            if (!id.equals(kimlik(metin))) return false;
            return Kripto.dogrula(ap, metin, (String) so);
        } catch (Exception e) {
            return false;
        }
    }
}
