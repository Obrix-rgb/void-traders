package dev.obrix.voidtraders;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Gömülü Tor (libtor.so, Guardian Project derlemesi). Uygulama açılınca Tor başlar,
 * kalıcı bir v3 .onion adresi üretir ve yerel oyun portuna yönlendirir.
 * Dış ağdaki oyuncular bu adres üzerinden SOCKS5 ile bağlanır — UPnP'ye gerek yoktur.
 */
public final class TorAg {
    public interface Gozlemci {
        void torDurumu();
    }

    private static TorAg ORNEK;
    private final Context ctx;
    private Process proc;
    private Thread okuyucu;
    private Thread gozcu;
    private volatile boolean calisiyor;
    private volatile boolean hazir;
    private volatile boolean durduruldu;
    private volatile int lanPort;
    private volatile String onion = "";
    private volatile String sonHata = "";
    private volatile long baslangic;
    private final List<String> gunluk = new CopyOnWriteArrayList<>();
    private volatile Gozlemci gozlemci;

    public static synchronized TorAg al(Context context) {
        if (ORNEK == null) ORNEK = new TorAg(context.getApplicationContext());
        return ORNEK;
    }

    private TorAg(Context context) {
        this.ctx = context;
    }

    public void gozlemci(Gozlemci g) {
        this.gozlemci = g;
    }

    private void bildir() {
        Gozlemci g = gozlemci;
        if (g != null) g.torDurumu();
    }

    public boolean hazir() {
        return hazir;
    }

    public boolean calisiyor() {
        return calisiyor;
    }

    public String onion() {
        return onion;
    }

    public String sonHata() {
        return sonHata;
    }

    public List<String> gunluk() {
        return new ArrayList<>(gunluk);
    }

    private void log(String s) {
        gunluk.add(s);
        if (gunluk.size() > 400) gunluk.remove(0);
    }

    public Map<String, Object> durum() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("calisiyor", calisiyor);
        m.put("hazir", hazir);
        m.put("onion", onion);
        m.put("sure", baslangic == 0 ? 0 : (System.currentTimeMillis() - baslangic) / 1000);
        m.put("hata", sonHata == null ? "" : sonHata);
        int bas = Math.max(0, gunluk.size() - 40);
        m.put("gunluk", new ArrayList<>(gunluk.subList(bas, gunluk.size())));
        return m;
    }

    private File kok() {
        File f = new File(ctx.getFilesDir(), "tor");
        if (!f.exists()) f.mkdirs();
        return f;
    }

    public synchronized void basla(int port) {
        if (calisiyor && lanPort == port && (hazir || proc != null)) return;
        durdur();
        lanPort = port;
        durduruldu = false;
        hazir = false;
        onion = "";
        sonHata = "";
        baslangic = System.currentTimeMillis();
        File kok = kok();
        File veri = new File(kok, "veri");
        File hs = new File(kok, "hs");
        File onbellek = new File(kok, "onbellek");
        File torrc = new File(kok, "torrc");
        veri.mkdirs();
        hs.mkdirs();
        onbellek.mkdirs();
        try {
            String rc = "SocksPort 127.0.0.1:" + Socks.TOR_SOCKS + "\n"
                    + "SocksPolicy accept 127.0.0.1\n"
                    + "DataDirectory " + veri.getAbsolutePath() + "\n"
                    + "CacheDirectory " + onbellek.getAbsolutePath() + "\n"
                    + "HiddenServiceDir " + hs.getAbsolutePath() + "\n"
                    + "HiddenServiceVersion 3\n"
                    + "HiddenServicePort " + port + " 127.0.0.1:" + port + "\n"
                    + "AvoidDiskWrites 1\n"
                    + "Log notice stdout\n";
            try (FileOutputStream o = new FileOutputStream(torrc)) {
                o.write(rc.getBytes(StandardCharsets.UTF_8));
            }
            log("Tor başlatılıyor (gelen port " + port + ")");
            for (String aday : adaylar()) {
                if (aday == null) continue;
                try {
                    ProcessBuilder pb = new ProcessBuilder(aday, "--ignore-missing-torrc", "-f", torrc.getAbsolutePath());
                    pb.redirectErrorStream(true);
                    pb.directory(kok);
                    Map<String, String> env = pb.environment();
                    env.put("HOME", kok.getAbsolutePath());
                    String lib = ctx.getApplicationInfo().nativeLibraryDir;
                    env.put("LD_LIBRARY_PATH", lib == null ? "" : lib);
                    proc = pb.start();
                    calisiyor = true;
                    log("Tor süreci başladı: " + aday);
                    okuyucu = new Thread(new Runnable() {
                        @Override
                        public void run() {
                            oku();
                        }
                    });
                    okuyucu.setDaemon(true);
                    okuyucu.start();
                    gozcu = new Thread(new Runnable() {
                        @Override
                        public void run() {
                            gozetle(hs);
                        }
                    });
                    gozcu.setDaemon(true);
                    gozcu.start();
                    break;
                } catch (Exception e) {
                    log("çalıştırılamadı " + aday + ": " + e.getMessage());
                    sonHata = e.getMessage();
                }
            }
            if (proc == null) {
                sonHata = "Tor ikilisi çalıştırılamadı. " + (sonHata == null ? "" : sonHata);
                log(sonHata);
            }
            bildir();
        } catch (Exception e) {
            sonHata = "torrc yazılamadı: " + e.getMessage();
            log(sonHata);
            bildir();
        }
    }

    private List<String> adaylar() {
        List<String> l = new ArrayList<>();
        try {
            String lib = ctx.getApplicationInfo().nativeLibraryDir;
            if (lib != null) {
                File f = new File(lib, "libtor.so");
                if (f.exists()) {
                    if (!f.canExecute()) f.setExecutable(true);
                    l.add(f.getAbsolutePath());
                }
            }
        } catch (Exception ignored) {
        }
        try {
            File f = new File(ctx.getCodeCacheDir(), "tor");
            if (!f.exists()) {
                try (InputStream in = ctx.getAssets().open("libtor.bin");
                     FileOutputStream out = new FileOutputStream(f)) {
                    byte[] b = new byte[65536];
                    int r;
                    while ((r = in.read(b)) > 0) out.write(b, 0, r);
                }
                f.setExecutable(true);
            }
            l.add(f.getAbsolutePath());
        } catch (Exception ignored) {
        }
        return l;
    }

    private void oku() {
        Process p = proc;
        if (p == null) return;
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
            String satir;
            while ((satir = br.readLine()) != null) {
                log(satir);
                if (satir.contains("Bootstrapped 100%")) {
                    hazir = true;
                    bildir();
                }
                if (satir.contains("Could not bind") || satir.contains("Error")) {
                    sonHata = satir;
                }
            }
            br.close();
        } catch (Exception e) {
            log("Tor günlük okuması bitti: " + e.getMessage());
        }
        if (durduruldu) return;
        int kod = -1;
        try {
            kod = p.waitFor();
        } catch (Exception ignored) {
        }
        calisiyor = false;
        hazir = false;
        if (kod != 0 && (sonHata == null || sonHata.isEmpty())) sonHata = "Tor süreci kapandı (kod " + kod + ")";
        log("Tor süreci kapandı, kod " + kod);
        bildir();
    }

    private void gozetle(File hs) {
        File host = new File(hs, "hostname");
        while (!durduruldu && calisiyor) {
            if (onion.isEmpty()) {
                try {
                    if (host.exists()) {
                        String s = new String(Files.readAllBytes(host.toPath()), StandardCharsets.UTF_8).trim();
                        if (s.endsWith(".onion") && s.length() > 20) {
                            onion = s;
                            log("onion adresi hazır: " + s);
                            bildir();
                        }
                    }
                } catch (Exception ignored) {
                }
            }
            try {
                Thread.sleep(1200);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    public synchronized void durdur() {
        durduruldu = true;
        hazir = false;
        calisiyor = false;
        Process p = proc;
        if (p != null) {
            try {
                p.destroy();
            } catch (Exception ignored) {
            }
            proc = null;
        }
        okuyucu = null;
        gozcu = null;
    }
}
