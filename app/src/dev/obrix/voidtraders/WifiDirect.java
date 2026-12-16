package dev.obrix.voidtraders;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.net.wifi.p2p.WifiP2pConfig;
import android.net.wifi.p2p.WifiP2pDevice;
import android.net.wifi.p2p.WifiP2pDeviceList;
import android.net.wifi.p2p.WifiP2pInfo;
import android.net.wifi.p2p.WifiP2pManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Wi‑Fi Direct: internet/Wi-Fi olmadan iki telefon aynı grupta buluşur; gerisini TCP katmanı çözer. */
public final class WifiDirect {
    public interface Geri {
        void durum(String metin);

        void liste(String json);

        void grupAdresi(String ip);
    }

    private final Context ctx;
    private final Geri geri;
    private final WifiP2pManager manager;
    private WifiP2pManager.Channel kanal;
    private BroadcastReceiver alici;
    private boolean kayitli;
    private volatile String durumMetni = "hazır";
    private final List<Map<String, Object>> cihazlar = new ArrayList<>();

    public WifiDirect(Context ctx, Geri geri) {
        this.ctx = ctx.getApplicationContext();
        this.geri = geri;
        this.manager = (WifiP2pManager) this.ctx.getSystemService(Context.WIFI_P2P_SERVICE);
        if (manager == null) {
            durumMetni = "Wi‑Fi Direct desteklenmiyor";
            return;
        }
        kanal = manager.initialize(this.ctx, android.os.Looper.getMainLooper(),
                new WifiP2pManager.ChannelListener() {
                    @Override
                    public void onChannelDisconnected() {
                        durumMetni = "kanal koptu; yeniden tarayabilirsin";
                    }
                });
        alici = new BroadcastReceiver() {
            @Override
            public void onReceive(Context c, Intent i) {
                String a = i.getAction();
                if (WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION.equals(a)) {
                    int durum = i.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1);
                    boolean acik = durum == WifiP2pManager.WIFI_P2P_STATE_ENABLED;
                    durumVer(acik ? "Wi‑Fi Direct açık" : "Wi‑Fi Direct kapalı");
                } else if (WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION.equals(a)) {
                    isteCihazlar();
                } else if (WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION.equals(a)) {
                    isteBaglanti();
                }
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION);
        f.addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION);
        f.addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION);
        try {
            this.ctx.registerReceiver(alici, f);
            kayitli = true;
        } catch (Exception ignored) {
        }
    }

    public void bitti() {
        if (kayitli) {
            try {
                ctx.unregisterReceiver(alici);
            } catch (Exception ignored) {
            }
            kayitli = false;
        }
    }

    public String durum() {
        return durumMetni;
    }

    public String cihazlarJson() {
        synchronized (cihazlar) {
            return Json.yaz(new ArrayList<Object>(cihazlar));
        }
    }

    private void durumVer(String s) {
        durumMetni = s;
        geri.durum(s);
    }

    public void tara() {
        if (manager == null) {
            durumVer("Wi‑Fi Direct desteklenmiyor");
            return;
        }
        try {
            WifiManager wm = (WifiManager) ctx.getSystemService(Context.WIFI_SERVICE);
            if (wm != null && !wm.isWifiEnabled()) {
                durumVer("Wi‑Fi kapalı — açıp tekrar dene");
                return;
            }
        } catch (Exception ignored) {
        }
        durumVer("Taranıyor…");
        try {
            manager.discoverPeers(kanal, new WifiP2pManager.ActionListener() {
                @Override
                public void onSuccess() {
                    durumVer("Taranıyor…");
                }

                @Override
                public void onFailure(int neden) {
                    durumVer("Tarama başarısız: " + nedenAd(neden));
                }
            });
        } catch (Exception e) {
            durumVer("Tarama hatası: " + e.getMessage());
        }
    }

    public void baglan(String mac) {
        if (manager == null || mac == null || mac.isEmpty()) return;
        try {
            WifiP2pConfig cfg = new WifiP2pConfig();
            cfg.deviceAddress = mac;
            cfg.groupOwnerIntent = 7;
            durumVer("Bağlanıyor…");
            manager.connect(kanal, cfg, new WifiP2pManager.ActionListener() {
                @Override
                public void onSuccess() {
                    durumVer("Bağlanıyor…");
                }

                @Override
                public void onFailure(int neden) {
                    durumVer("Bağlanamadı: " + nedenAd(neden));
                }
            });
        } catch (Exception e) {
            durumVer("Bağlanma hatası: " + e.getMessage());
        }
    }

    public void kes() {
        if (manager == null) return;
        try {
            manager.removeGroup(kanal, new WifiP2pManager.ActionListener() {
                @Override
                public void onSuccess() {
                    durumVer("Grup kapatıldı");
                }

                @Override
                public void onFailure(int neden) {
                    durumVer("Grup kapatılamadı: " + nedenAd(neden));
                }
            });
        } catch (Exception ignored) {
        }
    }

    private void isteCihazlar() {
        if (manager == null) return;
        try {
            manager.requestPeers(kanal, new WifiP2pManager.PeerListListener() {
                @Override
                public void onPeersAvailable(WifiP2pDeviceList peers) {
                    List<Map<String, Object>> l = new ArrayList<>();
                    for (WifiP2pDevice d : peers.getDeviceList()) {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("mac", d.deviceAddress);
                        m.put("ad", d.deviceName == null || d.deviceName.isEmpty() ? d.deviceAddress : d.deviceName);
                        m.put("durum", cihazDurum(d.status));
                        l.add(m);
                    }
                    synchronized (cihazlar) {
                        cihazlar.clear();
                        cihazlar.addAll(l);
                    }
                    geri.liste(Json.yaz(l));
                }
            });
        } catch (Exception ignored) {
        }
    }

    private void isteBaglanti() {
        if (manager == null) return;
        try {
            manager.requestConnectionInfo(kanal, new WifiP2pManager.ConnectionInfoListener() {
                @Override
                public void onConnectionInfoAvailable(WifiP2pInfo info) {
                    if (!info.groupFormed) {
                        durumVer("Bağlı değil");
                        return;
                    }
                    String ip = info.groupOwnerAddress == null ? "" : info.groupOwnerAddress.getHostAddress();
                    if (info.isGroupOwner) {
                        durumVer("Grup sahibisin — arkadaşın seni bulacak");
                    } else {
                        durumVer("Bağlandın — grup sahibi " + ip);
                        if (!ip.isEmpty()) geri.grupAdresi(ip);
                    }
                }
            });
        } catch (Exception ignored) {
        }
    }

    private static String cihazDurum(int status) {
        switch (status) {
            case WifiP2pDevice.CONNECTED:
                return "bağlı";
            case WifiP2pDevice.INVITED:
                return "davetli";
            case WifiP2pDevice.FAILED:
                return "başarısız";
            case WifiP2pDevice.AVAILABLE:
                return "uygun";
            default:
                return "erişilemez";
        }
    }

    private static String nedenAd(int neden) {
        switch (neden) {
            case WifiP2pManager.P2P_UNSUPPORTED:
                return "cihaz desteklemiyor";
            case WifiP2pManager.BUSY:
                return "sistem meşgul";
            case WifiP2pManager.ERROR:
                return "hata";
            case WifiP2pManager.NO_SERVICE_REQUESTS:
                return "servis isteği yok";
            default:
                return "kod " + neden;
        }
    }
}
