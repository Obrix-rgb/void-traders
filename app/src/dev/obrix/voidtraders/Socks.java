package dev.obrix.voidtraders;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** SOcks5 istemcisi: .onion adreslerine Tor üzerinden bağlanmak için (gömülü Tor ya da Orbot). */
public final class Socks {
    public static final int ORBOT_SOCKS = 9050;
    /** Gömülü TorAg'nin yerel SOCKS portu (Obrix Messages 9151'i kullanıyor; çakışmasın). */
    public static final int TOR_SOCKS = 9161;

    private Socks() {
    }

    public static boolean onionMu(String str) {
        return str != null && str.toLowerCase().endsWith(".onion");
    }

    public static boolean portAcik(int i) {
        try {
            Socket socket = new Socket();
            try {
                socket.connect(new InetSocketAddress("127.0.0.1", i), 700);
                return true;
            } finally {
                socket.close();
            }
        } catch (Exception unused) {
            return false;
        }
    }

    public static Socket ac(String host, int port, int timeoutMs) throws IOException {
        int proxy = TOR_SOCKS;
        if (!portAcik(TOR_SOCKS)) {
            proxy = ORBOT_SOCKS;
            if (!portAcik(ORBOT_SOCKS)) {
                throw new IOException("Tor SOCKS bulunamadı (Tor kapalı)");
            }
        }
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress("127.0.0.1", proxy), Math.max(2000, timeoutMs));
            socket.setSoTimeout(Math.max(8000, timeoutMs));
            socket.setTcpNoDelay(true);
            OutputStream out = socket.getOutputStream();
            InputStream in = socket.getInputStream();
            out.write(new byte[]{5, 1, 0});
            out.flush();
            byte[] greeting = oku(in, 2);
            if (greeting[0] != 5 || greeting[1] != 0) {
                throw new IOException("SOCKS el sıkışma reddi");
            }
            byte[] hostBytes = host.getBytes(StandardCharsets.UTF_8);
            if (hostBytes.length > 255) throw new IOException("adres çok uzun");
            byte[] req = new byte[hostBytes.length + 7];
            req[0] = 5;
            req[1] = 1;
            req[2] = 0;
            req[3] = 3;
            req[4] = (byte) hostBytes.length;
            System.arraycopy(hostBytes, 0, req, 5, hostBytes.length);
            req[hostBytes.length + 5] = (byte) (port >> 8);
            req[hostBytes.length + 6] = (byte) port;
            out.write(req);
            out.flush();
            byte[] resp = oku(in, 4);
            if (resp[0] != 5) throw new IOException("SOCKS sürüm hatası");
            if (resp[1] != 0) throw new IOException("SOCKS bağlantı reddi (kod " + (resp[1] & 255) + ")");
            int atyp = resp[3];
            if (atyp == 1) {
                oku(in, 4);
            } else if (atyp == 3) {
                oku(in, oku(in, 1)[0] & 255);
            } else if (atyp == 4) {
                oku(in, 16);
            } else {
                throw new IOException("SOCKS adres türü bilinmiyor");
            }
            oku(in, 2);
            socket.setSoTimeout(0);
            return socket;
        } catch (IOException e) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
            throw e;
        }
    }

    private static byte[] oku(InputStream in, int n) throws IOException {
        byte[] b = new byte[n];
        int i = 0;
        while (i < n) {
            int r = in.read(b, i, n - i);
            if (r < 0) throw new IOException("SOCKS bağlantısı kapandı");
            i += r;
        }
        return b;
    }
}
