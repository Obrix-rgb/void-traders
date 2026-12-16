import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;

/**
 * Void Traders arayüz şifresini (assets/vt.dat) çözer — "çözme anahtarı" bu depodadır.
 *
 * Kullanım:
 *   unzip -p VoidTraders-2.0.0.apk assets/vt.dat > vt.dat
 *   java anahtar/Coz.java vt.dat [anahtar/ui-tohum.txt] [anahtar/imza-sha256.txt] [cikti.html]
 *
 * Biçim:  "VTUI1" | tuz(16) | nonce(12) | AES-256-GCM(gzip(html), AAD="VTUI1")
 * Anahtar: SHA-256( hex(tuz) + "|" + imza-sha256 + "|" + ui-tohum + "|VT-UI-V1" )
 *
 * Not: anahtar tek başına yetmez; imza-sha256.txt APK'nın imza sertifikasının özetidir. APK'yı
 * değiştirip başka anahtarla imzalarsanız bu dosyanın özeti o APK'yla eşleşmez ve vitrin (Vault)
 * çözmeyi zaten reddeder. Bu araç yalnızca resmi APK'nın içeriğini okumak içindir.
 */
public final class Coz {
    public static void main(String[] a) throws Exception {
        Path vt = Paths.get(a.length > 0 ? a[0] : "vt.dat");
        Path tohumDosya = Paths.get(a.length > 1 ? a[1] : "anahtar/ui-tohum.txt");
        Path imzaDosya = Paths.get(a.length > 2 ? a[2] : "anahtar/imza-sha256.txt");
        Path cikti = Paths.get(a.length > 3 ? a[3] : vt.getFileName().toString().replace(".dat", ".html"));

        byte[] blob = Files.readAllBytes(vt);
        if (blob.length < 5 + 16 + 12 + 16) throw new IllegalStateException("vt.dat çok kısa");
        if (!"VTUI1".equals(new String(blob, 0, 5, StandardCharsets.UTF_8))) throw new IllegalStateException("vt.dat tanınmadı (VTUI1 yok)");
        byte[] tuz = Arrays.copyOfRange(blob, 5, 21);
        byte[] nonce = Arrays.copyOfRange(blob, 21, 33);
        byte[] sifre = Arrays.copyOfRange(blob, 33, blob.length);

        String tohum = new String(Files.readAllBytes(tohumDosya), StandardCharsets.UTF_8).trim();
        String imza = new String(Files.readAllBytes(imzaDosya), StandardCharsets.UTF_8).trim().toLowerCase();

        String kms = hex(tuz) + "|" + imza + "|" + tohum + "|VT-UI-V1";
        byte[] anahtar = MessageDigest.getInstance("SHA-256").digest(kms.getBytes(StandardCharsets.UTF_8));
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(anahtar, "AES"), new GCMParameterSpec(128, nonce));
        c.updateAAD("VTUI1".getBytes(StandardCharsets.UTF_8));
        byte[] acik = c.doFinal(sifre);

        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(acik))) {
            byte[] buf = new byte[8192];
            int r;
            while ((r = gz.read(buf)) > 0) bo.write(buf, 0, r);
        }
        Files.write(cikti, bo.toByteArray());
        System.out.println("cozuldu: " + cikti + " (" + bo.size() + " bayt HTML)");
    }

    private static String hex(byte[] b) {
        char[] h = "0123456789abcdef".toCharArray();
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(h[(x >> 4) & 15]).append(h[x & 15]);
        return sb.toString();
    }
}
