package dev.obrix.voidtraders;

import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;

/** Düğüm kimliği: kalıcı ECDSA P-256 anahtar çifti + ondan türeyen 16 haneli düğüm kimliği. */
public final class Kimlik {
    public final PrivateKey ozel;
    public final PublicKey acik;
    public final String pubB64;
    public final String dugumId;

    public Kimlik(PrivateKey ozel, PublicKey acik) {
        this.ozel = ozel;
        this.acik = acik;
        this.pubB64 = Kripto.acikB64(acik);
        this.dugumId = Kripto.dugumId(acik);
    }

    public static Kimlik uret() {
        KeyPair kp = Kripto.anahtarCifti();
        return new Kimlik(kp.getPrivate(), kp.getPublic());
    }

    public static Kimlik yukle(String ozelB64, String acikB64) {
        PrivateKey o = Kripto.ozelAnahtar(ozelB64);
        PublicKey a = Kripto.acikAnahtar(acikB64);
        if (o == null || a == null) return null;
        return new Kimlik(o, a);
    }

    public String imzala(String metin) {
        return Kripto.imzala(ozel, metin);
    }

    public String kisaltma() {
        return dugumId.substring(0, 6);
    }
}
