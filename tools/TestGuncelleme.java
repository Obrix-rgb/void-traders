import dev.obrix.voidtraders.Json;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Map;

/**
 * update.json imzasını JVM'de doğrular (Guncelleme.java#imzaMetni ile aynı metin).
 * Ayrıca Guncelleme.java içindeki gömülü açık anahtarın anahtar/guncelleme-acik-anahtar.txt ile
 * aynı olduğunu denetler.
 * Kullanım: java TestGuncelleme update.json [guncelleme-acik-anahtar.txt]
 */
public final class TestGuncelleme {
    public static void main(String[] a) throws Exception {
        Path p = Paths.get(a[0]);
        String s = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
        Map<String, Object> m = Json.nesneOku(s);

        long kod = Json.sayi(m.get("kod"), 0);
        String ad = Json.al(m, "ad", "");
        String url = Json.al(m, "url", "");
        String sha = Json.al(m, "sha256", "");
        boolean zorunlu = Json.alBool(m, "zorunlu", true);
        String yayin = Json.al(m, "yayin", "");
        String notlar = Json.al(m, "notlar", "");
        String imza = Json.al(m, "imza", "");
        String surum = Json.al(m, "surum", "");

        if (surum.isEmpty()) throw new RuntimeException("surum alanı yok");
        if (!url.startsWith("https://github.com/")) throw new RuntimeException("url github değil: " + url);
        if (kod <= 0 || ad.isEmpty() || sha.length() != 64 || yayin.isEmpty() || imza.isEmpty()) {
            throw new RuntimeException("alan eksik/geçersiz");
        }

        String metin = "VT-UPDATE-V1\n" + kod + "\n" + ad + "\n" + url + "\n" + sha + "\n"
                + (zorunlu ? "true" : "false") + "\n" + yayin + "\n"
                + hex(MessageDigest.getInstance("SHA-256").digest(notlar.getBytes(StandardCharsets.UTF_8)));

        Path pemYolu = Paths.get(a.length > 1 ? a[1] : "anahtar/guncelleme-acik-anahtar.txt");
        String pem = new String(Files.readAllBytes(pemYolu), StandardCharsets.UTF_8);
        String b64 = pem.replace("-----BEGIN PUBLIC KEY-----", "").replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s", "");
        PublicKey acik = KeyFactory.getInstance("EC")
                .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(b64)));
        Signature sg = Signature.getInstance("SHA256withECDSA");
        sg.initVerify(acik);
        sg.update(metin.getBytes(StandardCharsets.UTF_8));
        if (!sg.verify(Base64.getDecoder().decode(imza))) throw new RuntimeException("imza DOĞRULANAMADI");
        System.out.println("TestGuncelleme: imza gecerli (kod " + kod + ", " + ad + ")");

        // Guncelleme.java içindeki sabit, PEM'in base64 gövdesiyle aynı olmalı
        Path java = Paths.get("app/src/dev/obrix/voidtraders/Guncelleme.java");
        if (Files.exists(java)) {
            String js = new String(Files.readAllBytes(java), StandardCharsets.UTF_8);
            String duz = js.replaceAll("\\s", "").replace("\"+\"", "").replace("\"", "");
            if (!duz.contains(b64)) throw new RuntimeException("Guncelleme.ACIK_ANAHTAR_B64, PEM ile aynı değil");
            System.out.println("TestGuncelleme: gomulu acik anahtar PEM ile ayni");
        }

        // imzayı bozunca reddedilmeli
        String bozuk = imza.substring(0, imza.length() - 4) + (imza.endsWith("AAAA") ? "BBBB" : "AAAA");
        boolean sonuc = false;
        try {
            Signature s2 = Signature.getInstance("SHA256withECDSA");
            s2.initVerify(acik);
            s2.update(metin.getBytes(StandardCharsets.UTF_8));
            sonuc = s2.verify(Base64.getDecoder().decode(bozuk));
        } catch (Exception e) {
            sonuc = false;
        }
        if (sonuc) throw new RuntimeException("bozuk imza gecti!");
        System.out.println("TestGuncelleme: bozuk imza reddedildi (gecti)");
    }

    private static String hex(byte[] b) {
        char[] h = "0123456789abcdef".toCharArray();
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(h[(x >> 4) & 15]).append(h[x & 15]);
        return sb.toString();
    }
}
