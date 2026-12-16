package dev.obrix.voidtraders;

import java.util.LinkedHashMap;
import java.util.Map;

/** Bir ticaret tarafının verdiği/aldığı: kredi + 5 kaynak. */
public final class Miktar {
    public long kredi;
    public long[] r = new long[5];

    public static Miktar oku(Object o) {
        if (!(o instanceof Map)) return null;
        Map<?, ?> m = (Map<?, ?>) o;
        Miktar x = new Miktar();
        x.kredi = Json.sayi(m.get("kredi"), 0);
        Object ro = m.get("r");
        if (ro instanceof Iterable) {
            int i = 0;
            for (Object v : (Iterable<?>) ro) {
                if (i >= 5) break;
                x.r[i++] = Json.sayi(v, 0);
            }
            for (; i < 5; i++) x.r[i] = 0;
        } else if (ro instanceof long[]) {
            long[] a = (long[]) ro;
            for (int i = 0; i < 5 && i < a.length; i++) x.r[i] = a[i];
        } else if (ro instanceof int[]) {
            int[] a = (int[]) ro;
            for (int i = 0; i < 5 && i < a.length; i++) x.r[i] = a[i];
        } else if (ro != null) {
            return null;
        }
        return x;
    }

    public boolean gecerli() {
        if (kredi < 0) return false;
        for (long x : r) if (x < 0) return false;
        return true;
    }

    public boolean bos() {
        if (kredi != 0) return false;
        for (long x : r) if (x != 0) return false;
        return true;
    }

    public long toplamKaynak() {
        long s = 0;
        for (long x : r) s += x;
        return s;
    }

    public Map<String, Object> json() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kredi", kredi);
        long[] k = new long[5];
        System.arraycopy(r, 0, k, 0, 5);
        m.put("r", k);
        return m;
    }

    public Miktar kopya() {
        Miktar x = new Miktar();
        x.kredi = kredi;
        System.arraycopy(r, 0, x.r, 0, 5);
        return x;
    }

    /** "120 Cevher + 300 ₡" gibi kısa metin. */
    public String metin() {
        StringBuilder sb = new StringBuilder();
        if (kredi > 0) sb.append(kredi).append(" ₡");
        for (int i = 0; i < 5; i++) {
            if (r[i] > 0) {
                if (sb.length() > 0) sb.append(" + ");
                sb.append(r[i]).append(" ").append(Kurallar.KAYNAK_AD[i]);
            }
        }
        return sb.length() == 0 ? "—" : sb.toString();
    }
}
