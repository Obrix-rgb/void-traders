import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.zip.GZIPOutputStream;

/**
 * vt.dat üretir: "VTUI1" + tuz(16) + nonce(12) + AES-256-GCM(gzip(html)).
 * Anahtar: sha256(hex(tuz) + "|" + imzaSHA256 + "|" + tohum + "|VT-UI-V1"), AAD = "VTUI1".
 * Vault.java'daki çözme mantığının aynısı.
 * Kullanım: java VaultYaz <ui.html> <gizli.txt> <imza-sha256.txt> <vt.dat>
 */
public final class VaultYaz {
    public static void main(String[] a) throws Exception {
        if (a.length != 4) {
            System.out.println("kullanim: VaultYaz ui.html gizli.txt imza.txt vt.dat");
            System.exit(2);
        }
        byte[] html = Files.readAllBytes(Paths.get(a[0]));
        String tohum = new String(Files.readAllBytes(Paths.get(a[1])), StandardCharsets.UTF_8).trim();
        String imza = new String(Files.readAllBytes(Paths.get(a[2])), StandardCharsets.UTF_8).trim().toLowerCase();

        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        GZIPOutputStream gz = new GZIPOutputStream(bo);
        gz.write(html);
        gz.close();
        byte[] acik = bo.toByteArray();

        byte[] tuz = new byte[16];
        byte[] nonce = new byte[12];
        SecureRandom rnd = new SecureRandom();
        rnd.nextBytes(tuz);
        rnd.nextBytes(nonce);

        String kms = hex(tuz) + "|" + imza + "|" + tohum + "|VT-UI-V1";
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] anahtar = md.digest(kms.getBytes(StandardCharsets.UTF_8));

        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(anahtar, "AES"), new GCMParameterSpec(128, nonce));
        c.updateAAD("VTUI1".getBytes(StandardCharsets.UTF_8));
        byte[] sifre = c.doFinal(acik);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write("VTUI1".getBytes(StandardCharsets.UTF_8));
        out.write(tuz);
        out.write(nonce);
        out.write(sifre);
        Files.write(Paths.get(a[3]), out.toByteArray());
        System.out.println("vt.dat yazildi: " + out.size() + " bayt (acik " + html.length + " → gzip " + acik.length + ")");
    }

    private static String hex(byte[] b) {
        char[] h = "0123456789abcdef".toCharArray();
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(h[(x >> 4) & 15]).append(h[x & 15]);
        return sb.toString();
    }
}
