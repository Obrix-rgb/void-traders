import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;

/**
 * Vault.java'daki çözme mantığının birebir JVM sınaması (Android'e özgü tek şey imzanın okunması).
 * Kullanım: java TestVault vt.dat gizli.txt imza.txt beklenen.html
 */
public final class TestVault {
    public static void main(String[] a) throws Exception {
        byte[] blob = Files.readAllBytes(Paths.get(a[0]));
        String tohum = new String(Files.readAllBytes(Paths.get(a[1])), StandardCharsets.UTF_8).trim();
        String imza = new String(Files.readAllBytes(Paths.get(a[2])), StandardCharsets.UTF_8).trim().toLowerCase();
        byte[] beklenen = Files.readAllBytes(Paths.get(a[3]));

        if (!"VTUI1".equals(new String(blob, 0, 5, StandardCharsets.UTF_8))) throw new RuntimeException("sihir yok");
        byte[] tuz = Arrays.copyOfRange(blob, 5, 21);
        byte[] nonce = Arrays.copyOfRange(blob, 21, 33);
        byte[] sifre = Arrays.copyOfRange(blob, 33, blob.length);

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
        byte[] sonuc = bo.toByteArray();
        if (!Arrays.equals(sonuc, beklenen)) throw new RuntimeException("çözülen HTML beklenenle aynı değil");
        System.out.println("TestVault: gecti (" + sonuc.length + " bayt)");

        // yanlış imza (yeniden paketlenmiş APK) → çözme başarısız olmalı
        String yanlis = "0000000000000000000000000000000000000000000000000000000000000000";
        try {
            String kms2 = hex(tuz) + "|" + yanlis + "|" + tohum + "|VT-UI-V1";
            byte[] a2 = MessageDigest.getInstance("SHA-256").digest(kms2.getBytes(StandardCharsets.UTF_8));
            Cipher c2 = Cipher.getInstance("AES/GCM/NoPadding");
            c2.init(Cipher.DECRYPT_MODE, new SecretKeySpec(a2, "AES"), new GCMParameterSpec(128, nonce));
            c2.updateAAD("VTUI1".getBytes(StandardCharsets.UTF_8));
            c2.doFinal(sifre);
            throw new RuntimeException("yanlış imzayla çözüldü!");
        } catch (javax.crypto.AEADBadTagException beklenenHata) {
            System.out.println("TestVault: yanlis imza reddedildi (gecti)");
        }
    }

    private static String hex(byte[] b) {
        char[] h = "0123456789abcdef".toCharArray();
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(h[(x >> 4) & 15]).append(h[x & 15]);
        return sb.toString();
    }
}
