package dev.obrix.voidtraders;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** Kalıcılık: kimlik anahtarları, profil, ayarlar (SharedPreferences) ve olay defteri (dosya). */
public final class Kasa {
    private final SharedPreferences sp;
    private final File defterDosyasi;

    public Kasa(Context c) {
        this.sp = c.getSharedPreferences("vt", Context.MODE_PRIVATE);
        this.defterDosyasi = new File(c.getFilesDir(), "defter.json");
    }

    // ------------------------------------------------------------------ kimlik
    public Kimlik kimlik() {
        String ozel = sp.getString("ozel", "");
        String acik = sp.getString("acik", "");
        if (!ozel.isEmpty() && !acik.isEmpty()) {
            Kimlik k = Kimlik.yukle(ozel, acik);
            if (k != null) return k;
        }
        Kimlik k = Kimlik.uret();
        sp.edit().putString("ozel", Kripto.ozelB64(k.ozel)).putString("acik", k.pubB64).apply();
        return k;
    }

    // ------------------------------------------------------------------ profil
    public Dugum.Profil profil() {
        Dugum.Profil p = new Dugum.Profil();
        p.kurulu = sp.getBoolean("kurulu", false);
        p.ad = sp.getString("ad", "");
        p.galaksi = sp.getString("galaksi", "");
        p.renk = sp.getInt("renk", 0);
        if (p.galaksi.isEmpty()) {
            p.galaksi = "Nebula-" + (1000 + new java.util.Random().nextInt(9000));
            sp.edit().putString("galaksi", p.galaksi).apply();
        }
        return p;
    }

    public void profilKaydet(Dugum.Profil p) {
        sp.edit()
                .putBoolean("kurulu", p.kurulu)
                .putString("ad", p.ad == null ? "" : p.ad)
                .putString("galaksi", p.galaksi == null ? "" : p.galaksi)
                .putInt("renk", p.renk)
                .apply();
    }

    // ------------------------------------------------------------------ ayarlar
    public String ayar(String k, String varsayilan) {
        return sp.getString("a_" + k, varsayilan);
    }

    public void ayarYaz(String k, String v) {
        sp.edit().putString("a_" + k, v == null ? "" : v).apply();
    }

    public String guncellemeOku() {
        return sp.getString("guncelleme", "");
    }

    public void guncellemeYaz(String json) {
        sp.edit().putString("guncelleme", json == null ? "" : json).apply();
    }

    // ------------------------------------------------------------------ defter dosyası
    public Defter.Depo defterDeposu() {
        return new Defter.Depo() {
            @Override
            public synchronized String oku() {
                if (!defterDosyasi.exists()) return null;
                try (FileInputStream in = new FileInputStream(defterDosyasi)) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int r;
                    while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
                    return new String(bo.toByteArray(), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    return null;
                }
            }

            @Override
            public synchronized void yaz(String json) {
                try {
                    File gecici = new File(defterDosyasi.getParentFile(), "defter.json.tmp");
                    try (FileOutputStream o = new FileOutputStream(gecici)) {
                        o.write(json.getBytes(StandardCharsets.UTF_8));
                        o.getFD().sync();
                    }
                    if (!gecici.renameTo(defterDosyasi)) {
                        // yeniden adlandırma olmadıysa doğrudan yaz
                        try (FileOutputStream o = new FileOutputStream(defterDosyasi)) {
                            o.write(json.getBytes(StandardCharsets.UTF_8));
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        };
    }
}
