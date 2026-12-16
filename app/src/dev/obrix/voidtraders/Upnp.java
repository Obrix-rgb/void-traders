package dev.obrix.voidtraders;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Router'da UPnP IGD ile TCP port eşlemesi açar (internetten gelen bağlantılar için).
 * Harici kütüphane yok: SSDP + SOAP/HTTP.
 */
public final class Upnp {
    private Upnp() {
    }

    public static final class Sonuc {
        public boolean oldu;
        public String disIp = "";
        public int port;
        public String mesaj = "";
    }

    private static final String ARAMA =
            "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n"
                    + "MAN: \"ssdp:discover\"\r\nMX: 2\r\n"
                    + "ST: urn:schemas-upnp-org:device:InternetGatewayDevice:1\r\n\r\n";

    public static Sonuc esle(int port) {
        Sonuc s = new Sonuc();
        s.port = port;
        try {
            List<String> konumlar = ssdpBul();
            if (konumlar.isEmpty()) {
                s.mesaj = "UPnP aygıtı bulunamadı (router'da UPnP kapalı olabilir)";
                return s;
            }
            for (String konum : konumlar) {
                try {
                    String xml = httpGet(konum);
                    String[] servis = servisBul(xml, konum);
                    if (servis == null) continue;
                    String icIp = yerelIp();
                    if (icIp == null) {
                        s.mesaj = "Yerel IP bulunamadı";
                        return s;
                    }
                    if (!portYaz(servis[0], servis[1], icIp, port)) continue;
                    String dis = disIpOku(servis[0], servis[1]);
                    s.oldu = true;
                    s.disIp = dis == null ? "" : dis;
                    s.mesaj = "Port eşlemesi açıldı";
                    return s;
                } catch (Exception ignored) {
                }
            }
            s.mesaj = "Router port eşlemesine izin vermedi";
        } catch (Exception e) {
            s.mesaj = "UPnP hatası: " + e.getMessage();
        }
        return s;
    }

    private static List<String> ssdpBul() {
        List<String> l = new ArrayList<>();
        DatagramSocket s = null;
        try {
            s = new DatagramSocket();
            s.setSoTimeout(600);
            byte[] b = ARAMA.getBytes(StandardCharsets.UTF_8);
            InetAddress grup = InetAddress.getByName("239.255.255.250");
            for (int deneme = 0; deneme < 3 && l.isEmpty(); deneme++) {
                s.send(new DatagramPacket(b, b.length, grup, 1900));
                long bitis = System.currentTimeMillis() + 1200;
                while (System.currentTimeMillis() < bitis) {
                    try {
                        byte[] al = new byte[2048];
                        DatagramPacket p = new DatagramPacket(al, al.length);
                        s.receive(p);
                        String cevap = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8);
                        String konum = baslik(cevap, "LOCATION");
                        if (konum != null && !l.contains(konum)) l.add(konum);
                    } catch (SocketTimeoutException e) {
                        break;
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (s != null) s.close();
        }
        return l;
    }

    private static String baslik(String cevap, String ad) {
        for (String satir : cevap.split("\r\n")) {
            int i = satir.indexOf(':');
            if (i > 0 && satir.substring(0, i).trim().equalsIgnoreCase(ad)) {
                return satir.substring(i + 1).trim();
            }
        }
        return null;
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(4000);
        c.setRequestMethod("GET");
        try {
            InputStream in = c.getInputStream();
            return oku(in);
        } finally {
            c.disconnect();
        }
    }

    private static String oku(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int r;
        while ((r = in.read(buf)) > 0) {
            bo.write(buf, 0, r);
            if (bo.size() > 512 * 1024) break;
        }
        in.close();
        return new String(bo.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String etiket(String s, String ad) {
        Matcher m = Pattern.compile("<" + ad + ">(.*?)</" + ad + ">", Pattern.DOTALL).matcher(s);
        return m.find() ? m.group(1).trim() : null;
    }

    private static String[] servisBul(String xml, String konum) throws Exception {
        Matcher ms = Pattern.compile("<service>(.*?)</service>", Pattern.DOTALL).matcher(xml);
        while (ms.find()) {
            String blok = ms.group(1);
            String tip = etiket(blok, "serviceType");
            String cu = etiket(blok, "controlURL");
            if (tip == null || cu == null) continue;
            if (!tip.contains("WANIPConnection") && !tip.contains("WANPPPConnection")) continue;
            String tam = new URL(new URL(konum), cu).toString();
            return new String[]{tam, tip};
        }
        return null;
    }

    private static String soayla(String url, String tip, String eylem, String args) throws Exception {
        String govde = "<?xml version=\"1.0\"?>\r\n"
                + "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" "
                + "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body>"
                + "<u:" + eylem + " xmlns:u=\"" + tip + "\">" + args + "</u:" + eylem + ">"
                + "</s:Body></s:Envelope>";
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(5000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
        c.setRequestProperty("SOAPAction", "\"" + tip + "#" + eylem + "\"");
        byte[] b = govde.getBytes(StandardCharsets.UTF_8);
        c.setFixedLengthStreamingMode(b.length);
        OutputStream o = c.getOutputStream();
        o.write(b);
        o.flush();
        o.close();
        int kod = c.getResponseCode();
        InputStream in = kod >= 400 ? c.getErrorStream() : c.getInputStream();
        String cevap = in == null ? "" : oku(in);
        c.disconnect();
        return kod >= 200 && kod < 300 ? cevap : null;
    }

    private static boolean portYaz(String url, String tip, String icIp, int port) {
        try {
            String args = "<NewRemoteHost></NewRemoteHost>"
                    + "<NewExternalPort>" + port + "</NewExternalPort>"
                    + "<NewProtocol>TCP</NewProtocol>"
                    + "<NewInternalPort>" + port + "</NewInternalPort>"
                    + "<NewInternalClient>" + icIp + "</NewInternalClient>"
                    + "<NewEnabled>1</NewEnabled>"
                    + "<NewPortMappingDescription>VoidTraders</NewPortMappingDescription>"
                    + "<NewLeaseDuration>0</NewLeaseDuration>";
            return soayla(url, tip, "AddPortMapping", args) != null;
        } catch (Exception e) {
            return false;
        }
    }

    private static String disIpOku(String url, String tip) {
        try {
            String cevap = soayla(url, tip, "GetExternalIPAddress", "");
            if (cevap == null) return null;
            Matcher m = Pattern.compile("<NewExternalIPAddress>(.*?)</NewExternalIPAddress>").matcher(cevap);
            return m.find() ? m.group(1).trim() : null;
        } catch (Exception e) {
            return null;
        }
    }

    public static String yerelIp() {
        DatagramSocket s = null;
        try {
            s = new DatagramSocket();
            s.connect(InetAddress.getByName("8.8.8.8"), 9000);
            return s.getLocalAddress().getHostAddress();
        } catch (Exception e) {
            return null;
        } finally {
            if (s != null) s.close();
        }
    }
}
