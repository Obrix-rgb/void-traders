package dev.obrix.voidtraders;

/** Oyunun tüm sabitleri ve ekonomi formülleri (v2). Değişiklik → hem Defter hem arayüz aynı sayıları görür. */
public final class Kurallar {
    private Kurallar() {
    }

    public static final String[] KAYNAK_AD = {"Cevher", "Buz", "Yakıt", "Plazma", "Kristal"};
    public static final String[] KAYNAK_KISA = {"Cev", "Buz", "Yak", "Plz", "Kri"};
    public static final String[] BINA_AD = {
            "Maden", "Buz Kapanı", "Yakıt Arıtıcı", "Plazma Toplayıcı", "Kristal Lab.", "Depo",
            "Kışla", "Kale"
    };
    public static final String[] BINA_SIMGE = {"⛏", "❄", "⚙", "⚡", "💎", "📦", "⚔", "🛡"};
    public static final int BINA_SAYISI = 8;
    public static final int Kisla = 6;
    public static final int Kale = 7;

    /** Taban fiyat (1 birim kaynağın kredi karşılığı) — yalnız servet hesabı ve ipucu içindir. */
    public static final long[] TABAN_FIYAT = {2, 3, 5, 9, 16};

    /** Bina → ana kaynak indeksi ve yan kaynak indeksi (yükseltme maliyeti). */
    public static final int[] ANA = {0, 1, 2, 3, 4, 0, 0, 0};
    public static final int[] YAN = {2, 0, 1, 2, 3, 1, 2, 4};

    public static final long BAS_KREDI = 3000;
    public static final long[] BAS_KAYNAK = {500, 500, 500, 300, 200};
    public static final int BAS_SEVIYE = 1;
    public static final int MAX_SEVIYE = 25;

    // ---------------------------------------------------------------- zaman
    /** 1 oyun günü = 10 gerçek dakika. */
    public static final long GUN_MS = 10 * 60 * 1000L;
    /** 1 oyun yılı = 24 oyun günü (4 saat). */
    public static final int YIL_GUN = 24;
    /** Yeni alınan bölge kaç oyun günü saldırılamaz. */
    public static final int KORUMA_GUN = 7;
    /** Haraç kaç oyun günü sürer. */
    public static final int HARAC_GUN = 1;
    public static final double HARAC_ORAN = 0.20;
    /** Galaktik Merkez yalnız yılın son kaç oyun gününde saldırılabilir. */
    public static final int HUCUM_SON_GUN = 2;

    /**
     * Yıldız maden stoğu döngüsü (GERÇEK saat): zenginlik 1 → 5 sa, 2 → 10 sa, 3 → 20 sa.
     * Ordu bir yıldıza konuşlanınca bu süre boyunca maden çıkarır; süre dolunca stok teslim edilir
     * ve ordu kendiliğinden eve döner. Uygulama kapalıyken de zaman damgasıyla işler.
     */
    public static final int[] DONGU_SAAT = {5, 10, 20};

    public static long donguMs(int zenginlik) {
        int i = Math.max(1, Math.min(3, zenginlik)) - 1;
        return DONGU_SAAT[i] * 3600_000L;
    }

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

    /** Kale'nin gezegene kattığı taban savunma puanı. */
    public static double kaleSavunma(int seviye) {
        return 30.0 * Math.pow(seviye, 1.15);
    }

    public static String kisalt(String s, int max) {
        if (s == null) return "";
        s = s.replaceAll("[\\p{Cntrl}]", "").trim();
        if (s.length() > max) s = s.substring(0, max);
        return s;
    }
}
