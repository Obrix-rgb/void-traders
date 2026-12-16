package dev.obrix.voidtraders;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Taşıma katmanı: TCP sunucusu (gelen eşler), TCP istemcisi (bilinen adreslere),
 * UDP yayın keşfi (aynı ağ) ve eş değişimi (PEX). Protokolün anlamı Dugum'dedir.
 */
public final class Ag {
    public static final int ILK_PORT = 41888;
    public static final int PORT_ADEDI = 10;
    public static final int KESIF_PORT = 41890;

    public interface Dinleyici {
        Map<String, Object> merhaba();

        boolean merhabaKabul(Map<String, Object> m);

        void mesaj(Es es, Map<String, Object> m);

        void esEklendi(Es es);

        void esGitti(Es es);

        void bilgi(String s);

        Map<String, Object> ilan();

        void ilanGeldi(String ip, Map<String, Object> m);
    }

    public static final class Es {
        public final Socket soket;
        public final DataInputStream in;
        public final OutputStream out;
        public final boolean baslatti;
        public String nodeId = "";
        public String ad = "";
        public int port;
        public List<Object> adresler = new ArrayList<>();
        public long sonGorulme = System.currentTimeMillis();
        public boolean kapali;
        /** Uzak adres etiketi: "1.2.3.4" ya da "xxxx.onion" (Tor bağlantılarında soket 127.0.0.1 görünür). */
        public String uzak = "";

        Es(Socket s, boolean b, InputStream i, OutputStream o) {
            soket = s;
            baslatti = b;
            in = new DataInputStream(new BufferedInputStream(i));
            out = new BufferedOutputStream(o);
        }

        public String ip() {
            if (uzak != null && !uzak.isEmpty()) return uzak;
            return soket.getInetAddress().getHostAddress();
        }

        public synchronized void gonder(Map<String, Object> m) {
            if (kapali) return;
            try {
                cerceveYaz(out, m);
            } catch (Exception e) {
                kapat();
            }
        }

        public synchronized void kapat() {
            if (kapali) return;
            kapali = true;
            try {
                soket.close();
            } catch (Exception ignored) {
            }
        }
    }

    private final String dugumId;
    private final int port;
    private final Dinleyici dinleyici;
    private final ConcurrentHashMap<String, Es> esler = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> denemeler = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Boolean> deniyor = new ConcurrentHashMap<>();
    private final ExecutorService havuz = Executors.newCachedThreadPool();
    private final ScheduledExecutorService zamanlayici = Executors.newSingleThreadScheduledExecutor();
    private volatile boolean calisiyor;
    private ServerSocket sunucu;
    private DatagramSocket kesifSoketi;

    public Ag(String dugumId, int port, Dinleyici dinleyici) {
        this.dugumId = dugumId;
        this.port = port;
        this.dinleyici = dinleyici;
    }

    public int port() {
        return port;
    }

    public void baslat() {
        calisiyor = true;
        try {
            sunucu = new ServerSocket();
            sunucu.setReuseAddress(true);
            sunucu.bind(new InetSocketAddress(port));
            havuz.execute(new Runnable() {
                public void run() {
                    kabulDongusu();
                }
            });
        } catch (Exception e) {
            calisiyor = false;
            dinleyici.bilgi("Dinleyici başlatılamadı: " + e.getMessage());
            return;
        }
        havuz.execute(new Runnable() {
            public void run() {
                kesifDongusu();
            }
        });
        zamanlayici.scheduleAtFixedRate(new Runnable() {
            public void run() {
                bakim();
            }
        }, 8, 8, TimeUnit.SECONDS);
    }

    public void durdur() {
        calisiyor = false;
        try {
            if (sunucu != null) sunucu.close();
        } catch (Exception ignored) {
        }
        try {
            if (kesifSoketi != null) kesifSoketi.close();
        } catch (Exception ignored) {
        }
        tumunuKapat();
        havuz.shutdownNow();
        zamanlayici.shutdownNow();
    }

    public Es esBul(String nodeId) {
        Es e = esler.get(nodeId);
        return e != null && !e.kapali ? e : null;
    }

    public List<Es> esler() {
        return new ArrayList<>(esler.values());
    }

    public void herkeseGonder(Map<String, Object> m, Es haric) {
        for (Es e : esler.values()) {
            if (e != haric && !e.kapali) e.gonder(m);
        }
    }

    public void tumunuKapat() {
        for (Es e : esler.values()) e.kapat();
        esler.clear();
    }

    /** Bilinen bir adrese bağlanmayı kuyruğa al (aynı adres için 15 sn'de bir deneme). */
    public void adresEkle(final String ip, final int hedefPort) {
        if (ip == null || ip.isEmpty() || hedefPort <= 0 || !calisiyor) return;
        if (hedefPort == this.port && ("127.0.0.1".equals(ip) || yerelMi(ip))) return;
        final String k = ip + ":" + hedefPort;
        long simdi = System.currentTimeMillis();
        Long son = denemeler.get(k);
        long bekle = ip.endsWith(".onion") ? 45000 : 15000;
        if (son != null && simdi - son < bekle) return;
        if (deniyor.putIfAbsent(k, Boolean.TRUE) != null) return;
        denemeler.put(k, simdi);
        havuz.execute(new Runnable() {
            public void run() {
                try {
                    baglan(ip, hedefPort);
                } finally {
                    deniyor.remove(k);
                }
            }
        });
    }

    private boolean yerelMi(String ip) {
        for (String a : yerelAdresler()) if (a.equals(ip)) return true;
        return false;
    }

    private void kabulDongusu() {
        while (calisiyor) {
            try {
                final Socket s = sunucu.accept();
                s.setTcpNoDelay(true);
                final Es es = new Es(s, false, s.getInputStream(), s.getOutputStream());
                havuz.execute(new Runnable() {
                    public void run() {
                        okuDongu(es);
                    }
                });
            } catch (Exception e) {
                if (!calisiyor) break;
                try {
                    Thread.sleep(200);
                } catch (InterruptedException ie) {
                    break;
                }
            }
        }
    }

    private void baglan(String ip, int hedefPort) {
        Socket s = null;
        try {
            if (ip.endsWith(".onion")) {
                s = Socks.ac(ip, hedefPort, 45000);
            } else {
                s = new Socket();
                s.connect(new InetSocketAddress(ip, hedefPort), 4000);
            }
            s.setTcpNoDelay(true);
            Es es = new Es(s, true, s.getInputStream(), s.getOutputStream());
            es.uzak = ip;
            es.gonder(dinleyici.merhaba());
            okuDongu(es);
        } catch (Exception e) {
            try {
                if (s != null) s.close();
            } catch (Exception ignored) {
            }
        }
    }

    private void okuDongu(Es es) {
        boolean eklendi = false;
        try {
            es.soket.setSoTimeout(es.ip().endsWith(".onion") ? 30000 : 12000);
            Map<String, Object> m = cerceveOku(es.in);
            if (!"merhaba".equals(m.get("t")) || !dinleyici.merhabaKabul(m)) {
                es.kapat();
                return;
            }
            es.nodeId = Json.al(m, "n", "");
            es.ad = Json.al(m, "ad", "");
            es.port = (int) Json.sayi(m.get("port"), 0);
            Object adr = m.get("adresler");
            if (adr instanceof List) es.adresler = new ArrayList<Object>((List<?>) adr);
            if (!es.baslatti) es.gonder(dinleyici.merhaba());

            synchronized (esler) {
                Es mevcut = esler.get(es.nodeId);
                if (mevcut != null && !mevcut.kapali) {
                    boolean yeniKazanir = es.baslatti
                            ? dugumId.compareTo(es.nodeId) < 0
                            : es.nodeId.compareTo(dugumId) < 0;
                    if (!yeniKazanir) {
                        es.kapat();
                        return;
                    }
                    esler.remove(es.nodeId);
                    mevcut.kapat();
                    dinleyici.esGitti(mevcut);
                }
                esler.put(es.nodeId, es);
            }
            es.soket.setSoTimeout(0);
            esklendiBildir(es);
            eklendi = true;
            while (calisiyor && !es.kapali) {
                Map<String, Object> x = cerceveOku(es.in);
                es.sonGorulme = System.currentTimeMillis();
                dinleyici.mesaj(es, x);
            }
        } catch (Exception e) {
            // bağlantı koptu ya da el sıkışma başarısız
        } finally {
            es.kapat();
            boolean cikarildi = false;
            synchronized (esler) {
                if (!es.nodeId.isEmpty() && esler.get(es.nodeId) == es) {
                    esler.remove(es.nodeId);
                    cikarildi = true;
                }
            }
            if (eklendi && cikarildi) dinleyici.esGitti(es);
        }
    }

    private void esklendiBildir(Es es) {
        try {
            dinleyici.esEklendi(es);
        } catch (Exception ignored) {
        }
    }

    private void bakim() {
        long simdi = System.currentTimeMillis();
        for (Es e : esler.values()) {
            if (e.kapali) continue;
            if (simdi - e.sonGorulme > 45000) {
                e.kapat();
                continue;
            }
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("t", "canli");
            e.gonder(p);
        }
        if (denemeler.size() > 500) {
            for (Map.Entry<String, Long> en : denemeler.entrySet()) {
                if (simdi - en.getValue() > 300000) denemeler.remove(en.getKey());
            }
        }
    }

    // ------------------------------------------------------------------ keşif (UDP yayın)
    private void kesifDongusu() {
        DatagramSocket s = null;
        try {
            s = new DatagramSocket(null);
            s.setReuseAddress(true);
            s.bind(new InetSocketAddress(KESIF_PORT));
            s.setBroadcast(true);
            s.setSoTimeout(1000);
            kesifSoketi = s;
            byte[] al = new byte[2048];
            long son = 0;
            while (calisiyor) {
                long simdi = System.currentTimeMillis();
                if (simdi - son > 2500) {
                    son = simdi;
                    Map<String, Object> ilan = dinleyici.ilan();
                    if (ilan != null) {
                        byte[] veri = Json.yaz(ilan).getBytes(StandardCharsets.UTF_8);
                        for (String b : yayinAdresleri()) {
                            try {
                                s.send(new DatagramPacket(veri, veri.length, InetAddress.getByName(b), KESIF_PORT));
                            } catch (Exception ignored) {
                            }
                        }
                    }
                }
                try {
                    DatagramPacket p = new DatagramPacket(al, al.length);
                    s.receive(p);
                    String metin = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8);
                    Map<String, Object> m = Json.nesneOku(metin);
                    if ("ilan".equals(m.get("t")) && !dugumId.equals(Json.al(m, "n", ""))) {
                        dinleyici.ilanGeldi(p.getAddress().getHostAddress(), m);
                    }
                } catch (SocketTimeoutException e) {
                    // sıradaki tur
                }
            }
        } catch (Exception e) {
            dinleyici.bilgi("Ağ keşfi başlatılamadı: " + e.getMessage());
        } finally {
            if (s != null) s.close();
        }
    }

    // ------------------------------------------------------------------ çerçeve
    static void cerceveYaz(OutputStream o, Map<String, Object> m) throws IOException {
        byte[] ham = Json.yaz(m).getBytes(StandardCharsets.UTF_8);
        byte[] govde = ham;
        int bayrak = 0;
        if (ham.length > 2048) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            GZIPOutputStream gz = new GZIPOutputStream(bo);
            gz.write(ham);
            gz.close();
            govde = bo.toByteArray();
            bayrak = 1;
        }
        synchronized (o) {
            java.io.DataOutputStream d = new java.io.DataOutputStream(o);
            d.writeInt(govde.length);
            d.writeByte(bayrak);
            d.write(govde);
            d.flush();
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> cerceveOku(DataInputStream in) throws IOException {
        int n = in.readInt();
        if (n <= 0 || n > 6_000_000) throw new IOException("çerçeve boyu");
        int bayrak = in.readUnsignedByte();
        byte[] b = new byte[n];
        in.readFully(b);
        if ((bayrak & 1) != 0) {
            GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(b));
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            int toplam = 0;
            while ((r = gz.read(buf)) > 0) {
                toplam += r;
                if (toplam > 12_000_000) throw new IOException("açılmış çerçeve çok büyük");
                bo.write(buf, 0, r);
            }
            b = bo.toByteArray();
        }
        Object o = Json.ayristir(new String(b, StandardCharsets.UTF_8));
        if (!(o instanceof Map)) throw new IOException("JSON nesne değil");
        return (Map<String, Object>) o;
    }

    // ------------------------------------------------------------------ yardımcılar
    public static List<String> yayinAdresleri() {
        LinkedHashSet<String> l = new LinkedHashSet<>();
        l.add("255.255.255.255");
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    InetAddress b = ia.getBroadcast();
                    if (b != null) l.add(b.getHostAddress());
                }
            }
        } catch (Exception ignored) {
        }
        return new ArrayList<>(l);
    }

    public static List<String> yerelAdresler() {
        List<String> l = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    InetAddress a = ia.getAddress();
                    if (a != null && a.getAddress().length == 4 && a.isSiteLocalAddress()) {
                        String s = a.getHostAddress();
                        if (!l.contains(s)) l.add(s);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return l;
    }

    public static int bosPort(int bas, int adet) {
        for (int p = bas; p < bas + adet; p++) {
            ServerSocket s = null;
            try {
                s = new ServerSocket();
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(p));
                return p;
            } catch (Exception ignored) {
            } finally {
                if (s != null) try {
                    s.close();
                } catch (Exception ignored) {
                }
            }
        }
        return 0;
    }
}
