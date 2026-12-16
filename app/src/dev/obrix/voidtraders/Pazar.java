package dev.obrix.voidtraders;

import java.security.PublicKey;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pazar: imzalı teklifler, sohbet, kabul ve pakt teklifleri (defter dışı, geçici mesajlar). */
public final class Pazar {
    public static final long TEKLIF_OMUR_MS = 10 * 60 * 1000L;
    public static final int SOHBET_SINIR = 200;

    private final LinkedHashMap<String, Map<String, Object>> teklifler = new LinkedHashMap<>();
    private final LinkedHashMap<String, Map<String, Object>> sohbetler = new LinkedHashMap<>();

    // ------------------------------------------------------------------ teklif
    public static Map<String, Object> teklifOlustur(Kimlik k, String ad, Miktar ver, Miktar al, long ts) {
        String id = Kripto.rastgeleHex(8);
        long bitis = ts + TEKLIF_OMUR_MS;
        Map<String, Object> govde = new LinkedHashMap<>();
        govde.put("id", id);
        govde.put("ts", ts);
        govde.put("n", k.dugumId);
        govde.put("ad", ad);
        govde.put("ver", ver.json());
        govde.put("al", al.json());
        govde.put("bitis", bitis);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("t", "teklif");
        m.putAll(govde);
        m.put("p", k.pubB64);
        m.put("s", k.imzala("VT1|OFFER|" + Json.kanon(govde)));
        return m;
    }

    public static boolean teklifDogrula(Map<String, Object> m) {
        try {
            if (!"teklif".equals(m.get("t"))) return false;
            PublicKey acik = Kripto.acikAnahtar(Json.al(m, "p", ""));
            if (acik == null || !Kripto.dugumId(acik).equals(Json.al(m, "n", ""))) return false;
            Miktar ver = Miktar.oku(m.get("ver"));
            Miktar al = Miktar.oku(m.get("al"));
            if (ver == null || al == null || !ver.gecerli() || !al.gecerli()) return false;
            if (ver.bos() && al.bos()) return false;
            Map<String, Object> govde = new LinkedHashMap<>();
            govde.put("id", m.get("id"));
            govde.put("ts", m.get("ts"));
            govde.put("n", m.get("n"));
            govde.put("ad", m.get("ad"));
            govde.put("ver", m.get("ver"));
            govde.put("al", m.get("al"));
            govde.put("bitis", m.get("bitis"));
            return Kripto.dogrula(acik, "VT1|OFFER|" + Json.kanon(govde), Json.al(m, "s", ""));
        } catch (Exception e) {
            return false;
        }
    }

    public synchronized boolean teklifEkle(Map<String, Object> m) {
        if (!teklifDogrula(m)) return false;
        String id = Json.al(m, "id", "");
        if (id.isEmpty() || teklifler.containsKey(id)) return false;
        teklifler.put(id, m);
        return true;
    }

    public synchronized Map<String, Object> teklif(String id) {
        return teklifler.get(id);
    }

    public synchronized void teklifSil(String id) {
        teklifler.remove(id);
    }

    public synchronized List<Map<String, Object>> teklifListesi(long simdi) {
        List<Map<String, Object>> l = new ArrayList<>();
        List<String> sil = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> e : teklifler.entrySet()) {
            Map<String, Object> m = e.getValue();
            if (Json.sayi(m.get("bitis"), 0) <= simdi) {
                sil.add(e.getKey());
                continue;
            }
            l.add(new LinkedHashMap<>(m));
        }
        for (String id : sil) teklifler.remove(id);
        return l;
    }

    public synchronized List<Map<String, Object>> tumTeklifler() {
        List<Map<String, Object>> l = new ArrayList<>();
        for (Map<String, Object> m : teklifler.values()) l.add(new LinkedHashMap<>(m));
        return l;
    }

    // ------------------------------------------------------------------ kabul
    public static Map<String, Object> kabulOlustur(Kimlik k, String teklifId, long ts) {
        Map<String, Object> govde = new LinkedHashMap<>();
        govde.put("id", Kripto.rastgeleHex(8));
        govde.put("oid", teklifId);
        govde.put("n", k.dugumId);
        govde.put("ts", ts);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("t", "kabul");
        m.putAll(govde);
        m.put("p", k.pubB64);
        m.put("s", k.imzala("VT1|ACCEPT|" + Json.kanon(govde)));
        return m;
    }

    public static boolean kabulDogrula(Map<String, Object> m) {
        try {
            if (!"kabul".equals(m.get("t"))) return false;
            PublicKey acik = Kripto.acikAnahtar(Json.al(m, "p", ""));
            if (acik == null || !Kripto.dugumId(acik).equals(Json.al(m, "n", ""))) return false;
            Map<String, Object> govde = new LinkedHashMap<>();
            govde.put("id", m.get("id"));
            govde.put("oid", m.get("oid"));
            govde.put("n", m.get("n"));
            govde.put("ts", m.get("ts"));
            return Kripto.dogrula(acik, "VT1|ACCEPT|" + Json.kanon(govde), Json.al(m, "s", ""));
        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ sohbet
    public static Map<String, Object> sohbetOlustur(Kimlik k, String ad, String metin, long ts) {
        Map<String, Object> govde = new LinkedHashMap<>();
        govde.put("id", Kripto.rastgeleHex(8));
        govde.put("ts", ts);
        govde.put("n", k.dugumId);
        govde.put("ad", ad);
        govde.put("m", metin);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("t", "sohbet");
        m.putAll(govde);
        m.put("p", k.pubB64);
        m.put("s", k.imzala("VT1|CHAT|" + Json.kanon(govde)));
        return m;
    }

    public static boolean sohbetDogrula(Map<String, Object> m) {
        try {
            if (!"sohbet".equals(m.get("t"))) return false;
            PublicKey acik = Kripto.acikAnahtar(Json.al(m, "p", ""));
            if (acik == null || !Kripto.dugumId(acik).equals(Json.al(m, "n", ""))) return false;
            Map<String, Object> govde = new LinkedHashMap<>();
            govde.put("id", m.get("id"));
            govde.put("ts", m.get("ts"));
            govde.put("n", m.get("n"));
            govde.put("ad", m.get("ad"));
            govde.put("m", m.get("m"));
            return Kripto.dogrula(acik, "VT1|CHAT|" + Json.kanon(govde), Json.al(m, "s", ""));
        } catch (Exception e) {
            return false;
        }
    }

    public synchronized boolean sohbetEkle(Map<String, Object> m) {
        if (!sohbetDogrula(m)) return false;
        String id = Json.al(m, "id", "");
        if (id.isEmpty() || sohbetler.containsKey(id)) return false;
        // İmzalı ham mesaj saklanır: yeni katılan eşe aynen aktarılabilir ve yeniden doğrulanabilir.
        sohbetler.put(id, new LinkedHashMap<>(m));
        while (sohbetler.size() > SOHBET_SINIR) {
            String ilk = sohbetler.keySet().iterator().next();
            sohbetler.remove(ilk);
        }
        return true;
    }

    public synchronized List<Map<String, Object>> sohbetListesi() {
        return new ArrayList<>(sohbetler.values());
    }

    public synchronized List<Map<String, Object>> sonSohbetler(int adet) {
        List<Map<String, Object>> all = new ArrayList<>(sohbetler.values());
        if (all.size() <= adet) return all;
        return new ArrayList<>(all.subList(all.size() - adet, all.size()));
    }
}
