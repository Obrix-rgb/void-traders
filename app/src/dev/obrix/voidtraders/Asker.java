package dev.obrix.voidtraders;

/** Asker türleri: saldırı/savunma/hız, özel güçler, seviye çarpanı, maliyetler. */
public final class Asker {
    private Asker() {
    }

    public static final String[] ID = {"lejyon", "nisanci", "muhafiz", "yikici", "akinci", "komando"};
    public static final String[] AD = {"Lejyoner", "Nişancı", "Muhafız", "Yıkıcı", "Akıncı", "Komando"};
    public static final String[] KISA = {"Lej", "Niş", "Muh", "Yık", "Akı", "Kom"};
    public static final String[] OZEL_AD = {"Kalkan Duvarı", "İlk Vuruş", "Siper", "Kuşatma", "Yıldırım", "Baskın"};
    public static final String[] OZEL = {
            "Savunmada savunma puanı +%15",
            "Saldırıda saldırı puanı +%25",
            "Savunmada savunma puanı +%20",
            "Yıldız ve merkez savunmasına karşı +%30",
            "Ordu yürüyüş hızı +%35",
            "Ganimet +%50, saldırı kaybı −%15"
    };

    public static final double[] SAL = {10, 18, 6, 22, 9, 26};
    public static final double[] SAV = {12, 5, 22, 10, 6, 18};
    public static final double[] HIZ = {50, 45, 35, 25, 90, 60};
    public static final long[] KREDI = {120, 170, 150, 280, 100, 450};
    public static final int[][] MALZEME = {
            {30, 15, 0, 0, 0},
            {20, 0, 25, 10, 0},
            {45, 25, 0, 0, 0},
            {60, 0, 40, 20, 5},
            {15, 10, 25, 0, 0},
            {40, 30, 20, 35, 20}
    };
    /** Üretim için Kışla seviyesi şartı. */
    public static final int[] KISLA_GEREK = {1, 2, 2, 3, 2, 5};
    /** Maden bölgesinde dakikada kişi başına çıkarılan kaynak (zenginlik ile çarpılır). */
    public static final double[] MADEN_GUC = {0.15, 0.05, 0.10, 0.45, 0.05, 0.20};
    public static final int MAX_SV = 10;

    public static final int LEJYON = 0;
    public static final int NISANCI = 1;
    public static final int MUHAFIZ = 2;
    public static final int YIKICI = 3;
    public static final int AKINCI = 4;
    public static final int KOMANDO = 5;

    public static int tip(String id) {
        if (id == null) return -1;
        for (int i = 0; i < ID.length; i++) if (ID[i].equals(id)) return i;
        return -1;
    }

    public static int tipSayisi() {
        return ID.length;
    }

    /** Seviye çarpanı: sv 1 → 1.0, her seviye +%12. */
    public static double carpan(int sv) {
        if (sv < 1) sv = 1;
        if (sv > MAX_SV) sv = MAX_SV;
        return 1.0 + 0.12 * (sv - 1);
    }

    public static double saldiriGuc(int tip, long adet, int sv) {
        return adet * SAL[tip] * carpan(sv);
    }

    public static double savunmaGuc(int tip, long adet, int sv) {
        return adet * SAV[tip] * carpan(sv);
    }

    /** Saldırıda özel güç çarpanı. yildizSavunmasi: hedef yıldız/merkez ise true. */
    public static double ozelSaldiri(int tip, boolean yildizSavunmasi) {
        if (tip == NISANCI) return 1.25;
        if (tip == YIKICI) return yildizSavunmasi ? 1.30 : 1.0;
        return 1.0;
    }

    /** Savunmada özel güç çarpanı. */
    public static double ozelSavunma(int tip) {
        if (tip == LEJYON) return 1.15;
        if (tip == MUHAFIZ) return 1.20;
        return 1.0;
    }

    public static long uretimKredi(int tip, long adet) {
        return KREDI[tip] * adet;
    }

    public static long[] uretimKaynak(int tip, long adet) {
        long[] r = new long[5];
        for (int i = 0; i < 5; i++) r[i] = MALZEME[tip][i] * adet;
        return r;
    }

    /** Asker türü seviye yükseltme maliyeti (sv → sv+1). */
    public static long yukseltKredi(int tip, int sv) {
        return KREDI[tip] * sv;
    }

    public static long[] yukseltKaynak(int tip, int sv) {
        long[] r = new long[5];
        for (int i = 0; i < 5; i++) r[i] = MALZEME[tip][i] * sv;
        return r;
    }

    /** Ordunun yürüyüş hızı: kişi sayısına göre ağırlıklı ortalama (Akıncı +%35). */
    public static double orduHizi(long[] adet) {
        double toplam = 0, agirlik = 0;
        for (int i = 0; i < ID.length; i++) {
            if (adet[i] <= 0) continue;
            double h = HIZ[i] * (i == AKINCI ? 1.35 : 1.0);
            toplam += h * adet[i];
            agirlik += adet[i];
        }
        if (agirlik <= 0) return HIZ[0];
        return toplam / agirlik;
    }

    public static double madenHizi(long[] adet, int[] sv) {
        double s = 0;
        for (int i = 0; i < ID.length; i++) {
            if (adet[i] <= 0) continue;
            s += adet[i] * MADEN_GUC[i] * carpan(sv == null ? 1 : sv[i]);
        }
        return s;
    }

    public static long toplam(long[] adet) {
        long s = 0;
        for (long x : adet) s += x;
        return s;
    }
}
