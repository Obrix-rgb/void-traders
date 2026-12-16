#!/usr/bin/env python3
"""index.html + stil.css + uygulama.js → tek dosya HTML (APK içine şifreli gömülür).
Kullanım: python3 tools/build_ui.py <ui dizini> <çıktı.html>"""
import re
import sys
from pathlib import Path


def main() -> int:
    if len(sys.argv) != 3:
        print(__doc__)
        return 2
    kok = Path(sys.argv[1])
    cikti = Path(sys.argv[2])
    html = (kok / "index.html").read_text(encoding="utf-8")
    css = (kok / "stil.css").read_text(encoding="utf-8")
    js = (kok / "uygulama.js").read_text(encoding="utf-8")

    if "</script" in js.lower():
        print("HATA: uygulama.js içinde </script> var; gömme bozulur")
        return 1
    if "</style" in css.lower():
        print("HATA: stil.css içinde </style> var; gömme bozulur")
        return 1

    link = re.search(r'<link[^>]+href="stil\.css"[^>]*>', html)
    if not link:
        print("HATA: index.html içinde stil.css bağlantısı bulunamadı")
        return 1
    html = html.replace(link.group(0), "<style>\n" + css + "\n</style>")

    script = re.search(r'<script[^>]+src="uygulama\.js"[^>]*></script>', html)
    if not script:
        print("HATA: index.html içinde uygulama.js betiği bulunamadı")
        return 1
    html = html.replace(script.group(0), "<script>\n" + js + "\n</script>")

    three = re.search(r'<script[^>]+src="three\.min\.js"[^>]*></script>', html)
    if three:
        t = (kok / "three.min.js").read_text(encoding="utf-8")
        if "</script" in t.lower():
            print("HATA: three.min.js içinde </script> var; gömme bozulur")
            return 1
        html = html.replace(three.group(0), "<script>\n" + t + "\n</script>")

    cikti.write_text(html, encoding="utf-8")
    print(f"birleşik arayüz: {cikti} ({len(html)} karakter)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
