package dev.obrix.voidtraders;

import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;

import java.util.LinkedHashMap;
import java.util.Map;

/** Arayüz köprüsü: JS tarafı "VT.*" çağırır, Java tarafı "window.__vt.olay(...)" ile iter. */
public final class Kopru implements Dugum.Arayuz {
    private final MainActivity act;
    private final Dugum dugum;
    private final Kasa kasa;
    private final Handler ana = new Handler(Looper.getMainLooper());
    private boolean yayinBekliyor;

    Kopru(MainActivity act, Dugum dugum, Kasa kasa) {
        this.act = act;
        this.dugum = dugum;
        this.kasa = kasa;
    }

    // ------------------------------------------------------------------ Java → JS
    @Override
    public void durumDegisti() {
        synchronized (this) {
            if (yayinBekliyor) return;
            yayinBekliyor = true;
        }
        ana.postDelayed(new Runnable() {
            @Override
            public void run() {
                synchronized (Kopru.this) {
                    yayinBekliyor = false;
                }
                try {
                    olayJson("dunya", dugum.durumJson());
                } catch (Exception ignored) {
                }
            }
        }, 150);
    }

    @Override
    public void bilgi(String seviye, String metin) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("seviye", seviye);
        m.put("metin", metin);
        olay("bilgi", m);
    }

    @Override
    public void profilDegisti() {
        kasa.profilKaydet(dugum.profil());
    }

    void olay(String tur, Object veri) {
        olayJson(tur, Json.yaz(veri));
    }

    void olayJson(String tur, String json) {
        act.jsCalistir("window.__vt && window.__vt.olay(" + Json.yaz(tur) + "," + json + ");");
    }

    // ------------------------------------------------------------------ JS → Java
    @JavascriptInterface
    public String durum() {
        return dugum.durumJson();
    }

    @JavascriptInterface
    public String bilgi() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("surum", act.surumAdi());
        m.put("kod", (long) act.surumKodu());
        m.put("wifiIzin", act.wifiIzinVar());
        m.put("wifiDurum", act.wifiDurum());
        m.put("wifiCihazlar", act.wifiCihazlarJson());
        m.put("tor", act.torDurumJson());
        Map<String, Object> g = Guncelleme.kayitli(act, act.surumKodu());
        m.put("guncelleme", g == null ? "" : Json.yaz(g));
        return Json.yaz(m);
    }

    @JavascriptInterface
    public void kur(String ad, int renk) {
        sonuc(dugum.kur(ad, renk));
    }

    @JavascriptInterface
    public void adDegistir(String ad) {
        sonuc(dugum.adDegistir(ad));
    }

    @JavascriptInterface
    public void galaksiDegistir(String g) {
        sonuc(dugum.galaksiDegistir(g));
    }

    @JavascriptInterface
    public void baglan(String hedef) {
        sonuc(dugum.baglan(hedef));
    }

    @JavascriptInterface
    public void yukselt(int b) {
        sonuc(dugum.yukselt(b));
    }

    @JavascriptInterface
    public void askerUret(String tip, int adet) {
        sonuc(dugum.askerUret(tip, adet));
    }

    @JavascriptInterface
    public void askerYukselt(String tip) {
        sonuc(dugum.askerYukselt(tip));
    }

    @JavascriptInterface
    public void orduYolla(String gorev, String hedef, String adetJson) {
        sonuc(dugum.orduYolla(gorev, hedef, adetJson));
    }

    @JavascriptInterface
    public void orduGeri(String id) {
        sonuc(dugum.orduGeri(id));
    }

    @JavascriptInterface
    public void savas(String id) {
        sonuc(dugum.savas(id));
    }

    @JavascriptInterface
    public void teklifVer(String verJson, String alJson) {
        sonuc(dugum.teklifVer(Json.nesneOku(verJson), Json.nesneOku(alJson)));
    }

    @JavascriptInterface
    public void teklifKabul(String id) {
        sonuc(dugum.teklifKabul(id));
    }

    @JavascriptInterface
    public void teklifIptal(String id) {
        sonuc(dugum.teklifIptal(id));
    }

    @JavascriptInterface
    public void sohbet(String metin) {
        sonuc(dugum.sohbetGonder(metin));
    }

    @JavascriptInterface
    public void paktOner(String hedef, String ad) {
        sonuc(dugum.paktOner(hedef, ad));
    }

    @JavascriptInterface
    public void paktKabul(String id) {
        sonuc(dugum.paktKabul(id));
    }

    @JavascriptInterface
    public void paktRet(String id) {
        sonuc(dugum.paktRet(id));
    }

    @JavascriptInterface
    public void paktBoz(String id) {
        sonuc(dugum.paktBoz(id));
    }

    @JavascriptInterface
    public void torAc() {
        act.torBasla();
    }

    @JavascriptInterface
    public void torKapat() {
        act.torKapat();
    }

    @JavascriptInterface
    public void wifiTarama() {
        act.wifiTarama();
    }

    @JavascriptInterface
    public void wifiBaglan(String mac) {
        act.wifiBaglan(mac);
    }

    @JavascriptInterface
    public void wifiKes() {
        act.wifiKes();
    }

    @JavascriptInterface
    public void guncellemeDenetle() {
        act.guncellemeDenetle(true);
    }

    @JavascriptInterface
    public void guncellemeIndir() {
        act.guncellemeIndir();
    }

    @JavascriptInterface
    public void guncellemeKur() {
        act.guncellemeKur();
    }

    @JavascriptInterface
    public void titret() {
        act.titret();
    }

    @JavascriptInterface
    public void kopyala(String metin) {
        act.kopyala(metin);
        bilgi("bilgi", "Kopyalandı");
    }

    private void sonuc(String hata) {
        if (hata != null) bilgi("uyari", hata);
    }
}
