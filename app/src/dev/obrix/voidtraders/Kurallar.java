package dev.obrix.voidtraders;

/** Oyunun tüm sabitleri ve ekonomi formülleri. Değişiklik → hem Defter hem arayüz aynı sayıları görür. */
public final class Kurallar {
    private Kurallar() {
    }

    public static final String[] KAYNAK_AD = {"Cevher", "Buz", "Yakıt", "Plazma", "Kristal"};
    public static final String[] KAYNAK_KISA = {"Cev", "Buz", "Yak", "Plz", "Kri"};
    public static final String[] BINA_AD = {
            "Maden", "Buz Kapanı", "Yakıt Arıtıcı", "Plazma Toplayıcı", "Kristal Lab.", "Depo"
    };
    public static final String[] BINA_SIMGE = {"⛏", "❄", "⚙", "⚡", "💎", "📦"};

    /** Taban fiyat (1 birim kaynağın kredi karşılığı) — yalnız servet hesabı ve ipucu içindir. */
    public static final long[] TABAN_FIYAT = {2, 3, 5, 9, 16};

    /** Bina → ana kaynak indeksi (üretilen) ve yan kaynak indeksi (yükseltme maliyeti). */
    public static final int[] ANA = {0, 1, 2, 3, 4, 0};
    public static final int[] YAN = {2, 0, 1, 2, 3, 1};

    public static final long BAS_KREDI = 3000;
    public static final long[] BAS_KAYNAK = {500, 500, 500, 300, 200};
    public static final int BAS_SEVIYE = 1;
    public static final int MAX_SEVIYE = 25;

    /** Geciken oyuncuya verilen telafi sınırı (dakika). */
    public static final long TELAFI_DAKIKA = 30;

    /** Kaynak üretimi: dakikada 24 × seviye. */
    public static long oran(int seviye) {
        return 24L * seviye;
    }

    /** Depo kapasitesi (her kaynak için ayrı). */
    public static long kapasite(int depoSeviye) {
        return 600L + 300L * depoSeviye;
    }

    /** Kredi geliri: dakikada 3 + tüm bina seviyelerinin toplamı. */
    public static long gelir(int[] bina) {
        long s = 0;
        for (int x : bina) s += x;
        return 3L + s;
    }

    public static long krediMaliyet(int seviye) {
        return Math.round(200.0 * Math.pow(seviye, 1.4));
    }

    public static long anaMaliyet(int seviye) {
        return 120L * seviye;
    }

    public static long yanMaliyet(int seviye) {
        return 60L * seviye;
    }

    public static String kisalt(String s, int max) {
        if (s == null) return "";
        s = s.replaceAll("[\\p{Cntrl}]", "").trim();
        if (s.length() > max) s = s.substring(0, max);
        return s;
    }
}
