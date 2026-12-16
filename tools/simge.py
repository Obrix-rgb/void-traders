#!/usr/bin/env python3
"""Void Traders simgesi: halkalı gezegen, yıldız alanı, sıcak altın yörünge. Yalnız PIL."""
from PIL import Image, ImageChops, ImageDraw, ImageFilter
import math
import os
import random

N = 1024


def kar(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def arka():
    img = Image.new("RGBA", (N, N), (5, 6, 15, 255))
    d = ImageDraw.Draw(img)
    ust = (14, 22, 62)
    alt = (4, 6, 15)
    for y in range(N):
        d.line([(0, y), (N, y)], fill=kar(ust, alt, y / (N - 1)) + (255,))

    def isilti(cx, cy, r, renk, alpha):
        kat = Image.new("RGBA", (N, N), (0, 0, 0, 0))
        dd = ImageDraw.Draw(kat)
        dd.ellipse([cx - r, cy - r, cx + r, cy + r], fill=renk + (alpha,))
        kat = kat.filter(ImageFilter.GaussianBlur(90))
        img.alpha_composite(kat)

    isilti(230, 220, 430, (34, 211, 238), 80)
    isilti(820, 850, 430, (139, 92, 246), 95)

    rnd = random.Random(7)
    for _ in range(110):
        x = rnd.randrange(N)
        y = rnd.randrange(N)
        r = rnd.choice([1, 1, 1, 2, 2, 3])
        a = rnd.randrange(50, 210)
        d.ellipse([x - r, y - r, x + r, y + r], fill=(255, 255, 255, a))
    return img


def gezegen_katmani():
    cx, cy, R = 512, 540, 236
    kat = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(kat)

    # atmosfer halesi
    for i in range(16, 0, -1):
        rr = R + i * 5
        d.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], fill=(56, 189, 248, 3 + (16 - i) // 2))

    # gövde
    d.ellipse([cx - R, cy - R, cx + R, cy + R], fill=(14, 116, 144, 255))

    maske = Image.new("L", (N, N), 0)
    ImageDraw.Draw(maske).ellipse([cx - R, cy - R, cx + R, cy + R], fill=255)

    # bulut bantları
    bant = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bant)
    rnd = random.Random(11)
    for i in range(10):
        yy = cy - R + (i * 2 + 1) * R / 10
        h = R / 10 * (0.45 + rnd.random() * 0.6)
        renk = rnd.choice([
            (103, 232, 249, 84), (14, 116, 144, 130), (165, 243, 252, 52), (8, 145, 178, 110),
            (56, 189, 248, 70)
        ])
        bd.ellipse([cx - R * 1.3, yy - h / 2, cx + R * 1.3, yy + h / 2], fill=renk)
    bant = bant.filter(ImageFilter.GaussianBlur(6))
    bant.putalpha(ImageChops.multiply(bant.getchannel("A"), maske))
    kat.alpha_composite(bant)

    # sağ-alt karartma
    golge = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    gd = ImageDraw.Draw(golge)
    gd.ellipse([cx - R * 0.1 + 70, cy - R * 0.1 + 80, cx + R + 200, cy + R + 200], fill=(0, 0, 0, 190))
    golge = golge.filter(ImageFilter.GaussianBlur(70))
    golge.putalpha(ImageChops.multiply(golge.getchannel("A"), maske))
    kat.alpha_composite(golge)

    # sol-üst ışık
    isik = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    ImageDraw.Draw(isik).ellipse([cx - R * 0.75, cy - R * 0.9, cx - R * 0.05, cy - R * 0.25],
                                 fill=(255, 255, 255, 85))
    isik = isik.filter(ImageFilter.GaussianBlur(45))
    isik.putalpha(ImageChops.multiply(isik.getchannel("A"), maske))
    kat.alpha_composite(isik)
    return kat


def yorunge(ust_kat=False):
    cx, cy = 512, 540
    kat = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(kat)
    kutu = [cx - 396, cy - 128, cx + 396, cy + 128]
    if ust_kat:
        d.arc(kutu, 0, 180, fill=(251, 191, 36, 235), width=14)
        d.arc(kutu, 12, 168, fill=(253, 224, 71, 60), width=30)
    else:
        d.arc(kutu, 180, 360, fill=(180, 130, 24, 230), width=14)
    return kat


def ay_katmani():
    kat = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(kat)
    x, y, r = 792, 420, 30
    d.ellipse([x - r * 2, y - r * 2, x + r * 2, y + r * 2], fill=(251, 191, 36, 40))
    d.ellipse([x - r, y - r, x + r, y + r], fill=(253, 230, 138, 255))
    d.ellipse([x - r * 0.55, y - r * 0.55, x + r * 0.1, y + r * 0.1], fill=(255, 251, 235, 200))
    return kat


def yuvarlak_maske(boyut=N, oran=0.225):
    m = Image.new("L", (boyut, boyut), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, boyut - 1, boyut - 1], radius=int(boyut * oran), fill=255)
    return m


def uret():
    img = arka()
    img.alpha_composite(yorunge(False))
    img.alpha_composite(gezegen_katmani())
    img.alpha_composite(yorunge(True))
    img.alpha_composite(ay_katmani())
    son = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    son.paste(img, (0, 0), yuvarlak_maske())
    return son


def main():
    kok = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    res = os.path.join(kok, "app", "res")
    tam = uret()
    for klasor, boyut in [("mipmap-mdpi", 48), ("mipmap-hdpi", 72), ("mipmap-xhdpi", 96),
                          ("mipmap-xxhdpi", 144), ("mipmap-xxxhdpi", 192)]:
        hedef = os.path.join(res, klasor, "ikon.png")
        os.makedirs(os.path.dirname(hedef), exist_ok=True)
        tam.resize((boyut, boyut), Image.LANCZOS).save(hedef)
    tam.resize((512, 512), Image.LANCZOS).save(os.path.join(kok, "simge-onizleme.png"))
    print("simge yazildi")


if __name__ == "__main__":
    main()
