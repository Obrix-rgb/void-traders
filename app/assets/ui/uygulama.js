/* Void Traders — arayüz mantığı (tek dosya, bağımlılık yok) */
'use strict';

(function () {
  // ============================================================ DURUM
  var D = null;                 // dünya durumu (Java'dan "dunya" olayı)
  var bilgi = { surum: '1.0.0', kod: 1 };
  var sekme = 'gezegen';
  var gunc = null;              // güncelleme manifesti
  var paktHedef = null;
  var paktHedefAd = '';
  var ayarAcik = false;
  var renkSecili = 0;
  var wifiDurumMetin = 'Hazır';
  var wifiCihazlar = [];
  var toastZaman = 0;
  var sonSohbetAdet = -1;

  var KAYNAK_AD = ['Cevher', 'Buz', 'Yakıt', 'Plazma', 'Kristal'];
  var KAYNAK_IKON = ['i-cevher', 'i-buz', 'i-yakit', 'i-plazma', 'i-kristal'];
  var KAYNAK_SINIF = ['r-cevher', 'r-buz', 'r-yakit', 'r-plazma', 'r-kristal'];
  var BINA_AD = ['Maden', 'Buz Kapanı', 'Yakıt Arıtıcı', 'Plazma Toplayıcı', 'Kristal Lab.', 'Depo'];
  var BINA_IKON = ['i-cevher', 'i-buz', 'i-yakit', 'i-plazma', 'i-kristal', 'i-depo'];
  var BINA_ANA = [0, 1, 2, 3, 4, 0];
  var BINA_YAN = [2, 0, 1, 2, 3, 1];
  var MAX_SEVIYE = 25;

  var PALET = [
    { ad: 'Turkuaz', ana: '#0e7490', acik: '#67e8f9', koyu: '#083344', nokta: '#22d3ee' },
    { ad: 'Kızıl', ana: '#b91c1c', acik: '#fca5a5', koyu: '#450a0a', nokta: '#f87171' },
    { ad: 'Kehribar', ana: '#b45309', acik: '#fcd34d', koyu: '#451a03', nokta: '#fbbf24' },
    { ad: 'Menekşe', ana: '#6d28d9', acik: '#c4b5fd', koyu: '#2e1065', nokta: '#a78bfa' },
    { ad: 'Zümrüt', ana: '#047857', acik: '#6ee7b7', koyu: '#022c22', nokta: '#34d399' },
    { ad: 'Gül', ana: '#be185d', acik: '#f9a8d4', koyu: '#500724', nokta: '#f472b6' },
    { ad: 'Çivit', ana: '#3730a3', acik: '#a5b4fc', koyu: '#1e1b4b', nokta: '#818cf8' },
    { ad: 'Buz', ana: '#0369a1', acik: '#bae6fd', koyu: '#082f49', nokta: '#7dd3fc' }
  ];

  // ============================================================ ARAÇLAR
  function $(id) {
    return document.getElementById(id);
  }

  function simdi() {
    return (typeof performance !== 'undefined' && performance.now) ? performance.now() : Date.now();
  }

  function vt(ad) {
    if (typeof VT === 'undefined' || !VT || typeof VT[ad] !== 'function') return null;
    var args = Array.prototype.slice.call(arguments, 1);
    try {
      return VT[ad].apply(VT, args);
    } catch (e) {
      return null;
    }
  }

  function say(n) {
    n = Math.floor(Number(n) || 0);
    var neg = n < 0;
    var s = String(Math.abs(n));
    var o = '';
    while (s.length > 3) {
      o = '.' + s.slice(-3) + o;
      s = s.slice(0, -3);
    }
    return (neg ? '-' : '') + s + o;
  }

  function kacis(s) {
    return String(s === null || s === undefined ? '' : s)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function svg(id, sinif) {
    return '<svg' + (sinif ? ' class="' + sinif + '"' : '') + '><use href="#' + id + '"/></svg>';
  }

  function palet(i) {
    i = Math.floor(Number(i) || 0);
    return PALET[((i % 8) + 8) % 8];
  }

  function zaman(ts) {
    var d = Math.max(0, Date.now() - (Number(ts) || 0));
    if (d < 60000) return 'az önce';
    var dk = Math.floor(d / 60000);
    if (dk < 60) return dk + ' dk';
    var sa = Math.floor(dk / 60);
    if (sa < 24) return sa + ' sa';
    return Math.floor(sa / 24) + ' gün';
  }

  function saat(ts) {
    var d = new Date(Number(ts) || 0);
    function iki(x) { return (x < 10 ? '0' : '') + x; }
    return iki(d.getHours()) + ':' + iki(d.getMinutes());
  }

  function kalan(ts) {
    var d = Math.max(0, (Number(ts) || 0) - Date.now());
    var s = Math.floor(d / 1000);
    var dk = Math.floor(s / 60);
    s = s % 60;
    return dk > 0 ? dk + ' dk ' + s + ' sn' : s + ' sn';
  }

  function mulberry32(a) {
    return function () {
      a |= 0;
      a = (a + 0x6D2B79F5) | 0;
      var t = Math.imul(a ^ (a >>> 15), 1 | a);
      t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  function toast(metin, seviye) {
    var t = $('toast');
    if (!t) return;
    t.textContent = String(metin === null || metin === undefined ? '' : metin);
    t.className = 'toast acik ' + (seviye || '');
    if (toastZaman) clearTimeout(toastZaman);
    toastZaman = setTimeout(function () {
      t.className = 'toast ' + (seviye || '');
    }, 2600);
    if (seviye === 'iyi' || seviye === 'uyari' || seviye === 'hata') vt('titret');
  }

  // ============================================================ YILDIZ ARKAPLANI
  function yildizAlaniCiz() {
    var c = $('yildiz-kanvas');
    if (!c || !c.getContext) return;
    var dpr = Math.min((typeof window !== 'undefined' && window.devicePixelRatio) || 1, 2);
    var w = (typeof window !== 'undefined' && window.innerWidth) || 360;
    var h = (typeof window !== 'undefined' && window.innerHeight) || 720;
    c.width = Math.floor(w * dpr);
    c.height = Math.floor(h * dpr);
    var x = c.getContext('2d');
    if (!x) return;
    try {
      x.setTransform(dpr, 0, 0, dpr, 0, 0);
    } catch (e) {
    }
    x.clearRect(0, 0, w, h);
    var rnd = mulberry32(99173);
    for (var i = 0; i < 170; i++) {
      var px = rnd() * w;
      var py = rnd() * h;
      var r = rnd() < 0.85 ? 0.7 + rnd() * 0.7 : 1.4 + rnd() * 1.1;
      x.globalAlpha = 0.25 + rnd() * 0.65;
      x.fillStyle = rnd() < 0.15 ? '#a5f3fc' : (rnd() < 0.1 ? '#fde68a' : '#ffffff');
      x.beginPath();
      x.arc(px, py, r, 0, Math.PI * 2);
      x.fill();
    }
    x.globalAlpha = 1;
  }

  // ============================================================ GEZEGEN ÇİZİMİ
  var sehirler = (function () {
    var r = mulberry32(77);
    var l = [];
    for (var i = 0; i < 14; i++) {
      var a = 0.25 + r() * 1.05;
      var rr = 0.42 + r() * 0.5;
      l.push([Math.cos(a) * rr, Math.sin(a) * rr, 0.5 + r()]);
    }
    return l;
  })();

  function yildizUret(tohum) {
    var r = mulberry32(tohum);
    var l = [];
    for (var i = 0; i < 64; i++) {
      l.push({ x: r(), y: r(), r: 0.4 + r() * 1.2, a: 0.25 + r() * 0.7, f: 0.4 + r() * 2.4, faz: r() * 6.28 });
    }
    return l;
  }

  function gezegenCiz(ctx, w, h, p, t, yildizlar) {
    ctx.clearRect(0, 0, w, h);

    // uzay zemini
    var bg = ctx.createLinearGradient(0, 0, 0, h);
    bg.addColorStop(0, '#04060f');
    bg.addColorStop(1, '#080c1c');
    ctx.fillStyle = bg;
    ctx.fillRect(0, 0, w, h);

    // nebula
    var nb = ctx.createRadialGradient(w * 0.12, h * 0.1, 0, w * 0.12, h * 0.1, w * 0.62);
    nb.addColorStop(0, p.ana + '66');
    nb.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = nb;
    ctx.fillRect(0, 0, w, h);
    var nb2 = ctx.createRadialGradient(w * 0.92, h * 0.95, 0, w * 0.92, h * 0.95, w * 0.6);
    nb2.addColorStop(0, 'rgba(139,92,246,0.22)');
    nb2.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = nb2;
    ctx.fillRect(0, 0, w, h);

    // yıldızlar
    for (var i = 0; i < yildizlar.length; i++) {
      var s = yildizlar[i];
      ctx.globalAlpha = s.a * (0.62 + 0.38 * Math.sin(t * 0.001 * s.f + s.faz));
      ctx.fillStyle = '#ffffff';
      ctx.beginPath();
      ctx.arc(s.x * w, s.y * h, s.r, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.globalAlpha = 1;

    var cx = w / 2;
    var cy = h * 0.56;
    var R = Math.min(w * 0.30, h * 0.32);
    var egim = -0.20;
    var cosE = Math.cos(egim), sinE = Math.sin(egim);
    function dondur(x0, y0) {
      return [cx + x0 * cosE - y0 * sinE, cy + x0 * sinE + y0 * cosE];
    }

    // gezegen halesi
    var halo = ctx.createRadialGradient(cx, cy, R * 0.8, cx, cy, R * 2.1);
    halo.addColorStop(0, p.acik + '44');
    halo.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = halo;
    ctx.beginPath();
    ctx.arc(cx, cy, R * 2.1, 0, Math.PI * 2);
    ctx.fill();

    // arka halka (üst yay)
    ctx.save();
    ctx.translate(cx, cy);
    ctx.rotate(egim);
    ctx.beginPath();
    ctx.ellipse(0, 0, R * 1.66, R * 0.46, 0, Math.PI, Math.PI * 2);
    ctx.strokeStyle = 'rgba(180,130,24,0.62)';
    ctx.lineWidth = Math.max(2, R * 0.055);
    ctx.stroke();
    ctx.restore();

    // ay (arka yarımdaysa)
    var ma = t * 0.00045;
    var mxp = dondur(Math.cos(ma) * R * 1.66, Math.sin(ma) * R * 0.46);
    var ayOn = Math.sin(ma) > 0;
    if (!ayOn) ayCiz(ctx, mxp[0], mxp[1], R * 0.075, 0.85);

    // gövde
    var body = ctx.createRadialGradient(cx - R * 0.4, cy - R * 0.45, R * 0.08, cx, cy, R * 1.08);
    body.addColorStop(0, p.acik);
    body.addColorStop(0.45, p.ana);
    body.addColorStop(1, p.koyu);
    ctx.beginPath();
    ctx.arc(cx, cy, R, 0, Math.PI * 2);
    ctx.fillStyle = body;
    ctx.fill();

    // gövdeye kırpılan detaylar
    ctx.save();
    ctx.beginPath();
    ctx.arc(cx, cy, R, 0, Math.PI * 2);
    ctx.clip();

    // bulut bantları (yavaş kayan)
    for (var b = 0; b < 7; b++) {
      var yy = cy - R + (b + 0.5) * (2 * R / 7);
      var yon = (b % 2 === 0) ? 1 : -1;
      var ph = ((t * 0.000011 * (0.7 + b * 0.07) * yon) % 1 + 1) % 1;
      var span = R * 3.4;
      var xx = cx - R * 1.7 + ph * span;
      ctx.globalAlpha = 0.16 + 0.07 * Math.sin(b * 1.7);
      ctx.fillStyle = (b % 2 === 0) ? p.acik : p.koyu;
      for (var k = -1; k <= 1; k++) {
        ctx.beginPath();
        ctx.ellipse(xx + k * span, yy, R * 1.15, R * (0.10 + 0.03 * ((b * 7) % 3)), 0, 0, Math.PI * 2);
        ctx.fill();
      }
    }
    ctx.globalAlpha = 1;

    // fırtına lekesi
    var fa = t * 0.00009;
    var fx = cx + Math.cos(fa) * R * 0.42;
    var fy = cy + Math.sin(fa) * R * 0.16 - R * 0.12;
    ctx.beginPath();
    ctx.ellipse(fx, fy, R * 0.23, R * 0.12, -0.2, 0, Math.PI * 2);
    ctx.fillStyle = p.acik;
    ctx.globalAlpha = 0.32;
    ctx.fill();
    ctx.globalAlpha = 1;

    // terminatör gölgesi
    var golge = ctx.createRadialGradient(cx - R * 0.45, cy - R * 0.5, R * 0.2, cx + R * 0.45, cy + R * 0.5, R * 1.6);
    golge.addColorStop(0, 'rgba(0,0,0,0)');
    golge.addColorStop(0.5, 'rgba(0,0,0,0.10)');
    golge.addColorStop(1, 'rgba(0,0,0,0.78)');
    ctx.fillStyle = golge;
    ctx.fillRect(cx - R, cy - R, R * 2, R * 2);

    // şehir ışıkları
    for (var c = 0; c < sehirler.length; c++) {
      var sc = sehirler[c];
      var tw = 0.5 + 0.5 * Math.sin(t * 0.002 * sc[2] + c);
      ctx.globalAlpha = 0.22 + 0.58 * tw;
      ctx.fillStyle = '#fde68a';
      ctx.beginPath();
      ctx.arc(cx + sc[0] * R, cy + sc[1] * R, Math.max(0.8, R * 0.014), 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.globalAlpha = 1;
    ctx.restore();

    // atmosfer çemberi
    ctx.beginPath();
    ctx.arc(cx, cy, R + 1.5, 0, Math.PI * 2);
    ctx.strokeStyle = p.acik;
    ctx.globalAlpha = 0.5;
    ctx.lineWidth = Math.max(1.5, R * 0.035);
    ctx.stroke();
    ctx.globalAlpha = 1;

    // ön halka (alt yay)
    ctx.save();
    ctx.translate(cx, cy);
    ctx.rotate(egim);
    ctx.beginPath();
    ctx.ellipse(0, 0, R * 1.66, R * 0.46, 0, 0, Math.PI);
    ctx.strokeStyle = 'rgba(251,191,36,0.88)';
    ctx.lineWidth = Math.max(2, R * 0.055);
    ctx.stroke();
    ctx.beginPath();
    ctx.ellipse(0, 0, R * 1.66, R * 0.46, 0, 0, Math.PI);
    ctx.strokeStyle = 'rgba(253,230,138,0.32)';
    ctx.lineWidth = Math.max(1, R * 0.02);
    ctx.stroke();
    ctx.restore();

    // ay (ön yarımdaysa)
    if (ayOn) ayCiz(ctx, mxp[0], mxp[1], R * 0.075, 0.95);

    // ticaret gemisi
    var ga = t * 0.00033 + 1.1;
    var gxp = Math.cos(ga) * R * 1.9;
    var gyp = Math.sin(ga) * R * 0.55;
    if (gyp > 0) {
      var gp = dondur(gxp, gyp);
      var g2 = dondur(Math.cos(ga - 0.14) * R * 1.9, Math.sin(ga - 0.14) * R * 0.55);
      ctx.beginPath();
      ctx.moveTo(g2[0], g2[1]);
      ctx.lineTo(gp[0], gp[1]);
      ctx.strokeStyle = 'rgba(94,234,212,0.35)';
      ctx.lineWidth = 1.5;
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(gp[0], gp[1], Math.max(1.6, R * 0.022), 0, Math.PI * 2);
      ctx.fillStyle = '#5eead4';
      ctx.fill();
    }
  }

  function ayCiz(ctx, x, y, r, a) {
    ctx.globalAlpha = a;
    var mg = ctx.createRadialGradient(x - r * 0.4, y - r * 0.4, r * 0.1, x, y, r);
    mg.addColorStop(0, '#fff7d6');
    mg.addColorStop(1, '#b45309');
    ctx.beginPath();
    ctx.arc(x, y, r, 0, Math.PI * 2);
    ctx.fillStyle = mg;
    ctx.fill();
    ctx.globalAlpha = 1;
  }

  var yildizlarHero = yildizUret(4242);
  var yildizlarOnizleme = yildizUret(909);

  // --- hero animasyonu ---
  var gez = (function () {
    var c = null, x = null, w = 0, h = 0, calisiyor = false, raf = 0, bas = 0, idx = 0;

    function boyut() {
      if (!c) return;
      var dpr = Math.min((typeof window !== 'undefined' && window.devicePixelRatio) || 1, 2);
      w = c.clientWidth || 360;
      h = c.clientHeight || 250;
      c.width = Math.round(w * dpr);
      c.height = Math.round(h * dpr);
      try {
        x.setTransform(dpr, 0, 0, dpr, 0, 0);
      } catch (e) {
      }
    }

    function kare() {
      if (!calisiyor) return;
      var t = simdi() - bas;
      try {
        gezegenCiz(x, w, h, PALET[idx], t, yildizlarHero);
      } catch (e) {
      }
      raf = requestAnimationFrame(kare);
    }

    function baslat(i) {
      c = $('gezegen-kanvas');
      if (!c || !c.getContext) return;
      if (calisiyor && idx === i) return;
      idx = ((Number(i) || 0) % 8 + 8) % 8;
      if (!x) x = c.getContext('2d');
      if (!x) return;
      boyut();
      bas = simdi();
      if (!calisiyor) {
        calisiyor = true;
        raf = requestAnimationFrame(kare);
      }
    }

    function durdur() {
      calisiyor = false;
      if (raf && typeof cancelAnimationFrame === 'function') cancelAnimationFrame(raf);
      raf = 0;
    }

    function yenidenBoyutla() {
      if (calisiyor) boyut();
    }

    return { baslat: baslat, durdur: durdur, boyut: yenidenBoyutla, calisiyorMu: function () { return calisiyor; } };
  })();

  // --- kurulum önizleme animasyonu ---
  var oniz = (function () {
    var c = null, x = null, w = 0, h = 0, calisiyor = false, raf = 0, bas = 0;

    function kare() {
      if (!calisiyor) return;
      var t = simdi() - bas;
      try {
        gezegenCiz(x, w, h, PALET[renkSecili], t, yildizlarOnizleme);
      } catch (e) {
      }
      raf = requestAnimationFrame(kare);
    }

    function baslat() {
      if (calisiyor) return;
      c = $('onizleme-kanvas');
      if (!c || !c.getContext) return;
      if (!x) x = c.getContext('2d');
      if (!x) return;
      var dpr = Math.min((typeof window !== 'undefined' && window.devicePixelRatio) || 1, 2);
      w = c.clientWidth || 360;
      h = c.clientHeight || 210;
      c.width = Math.round(w * dpr);
      c.height = Math.round(h * dpr);
      try {
        x.setTransform(dpr, 0, 0, dpr, 0, 0);
      } catch (e) {
      }
      bas = simdi();
      calisiyor = true;
      raf = requestAnimationFrame(kare);
    }

    function durdur() {
      calisiyor = false;
      if (raf && typeof cancelAnimationFrame === 'function') cancelAnimationFrame(raf);
      raf = 0;
    }

    return { baslat: baslat, durdur: durdur };
  })();

  // ============================================================ RENDER: ORTAK
  function ciz() {
    if (!D || !D.ben) return;
    var kurulu = !!D.ben.kurulu;
    $('ekran-kurulum').classList.toggle('gizli', kurulu);
    $('ekran-ana').classList.toggle('gizli', !kurulu);

    if (!kurulu) {
      gez.durdur();
      oniz.baslat();
      return;
    }
    oniz.durdur();

    $('ust-galaksi').textContent = (D.ben.galaksi || '—') + ' · ' + ((D.esler || []).length) + ' eş';

    if (ayarAcik) ayarBilgiYenile();

    cizSekme();

    if (sekme === 'gezegen') {
      var benG = gezegenBul(D.ben.id);
      gez.baslat(benG ? benG.renk : 0);
    } else {
      gez.durdur();
    }
  }

  function cizSekme() {
    if (!D) return;
    if (sekme === 'gezegen') cizGezegen();
    else if (sekme === 'pazar') cizPazar();
    else if (sekme === 'galaksi') cizGalaksi();
    else if (sekme === 'ag') cizAg();
    else if (sekme === 'sohbet') cizSohbet();
  }

  function sekmeSec(s) {
    if (s === sekme) return;
    sekme = s;
    var sayfalar = ['gezegen', 'pazar', 'galaksi', 'ag', 'sohbet'];
    for (var i = 0; i < sayfalar.length; i++) {
      var el = $('sayfa-' + sayfalar[i]);
      if (el) el.classList.toggle('gizli', sayfalar[i] !== s);
    }
    for (var j = 0; j < sayfalar.length; j++) {
      var nb = $('nav-' + sayfalar[j]);
      if (nb) nb.classList.toggle('aktif', sayfalar[j] === s);
    }
    if (s === 'gezegen') {
      var benG = D && D.ben ? gezegenBul(D.ben.id) : null;
      gez.baslat(benG ? benG.renk : 0);
    } else {
      gez.durdur();
    }
    cizSekme();
    if (s === 'sohbet') sohbetDibeKaydir(true);
    var ic = $('icerik');
    if (ic) ic.scrollTop = 0;
  }

  function gezegenBul(id) {
    if (!D || !D.dugumler) return null;
    for (var i = 0; i < D.dugumler.length; i++) {
      if (D.dugumler[i].id === id) return D.dugumler[i];
    }
    return null;
  }

  function krediMaliyet(sv) {
    return Math.round(200 * Math.pow(sv, 1.4));
  }

  // ============================================================ RENDER: GEZEGEN
  function cizGezegen() {
    var ben = D.ben;
    var g = gezegenBul(ben.id);
    if (!g) return;
    var p = palet(g.renk);

    $('gz-ad').textContent = g.ad;
    $('gz-alt').textContent = 'Servet ' + say(g.servet) + ' ₡ · ' + say(g.toplamBina) + ' yapı seviyesi';

    // hero rozetleri
    var esN = (D.esler || []).length;
    var html = '';
    if (esN > 0) {
      html += '<span class="rozet">● ' + esN + ' eş bağlı</span>';
    } else {
      html += '<span class="rozet notr">çevrimdışı · eş yok</span>';
    }
    var paktlar = g.paktlar || [];
    for (var i = 0; i < paktlar.length && i < 2; i++) {
      html += '<span class="rozet mor">⇄ ' + kacis(paktlar[i]) + '</span>';
    }
    $('gz-uyeler').innerHTML = html;

    // servet satırı
    $('gz-servet').innerHTML =
      '<div class="servet-kutu"><div class="servet-etiket">Kredi</div>' +
      '<div class="servet-deger altin">' + say(g.kredi) + '<span class="birim">₡</span></div></div>' +
      '<div class="servet-kutu"><div class="servet-etiket">Kredi geliri</div>' +
      '<div class="servet-deger teal">+' + say(g.gelir) + '<span class="birim">₡/dk</span></div></div>';

    // kaynaklar
    var kh = '';
    for (var k = 0; k < 5; k++) {
      var miktar = g.kaynak[k];
      var kap = g.kap;
      var oran = g.oran[k];
      var yuz = kap > 0 ? Math.min(100, Math.round(miktar * 100 / kap)) : 0;
      var doluMu = miktar >= kap;
      kh += '<div class="kaynak-kart ' + KAYNAK_SINIF[k] + (doluMu ? ' dolu' : '') + '">' +
        '<div class="kaynak-ikon">' + svg(KAYNAK_IKON[k]) + '</div>' +
        '<div class="kaynak-ad">' + KAYNAK_AD[k] + '</div>' +
        '<div class="kaynak-miktar">' + say(miktar) + '</div>' +
        '<div class="kaynak-oran">+' + say(oran) + '/dk</div>' +
        '<div class="kaynak-cubuk"><i style="width:' + yuz + '%"></i></div>' +
        '</div>';
    }
    $('gz-kaynaklar').innerHTML = kh;

    // binalar
    var bh = '';
    for (var b = 0; b < 6; b++) {
      var sv = g.bina[b];
      var maxMi = sv >= MAX_SEVIYE;
      var km = krediMaliyet(sv);
      var ai = BINA_ANA[b];
      var yi = BINA_YAN[b];
      var am = 120 * sv;
      var ym = 60 * sv;
      var yKredi = g.kredi >= km;
      var yAna = g.kaynak[ai] >= am;
      var yYan = g.kaynak[yi] >= ym;
      var hazir = !maxMi && yKredi && yAna && yYan;

      var alt = (b < 5)
        ? 'üretim <b>+' + say(g.oran[b]) + '/dk</b> ' + KAYNAK_AD[b]
        : 'depo kapasitesi <b>' + say(g.kap) + '</b> · kaynak başına';

      var fiyat = maxMi ? 'en üst seviye' :
        '<span class="' + (yKredi ? '' : 'yok') + '">' + say(km) + ' ₡</span> · ' +
        '<span class="' + (yAna ? '' : 'yok') + '">' + say(am) + ' ' + KAYNAK_AD[ai] + '</span> · ' +
        '<span class="' + (yYan ? '' : 'yok') + '">' + say(ym) + ' ' + KAYNAK_AD[yi] + '</span>';

      var btn = maxMi
        ? '<span class="rozet altin">MAX</span>'
        : '<button class="btn yuk-bt' + (hazir ? ' hazir' : '') + '" data-i="yukselt" data-b="' + b + '"' + (hazir ? '' : ' disabled') + '>Yükselt</button>';

      bh += '<div class="liste-kart">' +
        '<div class="bina-ikon b' + b + '">' + svg(BINA_IKON[b]) + '</div>' +
        '<div class="satir-govde">' +
        '<div class="satir-ad">' + BINA_AD[b] + ' <span class="rozet notr">Sv. ' + sv + '</span></div>' +
        '<div class="satir-alt">' + alt + '</div>' +
        '<div class="satir-fiyat" style="margin-top:4px">' + fiyat + '</div>' +
        '</div>' +
        '<div class="satir-sag">' + btn + '</div>' +
        '</div>';
    }
    $('gz-binalar').innerHTML = bh;
  }

  // ============================================================ RENDER: PAZAR
  function miktarNesne(ver, al) {
    var v = { kredi: 0, r: [0, 0, 0, 0, 0] };
    var a = { kredi: 0, r: [0, 0, 0, 0, 0] };
    for (var i = 0; i < 5; i++) {
      v.r[i] = Math.max(0, Math.floor(Number(ver[i]) || 0));
      a.r[i] = Math.max(0, Math.floor(Number(al[i]) || 0));
    }
    v.kredi = Math.max(0, Math.floor(Number(ver.kredi) || 0));
    a.kredi = Math.max(0, Math.floor(Number(al.kredi) || 0));
    return { ver: v, al: a };
  }

  function miktarMetin(m) {
    if (!m) return '—';
    var parca = [];
    if (Number(m.kredi) > 0) parca.push(say(m.kredi) + ' ₡');
    var r = m.r || [];
    for (var i = 0; i < 5; i++) {
      if (Number(r[i]) > 0) parca.push(say(r[i]) + ' ' + KAYNAK_AD[i]);
    }
    return parca.length ? parca.join(' + ') : '—';
  }

  function miktarDolu(m) {
    if (!m) return false;
    if (Number(m.kredi) > 0) return true;
    var r = m.r || [];
    for (var i = 0; i < 5; i++) if (Number(r[i]) > 0) return true;
    return false;
  }

  function cizPazar() {
    // --- bekleyen işlemler ---
    var bk = D.bekleyen || {};
    var kab = bk.kabuller || [];
    var imz = bk.imzalar || [];
    var bh = '';
    for (var i = 0; i < kab.length; i++) {
      bh += '<div class="liste-kart"><div class="bina-ikon b3">' + svg('i-pazar') + '</div>' +
        '<div class="satir-govde"><div class="satir-ad">' + kacis(kab[i].ad || 'Karşı taraf') + ' teklifini kabul etti</div>' +
        '<div class="satir-alt">sözleşme imzalanıyor, kaynaklar birazdan el değiştirecek…</div></div></div>';
    }
    for (var j = 0; j < imz.length; j++) {
      bh += '<div class="liste-kart"><div class="bina-ikon">' + svg('i-pazar') + '</div>' +
        '<div class="satir-govde"><div class="satir-ad">' + kacis(imz[j].ad || 'Karşı taraf') + ' ile sözleşme hazır</div>' +
        '<div class="satir-alt">karşı tarafın imzası bekleniyor…</div></div></div>';
    }
    if (!bh) bh = '<div class="bos-kutu">Şu an bekleyen işlem yok.</div>';
    $('pz-bekleyen').innerHTML = bh;

    // --- açık teklifler ---
    var teklifler = (D.teklifler || []).slice();
    teklifler.sort(function (a, b) {
      var aBen = a.n === D.ben.id ? 0 : 1;
      var bBen = b.n === D.ben.id ? 0 : 1;
      if (aBen !== bBen) return aBen - bBen;
      return (Number(a.bitis) || 0) - (Number(b.bitis) || 0);
    });

    var th = '';
    for (var k = 0; k < teklifler.length; k++) {
      var o = teklifler[k];
      var benim = o.n === D.ben.id;
      var sahipGez = gezegenBul(o.n);
      var p = palet(sahipGez ? sahipGez.renk : 0);
      var ad = benim ? (D.ben.ad + ' (sen)') : (o.ad || (sahipGez ? sahipGez.ad : 'Gezegen'));
      var sahipVar = !!sahipGez;
      th += '<div class="teklif-kart">' +
        '<div class="teklif-ust">' +
        '<div class="teklif-sahip"><span class="gez-nokta" style="background:' + p.nokta + ';color:' + p.nokta + '"></span>' + kacis(ad) + '</div>' +
        '<div class="teklif-kalan">kalan ' + kalan(o.bitis) + '</div>' +
        '</div>' +
        '<div class="teklif-yonler">' +
        '<div class="teklif-yon ver"><span class="etiket-kucuk">Veriyor</span><span class="miktar">' + kacis(miktarMetin(o.ver)) + '</span></div>' +
        '<div class="teklif-yon al"><span class="etiket-kucuk">İstiyor</span><span class="miktar">' + kacis(miktarMetin(o.al)) + '</span></div>' +
        '</div>' +
        '<div class="teklif-alt">' +
        (benim
          ? '<button class="btn kucuk-bt tehlike" data-i="teklif-iptal" data-id="' + kacis(o.id) + '">İptal et</button>'
          : '<button class="btn kucuk-bt birincil" data-i="teklif-kabul" data-id="' + kacis(o.id) + '"' + (sahipVar ? '' : ' disabled') + '>Kabul et</button>') +
        '</div>' +
        '</div>';
    }
    if (!th) {
      th = '<div class="bos-kutu">Açık teklif yok. İlk teklifi sen yayınla ya da arkadaşlarının gelmesini bekle.</div>';
    }
    $('pz-teklifler').innerHTML = th;
    var adetEl = $('pz-adet');
    if (adetEl) adetEl.textContent = teklifler.length ? teklifler.length + ' teklif' : '';
  }

  // ============================================================ RENDER: GALAKSİ
  function cizGalaksi() {
    // --- servet sıralaması ---
    var liste = (D.dugumler || []).slice();
    liste.sort(function (a, b) { return (Number(b.servet) || 0) - (Number(a.servet) || 0); });

    var sh = '';
    for (var i = 0; i < liste.length; i++) {
      var g = liste[i];
      var p = palet(g.renk);
      var benim = !!g.ben;
      var paktlar = g.paktlar || [];
      var paktVar = paktlar.length > 0;
      var rozetler = '';
      if (benim) rozetler += '<span class="rozet">sen</span>';
      for (var j = 0; j < paktlar.length && j < 2; j++) {
        rozetler += '<span class="rozet mor">' + kacis(paktlar[j]) + '</span>';
      }
      var ittifakBtn = (!benim && !paktVar)
        ? '<button class="btn kucuk-bt" data-i="pakt-oner-ac" data-n="' + kacis(g.id) + '" data-ad="' + kacis(g.ad) + '">İttifak</button>'
        : '';
      sh += '<div class="sira-kart' + (benim ? ' ben' : '') + '">' +
        '<div class="sira-no' + (i === 0 ? ' ilk' : '') + '">' + (i + 1) + '</div>' +
        '<div class="gez-mini" style="background:radial-gradient(circle at 32% 28%,' + p.acik + ',' + p.ana + ' 52%,' + p.koyu + ')"></div>' +
        '<div class="sira-govde">' +
        '<div class="sira-ad">' + kacis(g.ad) + ' ' + rozetler + '</div>' +
        '<div class="sira-alt"><span class="durum-nokta' + (g.cevrimici ? ' acik' : '') + '"></span> ' +
        (g.cevrimici ? 'çevrimiçi' : 'çevrimdışı') + ' · ' + say(g.toplamBina) + ' yapı</div>' +
        '</div>' +
        '<div class="sira-servet">' + say(g.servet) + '<small>₡ servet</small></div>' +
        ittifakBtn +
        '</div>';
    }
    if (!sh) sh = '<div class="bos-kutu">Galakside henüz başka gezegen yok.</div>';
    $('gl-siralama').innerHTML = sh;

    // --- ittifaklar (öneriler + aktifler) ---
    var ph = '';
    var bp = (D.bekleyen || {}).paktlar || [];
    for (var a = 0; a < bp.length; a++) {
      var o = bp[a];
      var gelen = o.yon === 'gelen';
      ph += '<div class="pakt-kart">' +
        '<div class="satir-govde">' +
        '<div class="pakt-ad">' + (gelen ? 'Gelen öneri: «' + kacis(o.ad) + '»' : 'Öneri gönderildi: «' + kacis(o.ad) + '»') + '</div>' +
        '<div class="pakt-alt">' + kacis(gelen ? 'öneren: ' + (o.karsiAd || o.karsi) : 'hedef: ' + (o.karsiAd || o.karsi)) + '</div>' +
        '</div>' +
        (gelen
          ? '<button class="btn kucuk-bt birincil" data-i="pakt-kabul" data-id="' + kacis(o.id) + '">Kabul et</button>' +
          '<button class="btn kucuk-bt tehlike" data-i="pakt-ret" data-id="' + kacis(o.id) + '">Reddet</button>'
          : '<span class="rozet notr">yanıt bekleniyor</span>') +
        '</div>';
    }
    var aktifler = D.paktlar || [];
    for (var b = 0; b < aktifler.length; b++) {
      var pk = aktifler[b];
      var bozuk = !!pk.bozuk;
      var benTaraf = (pk.a === D.ben.id || pk.b === D.ben.id);
      var ga = gezegenBul(pk.a), gb = gezegenBul(pk.b);
      var adA = ga ? ga.ad : pk.a;
      var adB = gb ? gb.ad : pk.b;
      ph += '<div class="pakt-kart' + (bozuk ? ' bozuk' : '') + '">' +
        '<div class="satir-govde">' +
        '<div class="pakt-ad">«' + kacis(pk.ad) + '»</div>' +
        '<div class="pakt-alt">' + kacis(adA) + ' ⇄ ' + kacis(adB) + ' · ' + (bozuk ? 'bozuldu' : 'aktif') + '</div>' +
        '</div>' +
        (!bozuk && benTaraf ? '<button class="btn kucuk-bt tehlike" data-i="pakt-boz" data-id="' + kacis(pk.id) + '">Boz</button>' : '') +
        '</div>';
    }
    if (!ph) ph = '<div class="bos-kutu">Henüz ittifak yok. Sıralamadaki bir gezegene “İttifak” öner.</div>';
    $('gl-paktlar').innerHTML = ph;

    // --- galaksi akışı ---
    var akis = (D.akis || []).slice();
    akis.reverse();
    var ah = '';
    for (var c = 0; c < akis.length && c < 30; c++) {
      var e = akis[c];
      ah += '<div class="akis-satir"><span class="akis-zaman">' + zaman(e.ts) + '</span>' +
        '<span class="akis-metin ' + kacis(e.tur || '') + '">' + kacis(e.metin) + '</span></div>';
    }
    if (!ah) ah = '<div class="bos-kutu">Henüz olay yok.</div>';
    $('gl-akis').innerHTML = ah;
  }

  // ============================================================ RENDER: AĞ
  function cizAg() {
    var ben = D.ben;
    $('ag-davet').textContent = ben.davet || 'Adres bulunamadı — Wi‑Fi ya da Wi‑Fi Direct bağlantısı gerekli';

    var html = '';
    var yerel = ben.yerel || [];
    for (var i = 0; i < yerel.length; i++) {
      html += '<div class="adres-satir"><span>Yerel ağ</span><b>' + kacis(yerel[i]) + '</b></div>';
    }
    if (ben.dis) {
      html += '<div class="adres-satir"><span>Dış ağ (UPnP)</span><b>' + kacis(ben.dis) + '</b></div>';
    }
    html += '<div class="adres-satir"><span>Düğüm kimliği</span><b>' + kacis(ben.id) + '</b></div>';
    html += '<div class="adres-satir"><span>Dinlenen port</span><b>' + kacis(String(ben.port)) + '</b></div>';
    $('ag-adresler').innerHTML = html;

    // eşler
    var esler = D.esler || [];
    var eh = '';
    for (var j = 0; j < esler.length; j++) {
      var es = esler[j];
      eh += '<div class="es-kart">' +
        '<span class="durum-nokta acik"></span>' +
        '<div class="es-govde">' +
        '<div class="es-ad">' + kacis(es.ad || ('eş ' + String(es.n || '').slice(0, 6))) + '</div>' +
        '<div class="es-alt">' + kacis(es.ip) + ':' + kacis(String(es.port)) + ' · ' + (es.yon === 'giden' ? 'giden bağlantı' : 'gelen bağlantı') + '</div>' +
        '</div>' +
        '<span class="rozet notr">' + kacis(String(es.n || '').slice(0, 6)) + '</span>' +
        '</div>';
    }
    if (!eh) eh = '<div class="bos-kutu">Henüz kimse bağlanmadı. Aynı Wi‑Fi ağındaysanız otomatik buluşursunuz; değilseniz davet kodunu paylaş.</div>';
    $('ag-esler').innerHTML = eh;
    var ea = $('ag-es-adet');
    if (ea) ea.textContent = esler.length ? esler.length + ' eş' : '';

    // wifi
    var wd = $('ag-wifi-durum');
    if (wd) wd.textContent = wifiDurumMetin + (wifiCihazlar.length ? ' · ' + wifiCihazlar.length + ' cihaz' : '');
    cizWifiListe();
  }

  function cizWifiListe() {
    var l = $('ag-wifi-liste');
    if (!l) return;
    var h = '';
    for (var i = 0; i < wifiCihazlar.length; i++) {
      var c = wifiCihazlar[i];
      var bagliMi = c.durum === 'bağlı';
      h += '<div class="wifi-cihaz">' +
        '<div><div class="ad">' + kacis(c.ad || c.mac) + '</div><div class="mac">' + kacis(c.mac) + (c.durum ? ' · ' + kacis(c.durum) : '') + '</div></div>' +
        '<button class="btn kucuk-bt' + (bagliMi ? '' : ' birincil') + '" data-i="wifi-baglan" data-mac="' + kacis(c.mac) + '"' + (bagliMi ? ' disabled' : '') + '>Bağlan</button>' +
        '</div>';
    }
    l.innerHTML = h;
  }

  // ============================================================ RENDER: SOHBET
  function cizSohbet() {
    var liste = (D.sohbet || []).slice();
    liste.sort(function (a, b) { return (Number(a.ts) || 0) - (Number(b.ts) || 0); });
    if (liste.length > 120) liste = liste.slice(liste.length - 120);
    var h = '';
    for (var i = 0; i < liste.length; i++) {
      var m = liste[i];
      var benim = m.n === D.ben.id;
      h += '<div class="sh-mesaj' + (benim ? ' ben' : '') + '">' +
        '<div class="sh-usta">' + (benim ? 'sen' : kacis(m.ad || 'Gezegen')) + ' · ' + saat(m.ts) + '</div>' +
        '<div class="sh-balon">' + kacis(m.m) + '</div>' +
        '</div>';
    }
    if (!h) h = '<div class="bos-kutu">Henüz mesaj yok. Galaksiye ilk sen seslen.</div>';
    $('sh-liste').innerHTML = h;
    if (sonSohbetAdet !== liste.length) {
      sonSohbetAdet = liste.length;
      sohbetDibeKaydir(false);
    }
  }

  function sohbetDibeKaydir(aninda) {
    var ic = $('icerik');
    if (!ic) return;
    if (aninda) ic.scrollTop = ic.scrollHeight;
    else setTimeout(function () { ic.scrollTop = ic.scrollHeight; }, 30);
  }

  // ============================================================ ETKİLEŞİM
  function girdiDeger(id) {
    var el = $(id);
    return el ? String(el.value || '').trim() : '';
  }

  function sayiDeger(id) {
    var v = parseInt(girdiDeger(id), 10);
    return isNaN(v) || v < 0 ? 0 : v;
  }

  function teklifGonder() {
    var ver = { kredi: sayiDeger('tv-kredi') };
    var al = { kredi: sayiDeger('ta-kredi') };
    for (var i = 0; i < 5; i++) {
      ver[i] = sayiDeger('tv-' + i);
      al[i] = sayiDeger('ta-' + i);
    }
    var topVer = ver.kredi, topAl = al.kredi;
    for (var j = 0; j < 5; j++) {
      topVer += ver[j];
      topAl += al[j];
    }
    if (topVer <= 0) {
      toast('Verdiğin miktar sıfır olamaz', 'uyari');
      return;
    }
    if (topAl <= 0) {
      toast('İstediğin miktar sıfır olamaz', 'uyari');
      return;
    }
    var m = miktarNesne(ver, al);
    vt('teklifVer', JSON.stringify(m.ver), JSON.stringify(m.al));
    var idler = ['tv-kredi', 'ta-kredi'];
    for (var k = 0; k < 5; k++) {
      idler.push('tv-' + k);
      idler.push('ta-' + k);
    }
    for (var l = 0; l < idler.length; l++) {
      var el = $(idler[l]);
      if (el) el.value = '';
    }
    toast('Teklif yayınlandı', 'iyi');
  }

  function sohbetGonder() {
    var el = $('sh-girdi');
    if (!el) return;
    var metin = String(el.value || '').trim();
    if (!metin) return;
    el.value = '';
    vt('sohbet', metin);
  }

  function ayarAc() {
    if (!D) return;
    ayarAcik = true;
    var a = $('ay-ad'), b = $('ay-galaksi');
    if (a) a.value = D.ben.ad || '';
    if (b) b.value = D.ben.galaksi || '';
    $('ayar-kaplama').classList.remove('gizli');
    ayarBilgiYenile();
  }

  function ayarBilgiYenile() {
    var el = $('ay-bilgi');
    if (!el || !D) return;
    el.textContent = 'Sürüm v' + (bilgi.surum || '?') + ' (kod ' + (bilgi.kod || 0) + ') · düğüm ' + D.ben.id + ' · port ' + D.ben.port;
  }

  function ayarKapat() {
    ayarAcik = false;
    $('ayar-kaplama').classList.add('gizli');
  }

  function paktAc(nodeId, ad) {
    paktHedef = nodeId;
    paktHedefAd = ad || '';
    var b = $('pk-baslik');
    if (b) b.textContent = paktHedefAd + ' ile ittifak';
    var el = $('pk-ad');
    if (el) el.value = '';
    $('pakt-kaplama').classList.remove('gizli');
  }

  function paktKapat() {
    paktHedef = null;
    $('pakt-kaplama').classList.add('gizli');
  }

  function guncellemeGoster(m) {
    if (!m) return;
    gunc = m;
    var sv = $('gn-surum');
    if (sv) {
      sv.textContent = 'Sürüm ' + (m.ad || ('#' + m.kod)) + ' yayında · sende v' + (bilgi.surum || '?');
    }
    var nl = $('gn-notlar');
    if (nl) nl.textContent = m.notlar || '';
    $('guncelleme-kaplama').classList.remove('gizli');
  }

  function islemYap(t) {
    if (!t || !t.getAttribute) return false;
    var i = t.getAttribute('data-i');
    if (!i) return false;

    if (i === 'kur') {
      var ad = girdiDeger('k-ad');
      if (!ad) {
        toast('Gezegen adı gerekli', 'uyari');
        return true;
      }
      vt('kur', ad, renkSecili);
    } else if (i === 'renk') {
      renkSecili = parseInt(t.getAttribute('data-r'), 10) || 0;
      renkDugmeleriniYenile();
    } else if (i === 'sekme') {
      sekmeSec(t.getAttribute('data-s') || 'gezegen');
    } else if (i === 'yukselt') {
      vt('yukselt', parseInt(t.getAttribute('data-b'), 10) || 0);
    } else if (i === 'teklif-ver') {
      teklifGonder();
    } else if (i === 'teklif-kabul') {
      vt('teklifKabul', t.getAttribute('data-id'));
      vt('titret');
    } else if (i === 'teklif-iptal') {
      vt('teklifIptal', t.getAttribute('data-id'));
    } else if (i === 'sohbet-gonder') {
      sohbetGonder();
    } else if (i === 'pakt-oner-ac') {
      paktAc(t.getAttribute('data-n'), t.getAttribute('data-ad'));
    } else if (i === 'pakt-oner-gonder') {
      var pad = girdiDeger('pk-ad');
      if (paktHedef) vt('paktOner', paktHedef, pad || 'İttifak');
      paktKapat();
    } else if (i === 'pakt-oner-kapat') {
      paktKapat();
    } else if (i === 'pakt-kabul') {
      vt('paktKabul', t.getAttribute('data-id'));
    } else if (i === 'pakt-ret') {
      vt('paktRet', t.getAttribute('data-id'));
    } else if (i === 'pakt-boz') {
      vt('paktBoz', t.getAttribute('data-id'));
    } else if (i === 'davet-kopyala') {
      if (D && D.ben && D.ben.davet) vt('kopyala', D.ben.davet);
    } else if (i === 'port-ac') {
      vt('portAc');
    } else if (i === 'baglan') {
      var h = girdiDeger('ag-girdi');
      if (!h) {
        toast('Davet kodu ya da adres gir', 'uyari');
        return true;
      }
      vt('baglan', h);
      var g = $('ag-girdi');
      if (g) g.value = '';
    } else if (i === 'wifi-tara') {
      vt('wifiTarama');
    } else if (i === 'wifi-baglan') {
      vt('wifiBaglan', t.getAttribute('data-mac'));
    } else if (i === 'wifi-kes') {
      vt('wifiKes');
    } else if (i === 'ayarlar') {
      ayarAc();
    } else if (i === 'ayar-kapat') {
      ayarKapat();
    } else if (i === 'ayar-kaydet') {
      var ya = girdiDeger('ay-ad');
      var yg = girdiDeger('ay-galaksi');
      if (ya && D && ya !== D.ben.ad) vt('adDegistir', ya);
      if (yg && D && yg !== D.ben.galaksi) vt('galaksiDegistir', yg);
      ayarKapat();
      toast('Kaydedildi', 'iyi');
    } else if (i === 'guncelleme-denetle') {
      vt('guncellemeDenetle');
    } else if (i === 'guncelleme-ac') {
      vt('guncellemeAc');
    } else {
      return false;
    }
    return true;
  }

  // ============================================================ RENK SEÇİMİ (KURULUM)
  function renkDugmeleriniOlustur() {
    var kap = $('k-renkler');
    if (!kap) return;
    var h = '';
    for (var i = 0; i < PALET.length; i++) {
      var p = PALET[i];
      h += '<button class="renk-nokta' + (i === renkSecili ? ' secili' : '') + '" data-i="renk" data-r="' + i +
        '" style="background:radial-gradient(circle at 32% 28%,' + p.acik + ',' + p.ana + ' 55%,' + p.koyu + ')" aria-label="' + p.ad + '"></button>';
    }
    kap.innerHTML = h;
  }

  function renkDugmeleriniYenile() {
    renkDugmeleriniOlustur();
  }

  // ============================================================ GERİ TUŞU
  function geri() {
    if (!$('guncelleme-kaplama').classList.contains('gizli')) return true;
    if (!$('pakt-kaplama').classList.contains('gizli')) {
      paktKapat();
      return true;
    }
    if (ayarAcik) {
      ayarKapat();
      return true;
    }
    if (sekme !== 'gezegen') {
      sekmeSec('gezegen');
      return true;
    }
    return false;
  }

  // ============================================================ BAŞLATMA
  function baslat() {
    var b = vt('bilgi');
    if (b) {
      try {
        var j = JSON.parse(b);
        bilgi.surum = j.surum || bilgi.surum;
        bilgi.kod = j.kod || bilgi.kod;
        if (j.wifiDurum) wifiDurumMetin = j.wifiDurum;
        if (j.wifiCihazlar) {
          try {
            wifiCihazlar = JSON.parse(j.wifiCihazlar) || [];
          } catch (e2) {
            wifiCihazlar = [];
          }
        }
        if (j.guncelleme) {
          try {
            guncellemeGoster(JSON.parse(j.guncelleme));
          } catch (e3) {
          }
        }
      } catch (e) {
      }
    }

    renkDugmeleriniOlustur();
    yildizAlaniCiz();

    var hedef = document.body || document.documentElement || document.getElementById('ekran-ana');
    if (hedef && hedef.addEventListener) {
      hedef.addEventListener('click', function (e) {
        var t = e && e.target ? e.target : null;
        if (t && t.id === 'ayar-kaplama') {
          ayarKapat();
          return;
        }
        if (t && t.id === 'pakt-kaplama') {
          paktKapat();
          return;
        }
        islemYap(t);
      });
    }
    var toastEl = $('toast');
    if (toastEl && toastEl.addEventListener) {
      toastEl.addEventListener('click', function () {
        toastEl.className = 'toast';
      });
    }

    var shGirdi = $('sh-girdi');
    if (shGirdi && shGirdi.addEventListener) {
      shGirdi.addEventListener('keydown', function (e) {
        if (e && (e.key === 'Enter' || e.keyCode === 13)) {
          sohbetGonder();
        }
      });
    }
    var agGirdi = $('ag-girdi');
    if (agGirdi && agGirdi.addEventListener) {
      agGirdi.addEventListener('keydown', function (e) {
        if (e && (e.key === 'Enter' || e.keyCode === 13)) {
          islemYap({ getAttribute: function (a) { return a === 'data-i' ? 'baglan' : null; } });
        }
      });
    }
    var kAd = $('k-ad');
    if (kAd && kAd.addEventListener) {
      kAd.addEventListener('keydown', function (e) {
        if (e && (e.key === 'Enter' || e.keyCode === 13)) {
          islemYap({ getAttribute: function (a) { return a === 'data-i' ? 'kur' : null; } });
        }
      });
    }

    if (typeof window !== 'undefined' && window.addEventListener) {
      window.addEventListener('resize', function () {
        yildizAlaniCiz();
        gez.boyut();
      });
    }

    // ilk durum
    var d = vt('durum');
    if (d) {
      try {
        D = JSON.parse(d);
        ciz();
      } catch (e) {
      }
    }
  }

  // ============================================================ DIŞ DÜNYA
  window.__vt = {
    olay: function (tur, veri) {
      if (tur === 'dunya') {
        D = veri;
        ciz();
      } else if (tur === 'bilgi') {
        toast(veri && veri.metin ? veri.metin : '', veri && veri.seviye ? veri.seviye : '');
      } else if (tur === 'guncelleme') {
        guncellemeGoster(veri);
      } else if (tur === 'wifiDurum') {
        wifiDurumMetin = String(veri || '');
        var wd = $('ag-wifi-durum');
        if (wd) wd.textContent = wifiDurumMetin;
      } else if (tur === 'wifiListe') {
        wifiCihazlar = veri || [];
        cizWifiListe();
        var wd2 = $('ag-wifi-durum');
        if (wd2) wd2.textContent = wifiDurumMetin + (wifiCihazlar.length ? ' · ' + wifiCihazlar.length + ' cihaz' : '');
      }
    },
    geri: geri,
    // test kancaları (arayüzden çağrılmaz)
    _durum: function () { return D; },
    _sekme: function (s) { sekmeSec(s); },
    _islem: function (i, ek) {
      var fake = {
        getAttribute: function (a) {
          if (a === 'data-i') return i;
          return ek && ek[a] !== undefined ? ek[a] : null;
        }
      };
      return islemYap(fake);
    }
  };

  if (document.readyState === 'loading' && document.addEventListener) {
    document.addEventListener('DOMContentLoaded', baslat);
  } else {
    baslat();
  }
})();
