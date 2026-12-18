package dev.obrix.voidtraders;

import java.util.LinkedHashMap;
import java.util.Map;

/** Bir ordu grubu: hangi birliklerden kaç tane, nereye, ne durumda. Defter durumundan türetilir. */
public final class Ordu {
    public String id;
    public String sahip;
    public long[] adet = new long[Asker.ID.length];
    /** "yildiz" | "merkez" | "gezegen" */
    public String gorev;
    public int yildiz = -1;
    public String hedef = "";
    public long kalkisTs;
    public long varisTs;
    /** "yolda" | "bekliyor" | "konuslu" | "donuyor" */
    public String durum = "yolda";
    /** Konuşlanma başlangıcı (maden üretimi bunun üzerinden hesaplanır). */
    public long konuslTs;
    /** Yıldızdaki kalış bitişi: bu anda ordu kendiliğinden eve döner (0 = süresiz, ör. Merkez). */
    public long konuslBitis;
    public boolean savasOldu;
    public boolean kazandi;

    public long toplam() {
        return Asker.toplam(adet);
    }

    public Ordu kopya() {
        Ordu o = new Ordu();
        o.id = id;
        o.sahip = sahip;
        System.arraycopy(adet, 0, o.adet, 0, adet.length);
        o.gorev = gorev;
        o.yildiz = yildiz;
        o.hedef = hedef;
        o.kalkisTs = kalkisTs;
        o.varisTs = varisTs;
        o.durum = durum;
        o.konuslTs = konuslTs;
        o.konuslBitis = konuslBitis;
        o.savasOldu = savasOldu;
        o.kazandi = kazandi;
        return o;
    }

    public Map<String, Object> json() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("sahip", sahip);
        long[] a = new long[adet.length];
        System.arraycopy(adet, 0, a, 0, adet.length);
        m.put("adet", a);
        m.put("gorev", gorev);
        m.put("yildiz", (long) yildiz);
        m.put("hedef", hedef == null ? "" : hedef);
        m.put("kalkisTs", kalkisTs);
        m.put("varisTs", varisTs);
        m.put("durum", durum);
        m.put("konuslTs", konuslTs);
        m.put("konuslBitis", konuslBitis);
        m.put("savasOldu", savasOldu);
        m.put("kazandi", kazandi);
        return m;
    }
}
