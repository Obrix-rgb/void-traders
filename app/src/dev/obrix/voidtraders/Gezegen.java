package dev.obrix.voidtraders;

import java.util.LinkedHashMap;
import java.util.Map;

/** Bir oyuncunun gezegen durumu (defterden türetilir, her eşte aynıdır). */
public final class Gezegen {
    public String id;
    public String ad;
    public int renk;
    public long kredi;
    public long[] kaynak = new long[5];
    public int[] bina = {1, 1, 1, 1, 1, 1};
    public long sonTs;

    public long kap() {
        return Kurallar.kapasite(bina[5]);
    }

    public long oran(int kaynakIdx) {
        return Kurallar.oran(bina[kaynakIdx]);
    }

    public long gelir() {
        return Kurallar.gelir(bina);
    }

    public long toplamBina() {
        long s = 0;
        for (int x : bina) s += x;
        return s;
    }

    public long servet() {
        long s = kredi;
        for (int i = 0; i < 5; i++) s += kaynak[i] * Kurallar.TABAN_FIYAT[i];
        return s;
    }

    /** Üretimi ts anına kadar ilerlet (kapasitede durur, kredi sınırsız). */
    public void otur(long ts) {
        if (ts <= sonTs) return;
        double dk = (ts - sonTs) / 60000.0;
        long cap = kap();
        for (int i = 0; i < 5; i++) {
            long ek = (long) Math.floor(oran(i) * dk);
            if (ek > 0) kaynak[i] = Math.min(cap, kaynak[i] + ek);
        }
        long ekK = (long) Math.floor(gelir() * dk);
        if (ekK > 0) kredi += ekK;
        sonTs = ts;
    }

    public boolean yeter(Miktar v) {
        if (v == null || !v.gecerli()) return false;
        if (kredi < v.kredi) return false;
        for (int i = 0; i < 5; i++) if (kaynak[i] < v.r[i]) return false;
        return true;
    }

    /** Verilen ver, alınan al: işlem sonrası depo kapasitesini aşmıyor mu? */
    public boolean aktarimUygun(Miktar ver, Miktar al) {
        long cap = kap();
        for (int i = 0; i < 5; i++) {
            long sonra = kaynak[i] - ver.r[i] + al.r[i];
            if (sonra > cap) return false;
        }
        return kredi - ver.kredi + al.kredi >= 0;
    }

    public void uygulaAktarim(Miktar ver, Miktar al) {
        kredi = kredi - ver.kredi + al.kredi;
        for (int i = 0; i < 5; i++) kaynak[i] = kaynak[i] - ver.r[i] + al.r[i];
    }

    public Gezegen kopya() {
        Gezegen g = new Gezegen();
        g.id = id;
        g.ad = ad;
        g.renk = renk;
        g.kredi = kredi;
        System.arraycopy(kaynak, 0, g.kaynak, 0, 5);
        System.arraycopy(bina, 0, g.bina, 0, 6);
        g.sonTs = sonTs;
        return g;
    }

    public Map<String, Object> json() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("ad", ad);
        m.put("renk", renk);
        m.put("kredi", kredi);
        long[] k = new long[5];
        System.arraycopy(kaynak, 0, k, 0, 5);
        m.put("kaynak", k);
        int[] b = new int[6];
        System.arraycopy(bina, 0, b, 0, 6);
        m.put("bina", b);
        m.put("sonTs", sonTs);
        m.put("kap", kap());
        long[] o = new long[5];
        for (int i = 0; i < 5; i++) o[i] = oran(i);
        m.put("oran", o);
        m.put("gelir", gelir());
        m.put("toplamBina", toplamBina());
        m.put("servet", servet());
        return m;
    }
}
