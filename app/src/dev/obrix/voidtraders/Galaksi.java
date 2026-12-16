package dev.obrix.voidtraders;

/**
 * Galaksinin deterministik haritası: galaksi adı tohumundan üretilen 40 yıldız + merkez.
 * Aynı galaksi adını kullanan tüm eşler aynı haritayı görür; harita defterde saklanmaz.
 */
public final class Galaksi {
    private Galaksi() {
    }

    public static final int YILDIZ_SAYISI = 40;

    public static final String[] TUR_AD = {"Kırmızı Cüce", "Sarı Yıldız", "Mavi Dev", "Beyaz Cüce", "Nötron Yıldızı", "İkili Yıldız"};
    public static final String[] TUR_KISA = {"K. Cüce", "Sarı", "Mavi Dev", "Beyaz Cüce", "Nötron", "İkili"};
    public static final String[] TUR_BONUS = {
            "Kaynak üretimi +%6", "Kredi geliri +%10", "Saldırı gücü +%8",
            "Savunma gücü +%8", "Ordu hızı +%12", "Maden üretimi +%15"
    };
    public static final double[] TUR_DEGER = {0.06, 0.10, 0.08, 0.08, 0.12, 0.15};
    public static final String[] TUR_RENK = {"#ff7b6b", "#ffd166", "#8ab4ff", "#e8f0ff", "#c084fc", "#ffa94d"};

    /** Galaktik Merkez'in nötr muhafız gücü. */
    public static final int MERKEZ_SAVUNMA = 3000;
    public static final String MERKEZ_AD = "Galaktik Merkez";
    public static final String[] MERKEZ_BONUS = {
            "Tüm kaynak üretimi +%25", "Ordu saldırı gücü +%15",
            "Ordu savunma gücü +%15", "Ordu hızı +%10"
    };

    public static final class Yildiz {
        public int i;
        public String ad;
        public String sistem;
        public double x, y, z;
        public int tur;
        public int maden;
        public int zenginlik;
        public int savunma;
        public String[] gezegenler;
    }

    // ---------------------------------------------------------------- rastgele
    private static int fnv(String s) {
        int h = 0x811c9dc5;
        for (int i = 0; i < s.length(); i++) {
            h ^= s.charAt(i);
            h *= 0x01000193;
        }
        return h;
    }

    private static final class Rng {
        int s;

        Rng(int seed) {
            s = seed == 0 ? 0x9E3779B9 : seed;
            for (int i = 0; i < 4; i++) sonraki();
        }

        int sonraki() {
            s ^= s << 13;
            s ^= s >>> 17;
            s ^= s << 5;
            return s;
        }

        double ond() {
            return (sonraki() & 0xffffffffL) / 4294967296.0;
        }

        int ara(int a, int b) {
            return a + (int) (ond() * (b - a + 1));
        }
    }

    private static final String[] ONEK = {
            "Al", "Ve", "Kor", "Zan", "Mir", "Sol", "Dra", "Cy", "Nyx", "Or", "Tau", "Ly",
            "Ael", "Ves", "Kry", "Xan", "Ori", "Pyr", "Hal", "Eur", "Ix", "Thal", "Rho", "Ur"
    };
    private static final String[] SON = {
            "dara", "x", "ion", "ta", "mir", "nus", "ra", "vex", "th", "lon", "sa", "gar",
            "nis", "tor", "quen", "dor", "el", "is", "ur", "ya"
    };
    private static final String[] ROMA = {"I", "II", "III", "IV"};

    private static String adUret(Rng r) {
        String a = ONEK[(int) (r.ond() * ONEK.length) % ONEK.length] + SON[(int) (r.ond() * SON.length) % SON.length];
        return a + "-" + (1 + (int) (r.ond() * 9));
    }

    private static volatile String onbellekAd = "";
    private static volatile Yildiz[] onbellek;

    public static synchronized Yildiz[] uret(String galaksiAdi) {
        String ad = galaksiAdi == null ? "" : galaksiAdi;
        Yildiz[] y = onbellek;
        if (y != null && onbellekAd.equals(ad)) return y;
        Rng r = new Rng(fnv("VT-GALAKSI|" + ad));
        y = new Yildiz[YILDIZ_SAYISI];
        for (int i = 0; i < YILDIZ_SAYISI; i++) {
            Yildiz z = new Yildiz();
            z.i = i;
            z.ad = adUret(r);
            String kok = z.ad.substring(0, z.ad.lastIndexOf('-'));
            z.sistem = kok + " Sistemi";
            int kol = i % 3;
            double t = i / (double) YILDIZ_SAYISI;
            double aci = kol * (2 * Math.PI / 3) + t * 5.4 + r.ond() * 0.30;
            double rad = 16 + t * 78 + r.ond() * 8;
            z.x = Math.round(Math.cos(aci) * rad * 10) / 10.0;
            z.z = Math.round(Math.sin(aci) * rad * 10) / 10.0;
            z.y = Math.round((r.ond() - 0.5) * 14 * 10) / 10.0;
            double u = r.ond();
            z.tur = u < 0.24 ? 0 : u < 0.48 ? 1 : u < 0.63 ? 2 : u < 0.75 ? 3 : u < 0.84 ? 4 : 5;
            z.maden = (int) (r.ond() * 5) % 5;
            z.zenginlik = 1 + (int) (r.ond() * 3) % 3;
            z.savunma = 120 + 90 * z.zenginlik + ((z.tur == 2 || z.tur == 4) ? 100 : 0) + (i % 4) * 20;
            int gp = 1 + (int) (r.ond() * 3) % 3;
            z.gezegenler = new String[gp];
            for (int k = 0; k < gp; k++) z.gezegenler[k] = kok + " " + ROMA[k];
            y[i] = z;
        }
        onbellekAd = ad;
        onbellek = y;
        return y;
    }

    public static Yildiz yildiz(String galaksiAdi, int i) {
        if (i < 0 || i >= YILDIZ_SAYISI) return null;
        return uret(galaksiAdi)[i];
    }

    // ---------------------------------------------------------------- konumlar / mesafe
    /** Bir oyuncunun ana gezegeninin galaksi haritasındaki konumu (kimlikten türetilir). */
    public static double[] anaGezegen(String dugumId) {
        int h = fnv("VT-ANA|" + dugumId);
        double aci = ((h & 0xffff) / 65536.0) * 2 * Math.PI;
        double rad = 30 + ((h >>> 16) & 0xffff) / 65536.0 * 46;
        double yy = (((h >>> 8) & 0xff) / 255.0 - 0.5) * 10;
        return new double[]{Math.round(Math.cos(aci) * rad * 10) / 10.0, yy, Math.round(Math.sin(aci) * rad * 10) / 10.0};
    }

    public static double mesafe(double[] a, double[] b) {
        double dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static double mesafe(Yildiz y, double[] p) {
        double dx = y.x - p[0], dy = y.y - p[1], dz = y.z - p[2];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Merkez (0,0,0) ile konum arasındaki uzaklık. */
    public static double merkezMesafe(double[] p) {
        return Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
    }

    /** Yol süresi (ms): mesafe / hız → oyun günü; 0.75 ölçek, en az 4 saniye. */
    public static long yolSuresiMs(double hiz, double mesafe) {
        double gun = mesafe / Math.max(1.0, hiz) * 0.75;
        return Math.max(4000L, Math.round(gun * Kurallar.GUN_MS));
    }

    // ---------------------------------------------------------------- oyun zamanı
    public static long gunIndex(long ts, long ilkKur) {
        if (ilkKur <= 0) return 0;
        long d = ts - ilkKur;
        return d < 0 ? 0 : d / Kurallar.GUN_MS;
    }

    public static int yilGun(long ts, long ilkKur) {
        long g = gunIndex(ts, ilkKur);
        return (int) (g % Kurallar.YIL_GUN);
    }

    public static int yilNo(long ts, long ilkKur) {
        return (int) (gunIndex(ts, ilkKur) / Kurallar.YIL_GUN) + 1;
    }

    /** Galaktik Merkez hücum penceresi açık mı? (yılın son HUCUM_SON_GUN günü) */
    public static boolean hucumGunu(long ts, long ilkKur) {
        if (ilkKur <= 0) return false;
        return yilGun(ts, ilkKur) >= Kurallar.YIL_GUN - Kurallar.HUCUM_SON_GUN;
    }

    /** Açık pencerenin bitiş anı (yıl sonu); pencere kapalıysa bir sonraki pencerenin başlangıcı. */
    public static long hucumSonraki(long ts, long ilkKur) {
        if (ilkKur <= 0) return 0;
        long g = gunIndex(ts, ilkKur);
        long yilBas = (g / Kurallar.YIL_GUN) * Kurallar.YIL_GUN;
        long pencereBas = ilkKur + (yilBas + Kurallar.YIL_GUN - Kurallar.HUCUM_SON_GUN) * Kurallar.GUN_MS;
        if (ts < pencereBas) return pencereBas;
        return ilkKur + (yilBas + Kurallar.YIL_GUN) * Kurallar.GUN_MS;
    }
}
