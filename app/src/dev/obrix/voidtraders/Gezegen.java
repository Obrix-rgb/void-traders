package dev.obrix.voidtraders;

import java.util.LinkedHashMap;
import java.util.Map;

/** Bir oyuncunun ana gezegeni ve üzerindeki her şey (defterden türetilir, her eşte aynıdır). */
public final class Gezegen {
    public String id;
    public String ad;
    public int renk;
    public long kredi;
    public long[] kaynak = new long[5];
    public int[] bina = {1, 1, 1, 1, 1, 1, 1, 1};
    /** Evdeki garnizon (üretilen ve dönen askerler). */
    public long[] asker = new long[Asker.ID.length];
    /** Asker türlerinin ayrı seviyeleri. */
    public int[] askerSv = {1, 1, 1, 1, 1, 1};
    /** Bu gezegeni haraca bağlayan oyuncu ("" = yok). */
    public String haracAlan = "";
    public long haracBitis;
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

    /** Evdeki garnizonun savunma puanı (Kale + bonus hariç). */
    public double garnizonSavunma() {
        double s = 0;
        for (int i = 0; i < Asker.ID.length; i++) {
            if (asker[i] <= 0) continue;
            s += Asker.savunmaGuc(i, asker[i], askerSv[i]) * Asker.ozelSavunma(i);
        }
        return s;
    }

    /** Garnizonun kabaca askerî gücü (sıralama için): saldırı + savunma. */
    public double askeriGuc() {
        double s = 0;
        for (int i = 0; i < Asker.ID.length; i++) {
            if (asker[i] <= 0) continue;
            s += (Asker.SAL[i] + Asker.SAV[i]) * Asker.carpan(askerSv[i]) * asker[i];
        }
        return s;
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
        System.arraycopy(bina, 0, g.bina, 0, Kurallar.BINA_SAYISI);
        System.arraycopy(asker, 0, g.asker, 0, Asker.ID.length);
        System.arraycopy(askerSv, 0, g.askerSv, 0, Asker.ID.length);
        g.haracAlan = haracAlan;
        g.haracBitis = haracBitis;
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
        int[] b = new int[Kurallar.BINA_SAYISI];
        System.arraycopy(bina, 0, b, 0, Kurallar.BINA_SAYISI);
        m.put("bina", b);
        m.put("asker", asker);
        m.put("askerSv", askerSv);
        m.put("haracAlan", haracAlan == null ? "" : haracAlan);
        m.put("haracBitis", haracBitis);
        m.put("sonTs", sonTs);
        m.put("kap", kap());
        long[] o = new long[5];
        for (int i = 0; i < 5; i++) o[i] = oran(i);
        m.put("oran", o);
        m.put("gelir", gelir());
        m.put("toplamBina", toplamBina());
        m.put("servet", servet());
        m.put("guc", Math.round(askeriGuc()));
        m.put("kale", Math.round(Kurallar.kaleSavunma(bina[Kurallar.Kale])));
        return m;
    }
}
