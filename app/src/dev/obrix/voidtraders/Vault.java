package dev.obrix.voidtraders;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Arayüz varlığını (vt.dat) çalışma anında açar. Anahtar, APK'nın kendi imza sertifikasından
 * ve koda gömülü (üretilmiş, karartılmış) tohumdan türetilir; dosyada anahtar yoktur.
 * İmza değiştirilmişse (yeniden paketleme) çözme reddedilir.
 */
public final class Vault {
    private static final String SIHIR = "VTUI1";
    private static final String EK = "|VT-UI-V1";

    private Vault() {
    }

    public static byte[] sha256(byte[] b) {
        try {
            return java.security.MessageDigest.getInstance("SHA-256").digest(b);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static String hex(byte[] b) {
        char[] h = "0123456789abcdef".toCharArray();
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(h[(x >> 4) & 15]).append(h[x & 15]);
        return sb.toString();
    }

    /** Uygulamanın imza sertifikasının SHA-256'sı (küçük harf hex). */
    @SuppressWarnings("deprecation")
    public static String imzaOzeti(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                SigningInfo si = pi.signingInfo;
                if (si == null) return "";
                Signature[] sg = si.hasMultipleSigners() ? si.getApkContentsSigners() : si.getSigningCertificateHistory();
                if (sg == null || sg.length == 0) return "";
                return hex(sha256(sg[0].toByteArray()));
            }
            PackageInfo pi = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES);
            if (pi.signatures == null || pi.signatures.length == 0) return "";
            return hex(sha256(pi.signatures[0].toByteArray()));
        } catch (Exception e) {
            return "";
        }
    }

    public static String ac(Context c) throws Exception {
        String imza = imzaOzeti(c);
        if (imza.isEmpty() || !imza.equalsIgnoreCase(Gizli.imza())) {
            throw new SecurityException("Uygulama imzası doğrulanamadı (kopya değiştirilmiş olabilir)");
        }
        byte[] blob;
        try (InputStream in = c.getAssets().open("vt.dat")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
            blob = bo.toByteArray();
        }
        if (blob.length < 5 + 16 + 12 + 16) throw new java.io.IOException("Arayüz verisi çok kısa");
        if (!SIHIR.equals(new String(blob, 0, 5, StandardCharsets.UTF_8))) throw new java.io.IOException("Arayüz verisi tanınmadı");
        byte[] tuz = Arrays.copyOfRange(blob, 5, 21);
        byte[] nonce = Arrays.copyOfRange(blob, 21, 33);
        byte[] sifre = Arrays.copyOfRange(blob, 33, blob.length);

        String kms = hex(tuz) + "|" + imza.toLowerCase() + "|" + Gizli.tohum() + EK;
        byte[] anahtar = sha256(kms.getBytes(StandardCharsets.UTF_8));
        Cipher ciph = Cipher.getInstance("AES/GCM/NoPadding");
        ciph.init(Cipher.DECRYPT_MODE, new SecretKeySpec(anahtar, "AES"), new GCMParameterSpec(128, nonce));
        ciph.updateAAD(SIHIR.getBytes(StandardCharsets.UTF_8));
        byte[] acik = ciph.doFinal(sifre);
        try (GZIPInputStream gz = new GZIPInputStream(new java.io.ByteArrayInputStream(acik))) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = gz.read(buf)) > 0) bo.write(buf, 0, r);
            return new String(bo.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
