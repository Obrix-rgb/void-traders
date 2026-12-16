#!/usr/bin/env python3
"""Gizli.java üretir: APK varlık şifrelemesinin tohumu ve imza özeti (XOR ile üç diziye bölünmüş).
Kullanım: python3 tools/gizli_uret.py <gizli.txt> <imza-sha256.txt> <çıktı Gizli.java>"""
import random
import sys
from pathlib import Path


def dizi_uret(metin: str, ad: str) -> str:
    veri = metin.encode("utf-8")
    a = [random.randrange(1, 256) for _ in veri]
    b = [random.randrange(1, 256) for _ in veri]
    c = [v ^ x ^ y for v, x, y in zip(veri, a, b)]

    def j(d):
        return "{" + ", ".join(str(x) for x in d) + "}"

    return (
        f"    private static final int[] {ad}A = {j(a)};\n"
        f"    private static final int[] {ad}B = {j(b)};\n"
        f"    private static final int[] {ad}C = {j(c)};\n"
    )


def main() -> int:
    if len(sys.argv) != 4:
        print(__doc__)
        return 2
    tohum = Path(sys.argv[1]).read_text(encoding="utf-8").strip()
    imza = Path(sys.argv[2]).read_text(encoding="utf-8").strip().lower()
    cikti = Path(sys.argv[3])
    rnd = random.Random()  # her derlemede farklı dizi değerleri
    random.seed(rnd.random())
    govde = [
        "// ÜRETİLMİŞ DOSYA — build.sh tarafından yazılır, depoya konmaz.\n",
        "package dev.obrix.voidtraders;\n\n",
        "final class Gizli {\n",
        "    private Gizli() {\n    }\n\n",
        dizi_uret(tohum, "T"),
        "\n",
        dizi_uret(imza, "I"),
        "\n",
        "    static String tohum() {\n        return coz(TA, TB, TC);\n    }\n\n",
        "    static String imza() {\n        return coz(IA, IB, IC);\n    }\n\n",
        "    private static String coz(int[] a, int[] b, int[] c) {\n",
        "        byte[] o = new byte[a.length];\n",
        "        for (int i = 0; i < a.length; i++) o[i] = (byte) (a[i] ^ b[i] ^ c[i]);\n",
        "        return new String(o, java.nio.charset.StandardCharsets.UTF_8);\n",
        "    }\n}\n",
    ]
    cikti.write_text("".join(govde), encoding="utf-8")
    print(f"Gizli.java yazıldı: {cikti} ({len(tohum)} harf tohum, {len(imza)} harf imza)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
