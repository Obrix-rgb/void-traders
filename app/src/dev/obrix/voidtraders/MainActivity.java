package dev.obrix.voidtraders;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity implements WifiDirect.Geri, TorAg.Gozlemci {
    private static final int IZIN_WIFI = 42;

    private WebView web;
    private Kopru kopru;
    private Kasa kasa;
    private Dugum dugum;
    private WifiDirect wifi;
    private TorAg tor;
    private final Handler ana = new Handler(Looper.getMainLooper());
    private final ExecutorService arka = Executors.newSingleThreadExecutor();
    private Map<String, Object> guncelleme;
    private String surumAdi = "2.0.0";
    private int surumKodu = 1;
    private boolean wifiIzinBekliyor;
    private volatile boolean guncellemeIndiriliyor;
    private boolean kurulumBekliyor;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(0xFF05060F);
        getWindow().setNavigationBarColor(0xFF05060F);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            surumAdi = pi.versionName;
            surumKodu = pi.versionCode;
        } catch (Exception ignored) {
        }
        Guncelleme.acilistaTemizle(this, surumKodu);

        kasa = new Kasa(this);
        Kimlik kimlik = kasa.kimlik();
        Dugum.Profil profil = kasa.profil();
        profil.surum = surumAdi;
        profil.kod = surumKodu;

        dugum = new Dugum(kimlik, profil, kasa.defterDeposu(), null);
        kopru = new Kopru(this, dugum, kasa);
        dugum.arayuzAta(kopru);
        wifi = new WifiDirect(this, this);
        dugum.baslat();

        tor = TorAg.al(this);
        tor.gozlemci(this);
        if ("1".equals(kasa.ayar("tor", "1"))) torBasla();

        web = new WebView(this);
        web.setBackgroundColor(0xFF05060F);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        s.setTextZoom(100);
        web.setVerticalScrollBarEnabled(false);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setLongClickable(false);
        web.addJavascriptInterface(kopru, "VT");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r == null ? null : r.getUrl();
                if (u != null && ("https".equals(u.getScheme()) || "http".equals(u.getScheme()))) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, u));
                    } catch (Exception ignored) {
                    }
                    return true;
                }
                return false;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage m) {
                return true;
            }
        });

        FrameLayout kok = new FrameLayout(this);
        kok.setBackgroundColor(0xFF05060F);
        kok.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(kok);

        String html;
        try {
            html = Vault.ac(this);
        } catch (Exception e) {
            html = hataHtml(e.getMessage());
        }
        web.loadDataWithBaseURL("https://voidtraders.local/", html, "text/html", "utf-8", null);

        Map<String, Object> kayitli = Guncelleme.kayitli(this, surumKodu);
        if (kayitli != null) {
            guncelleme = kayitli;
            guncellemeGoster(kayitli);
        }
        guncellemeDenetle(false);
    }

    private String hataHtml(String mesaj) {
        String g = mesaj == null ? "" : mesaj.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'></head>"
                + "<body style='background:#05060F;color:#cbd5e1;font-family:sans-serif;padding:32px;line-height:1.6'>"
                + "<h2 style='color:#f87171'>Void Traders açılamadı</h2>"
                + "<p>Arayüz verisi çözülemedi. Uygulama yeniden paketlenmiş ya da bozulmuş olabilir.</p>"
                + "<p style='opacity:.55;font-size:13px'>" + g + "</p></body></html>";
    }

    // ------------------------------------------------------------------ köprü yardımcıları
    void jsCalistir(final String js) {
        ana.post(new Runnable() {
            @Override
            public void run() {
                if (web == null) return;
                try {
                    web.evaluateJavascript(js, null);
                } catch (Exception ignored) {
                }
            }
        });
    }

    String surumAdi() {
        return surumAdi;
    }

    int surumKodu() {
        return surumKodu;
    }

    String wifiDurum() {
        return wifi == null ? "" : wifi.durum();
    }

    String wifiCihazlarJson() {
        return wifi == null ? "[]" : wifi.cihazlarJson();
    }

    String torDurumJson() {
        Map<String, Object> m = tor == null ? null : tor.durum();
        return m == null ? "{}" : Json.yaz(m);
    }

    // ------------------------------------------------------------------ Tor
    void torBasla() {
        if (tor == null || dugum == null) return;
        kasa.ayarYaz("tor", "1");
        final int p = dugum.port();
        arka.execute(new Runnable() {
            @Override
            public void run() {
                tor.basla(p);
                ana.post(new Runnable() {
                    @Override
                    public void run() {
                        torBildir();
                    }
                });
            }
        });
    }

    void torKapat() {
        if (tor == null) return;
        kasa.ayarYaz("tor", "0");
        tor.durdur();
        if (dugum != null) dugum.onionAyarla("");
        torBildir();
    }

    void torBildir() {
        Map<String, Object> d = tor == null ? null : tor.durum();
        if (d != null && dugum != null) {
            String on = tor.onion();
            if (on != null && !on.isEmpty() && !on.equals(dugum.onion())) dugum.onionAyarla(on);
        }
        if (kopru != null && d != null) kopru.olay("torDurum", d);
        if (kopru != null) kopru.durumDegisti();
    }

    @Override
    public void torDurumu() {
        ana.post(new Runnable() {
            @Override
            public void run() {
                torBildir();
            }
        });
    }

    // ------------------------------------------------------------------ güncelleme
    void guncellemeDenetle(final boolean kullanici) {
        arka.execute(new Runnable() {
            @Override
            public void run() {
                final Map<String, Object> g = Guncelleme.kontrol(MainActivity.this, surumKodu);
                ana.post(new Runnable() {
                    @Override
                    public void run() {
                        if (g != null) {
                            guncelleme = g;
                            guncellemeGoster(g);
                        } else if (kullanici && kopru != null) {
                            kopru.bilgi("bilgi", "Güncelleme yok — en son sürümdesin");
                        }
                    }
                });
            }
        });
    }

    private void guncellemeGoster(Map<String, Object> g) {
        if (kopru != null) kopru.olay("guncelleme", g);
    }

    /** Arayüzdeki "İndir ve kur" düğmesi: APK'yı uygulama içinden indirir. */
    void guncellemeIndir() {
        final Map<String, Object> g = guncelleme;
        if (g == null) {
            if (kopru != null) kopru.bilgi("uyari", "Güncelleme bilgisi yok — denetleniyor");
            guncellemeDenetle(true);
            return;
        }
        if (guncellemeIndiriliyor) return;
        guncellemeIndiriliyor = true;
        if (kopru != null) kopru.olay("guncelleme", Json.nesne("asama", "indiriliyor", "yuzde", -1L));
        arka.execute(new Runnable() {
            @Override
            public void run() {
                final String hata = Guncelleme.indir(MainActivity.this, g, new Guncelleme.Ilerleme() {
                    @Override
                    public void durum(String json) {
                        try {
                            if (kopru != null) kopru.olayJson("guncelleme", json);
                        } catch (Exception ignored) {
                        }
                    }
                });
                guncellemeIndiriliyor = false;
                ana.post(new Runnable() {
                    @Override
                    public void run() {
                        if (hata != null) {
                            if (kopru != null) {
                                kopru.olay("guncelleme", Json.nesne("asama", "hata", "mesaj", hata));
                                kopru.bilgi("hata", hata);
                            }
                            return;
                        }
                        if (kopru != null) kopru.olay("guncelleme", Json.nesne("asama", "indirildi", "yuzde", 100L));
                        guncellemeKur();
                    }
                });
            }
        });
    }

    /** İndirilen APK'dan kurulum ekranını açar. */
    void guncellemeKur() {
        String hata = Guncelleme.kur(this);
        if (hata != null) {
            if (hata.startsWith("İzin gerekiyor")) kurulumBekliyor = true;
            if (kopru != null) kopru.bilgi("uyari", hata);
            if (kopru != null) kopru.olay("guncelleme", Json.nesne("asama", "izin", "mesaj", hata));
        } else {
            kurulumBekliyor = false;
            if (kopru != null) kopru.olay("guncelleme", Json.nesne("asama", "kurulum", "mesaj", "Kurulum ekranı açıldı"));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (kurulumBekliyor) {
            kurulumBekliyor = false;
            guncellemeKur();
        }
    }

    // ------------------------------------------------------------------ Wi-Fi Direct
    boolean wifiIzinVar() {
        if (Build.VERSION.SDK_INT >= 33) {
            return checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED;
        }
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private String[] wifiIzinleri() {
        if (Build.VERSION.SDK_INT >= 33) return new String[]{Manifest.permission.NEARBY_WIFI_DEVICES};
        return new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    }

    void wifiTarama() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (wifi == null) return;
                if (!wifiIzinVar()) {
                    wifiIzinBekliyor = true;
                    requestPermissions(wifiIzinleri(), IZIN_WIFI);
                    return;
                }
                wifi.tara();
            }
        });
    }

    void wifiBaglan(final String mac) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (wifi == null) return;
                if (!wifiIzinVar()) {
                    wifiIzinBekliyor = true;
                    requestPermissions(wifiIzinleri(), IZIN_WIFI);
                    return;
                }
                wifi.baglan(mac);
            }
        });
    }

    void wifiKes() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (wifi != null) wifi.kes();
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int kod, String[] izinler, int[] sonuclar) {
        super.onRequestPermissionsResult(kod, izinler, sonuclar);
        if (kod == IZIN_WIFI) {
            boolean verildi = sonuclar.length > 0 && sonuclar[0] == PackageManager.PERMISSION_GRANTED;
            if (verildi) {
                if (wifiIzinBekliyor && wifi != null) wifi.tara();
            } else if (kopru != null) {
                kopru.bilgi("uyari", "Wi‑Fi Direct için izin gerekli (Yakındaki cihazlar / Konum)");
            }
            wifiIzinBekliyor = false;
        }
    }

    @Override
    public void durum(String metin) {
        if (kopru != null) kopru.olay("wifiDurum", metin);
    }

    @Override
    public void liste(String json) {
        if (kopru != null) kopru.olayJson("wifiListe", json);
    }

    @Override
    public void grupAdresi(String ip) {
        if (dugum != null) dugum.wifiDogrudan(ip);
        if (kopru != null) kopru.bilgi("bilgi", "Wi‑Fi Direct grubu: " + ip);
    }

    // ------------------------------------------------------------------ küçük yardımcılar
    void titret() {
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26) {
                v.vibrate(VibrationEffect.createOneShot(22, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                v.vibrate(22);
            }
        } catch (Exception ignored) {
        }
    }

    void kopyala(String metin) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Void Traders", metin));
        } catch (Exception ignored) {
        }
    }

    private void kapat() {
        super.onBackPressed();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (web == null) {
            super.onBackPressed();
            return;
        }
        web.evaluateJavascript(
                "(window.__vt && window.__vt.geri) ? String(window.__vt.geri()) : 'false'",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String v) {
                        if (v == null || !v.contains("true")) kapat();
                    }
                });
    }

    @Override
    protected void onDestroy() {
        try {
            if (dugum != null) dugum.durdur();
        } catch (Exception ignored) {
        }
        try {
            if (wifi != null) wifi.bitti();
        } catch (Exception ignored) {
        }
        try {
            if (tor != null) tor.gozlemci(null);
        } catch (Exception ignored) {
        }
        arka.shutdownNow();
        super.onDestroy();
    }
}
