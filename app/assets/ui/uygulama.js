/* Void Traders 2.0 — arayüz mantığı + 3B sahne (three.js r128, window.THREE olarak gömülü) */
'use strict';

(function () {
  // ============================================================ DURUM
  var D = null;
  var bilgi = { surum: '2.0.0', kod: 1 };
  var SAB = null;
  var sekme = 'gezegen';
  var secili = { tur: '', i: -1 };
  var seciliAsker = 0;
  var siralamaMod = 'guc';
  var torDurum = null;
  var wifiDurumMetin = 'Hazır';
  var wifiCihazlar = [];
  var gunc = null;
  var paktHedef = null;
  var orduHedef = null;
  var toastZaman = 0;
  var renkSecili = 0;
  var sonSohbetAdet = -1;

  var PALET = [
    { ad: 'Turkuaz', ana: '#0e7490', acik: '#67e8f9', koyu: '#083344', nokta: '#22d3ee', uc: 0x22d3ee },
    { ad: 'Kızıl', ana: '#b91c1c', acik: '#fca5a5', koyu: '#450a0a', nokta: '#f87171', uc: 0xf87171 },
    { ad: 'Kehribar', ana: '#b45309', acik: '#fcd34d', koyu: '#451a03', nokta: '#fbbf24', uc: 0xfbbf24 },
    { ad: 'Menekşe', ana: '#6d28d9', acik: '#c4b5fd', koyu: '#2e1065', nokta: '#a78bfa', uc: 0xa78bfa },
    { ad: 'Zümrüt', ana: '#047857', acik: '#6ee7b7', koyu: '#022c22', nokta: '#34d399', uc: 0x34d399 },
    { ad: 'Gül', ana: '#be185d', acik: '#f9a8d4', koyu: '#500724', nokta: '#f472b6', uc: 0xf472b6 },
    { ad: 'Çivit', ana: '#3730a3', acik: '#a5b4fc', koyu: '#1e1b4b', nokta: '#818cf8', uc: 0x818cf8 },
    { ad: 'Buz', ana: '#0369a1', acik: '#bae6fd', koyu: '#082f49', nokta: '#7dd3fc', uc: 0x7dd3fc }
  ];

  var KAYNAK_ICON = ['i-cevher', 'i-buz', 'i-yakit', 'i-plazma', 'i-kristal'];
  var BINA_ICON = ['i-cevher', 'i-buz', 'i-yakit', 'i-plazma', 'i-kristal', 'i-depo', 'i-kisla', 'i-kale'];
  var ASKER_RENK = ['#38bdf8', '#34d399', '#60a5fa', '#fb923c', '#fde047', '#f472b6'];
  var SAYFALAR = ['gezegen', 'galaksi', 'ordu', 'pazar', 'siralama', 'ag', 'sohbet'];

  // ============================================================ YARDIMCILAR
  function $(id) { return document.getElementById(id); }

  function vt(ad) {
    if (typeof VT === 'undefined' || !VT || typeof VT[ad] !== 'function') return null;
    var args = Array.prototype.slice.call(arguments, 1);
    try { return VT[ad].apply(VT, args); } catch (e) { return null; }
  }

  function say(n) {
    n = Math.floor(Number(n) || 0);
    var neg = n < 0;
    var s = String(Math.abs(n));
    var o = '';
    while (s.length > 3) { o = '.' + s.slice(-3) + o; s = s.slice(0, -3); }
    return (neg ? '-' : '') + s + o;
  }

  function kacis(s) {
    return String(s === null || s === undefined ? '' : s)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }

  function svg(id, sinif) {
    return '<svg' + (sinif ? ' class="' + sinif + '"' : '') + '><use href="#' + id + '"/></svg>';
  }

  function palet(i) {
    i = Math.floor(Number(i) || 0);
    return PALET[((i % 8) + 8) % 8];
  }

  function saat(ts) {
    var d = new Date(Number(ts) || 0);
    function iki(x) { return (x < 10 ? '0' : '') + x; }
    return iki(d.getHours()) + ':' + iki(d.getMinutes());
  }

  function us(ms) { return (Number(ms) / 1000); } // kullanılmıyor, tutarlılık için

  function sure(ms) {
    ms = Math.max(0, Number(ms) || 0);
    var s = Math.floor(ms / 1000);
    var dk = Math.floor(s / 60);
    var sa = Math.floor(dk / 60);
    var g = Math.floor(sa / 24);
    if (g > 0) return g + 'g ' + (sa % 24) + 's';
    if (sa > 0) return sa + 's ' + (dk % 60) + 'dk';
    if (dk > 0) return dk + 'dk ' + (s % 60) + 'sn';
    return s + 'sn';
  }

  function mulberry32(a) {
    return function () {
      a |= 0; a = (a + 0x6D2B79F5) | 0;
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
    toastZaman = setTimeout(function () { t.className = 'toast ' + (seviye || ''); }, 2800);
    if (seviye === 'iyi' || seviye === 'uyari' || seviye === 'hata') vt('titret');
  }

  function girdiDeger(id) {
    var e = $(id);
    return e ? String(e.value || '').trim() : '';
  }

  // ---------------------------------------------------------------- oyuncular
  function ben() {
    if (!D || !D.oyuncular) return null;
    for (var i = 0; i < D.oyuncular.length; i++) if (D.oyuncular[i].ben) return D.oyuncular[i];
    return null;
  }

  function oyuncu(id) {
    if (!D || !D.oyuncular) return null;
    for (var i = 0; i < D.oyuncular.length; i++) if (D.oyuncular[i].id === id) return D.oyuncular[i];
    return null;
  }

  function oyuncuAd(id) {
    if (!id) return 'sahipsiz';
    var o = oyuncu(id);
    return o ? o.ad : String(id).slice(0, 6);
  }

  function yildiz(i) {
    if (!D || !D.yildizlar) return null;
    for (var k = 0; k < D.yildizlar.length; k++) if (D.yildizlar[k].i === i) return D.yildizlar[k];
    return null;
  }

  function orduBul(id) {
    if (!D || !D.ordular) return null;
    for (var k = 0; k < D.ordular.length; k++) if (D.ordular[k].id === id) return D.ordular[k];
    return null;
  }

  function askerAd(i) { return (SAB && SAB.askerAd && SAB.askerAd[i]) || ('Asker ' + i); }
  function kaynakAd(i) { return (SAB && SAB.kaynakAd && SAB.kaynakAd[i]) || ('Kaynak ' + i); }
  function turAd(i) { return (SAB && SAB.turAd && SAB.turAd[i]) || 'Yıldız'; }
  function turRenk(i) { return (SAB && SAB.turRenk && SAB.turRenk[i]) || '#fff'; }
  function turBonus(i) { return (SAB && SAB.turBonus && SAB.turBonus[i]) || ''; }

  function mesafe(x1, y1, z1, x2, y2, z2) {
    var dx = x1 - x2, dy = y1 - y2, dz = z1 - z2;
    return Math.sqrt(dx * dx + dy * dy + dz * dz);
  }

  function carpan(sv) { return 1 + 0.12 * (Math.max(1, Math.min(10, sv)) - 1); }

  /** Java Asker.orduHizi + Galaksi.yolSuresiMs ile birebir aynı hesap. */
  function yolSuresi(adet, hizBonus, mesafeBirim) {
    var h = 0, t = 0;
    for (var i = 0; i < 6; i++) {
      var n = Number(adet[i]) || 0;
      if (n <= 0) continue;
      var hi = (SAB.askerHiz[i] || 50) * (i === 4 ? 1.35 : 1);
      h += hi * n; t += n;
    }
    var hiz = (t > 0 ? h / t : (SAB.askerHiz[0] || 50)) * (1 + (hizBonus || 0));
    var gun = mesafeBirim / Math.max(1, hiz) * 0.75;
    return Math.max(4000, Math.round(gun * SAB.gunMs));
  }

  function geriSayimlar() {
    var el = document.querySelectorAll('[data-ts]');
    for (var i = 0; i < el.length; i++) {
      var ts = Number(el[i].getAttribute('data-ts')) || 0;
      var d = ts - Date.now();
      if (d > 0) el[i].textContent = (el[i].getAttribute('data-onek') || '') + sure(d);
      else el[i].textContent = el[i].getAttribute('data-bitti') || 'bitti';
    }
  }

  function saatEtiketi(ts, bitti) {
    return '<span class="saat" data-ts="' + ts + '" data-bitti="' + kacis(bitti || 'bitti') + '">' + sure(ts - Date.now()) + '</span>';
  }
  // ============================================================ 3B SAHNE
  var S3 = (function () {
    var hazir = false, renderer = null, canvas = null, sahne = null, kamera = null, mod = '';
    var w = 1, h = 1;
    var dokuParlak = null, dokuHalka = null;
    var yildizNesne = {}, evNesne = {}, filoNesne = {}, secimHalka = null;
    var kam = { th: 0.75, ph: 0.98, r: 175, thH: 0.75, phH: 0.98, rH: 175 };
    var gezegen = null, ay = null, gezYildizlar = null;
    var askerModeller = [], askerAktif = 0, podyum = null;
    var parmak = {}, bas = null, pinchSon = 0, sonKare = 0;

    function varMi() { return hazir; }

    // ---------------- dokular
    function parlakDoku() {
      var c = document.createElement('canvas');
      c.width = c.height = 128;
      var x = c.getContext('2d');
      if (!x) return null;
      var g = x.createRadialGradient(64, 64, 0, 64, 64, 64);
      g.addColorStop(0, 'rgba(255,255,255,1)');
      g.addColorStop(0.22, 'rgba(255,255,255,.62)');
      g.addColorStop(0.55, 'rgba(255,255,255,.16)');
      g.addColorStop(1, 'rgba(255,255,255,0)');
      x.fillStyle = g;
      x.fillRect(0, 0, 128, 128);
      return new THREE.CanvasTexture(c);
    }

    function halkaDoku() {
      var c = document.createElement('canvas');
      c.width = c.height = 128;
      var x = c.getContext('2d');
      if (!x) return null;
      x.strokeStyle = 'rgba(255,255,255,.95)';
      x.lineWidth = 5;
      x.beginPath();
      x.arc(64, 64, 52, 0, Math.PI * 2);
      x.stroke();
      x.strokeStyle = 'rgba(255,255,255,.35)';
      x.lineWidth = 12;
      x.beginPath();
      x.arc(64, 64, 52, 0, Math.PI * 2);
      x.stroke();
      return new THREE.CanvasTexture(c);
    }

    function spriteKopya(doku, renk, olcek) {
      var m = new THREE.SpriteMaterial({
        map: doku || null, color: renk, transparent: true,
        blending: THREE.AdditiveBlending, depthWrite: false
      });
      var s = new THREE.Sprite(m);
      s.scale.set(olcek, olcek, 1);
      return s;
    }

    function yildizAlani(n, r) {
      var pos = new Float32Array(n * 3);
      var rnd = mulberry32(4242);
      for (var i = 0; i < n; i++) {
        var u = rnd() * 2 - 1;
        var phi = rnd() * Math.PI * 2;
        var s = Math.sqrt(Math.max(0, 1 - u * u));
        var d = r * (0.75 + rnd() * 0.5);
        pos[i * 3] = d * s * Math.cos(phi);
        pos[i * 3 + 1] = d * u;
        pos[i * 3 + 2] = d * s * Math.sin(phi);
      }
      var g = new THREE.BufferGeometry();
      g.setAttribute('position', new THREE.BufferAttribute(pos, 3));
      var m = new THREE.PointsMaterial({
        size: 1.7, color: 0xffffff, transparent: true, opacity: 0.8,
        sizeAttenuation: true, depthWrite: false
      });
      return new THREE.Points(g, m);
    }

    function galaksiTozu() {
      var N = 2400;
      var pos = new Float32Array(N * 3);
      var renk = new Float32Array(N * 3);
      var rnd = mulberry32(987654);
      for (var i = 0; i < N; i++) {
        var kol = Math.floor(rnd() * 3);
        var t = rnd();
        var aci = kol * (2 * Math.PI / 3) + t * 5.4 + (rnd() - 0.5) * 0.55;
        var rad = 6 + t * 108 + (rnd() - 0.5) * 14;
        pos[i * 3] = Math.cos(aci) * rad;
        pos[i * 3 + 1] = (rnd() - 0.5) * 9;
        pos[i * 3 + 2] = Math.sin(aci) * rad;
        var c = new THREE.Color().setHSL(0.55 + rnd() * 0.16, 0.7, 0.32 + rnd() * 0.28);
        renk[i * 3] = c.r; renk[i * 3 + 1] = c.g; renk[i * 3 + 2] = c.b;
      }
      var g = new THREE.BufferGeometry();
      g.setAttribute('position', new THREE.BufferAttribute(pos, 3));
      g.setAttribute('color', new THREE.BufferAttribute(renk, 3));
      var m = new THREE.PointsMaterial({
        size: 1.5, vertexColors: true, transparent: true, opacity: 0.55,
        depthWrite: false, blending: THREE.AdditiveBlending, sizeAttenuation: true
      });
      return new THREE.Points(g, m);
    }

    function renkSayi(hex) { return new THREE.Color(hex || '#ffffff'); }

    // ---------------- GALAKSİ
    function galaksiKur() {
      sahne = new THREE.Scene();
      kamera = new THREE.PerspectiveCamera(55, w / Math.max(1, h), 0.1, 5000);
      kam.th = 0.75; kam.ph = 0.98; kam.r = 175;
      kam.thH = kam.th; kam.phH = kam.ph; kam.rH = kam.r;
      yildizNesne = {}; evNesne = {}; filoNesne = {};

      sahne.add(yildizAlani(1200, 900));
      sahne.add(galaksiTozu());

      // galaktik merkez
      var mk = new THREE.Mesh(new THREE.SphereGeometry(3.2, 24, 18),
        new THREE.MeshBasicMaterial({ color: 0xffe08a }));
      sahne.add(mk);
      var mg = spriteKopya(dokuParlak, 0xffc94d, 44);
      sahne.add(mg);
      var mr = spriteKopya(dokuHalka, 0xfbbf24, 26);
      sahne.add(mr);
      merkezNesne = { mesh: mk, glow: mg, ring: mr };

      // yıldızlar
      var grup = new THREE.Group();
      var yl = (D && D.yildizlar) || [];
      for (var i = 0; i < yl.length; i++) {
        var y = yl[i];
        var c = new THREE.Color(turRenk(y.tur));
        var rad = [0.95, 1.25, 2.0, 0.85, 0.65, 1.55][y.tur] || 1;
        var mesh = new THREE.Mesh(new THREE.SphereGeometry(rad, 14, 10),
          new THREE.MeshBasicMaterial({ color: c }));
        mesh.position.set(y.x, y.y, y.z);
        grup.add(mesh);
        var glow = spriteKopya(dokuParlak, c, 6.5 + rad * 3.2);
        glow.position.set(y.x, y.y, y.z);
        grup.add(glow);
        var halka = spriteKopya(dokuHalka, 0xffffff, 5.2 + rad);
        halka.position.set(y.x, y.y, y.z);
        halka.visible = false;
        grup.add(halka);
        yildizNesne[y.i] = { mesh: mesh, glow: glow, halka: halka };
      }
      sahne.add(grup);

      // oyuncu ev gezegenleri
      var oy = (D && D.oyuncular) || [];
      for (var k = 0; k < oy.length; k++) {
        var o = oy[k];
        var p = palet(o.renk);
        var pm = new THREE.Mesh(new THREE.SphereGeometry(1.3, 16, 12),
          new THREE.MeshBasicMaterial({ color: renkSayi(p.nokta) }));
        pm.position.set(o.x, o.y, o.z);
        sahne.add(pm);
        var ph = spriteKopya(dokuHalka, renkSayi(p.acik), 7.5);
        ph.position.set(o.x, o.y, o.z);
        sahne.add(ph);
        evNesne[o.id] = { mesh: pm, halka: ph };
      }

      secimHalka = spriteKopya(dokuHalka, 0xfde68a, 11);
      secimHalka.visible = false;
      sahne.add(secimHalka);

      galaksiGuncelle();
    }

    var merkezNesne = null;

    function galaksiGuncelle() {
      if (!sahne || mod !== 'galaksi') return;
      var yl = (D && D.yildizlar) || [];
      for (var i = 0; i < yl.length; i++) {
        var y = yl[i];
        var n = yildizNesne[y.i];
        if (!n) continue;
        if (y.sahip) {
          var o = oyuncu(y.sahip);
          n.halka.visible = true;
          n.halka.material.color.set(renkSayi(palet(o ? o.renk : 0).nokta));
        } else {
          n.halka.visible = false;
        }
      }
      if (merkezNesne) {
        if (D.merkez && D.merkez.sahip) {
          var mo = oyuncu(D.merkez.sahip);
          merkezNesne.ring.material.color.set(renkSayi(palet(mo ? mo.renk : 0).nokta));
        } else {
          merkezNesne.ring.material.color.set(0xfbbf24);
        }
      }
      // seçim halkası
      if (secili.tur === 'yildiz') {
        var sy = yildiz(secili.i);
        if (sy) { secimHalka.position.set(sy.x, sy.y, sy.z); secimHalka.visible = true; }
        else secimHalka.visible = false;
      } else if (secili.tur === 'merkez') {
        secimHalka.position.set(0, 0, 0); secimHalka.visible = true;
      } else if (secili.tur === 'gezegen') {
        var so = oyuncu(secili.i);
        if (so) { secimHalka.position.set(so.x, so.y, so.z); secimHalka.visible = true; }
        else secimHalka.visible = false;
      } else {
        secimHalka.visible = false;
      }
    }

    function hedefNokta(o) {
      if (o.gorev === 'merkez') return [0, 0, 0];
      if (o.gorev === 'yildiz') { var y = yildiz(o.yildiz); return y ? [y.x, y.y, y.z] : null; }
      if (o.gorev === 'gezegen') { var h = oyuncu(o.hedef); return h ? [h.x, h.y, h.z] : null; }
      return null;
    }

    function filoGuncelle() {
      if (!sahne || mod !== 'galaksi') return;
      var simdi = Date.now();
      var ordular = (D && D.ordular) || [];
      var gorulen = {};
      for (var k = 0; k < ordular.length; k++) {
        var o = ordular[k];
        if (o.durum !== 'yolda' && o.durum !== 'donuyor') continue;
        var hedef = hedefNokta(o);
        var sa = oyuncu(o.sahip);
        if (!hedef || !sa) continue;
        var ev = [sa.x, sa.y, sa.z];
        var t = (simdi - o.kalkisTs) / Math.max(1, o.varisTs - o.kalkisTs);
        t = Math.max(0, Math.min(1, t));
        var a = (o.durum === 'donuyor') ? hedef : ev;
        var b = (o.durum === 'donuyor') ? ev : hedef;
        var x = a[0] + (b[0] - a[0]) * t;
        var y = a[1] + (b[1] - a[1]) * t;
        var z = a[2] + (b[2] - a[2]) * t;
        var sp = filoNesne[o.id];
        if (!sp) {
          sp = spriteKopya(dokuParlak, renkSayi(palet(sa.renk).acik), 5.2);
          sahne.add(sp);
          filoNesne[o.id] = sp;
        }
        sp.position.set(x, y, z);
        gorulen[o.id] = true;
      }
      for (var id in filoNesne) {
        if (!gorulen[id]) {
          sahne.remove(filoNesne[id]);
          delete filoNesne[id];
        }
      }
    }

    // ---------------- GEZEGEN
    function gezegenDokusu(pal, id) {
      var c = document.createElement('canvas');
      c.width = 512; c.height = 256;
      var x = c.getContext('2d');
      if (!x) return null;
      var tohum = 0;
      for (var i = 0; i < id.length; i++) tohum = (tohum * 31 + id.charCodeAt(i)) | 0;
      var rnd = mulberry32(tohum);
      x.fillStyle = pal.ana;
      x.fillRect(0, 0, 512, 256);
      // bantlar
      for (var b = 0; b < 16; b++) {
        var y = rnd() * 256;
        var hh = 6 + rnd() * 26;
        x.globalAlpha = 0.12 + rnd() * 0.25;
        x.fillStyle = rnd() < 0.5 ? pal.acik : pal.koyu;
        x.fillRect(0, y, 512, hh);
      }
      // lekeler (kıtalar)
      for (var k = 0; k < 26; k++) {
        var cx = rnd() * 512, cy = 30 + rnd() * 196, rr = 12 + rnd() * 46;
        var g = x.createRadialGradient(cx, cy, 0, cx, cy, rr);
        x.globalAlpha = 0.2 + rnd() * 0.35;
        g.addColorStop(0, rnd() < 0.45 ? pal.acik : pal.koyu);
        g.addColorStop(1, 'rgba(0,0,0,0)');
        x.fillStyle = g;
        x.beginPath(); x.arc(cx, cy, rr, 0, Math.PI * 2); x.fill();
      }
      // kutuplar
      x.globalAlpha = 0.5;
      var gp = x.createLinearGradient(0, 0, 0, 42);
      gp.addColorStop(0, '#ffffff'); gp.addColorStop(1, 'rgba(255,255,255,0)');
      x.fillStyle = gp; x.fillRect(0, 0, 512, 42);
      var gp2 = x.createLinearGradient(0, 256, 0, 214);
      gp2.addColorStop(0, '#ffffff'); gp2.addColorStop(1, 'rgba(255,255,255,0)');
      x.fillStyle = gp2; x.fillRect(0, 214, 512, 42);
      x.globalAlpha = 1;
      return new THREE.CanvasTexture(c);
    }

    function gezegenKur() {
      sahne = new THREE.Scene();
      kamera = new THREE.PerspectiveCamera(42, w / Math.max(1, h), 0.1, 3000);
      kamera.position.set(0, 0.7, 7.4);
      kamera.lookAt(0, 0, 0);
      sahne.add(new THREE.AmbientLight(0x93a7d6, 0.85));
      var dl = new THREE.DirectionalLight(0xffffff, 1.15);
      dl.position.set(5, 3.5, 6);
      sahne.add(dl);
      sahne.add(yildizAlani(700, 600));

      var b = ben() || { renk: 0, id: 'x' };
      var p = palet(b.renk);
      var doku = gezegenDokusu(p, b.id || 'x');
      gezegen = new THREE.Mesh(new THREE.SphereGeometry(2, 48, 32),
        new THREE.MeshStandardMaterial({ map: doku, roughness: 0.86, metalness: 0.06 }));
      sahne.add(gezegen);

      var atm = new THREE.Mesh(new THREE.SphereGeometry(2.14, 32, 24),
        new THREE.MeshBasicMaterial({ color: renkSayi(p.acik), transparent: true, opacity: 0.12, side: THREE.BackSide }));
      sahne.add(atm);

      var halka = new THREE.Mesh(new THREE.RingGeometry(2.9, 4.4, 64),
        new THREE.MeshBasicMaterial({ color: 0xd9a641, transparent: true, opacity: 0.42, side: THREE.DoubleSide }));
      halka.rotation.x = -Math.PI / 2 + 0.36;
      halka.rotation.z = 0.2;
      sahne.add(halka);

      ay = new THREE.Mesh(new THREE.SphereGeometry(0.3, 18, 12),
        new THREE.MeshStandardMaterial({ color: 0xcbd5e1, roughness: 1 }));
      sahne.add(ay);
    }

    // ---------------- ASKER MODELLERİ
    function sm(renk, opt) {
      return new THREE.MeshStandardMaterial({
        color: renk, roughness: (opt && opt.p) || 0.5, metalness: (opt && opt.m) || 0.45,
        emissive: (opt && opt.e) || 0x000000, emissiveIntensity: (opt && opt.ei) || 0
      });
    }
    function kutu(wd, hh, dd, mat) { return new THREE.Mesh(new THREE.BoxGeometry(wd, hh, dd), mat); }
    function kure(r, mat, s1, s2) { return new THREE.Mesh(new THREE.SphereGeometry(r, s1 || 16, s2 || 12), mat); }
    function sil(r1, r2, hh, mat) { return new THREE.Mesh(new THREE.CylinderGeometry(r1, r2, hh, 16), mat); }
    function koni(r, hh, mat) { return new THREE.Mesh(new THREE.ConeGeometry(r, hh, 16), mat); }
    function konum(m, x, y, z) { m.position.set(x, y, z); return m; }
    function acisal(m, rx, ry, rz) { m.rotation.set(rx || 0, ry || 0, rz || 0); return m; }

    function modelLejyon() {
      var g = new THREE.Group();
      var ana = sm(0x38bdf8), koyu = sm(0x0e7490), altin = sm(0xfbbf24);
      g.add(konum(kutu(0.24, 0.6, 0.26, koyu), -0.17, 0.30, 0));
      g.add(konum(kutu(0.24, 0.6, 0.26, koyu), 0.17, 0.30, 0));
      g.add(konum(kutu(0.62, 0.72, 0.36, ana), 0, 0.98, 0));
      g.add(konum(kutu(0.66, 0.1, 0.4, altin), 0, 0.66, 0));
      g.add(konum(kure(0.17, koyu), -0.42, 1.26, 0));
      g.add(konum(kure(0.17, koyu), 0.42, 1.26, 0));
      g.add(konum(kure(0.21, ana), 0, 1.55, 0));
      g.add(konum(koni(0.24, 0.34, altin), 0, 1.85, 0));
      g.add(konum(kutu(0.16, 0.5, 0.2, koyu), -0.44, 1.0, 0));
      g.add(konum(kutu(0.16, 0.5, 0.2, koyu), 0.44, 1.0, 0));
      var kalkan = sil(0.44, 0.44, 0.07, altin);
      konum(kalkan, -0.58, 1.0, 0.3); acisal(kalkan, Math.PI / 2, 0, 0);
      g.add(kalkan);
      g.add(konum(kure(0.1, koyu), -0.58, 1.0, 0.36));
      var mizrak = sil(0.025, 0.025, 1.9, altin);
      g.add(konum(mizrak, 0.55, 1.1, 0));
      g.add(konum(koni(0.07, 0.3, altin), 0.55, 2.2, 0));
      return g;
    }

    function modelNisanci() {
      var g = new THREE.Group();
      var ana = sm(0x34d399), koyu = sm(0x065f46), koyu2 = sm(0x1f2937);
      g.add(konum(kutu(0.2, 0.62, 0.22, koyu), -0.14, 0.31, 0));
      g.add(konum(kutu(0.2, 0.62, 0.22, koyu), 0.14, 0.31, 0));
      g.add(konum(kutu(0.46, 0.66, 0.28, ana), 0, 0.95, 0));
      g.add(konum(kure(0.18, ana), 0, 1.46, 0));
      g.add(konum(koni(0.25, 0.42, koyu), 0, 1.56, -0.04));
      g.add(konum(kutu(0.13, 0.44, 0.16, koyu), -0.33, 0.98, 0));
      g.add(konum(kutu(0.13, 0.44, 0.16, koyu), 0.33, 0.98, 0));
      var tufek = kutu(0.07, 0.09, 1.25, koyu2);
      g.add(konum(tufek, 0.24, 1.02, 0.42));
      g.add(konum(kure(0.055, sm(0x34d399, { e: 0x34d399, ei: 0.8 })), 0.24, 1.11, 0.5));
      var dip = kutu(0.06, 0.28, 0.06, koyu2);
      g.add(konum(dip, 0.24, 1.16, 0.16));
      return g;
    }

    function modelMuhafiz() {
      var g = new THREE.Group();
      var ana = sm(0x60a5fa), koyu = sm(0x1e3a8a), celik = sm(0xdcdfe8, { m: 0.7, p: 0.35 });
      g.add(konum(kutu(0.3, 0.62, 0.32, koyu), -0.2, 0.31, 0));
      g.add(konum(kutu(0.3, 0.62, 0.32, koyu), 0.2, 0.31, 0));
      g.add(konum(kutu(0.8, 0.78, 0.46, ana), 0, 1.0, 0));
      g.add(konum(kutu(0.84, 0.12, 0.5, celik), 0, 0.62, 0));
      g.add(konum(kure(0.24, koyu), -0.52, 1.34, 0));
      g.add(konum(kure(0.24, koyu), 0.52, 1.34, 0));
      g.add(konum(kure(0.23, ana), 0, 1.62, 0));
      g.add(konum(kutu(0.42, 0.12, 0.34, celik), 0, 1.78, 0));
      g.add(konum(kutu(0.18, 0.52, 0.24, koyu), -0.54, 1.0, 0));
      g.add(konum(kutu(0.18, 0.52, 0.24, koyu), 0.54, 1.0, 0));
      var kalkan = kutu(1.0, 1.3, 0.09, celik);
      g.add(konum(kalkan, 0.18, 1.05, 0.42));
      g.add(konum(kutu(0.5, 0.3, 0.05, ana), 0.18, 1.35, 0.48));
      return g;
    }

    function modelYikici() {
      var g = new THREE.Group();
      var ana = sm(0xfb923c), koyu = sm(0x7c2d12), celik = sm(0x94a3b8, { m: 0.7 });
      g.add(konum(kutu(1.0, 0.75, 0.62, ana), 0, 1.35, 0));
      g.add(konum(kutu(0.5, 0.3, 0.12, celik), 0, 1.42, 0.34));
      g.add(konum(kutu(0.36, 0.26, 0.32, koyu), 0, 1.86, 0));
      g.add(konum(kure(0.075, new THREE.MeshBasicMaterial({ color: 0xfde047 })), 0, 1.87, 0.19));
      g.add(konum(kutu(0.28, 0.72, 0.34, koyu), -0.34, 0.46, 0));
      g.add(konum(kutu(0.28, 0.72, 0.34, koyu), 0.34, 0.46, 0));
      g.add(konum(kutu(0.42, 0.18, 0.52, koyu), -0.34, 0.09, 0.05));
      g.add(konum(kutu(0.42, 0.18, 0.52, koyu), 0.34, 0.09, 0.05));
      var kl = sil(0.13, 0.13, 0.85, koyu); konum(kl, -0.62, 1.35, 0.36); acisal(kl, Math.PI / 2, 0, 0); g.add(kl);
      var kr = sil(0.13, 0.13, 0.85, koyu); konum(kr, 0.62, 1.35, 0.36); acisal(kr, Math.PI / 2, 0, 0); g.add(kr);
      var ul = sil(0.17, 0.17, 0.16, celik); konum(ul, -0.62, 1.35, 0.8); acisal(ul, Math.PI / 2, 0, 0); g.add(ul);
      var ur = sil(0.17, 0.17, 0.16, celik); konum(ur, 0.62, 1.35, 0.8); acisal(ur, Math.PI / 2, 0, 0); g.add(ur);
      return g;
    }

    function modelAkinci() {
      var g = new THREE.Group();
      var ana = sm(0xfde047), koyu = sm(0x713f12), celik = sm(0x94a3b8, { m: 0.7 });
      g.add(konum(kutu(0.5, 0.22, 1.75, ana), 0, 0.82, 0));
      var burun = koni(0.25, 0.55, ana); konum(burun, 0, 0.82, 1.12); acisal(burun, Math.PI / 2, 0, 0); g.add(burun);
      var yl = sil(0.16, 0.16, 1.05, koyu); konum(yl, -0.42, 0.82, -0.05); acisal(yl, Math.PI / 2, 0, 0); g.add(yl);
      var yr = sil(0.16, 0.16, 1.05, koyu); konum(yr, 0.42, 0.82, -0.05); acisal(yr, Math.PI / 2, 0, 0); g.add(yr);
      g.add(konum(kutu(0.34, 0.12, 0.7, celik), 0, 1.0, -0.1));
      var govde = kutu(0.4, 0.5, 0.32, koyu); konum(govde, 0, 1.24, -0.12); acisal(govde, -0.25, 0, 0); g.add(govde);
      g.add(konum(kure(0.18, ana), 0, 1.58, -0.02));
      g.add(konum(kure(0.11, new THREE.MeshBasicMaterial({ color: 0x7dd3fc })), 0, 0.82, -0.92));
      g.add(konum(kure(0.07, new THREE.MeshBasicMaterial({ color: 0x7dd3fc })), -0.42, 0.82, -0.6));
      g.add(konum(kure(0.07, new THREE.MeshBasicMaterial({ color: 0x7dd3fc })), 0.42, 0.82, -0.6));
      return g;
    }

    function modelKomando() {
      var g = new THREE.Group();
      var ana = sm(0xf472b6), koyu = sm(0x831843), siyah = sm(0x111827), altin = sm(0xfbbf24);
      g.add(konum(kutu(0.22, 0.62, 0.24, koyu), -0.16, 0.31, 0));
      g.add(konum(kutu(0.22, 0.62, 0.24, koyu), 0.16, 0.31, 0));
      g.add(konum(kutu(0.56, 0.7, 0.32, siyah), 0, 0.98, 0));
      g.add(konum(kutu(0.6, 0.4, 0.36, ana), 0, 1.08, 0));
      g.add(konum(kure(0.2, siyah), 0, 1.52, 0));
      g.add(konum(kutu(0.28, 0.08, 0.12, new THREE.MeshBasicMaterial({ color: 0x7dd3fc })), 0, 1.54, 0.16));
      g.add(konum(kure(0.16, ana), -0.4, 1.3, 0));
      g.add(konum(kure(0.16, ana), 0.4, 1.3, 0));
      var pelerin = kutu(0.72, 1.1, 0.05, koyu);
      konum(pelerin, 0, 1.02, -0.26); acisal(pelerin, 0.15, 0, 0); g.add(pelerin);
      var kolL = kutu(0.14, 0.46, 0.18, siyah); konum(kolL, -0.42, 1.02, 0.04); acisal(kolL, 0, 0, 0.25); g.add(kolL);
      var kolR = kutu(0.14, 0.46, 0.18, siyah); konum(kolR, 0.42, 1.02, 0.04); acisal(kolR, 0, 0, -0.25); g.add(kolR);
      var bicL = kutu(0.05, 0.85, 0.12, altin); konum(bicL, -0.55, 1.25, 0.2); acisal(bicL, 0, 0, 0.5); g.add(bicL);
      var bicR = kutu(0.05, 0.85, 0.12, altin); konum(bicR, 0.55, 1.25, 0.2); acisal(bicR, 0, 0, -0.5); g.add(bicR);
      return g;
    }

    function askerKur() {
      sahne = new THREE.Scene();
      kamera = new THREE.PerspectiveCamera(40, w / Math.max(1, h), 0.1, 600);
      kamera.position.set(0, 1.55, 6.6);
      kamera.lookAt(0, 1.05, 0);
      sahne.add(new THREE.AmbientLight(0x9db0d6, 0.9));
      var dl = new THREE.DirectionalLight(0xffffff, 1.25);
      dl.position.set(4, 6, 5);
      sahne.add(dl);
      var p1 = new THREE.PointLight(0x38bdf8, 0.7, 40);
      p1.position.set(-4, 2.5, -3);
      sahne.add(p1);
      sahne.add(yildizAlani(500, 500));

      podyum = new THREE.Mesh(new THREE.CylinderGeometry(1.6, 1.75, 0.18, 48),
        new THREE.MeshStandardMaterial({ color: 0x1e293b, roughness: 0.7, metalness: 0.45 }));
      podyum.position.y = -0.09;
      sahne.add(podyum);
      var halka = new THREE.Mesh(new THREE.TorusGeometry(1.62, 0.035, 10, 60),
        new THREE.MeshBasicMaterial({ color: 0xfbbf24 }));
      halka.rotation.x = Math.PI / 2;
      halka.position.y = 0.02;
      sahne.add(halka);

      askerModeller = [modelLejyon(), modelNisanci(), modelMuhafiz(), modelYikici(), modelAkinci(), modelKomando()];
      for (var i = 0; i < askerModeller.length; i++) {
        askerModeller[i].visible = (i === askerAktif);
        sahne.add(askerModeller[i]);
      }
    }

    function askerSec(i) {
      askerAktif = i;
      for (var k = 0; k < askerModeller.length; k++) askerModeller[k].visible = (k === i);
    }

    // ---------------- YAŞAM DÖNGÜSÜ
    function kur() {
      if (typeof THREE === 'undefined') return false;
      canvas = $('gl');
      if (!canvas) return false;
      try {
        renderer = new THREE.WebGLRenderer({ canvas: canvas, antialias: true });
        renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
        renderer.setClearColor(0x02030a, 1);
        hazir = true;
      } catch (e) {
        renderer = null;
        hazir = false;
        return false;
      }
      dokuParlak = parlakDoku();
      dokuHalka = halkaDoku();
      olaylariBagla();
      boyut();
      modSec('galaksi');
      istek(0);
      return true;
    }

    function boyut() {
      if (!hazir) return;
      var s = $('sahne');
      if (!s) return;
      var r = s.getBoundingClientRect ? s.getBoundingClientRect() : { width: 360, height: 260 };
      w = Math.max(1, Math.round(r.width));
      h = Math.max(1, Math.round(r.height));
      renderer.setSize(w, h, false);
      if (kamera) {
        kamera.aspect = w / h;
        kamera.updateProjectionMatrix();
      }
    }

    function modSec(m) {
      if (!hazir) return;
      if (m === mod) return;
      mod = m;
      if (m === 'galaksi') galaksiKur();
      else if (m === 'gezegen') gezegenKur();
      else if (m === 'asker') askerKur();
      boyut();
    }

    function guncelle() {
      if (!hazir) return;
      if (mod === 'galaksi') { galaksiGuncelle(); }
    }

    function zoom(kat) {
      kam.rH = Math.max(45, Math.min(330, kam.rH * kat));
    }

    // ---------------- EKRAN / TIKLAMA
    function ekran(x, y, z) {
      if (!kamera) return null;
      var v = new THREE.Vector3(x, y, z);
      v.project(kamera);
      return { x: (v.x * 0.5 + 0.5) * w, y: (-v.y * 0.5 + 0.5) * h, z: v.z };
    }

    function tiklama(sx, sy) {
      if (mod !== 'galaksi' || !kamera || !D) return null;
      var en = null, enD = 1e9;
      var yl = D.yildizlar || [];
      for (var i = 0; i < yl.length; i++) {
        var y = yl[i];
        var p = ekran(y.x, y.y, y.z);
        if (!p || p.z > 1) continue;
        var d = Math.sqrt((p.x - sx) * (p.x - sx) + (p.y - sy) * (p.y - sy));
        if (d < 26 && d < enD) { en = { tur: 'yildiz', i: y.i }; enD = d; }
      }
      var pc = ekran(0, 0, 0);
      if (pc && pc.z < 1) {
        var dc = Math.sqrt((pc.x - sx) * (pc.x - sx) + (pc.y - sy) * (pc.y - sy));
        if (dc < 32 && dc < enD) { en = { tur: 'merkez', i: -1 }; enD = dc; }
      }
      var oy = D.oyuncular || [];
      for (var k = 0; k < oy.length; k++) {
        var o = oy[k];
        var po = ekran(o.x, o.y, o.z);
        if (!po || po.z > 1) continue;
        var dd = Math.sqrt((po.x - sx) * (po.x - sx) + (po.y - sy) * (po.y - sy));
        if (dd < 24 && dd < enD) { en = { tur: 'gezegen', i: o.id }; enD = dd; }
      }
      return en;
    }

    function sayac(o) { var n = 0; for (var k in o) n++; return n; }

    function olaylariBagla() {
      var c = canvas;
      c.addEventListener('pointerdown', function (e) {
        parmak[e.pointerId] = { x: e.clientX, y: e.clientY };
        try { c.setPointerCapture(e.pointerId); } catch (err) { }
        if (sayac(parmak) === 1) bas = { x: e.clientX, y: e.clientY, t: Date.now(), tasindi: false };
        pinchSon = 0;
      });
      c.addEventListener('pointermove', function (e) {
        var p = parmak[e.pointerId];
        if (!p) return;
        var dx = e.clientX - p.x, dy = e.clientY - p.y;
        p.x = e.clientX; p.y = e.clientY;
        var n = sayac(parmak);
        if (n >= 2) {
          var kim = Object.keys(parmak);
          var a = parmak[kim[0]], b = parmak[kim[1]];
          var d = Math.sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y));
          if (pinchSon > 0 && d > 0) {
            var oran = d / pinchSon;
            kam.rH = Math.max(45, Math.min(330, kam.rH / oran));
          }
          pinchSon = d;
          if (bas) bas.tasindi = true;
          return;
        }
        if (!bas) return;
        if (Math.abs(e.clientX - bas.x) + Math.abs(e.clientY - bas.y) > 6) bas.tasindi = true;
        if (bas.tasindi && mod === 'galaksi') {
          kam.thH -= dx * 0.006;
          kam.phH = Math.max(0.22, Math.min(1.45, kam.phH - dy * 0.005));
        }
      });
      var bitir = function (e) {
        delete parmak[e.pointerId];
        if (bas && !bas.tasindi && Date.now() - bas.t < 500 && sayac(parmak) === 0) {
          var r = c.getBoundingClientRect ? c.getBoundingClientRect() : { left: 0, top: 0 };
          var t = tiklama(e.clientX - r.left, e.clientY - r.top);
          bas = null;
          if (t) { secimYap(t); return; }
        }
        if (sayac(parmak) === 0) bas = null;
        pinchSon = 0;
      };
      c.addEventListener('pointerup', bitir);
      c.addEventListener('pointercancel', function (e) { delete parmak[e.pointerId]; bas = null; pinchSon = 0; });
      c.addEventListener('wheel', function (e) {
        if (e && typeof e.preventDefault === 'function') e.preventDefault();
        zoom((e.deltaY || 0) > 0 ? 1.15 : 0.87);
      }, { passive: false });
    }

    // ---------------- DÖNGÜ
    function etiketGuncelle() {
      var et = $('secili-etiket');
      if (!et) return;
      if (mod !== 'galaksi' || !kamera || !secili.tur) { et.classList.add('gizli'); return; }
      var p = null;
      if (secili.tur === 'yildiz') {
        var y = yildiz(secili.i);
        if (y) p = ekran(y.x, y.y, y.z);
      } else if (secili.tur === 'merkez') {
        p = ekran(0, 0, 0);
      } else if (secili.tur === 'gezegen') {
        var o = oyuncu(secili.i);
        if (o) p = ekran(o.x, o.y, o.z);
      }
      if (!p || p.z > 1) { et.classList.add('gizli'); return; }
      et.classList.remove('gizli');
      et.style.left = Math.round(p.x) + 'px';
      et.style.top = Math.round(p.y) + 'px';
    }

    function istek(t) {
      if (typeof requestAnimationFrame !== 'function') return;
      requestAnimationFrame(istek);
      var simdi = (typeof performance !== 'undefined' && performance.now) ? performance.now() : Date.now();
      var dt = Math.min(0.05, (simdi - sonKare) / 1000 || 0.016);
      sonKare = simdi;
      if (!hazir || !sahne || !kamera) return;

      if (mod === 'galaksi') {
        kam.th += (kam.thH - kam.th) * 0.12;
        kam.ph += (kam.phH - kam.ph) * 0.12;
        kam.r += (kam.rH - kam.r) * 0.12;
        var cx = kam.r * Math.sin(kam.ph) * Math.cos(kam.th);
        var cy = kam.r * Math.cos(kam.ph);
        var cz = kam.r * Math.sin(kam.ph) * Math.sin(kam.th);
        kamera.position.set(cx, cy, cz);
        kamera.lookAt(0, 0, 0);
        filoGuncelle();
        if (merkezNesne) {
          var s = 1 + Math.sin(simdi * 0.002) * 0.05;
          merkezNesne.glow.scale.set(44 * s, 44 * s, 1);
        }
      } else if (mod === 'gezegen') {
        if (gezegen) gezegen.rotation.y += dt * 0.16;
        if (ay) {
          var a = simdi * 0.00025;
          ay.position.set(Math.cos(a) * 4.1, Math.sin(a) * 0.55, Math.sin(a) * 3.3);
        }
      } else if (mod === 'asker') {
        var m = askerModeller[askerAktif];
        if (m) {
          m.rotation.y += dt * 0.55;
          m.position.y = Math.sin(simdi * 0.0022) * 0.05;
        }
      }
      etiketGuncelle();
      renderer.render(sahne, kamera);
    }

    return {
      kur: kur, boyut: boyut, modSec: modSec, guncelle: guncelle,
      zoom: zoom, askerSec: askerSec, varMi: varMi, tiklama: tiklama
    };
  })();
  // ============================================================ RENDER
  function ciz() {
    if (!D || !D.ben) return;
    if (D.sabitler) SAB = D.sabitler;
    var kurulu = !!D.ben.kurulu;
    if (document.body && document.body.classList) {
      document.body.classList.toggle('kurulum-modu', !kurulu);
    }
    if (!kurulu) { kurulumCiz(); return; }
    cizUst();
    cizSekme();
    if (S3 && S3.varMi()) S3.guncelle();
    geriSayimlar();
  }

  function cizSekme() {
    for (var i = 0; i < SAYFALAR.length; i++) {
      var el = $('sayfa-' + SAYFALAR[i]);
      if (el) el.classList.toggle('gizli', SAYFALAR[i] !== sekme);
      var nb = $('nav-' + SAYFALAR[i]);
      if (nb) nb.classList.toggle('aktif', SAYFALAR[i] === sekme);
    }
    var m = (sekme === 'gezegen') ? 'gezegen' : ((sekme === 'ordu') ? 'asker' : 'galaksi');
    if (S3 && S3.varMi()) S3.modSec(m);
    if (sekme === 'gezegen') cizGezegen();
    else if (sekme === 'galaksi') cizGalaksi();
    else if (sekme === 'ordu') cizOrdu();
    else if (sekme === 'pazar') cizPazar();
    else if (sekme === 'siralama') cizSiralama();
    else if (sekme === 'ag') cizAg();
    else if (sekme === 'sohbet') cizSohbet();
  }

  function kurulumCiz() {
    var k = $('k-renkler');
    if (k && !k.innerHTML) {
      var h = '';
      for (var i = 0; i < PALET.length; i++) {
        h += '<button class="renk-nokta' + (i === renkSecili ? ' secili' : '') + '" data-i="renk" data-r="' + i + '" style="background:' + PALET[i].nokta + '"></button>';
      }
      k.innerHTML = h;
    }
  }

  function ozetKutu(etiket, deger, sinif) {
    return '<div class="ozet-kutu"><div class="ozet-etiket">' + kacis(etiket) + '</div>' +
      '<div class="ozet-deger ' + (sinif || '') + '">' + deger + '</div></div>';
  }

  function cizUst() {
    var b = ben();
    if (!b) return;
    if ($('ust-gezegen')) $('ust-gezegen').textContent = b.ad;
    if ($('ust-galaksi')) $('ust-galaksi').textContent = D.ben.galaksi || '';
    var h = '';
    h += '<span class="kaynak-cip"><svg><use href="#i-kredi"/></svg><b class="kk">' + say(b.kredi) + '</b><span class="kr">+' + say(b.gelir) + '</span></span>';
    for (var i = 0; i < 5; i++) {
      var dolu = Number(b.kaynak[i]) >= Number(b.kap);
      h += '<span class="kaynak-cip' + (dolu ? ' dolu' : '') + '"><svg><use href="#' + KAYNAK_ICON[i] + '"/></svg>' +
        '<b class="kk">' + say(b.kaynak[i]) + '</b><span class="kr">+' + say(b.oran[i]) + '</span></span>';
    }
    var ek = $('ust-kaynaklar');
    if (ek) ek.innerHTML = h;
    var z = D.zaman || {};
    var zc = $('ust-zaman');
    if (zc) zc.innerHTML = '<b>Yıl ' + (z.yil || 1) + ' · Gün ' + (z.yilGun || 1) + '/' + ((SAB && SAB.yilGun) || 24) + '</b><br>toplam ' + (z.gun || 1) + '. gün';
  }

  // ---------------------------------------------------------------- GEZEGEN
  function cizGezegen() {
    var b = ben();
    if (!b) return;
    if ($('gz-ad')) $('gz-ad').textContent = b.ad;
    if ($('gz-rozet')) {
      if (b.merkez) $('gz-rozet').textContent = 'GALAKTİK HÜKÜMDAR';
      else if (b.paktlar && b.paktlar.length) $('gz-rozet').textContent = b.paktlar[0];
      else $('gz-rozet').textContent = 'Ana gezegen';
    }
    var h = ozetKutu('Askerî güç', say(b.guc), 'altin') + ozetKutu('Servet', say(b.servet), 'teal') +
      ozetKutu('Yıldız', say(b.yildizSayisi), 'mor') + ozetKutu('Kale', say(b.kale), 'yesil');
    var bn = b.bonus || {};
    var bs = [];
    if (bn.kaynak) bs.push('kaynak +%' + Math.round(bn.kaynak * 100));
    if (bn.kredi) bs.push('kredi +%' + Math.round(bn.kredi * 100));
    if (bn.saldiri) bs.push('saldırı +%' + Math.round(bn.saldiri * 100));
    if (bn.savunma) bs.push('savunma +%' + Math.round(bn.savunma * 100));
    if (bn.hiz) bs.push('hız +%' + Math.round(bn.hiz * 100));
    if (bn.maden) bs.push('maden +%' + Math.round(bn.maden * 100));
    if (bs.length) h += '<div class="ince-yazi">Yıldız bonusları: ' + bs.join(' · ') + '</div>';
    if (b.haracAlan) h += '<div class="ince-yazi" style="color:#fca5a5">Haraç: ' + kacis(oyuncuAd(b.haracAlan)) + ' — kalan ' + saatEtiketi(b.haracBitis, 'bitti') + '</div>';
    if ($('gz-ozet')) $('gz-ozet').innerHTML = h;

    // kaynaklar
    var kh = '';
    for (var k = 0; k < 5; k++) {
      var miktar = Number(b.kaynak[k]) || 0;
      var kap = Number(b.kap) || 1;
      var yuz = Math.min(100, Math.round(miktar * 100 / kap));
      var dolu = miktar >= kap;
      kh += '<div class="kaynak-kart' + (dolu ? ' dolu' : '') + '">' +
        '<div class="kaynak-ikon">' + svg(KAYNAK_ICON[k]) + '</div>' +
        '<div class="kaynak-ad">' + kacis(kaynakAd(k)) + '</div>' +
        '<div class="kaynak-miktar">' + say(miktar) + '</div>' +
        '<div class="kaynak-oran">+' + say(b.oran[k]) + '/dk</div>' +
        '<div class="kaynak-cubuk"><i style="width:' + yuz + '%"></i></div></div>';
    }
    if ($('gz-kaynaklar')) $('gz-kaynaklar').innerHTML = kh;

    // binalar
    var bh = '';
    var binaSay = (SAB && SAB.binaAd) ? SAB.binaAd.length : 8;
    for (var i = 0; i < binaSay; i++) {
      var sv = b.bina[i];
      var maxMi = sv >= SAB.maxSeviye;
      var km = Math.round(200 * Math.pow(sv, 1.4));
      var ai = SAB.binaAna[i];
      var yi = SAB.binaYan[i];
      var am = 120 * sv;
      var ym = 60 * sv;
      var yKredi = b.kredi >= km;
      var yAna = b.kaynak[ai] >= am;
      var yYan = b.kaynak[yi] >= ym;
      var hazir = !maxMi && yKredi && yAna && yYan;
      var alt;
      if (i < 5) alt = 'üretim <b>+' + say(b.oran[i]) + '/dk</b> ' + kacis(kaynakAd(i));
      else if (i === 5) alt = 'depo kapasitesi <b>' + say(b.kap) + '</b> · kaynak başına';
      else if (i === 6) alt = 'asker üretimi + seviye sınırı · <b>sv. ' + sv + '</b>';
      else alt = 'gezegen savunması <b>+' + say(b.kale) + '</b>';
      var fiyat = maxMi ? 'en üst seviye' :
        '<span class="' + (yKredi ? '' : 'yok') + '">' + say(km) + ' ₡</span> · ' +
        '<span class="' + (yAna ? '' : 'yok') + '">' + say(am) + ' ' + kacis(kaynakAd(ai)) + '</span> · ' +
        '<span class="' + (yYan ? '' : 'yok') + '">' + say(ym) + ' ' + kacis(kaynakAd(yi)) + '</span>';
      var btn = maxMi ? '<span class="rozet altin">MAX</span>' :
        '<button class="btn kucuk yuk-bt' + (hazir ? ' hazir' : '') + '" data-i="yukselt" data-b="' + i + '"' + (hazir ? '' : ' disabled') + '>Yükselt</button>';
      bh += '<div class="liste-kart">' +
        '<div class="bina-ikon b' + i + '">' + svg(BINA_ICON[i]) + '</div>' +
        '<div class="satir-govde"><div class="satir-ad">' + kacis(SAB.binaAd[i]) + ' <span class="rozet notr">Sv. ' + sv + '</span></div>' +
        '<div class="satir-alt">' + alt + '</div>' +
        '<div class="satir-fiyat">' + fiyat + '</div></div>' +
        '<div class="satir-sag">' + btn + '</div></div>';
    }
    if ($('gz-binalar')) $('gz-binalar').innerHTML = bh;
  }

  // ---------------------------------------------------------------- GALAKSİ
  function yildizSahipEtiketi(y) {
    if (y.sahip) {
      if (y.benim) return '<span class="rozet yesil">senin</span>';
      return '<span class="rozet mor">' + kacis(oyuncuAd(y.sahip)) + '</span>';
    }
    return '<span class="rozet notr">sahipsiz</span>';
  }

  function merkezKartHtml() {
    var m = D.merkez || {};
    var z = D.zaman || {};
    var ad = m.sahip ? (m.benim ? 'SEN' : oyuncuAd(m.sahip)) : 'sahipsiz';
    var h = '<div class="kart-satir"><span class="kart-baslik">★ Galaktik Merkez</span>' +
      '<span class="rozet altin">' + kacis(ad) + '</span></div>';
    h += '<div class="secili-bilgi">Muhafız gücü <b>' + say(m.savunma) + '</b> · ' + kacis((SAB.merkezBonus || []).join(' · ')) + '</div>';
    if (m.benim) h += '<div class="secili-bilgi" style="color:#fde68a">Hükümdarsın — bonuslar aktif.</div>';
    if (z.hucumAcik) {
      h += '<div class="secili-bilgi"><span class="rozet yesil">HÜCUM PENCERESİ AÇIK</span> kapanmasına ' +
        saatEtiketi(z.hucumSonraki, 'kapandı') + '</div>';
    } else {
      h += '<div class="secili-bilgi"><span class="rozet notr">Koruma</span> yıllık hücum penceresi açılmasına ' +
        saatEtiketi(z.hucumSonraki, 'açıldı') + '</div>';
    }
    h += '<div class="btn-sira" style="margin-top:6px">' +
      '<button class="btn kucuk" data-i="merkez-sec">Merkezi seç</button>' +
      '<button class="btn kucuk birincil" data-i="ordu-ac" data-gorev="merkez">Sefer düzenle</button></div>';
    return h;
  }

  function yildizKartHtml(y) {
    if (!y) return '';
    var b = ben();
    var s = '<div class="secili-baslik"><span class="yildiz-nokta" style="background:' + turRenk(y.tur) + ';color:' + turRenk(y.tur) + '"></span>' +
      '<span class="ad">' + kacis(y.ad) + '</span><span class="rozet notr">' + kacis(turAd(y.tur)) + '</span></div>';
    s += '<div class="secili-satir">' +
      '<span class="rozet">' + kacis(turBonus(y.tur)) + '</span>' +
      '<span class="rozet">' + kacis(kaynakAd(y.maden)) + ' madeni · zenginlik ' + y.zenginlik + '</span>' +
      yildizSahipEtiketi(y) + '</div>';
    s += '<div class="secili-bilgi">Sistem: <b>' + kacis(y.sistem) + '</b> · Gezegenler: ' + kacis((y.gezegenler || []).join(', ')) + '</div>';
    var dist = b ? mesafe(b.x, b.y, b.z, y.x, y.y, y.z) : 0;
    if (b && y.savunma) s += '<div class="secili-bilgi">Savunma: <b>' + say(y.savunma) + '</b> · uzaklık: <b>' + Math.round(dist) + '</b> birim</div>';
    var kor = Number(y.korumaBitis) || 0;
    if (kor > Date.now()) {
      s += '<div class="secili-bilgi" style="color:#fca5a5">Koruma altında: ' + saatEtiketi(kor, 'bitti') + ' boyunca saldırılamaz</div>';
    }
    var ordular = D.ordular || [];
    var konusluToplam = 0;
    for (var i = 0; i < ordular.length; i++) {
      var o = ordular[i];
      if (o.durum === 'konuslu' && o.gorev === 'yildiz' && Number(o.yildiz) === Number(y.i)) konusluToplam += Number(o.toplam) || 0;
    }
    if (konusluToplam > 0) {
      // konuşlu ordunun eve dönüş sayacı
      var donus = 0;
      for (var k = 0; k < ordular.length; k++) {
        var ok0 = ordular[k];
        if (ok0.durum === 'konuslu' && ok0.gorev === 'yildiz' && Number(ok0.yildiz) === Number(y.i) && Number(ok0.konuslBitis) > 0) {
          donus = Number(ok0.konuslBitis);
        }
      }
      s += '<div class="secili-bilgi">Konuşlu ordu: <b>' + say(konusluToplam) + '</b> birlik' +
        (donus > 0 ? ' · eve dönüş: ' + saatEtiketi(donus, 'dönüyor') : '') + '</div>';
    }
    var stok = Number(y.stok) || 0;
    var teslim = Number(y.teslim) || 0;
    var donguMs = Number(y.donguMs) || 0;
    var donguBas = Number(y.donguBas) || 0;
    if (stok > 0) {
      var bitisTs = donguBas > 0 ? donguBas + donguMs : 0;
      s += '<div class="secili-bilgi">Maden stoğu: <b>' + say(stok) + ' ' + kacis(kaynakAd(y.maden)) + '</b> yıldızda birikiyor' +
        (bitisTs > 0 ? ' — teslime ' + saatEtiketi(bitisTs, 'hazır') : '') + '</div>';
    }
    if (teslim > 0) {
      s += '<div class="secili-bilgi" style="color:#fde68a">Teslim bekliyor: <b>' + say(teslim) + ' ' + kacis(kaynakAd(y.maden)) + '</b> — depoda yer açılınca eve gelir</div>';
    }
    if (y.benim && stok === 0 && teslim === 0) {
      s += '<div class="secili-bilgi" style="color:#a5f3fc">Bu yıldız senin — ordu gönder, maden işletsin (' +
        Math.round(donguMs / 3600000) + ' sa döngü).</div>';
    }
    if (stok === 0 && teslim === 0) {
      s += '<div class="secili-bilgi">Maden döngüsü: <b>' + Math.round(donguMs / 3600000) + ' saat</b> (zenginlik ' + y.zenginlik +
        ') — ordu bu süre kalır, sonunda stokla birlikte kendiliğinden eve döner. Uygulama kapalıyken de sayaç işler.</div>';
    }
    var engelli = (kor > Date.now()) && !y.benim;
    s += '<div class="btn-sira" style="margin-top:6px">' +
      '<button class="btn kucuk birincil" data-i="ordu-ac" data-gorev="yildiz" data-y="' + y.i + '"' + (engelli ? ' disabled' : '') + '>Ordu gönder</button>' +
      '</div>';
    return s;
  }

  function oyuncuKartHtml(o) {
    if (!o) return '';
    var b = ben();
    var s = '<div class="secili-baslik"><span class="yildiz-nokta" style="background:' + palet(o.renk).nokta + ';color:' + palet(o.renk).nokta + '"></span>' +
      '<span class="ad">' + kacis(o.ad) + '</span>' + (o.ben ? '<span class="rozet yesil">sen</span>' : '') + '</div>';
    s += '<div class="secili-satir"><span class="rozet altin">Güç ' + say(o.guc) + '</span>' +
      '<span class="rozet teal">Servet ' + say(o.servet) + '</span>' +
      '<span class="rozet mor">' + o.yildizSayisi + ' yıldız</span>' +
      (o.cevrimici ? '<span class="rozet yesil">çevrimiçi</span>' : '<span class="rozet notr">çevrimdışı</span>') + '</div>';
    if (o.haracAlan) s += '<div class="secili-bilgi">Haraç ödüyor: <b>' + kacis(oyuncuAd(o.haracAlan)) + '</b> · ' + saatEtiketi(o.haracBitis, 'bitti') + '</div>';
    if (o.paktlar && o.paktlar.length) s += '<div class="secili-bilgi">İttifak: ' + kacis(o.paktlar.join(', ')) + '</div>';
    if (b && !o.ben) {
      var muttefik = false;
      if (b.paktlar) for (var i = 0; i < b.paktlar.length; i++) if (o.paktlar && o.paktlar.indexOf(b.paktlar[i]) >= 0) muttefik = true;
      if (muttefik) s += '<div class="secili-bilgi">Müttefik — saldırılamaz.</div>';
      else {
        var dist = mesafe(b.x, b.y, b.z, o.x, o.y, o.z);
        s += '<div class="secili-bilgi">Uzaklık: <b>' + Math.round(dist) + '</b> birim</div>';
        s += '<div class="btn-sira" style="margin-top:6px">' +
          '<button class="btn kucuk birincil" data-i="ordu-ac" data-gorev="gezegen" data-o="' + kacis(o.id) + '">Baskın düzenle</button>' +
          '<button class="btn kucuk" data-i="pakt-oner-ac" data-n="' + kacis(o.id) + '" data-ad="' + kacis(o.ad) + '">İttifak öner</button></div>';
      }
    }
    return s;
  }

  function cizGalaksi() {
    var mk = $('gl-merkez');
    if (mk) mk.innerHTML = merkezKartHtml();
    var sc = $('gl-secili');
    if (sc) {
      var sh = '';
      if (secili.tur === 'yildiz') sh = yildizKartHtml(yildiz(secili.i));
      else if (secili.tur === 'merkez') sh = '';
      else if (secili.tur === 'gezegen') sh = oyuncuKartHtml(oyuncu(secili.i));
      if (sh) { sc.classList.remove('gizli'); sc.innerHTML = sh; }
      else sc.classList.add('gizli');
    }
    var b = ben();
    var yl = (D.yildizlar || []).slice();
    yl.sort(function (a, c) {
      var a1 = a.sahip ? (a.benim ? 0 : 1) : 2;
      var c1 = c.sahip ? (c.benim ? 0 : 1) : 2;
      if (a1 !== c1) return a1 - c1;
      if (!b) return 0;
      return mesafe(b.x, b.y, b.z, a.x, a.y, a.z) - mesafe(b.x, b.y, b.z, c.x, c.y, c.z);
    });
    var h = '';
    for (var i = 0; i < yl.length; i++) {
      var y = yl[i];
      var sec = (secili.tur === 'yildiz' && Number(secili.i) === Number(y.i));
      var kor = Number(y.korumaBitis) || 0;
      var ek = '';
      if (kor > Date.now()) ek = '<span class="saat" data-ts="' + kor + '" data-bitti="açık">' + sure(kor - Date.now()) + '</span>';
      h += '<div class="liste-kart yildiz-kart' + (sec ? ' secili' : '') + (y.benim ? ' benim' : '') + '" data-i="yildiz-sec" data-y="' + y.i + '">' +
        '<span class="yildiz-nokta" style="background:' + turRenk(y.tur) + ';color:' + turRenk(y.tur) + '"></span>' +
        '<div class="satir-govde"><div class="satir-ad">' + kacis(y.ad) + '</div>' +
        '<div class="satir-alt">' + kacis(turAd(y.tur)) + ' · ' + kacis(kaynakAd(y.maden)) + ' z.' + y.zenginlik + ' · sv.' + y.savunma + '</div></div>' +
        '<div class="satir-sag">' + yildizSahipEtiketi(y) +
        (Number(y.stok) > 0 ? ' <span class="rozet altin">stok ' + say(y.stok) + '</span>' : '') +
        (Number(y.teslim) > 0 ? ' <span class="rozet yesil">teslim ' + say(y.teslim) + '</span>' : '') +
        ek + '</div></div>';
    }
    if ($('gl-liste')) $('gl-liste').innerHTML = h;
    if ($('gl-sayac')) {
      var benim = 0;
      for (var k = 0; k < yl.length; k++) if (yl[k].benim) benim++;
      $('gl-sayac').textContent = benim + '/' + yl.length + ' yıldız sende';
    }
  }

  // ---------------------------------------------------------------- ORDU
  function askerOzet(adet) {
    var p = [];
    for (var i = 0; i < 6; i++) {
      var n = Number(adet && adet[i]) || 0;
      if (n > 0) p.push(n + ' ' + ((SAB.askerKisa && SAB.askerKisa[i]) || askerAd(i).slice(0, 3)));
    }
    return p.length ? p.join(' · ') : '—';
  }

  function cizOrdu() {
    var b = ben();
    if (!b) return;
    var asker = b.asker || [];
    var sv = b.askerSv || [1, 1, 1, 1, 1, 1];

    var h = '';
    for (var i = 0; i < 6; i++) {
      h += '<div class="asker-kart' + (i === seciliAsker ? ' secili' : '') + '" data-i="asker-sec" data-t="' + i + '">' +
        '<div class="ak-nokta" style="background:' + ASKER_RENK[i] + '"></div>' +
        '<div class="ak-ad">' + kacis(askerAd(i)) + '</div>' +
        '<div class="ak-sv">Sv. ' + (sv[i] || 1) + '</div>' +
        '<div class="ak-adet">' + say(asker[i] || 0) + '</div></div>';
    }
    if ($('or-askerler')) $('or-askerler').innerHTML = h;

    var t = seciliAsker;
    var s = sv[t] || 1;
    var cp = carpan(s);
    var oncekiAdet = '1';
    if ($('or-adet') && $('or-adet').value) oncekiAdet = $('or-adet').value;
    var dh = '<div class="asker-detay-ust">' +
      '<div class="bina-ikon" style="background:' + ASKER_RENK[t] + ';color:#04121f">' + svg('i-ordu') + '</div>' +
      '<div class="satir-govde"><div class="satir-ad">' + kacis(askerAd(t)) + ' <span class="rozet altin">Sv. ' + s + '</span></div>' +
      '<div class="satir-alt">' + kacis((SAB.askerOzelAd && SAB.askerOzelAd[t]) || '') + ' — ' + kacis((SAB.askerOzel && SAB.askerOzel[t]) || '') + '</div></div></div>';
    dh += '<div class="asker-istatistik">' +
      '<div class="o"><b>' + (Math.round(SAB.askerSal[t] * cp * 10) / 10) + '</b><span>saldırı</span></div>' +
      '<div class="o"><b>' + (Math.round(SAB.askerSav[t] * cp * 10) / 10) + '</b><span>savunma</span></div>' +
      '<div class="o"><b>' + SAB.askerHiz[t] + '</b><span>hız</span></div>' +
      '<div class="o"><b>' + (Math.round(SAB.askerMaden[t] * cp * 100) / 100) + '</b><span>maden/dk</span></div></div>';

    var mkredi = SAB.askerKredi[t];
    var mmal = SAB.askerMalzeme[t];
    var malMetin = [];
    for (var m = 0; m < 5; m++) if (mmal[m] > 0) malMetin.push(mmal[m] + ' ' + kaynakAd(m));
    dh += '<div class="uretim-satir"><input id="or-adet" class="girdi kucuk" type="number" inputmode="numeric" min="1" value="' + kacis(oncekiAdet) + '">' +
      '<button class="btn kucuk birincil" data-i="asker-uret" data-t="' + t + '">Üret</button>' +
      '<span class="ince-yazi">1 adet: ' + say(mkredi) + ' ₡ · ' + malMetin.join(' · ') +
      (b.bina[6] < SAB.askerKisla[t] ? ' <span style="color:#fca5a5">(Kışla ' + SAB.askerKisla[t] + ' gerekli)</span>' : '') + '</span></div>';

    var ukredi = Math.round(SAB.askerKredi[t] * s);
    var umal = [];
    for (var q = 0; q < 5; q++) if (mmal[q] > 0) umal.push((mmal[q] * s) + ' ' + kaynakAd(q));
    var maks = (s >= SAB.askerMaxSv);
    dh += '<div class="uretim-satir">' +
      (maks ? '<span class="rozet altin">MAX seviye</span>' :
        '<button class="btn kucuk" data-i="asker-yukselt" data-t="' + t + '"' + (s >= b.bina[6] ? ' disabled' : '') + '>Seviye yükselt</button>' +
        '<span class="ince-yazi">Sv. ' + (s + 1) + ': ' + say(ukredi) + ' ₡ · ' + umal.join(' · ') +
        (s >= b.bina[6] ? ' <span style="color:#fca5a5">(Kışla sv. ' + (s + 1) + ' gerekli)</span>' : '') + '</span>') + '</div>';
    var odakta = false;
    try {
      if (document.activeElement && document.activeElement.id === 'or-adet') odakta = true;
    } catch (e) { }
    if ($('or-detay') && !odakta) {
      $('or-detay').innerHTML = dh;
      var in2 = $('or-adet');
      if (in2) in2.value = oncekiAdet;
    }

    var ordular = D.ordular || [];
    var oh = '';
    for (var k = 0; k < ordular.length; k++) {
      var o = ordular[k];
      var durum = o.durum;
      var durumEt = '';
      if (durum === 'yolda') durumEt = '<span class="rozet">yolda</span> <span class="saat" data-ts="' + o.varisTs + '" data-bitti="vardı">' + sure(o.varisTs - Date.now()) + '</span>';
      else if (durum === 'bekliyor') durumEt = '<span class="rozet yesil">hedefte</span> <span class="satir-alt">saldırı emri bekliyor</span>';
      else if (durum === 'konuslu') durumEt = '<span class="rozet altin">konuşlu</span>' +
        (o.gorev === 'yildiz'
          ? (' <span class="satir-alt">maden</span> ' + (Number(o.konuslBitis) > 0
              ? '<span class="saat" data-ts="' + o.konuslBitis + '" data-bitti="dönüyor">' + sure(Number(o.konuslBitis) - Date.now()) + '</span> <span class="satir-alt">sonra eve döner</span>'
              : ''))
          : '');
      else durumEt = '<span class="rozet notr">dönüyor</span> <span class="saat" data-ts="' + o.varisTs + '" data-bitti="vardı">' + sure(o.varisTs - Date.now()) + '</span>';
      var btns = '';
      if (o.benim) {
        if (durum === 'bekliyor') btns += '<button class="btn kucuk birincil" data-i="savas" data-id="' + kacis(o.id) + '">Saldır</button>';
        if (durum !== 'donuyor') btns += '<button class="btn kucuk" data-i="ordu-geri" data-id="' + kacis(o.id) + '">Geri çağır</button>';
      }
      oh += '<div class="liste-kart ordu-kart' + (o.benim ? ' benim' : '') + '">' +
        '<div class="bina-ikon" style="background:' + palet((oyuncu(o.sahip) || { renk: 0 }).renk).nokta + ';color:#04121f">' + svg('i-ordu') + '</div>' +
        '<div class="satir-govde"><div class="satir-ad">' + kacis(o.sahipAd) + ' → ' + kacis(o.hedefAd) + '</div>' +
        '<div class="satir-alt">' + kacis(askerOzet(o.adet)) + ' · ' + durumEt + '</div></div>' +
        '<div class="satir-sag">' + btns + '</div></div>';
    }
    if (!oh) oh = '<div class="bos-kutu">Henüz ordun yok. Birlik üret, sonra Galaksi sekmesinden bir yıldıza gönder.</div>';
    if ($('or-ordular')) $('or-ordular').innerHTML = oh;
    if ($('or-ordu-adet')) $('or-ordu-adet').textContent = ordular.length ? ordular.length + ' ordu' : '';
  }
  // ---------------------------------------------------------------- PAZAR
  function miktarMetin(m) {
    if (!m) return '—';
    var p = [];
    if (Number(m.kredi) > 0) p.push(say(m.kredi) + ' ₡');
    var r = m.r || [];
    for (var i = 0; i < 5; i++) if (Number(r[i]) > 0) p.push(say(r[i]) + ' ' + kaynakAd(i));
    return p.length ? p.join(' + ') : '—';
  }

  function cizPazar() {
    var bk = D.bekleyen || {};
    var kab = bk.kabuller || [];
    var imz = bk.imzalar || [];
    var bh = '';
    for (var i = 0; i < kab.length; i++) {
      bh += '<div class="liste-kart"><div class="bina-ikon">' + svg('i-pazar') + '</div>' +
        '<div class="satir-govde"><div class="satir-ad">' + kacis(kab[i].ad || 'Karşı taraf') + ' teklifini kabul etti</div>' +
        '<div class="satir-alt">sözleşme imzalanıyor…</div></div></div>';
    }
    for (var j = 0; j < imz.length; j++) {
      bh += '<div class="liste-kart"><div class="bina-ikon">' + svg('i-pazar') + '</div>' +
        '<div class="satir-govde"><div class="satir-ad">' + kacis(imz[j].ad || 'Karşı taraf') + ' ile sözleşme hazır</div>' +
        '<div class="satir-alt">karşı tarafın imzası bekleniyor…</div></div></div>';
    }
    if (!bh) bh = '<div class="bos-kutu">Bekleyen işlem yok.</div>';
    if ($('pz-bekleyen')) $('pz-bekleyen').innerHTML = bh;

    var teklifler = (D.teklifler || []).slice();
    teklifler.sort(function (a, c) {
      var a1 = a.n === D.ben.id ? 0 : 1;
      var c1 = c.n === D.ben.id ? 0 : 1;
      if (a1 !== c1) return a1 - c1;
      return (Number(a.bitis) || 0) - (Number(c.bitis) || 0);
    });
    var th = '';
    for (var k = 0; k < teklifler.length; k++) {
      var o = teklifler[k];
      var benim = o.n === D.ben.id;
      var og = oyuncu(o.n);
      var p = palet(og ? og.renk : 0);
      var ad = benim ? (D.ben.ad + ' (sen)') : (o.ad || (og ? og.ad : 'Gezegen'));
      th += '<div class="liste-kart">' +
        '<div class="bina-ikon">' + svg('i-pazar') + '</div>' +
        '<div class="satir-govde"><div class="satir-ad"><span class="yildiz-nokta" style="background:' + p.nokta + ';color:' + p.nokta + '"></span> ' + kacis(ad) + '</div>' +
        '<div class="satir-alt">verir: <b>' + kacis(miktarMetin(o.ver)) + '</b> · ister: <b>' + kacis(miktarMetin(o.al)) + '</b> · kalan ' + saatEtiketi(o.bitis, 'doldu') + '</div></div>' +
        '<div class="satir-sag">' +
        (benim
          ? '<button class="btn kucuk" data-i="teklif-iptal" data-id="' + kacis(o.id) + '">İptal</button>'
          : '<button class="btn kucuk birincil" data-i="teklif-kabul" data-id="' + kacis(o.id) + '">Kabul</button>') +
        '</div></div>';
    }
    if (!th) th = '<div class="bos-kutu">Açık teklif yok. İlk teklifi sen yayınla.</div>';
    if ($('pz-teklifler')) $('pz-teklifler').innerHTML = th;
    if ($('pz-adet')) $('pz-adet').textContent = teklifler.length ? teklifler.length + ' teklif' : '';
  }

  function teklifGonder() {
    var ver = { kredi: 0, r: [0, 0, 0, 0, 0] };
    var al = { kredi: 0, r: [0, 0, 0, 0, 0] };
    ver.kredi = Math.max(0, Math.floor(Number(girdiDeger('tv-kredi')) || 0));
    al.kredi = Math.max(0, Math.floor(Number(girdiDeger('ta-kredi')) || 0));
    for (var i = 0; i < 5; i++) {
      ver.r[i] = Math.max(0, Math.floor(Number(girdiDeger('tv-' + i)) || 0));
      al.r[i] = Math.max(0, Math.floor(Number(girdiDeger('ta-' + i)) || 0));
    }
    var bos = (ver.kredi + al.kredi) === 0;
    for (var k = 0; k < 5; k++) if (ver.r[k] + al.r[k] > 0) bos = false;
    if (bos) { toast('Bir miktar gir', 'uyari'); return; }
    vt('teklifVer', JSON.stringify(ver), JSON.stringify(al));
    var ids = ['tv-kredi', 'ta-kredi', 'tv-0', 'ta-0', 'tv-1', 'ta-1', 'tv-2', 'ta-2', 'tv-3', 'ta-3', 'tv-4', 'ta-4'];
    for (var q = 0; q < ids.length; q++) { var e = $(ids[q]); if (e) e.value = ''; }
  }

  // ---------------------------------------------------------------- SIRALAMA
  function cizSiralama() {
    var liste = (D.oyuncular || []).slice();
    var alan = (siralamaMod === 'servet') ? 'servet' : (siralamaMod === 'yildiz' ? 'yildizSayisi' : 'guc');
    liste.sort(function (a, b) { return (Number(b[alan]) || 0) - (Number(a[alan]) || 0); });
    var h = '';
    for (var i = 0; i < liste.length; i++) {
      var o = liste[i];
      var p = palet(o.renk);
      h += '<div class="liste-kart' + (o.ben ? ' benim' : '') + '">' +
        '<div class="sira-no">' + (i + 1) + '</div>' +
        '<span class="yildiz-nokta" style="background:' + p.nokta + ';color:' + p.nokta + '"></span>' +
        '<div class="satir-govde"><div class="satir-ad">' + kacis(o.ad) + (o.ben ? ' <span class="rozet yesil">sen</span>' : '') + '</div>' +
        '<div class="satir-alt">Güç <b>' + say(o.guc) + '</b> · Servet <b>' + say(o.servet) + '</b> · <b>' + o.yildizSayisi + '</b> yıldız</div></div>' +
        '<div class="satir-sag">' + (o.cevrimici ? '<span class="rozet yesil">●</span>' : '<span class="rozet notr">○</span>') + '</div></div>';
    }
    if (!h) h = '<div class="bos-kutu">Henüz kimse yok.</div>';
    if ($('sr-liste')) $('sr-liste').innerHTML = h;

    var ph = '';
    var bp = (D.bekleyen || {}).paktlar || [];
    for (var a = 0; a < bp.length; a++) {
      var o2 = bp[a];
      var gelen = o2.yon === 'gelen';
      ph += '<div class="liste-kart"><div class="satir-govde">' +
        '<div class="satir-ad">' + (gelen ? 'Gelen öneri: «' + kacis(o2.ad) + '»' : 'Öneri gönderildi: «' + kacis(o2.ad) + '»') + '</div>' +
        '<div class="satir-alt">' + kacis(gelen ? 'öneren: ' + (o2.karsiAd || o2.karsi) : 'hedef: ' + (o2.karsiAd || o2.karsi)) + '</div></div>' +
        (gelen ? '<div class="satir-sag"><button class="btn kucuk birincil" data-i="pakt-kabul" data-id="' + kacis(o2.id) + '">Kabul</button>' +
          '<button class="btn kucuk" data-i="pakt-ret" data-id="' + kacis(o2.id) + '">Ret</button></div>'
          : '<span class="rozet notr">bekleniyor</span>') + '</div>';
    }
    var aktifler = D.paktlar || [];
    for (var b = 0; b < aktifler.length; b++) {
      var pk = aktifler[b];
      var bozuk = !!pk.bozuk;
      var benTaraf = (pk.a === D.ben.id || pk.b === D.ben.id);
      var ga = oyuncu(pk.a);
      var gb = oyuncu(pk.b);
      ph += '<div class="liste-kart' + (bozuk ? ' yoksa' : '') + '"><div class="satir-govde">' +
        '<div class="satir-ad">«' + kacis(pk.ad) + '»</div>' +
        '<div class="satir-alt">' + kacis(ga ? ga.ad : pk.a) + ' ⇄ ' + kacis(gb ? gb.ad : pk.b) + ' · ' + (bozuk ? 'bozuldu' : 'aktif') + '</div></div>' +
        (!bozuk && benTaraf ? '<button class="btn kucuk" data-i="pakt-boz" data-id="' + kacis(pk.id) + '">Boz</button>' : '') + '</div>';
    }
    if (!ph) ph = '<div class="bos-kutu">İttifak yok.</div>';
    if ($('sr-paktlar')) $('sr-paktlar').innerHTML = ph;

    var akis = (D.akis || []).slice();
    if (akis.length > 40) akis = akis.slice(akis.length - 40);
    akis.reverse();
    var ah = '';
    for (var k = 0; k < akis.length; k++) {
      var m = akis[k];
      ah += '<div class="akis-satir ' + kacis(m.tur || '') + '"><span class="t">' + saat(m.ts) + '</span><span>' + kacis(m.metin) + '</span></div>';
    }
    if (!ah) ah = '<div class="bos-kutu">Galakside henüz olay yok.</div>';
    if ($('sr-akis')) $('sr-akis').innerHTML = ah;
  }

  // ---------------------------------------------------------------- AĞ
  function torMetni() {
    var t = torDurum;
    if (!t) return 'Tor: kapalı';
    if (t.onion) return 'Tor hazır — onion adresi açık';
    if (t.hazir) return 'Tor bağlandı — onion adresi hazırlanıyor…';
    if (t.calisiyor) return 'Tor başlatılıyor… (' + (t.sure || 0) + ' sn)';
    if (t.hata) return 'Tor hatası: ' + t.hata;
    return 'Tor kapalı';
  }

  function cizAg() {
    var b = D.ben || {};
    if ($('ag-davet')) $('ag-davet').textContent = b.davet || '—';
    var tor = torDurum || {};
    if ($('ag-tor')) {
      var th = kacis(torMetni());
      if (tor.onion) th += '<br>onion: <span style="color:#7dd3fc;word-break:break-all">' + kacis(tor.onion) + '</span>';
      if (b.onion && !tor.onion) th += '<br>onion: <span style="color:#7dd3fc;word-break:break-all">' + kacis(b.onion) + '</span>';
      $('ag-tor').innerHTML = th;
    }
    var tb = $('ag-tor-btn');
    if (tb) {
      tb.setAttribute('data-i', (tor.onion || b.onion) ? 'tor-kapat' : 'tor-ac');
      tb.textContent = (tor.onion || b.onion) ? "Tor'u kapat" : 'Tor ağını başlat';
    }
    var adr = b.yerel || [];
    var ah = '';
    for (var i = 0; i < adr.length; i++) ah += kacis(adr[i]) + '<br>';
    if (b.onion) ah += '<span style="color:#7dd3fc">' + kacis(b.onion) + ':' + (b.port || '') + '</span>';
    if ($('ag-adresler')) $('ag-adresler').innerHTML = ah;

    var esler = D.esler || [];
    var eh = '';
    for (var k = 0; k < esler.length; k++) {
      var e = esler[k];
      eh += '<div class="liste-kart"><div class="bina-ikon">' + svg('i-ag') + '</div>' +
        '<div class="satir-govde"><div class="satir-ad">' + kacis(e.ad || e.n) + ' ' + (e.tor ? '<span class="rozet mor">Tor</span>' : '<span class="rozet notr">yerel</span>') + '</div>' +
        '<div class="satir-alt">' + kacis(e.ip) + ':' + (e.port || '') + ' · ' + (e.yon === 'giden' ? 'giden' : 'gelen') + '</div></div></div>';
    }
    if (!eh) eh = '<div class="bos-kutu">Henüz bağlı eş yok.</div>';
    if ($('ag-esler')) $('ag-esler').innerHTML = eh;
    if ($('ag-es-adet')) $('ag-es-adet').textContent = esler.length ? esler.length + ' eş' : '';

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
      h += '<div class="liste-kart">' +
        '<div class="satir-govde"><div class="satir-ad">' + kacis(c.ad || c.mac) + '</div>' +
        '<div class="satir-alt">' + kacis(c.mac) + (c.durum ? ' · ' + kacis(c.durum) : '') + '</div></div>' +
        '<button class="btn kucuk' + (bagliMi ? '' : ' birincil') + '" data-i="wifi-baglan" data-mac="' + kacis(c.mac) + '"' + (bagliMi ? ' disabled' : '') + '>Bağlan</button>' +
        '</div>';
    }
    l.innerHTML = h;
  }

  // ---------------------------------------------------------------- SOHBET
  function cizSohbet() {
    var liste = (D.sohbet || []).slice();
    liste.sort(function (a, b) { return (Number(a.ts) || 0) - (Number(b.ts) || 0); });
    if (liste.length > 120) liste = liste.slice(liste.length - 120);
    var h = '';
    for (var i = 0; i < liste.length; i++) {
      var m = liste[i];
      var benim = m.n === D.ben.id;
      h += '<div class="sohbet-kart"><span class="kim">' + (benim ? 'sen' : kacis(m.ad || 'Gezegen')) + '</span>' +
        '<span class="zaman">' + saat(m.ts) + '</span><div class="metin">' + kacis(m.m) + '</div></div>';
    }
    if (!h) h = '<div class="bos-kutu">Henüz mesaj yok. Galaksiye ilk sen seslen.</div>';
    if ($('sh-liste')) $('sh-liste').innerHTML = h;
  }

  function sohbetGonder() {
    var m = girdiDeger('sh-girdi');
    if (!m) return;
    vt('sohbet', m);
    var e = $('sh-girdi');
    if (e) e.value = '';
  }

  // ---------------------------------------------------------------- KAPLAMALAR
  function ayarAc() {
    if (!D || !D.ben) return;
    if ($('ay-ad')) $('ay-ad').value = D.ben.ad;
    if ($('ay-galaksi')) $('ay-galaksi').value = D.ben.galaksi;
    if ($('ay-bilgi')) $('ay-bilgi').textContent = 'Sürüm ' + (bilgi.surum || '') + ' (' + (bilgi.kod || '') + ')';
    if ($('ayar-kaplama')) $('ayar-kaplama').classList.remove('gizli');
  }

  function ayarKapat() {
    if ($('ayar-kaplama')) $('ayar-kaplama').classList.add('gizli');
  }

  function paktAc(id, ad) {
    paktHedef = id;
    if ($('pk-baslik')) $('pk-baslik').textContent = (ad || 'Oyuncu') + ' ile ittifak';
    if ($('pk-ad')) $('pk-ad').value = '';
    if ($('pakt-kaplama')) $('pakt-kaplama').classList.remove('gizli');
  }

  function paktKapat() {
    if ($('pakt-kaplama')) $('pakt-kaplama').classList.add('gizli');
    paktHedef = null;
  }

  function orduAc(gorev, hedef) {
    var b = ben();
    if (!b) return;
    orduHedef = { gorev: gorev, hedef: hedef };
    var ad = '';
    if (gorev === 'yildiz') { var y = yildiz(Number(hedef)); ad = y ? y.ad : ('Yıldız #' + hedef); }
    else if (gorev === 'merkez') ad = 'Galaktik Merkez';
    else if (gorev === 'gezegen') ad = oyuncuAd(hedef) + ' gezegeni';
    if ($('ok-baslik')) $('ok-baslik').textContent = 'Ordu gönder → ' + ad;
    var h = '';
    for (var i = 0; i < 6; i++) {
      var n = Number(b.asker[i]) || 0;
      h += '<div class="ok-birim-satir"><div class="ad">' + kacis(askerAd(i)) +
        ' <span>(Sv. ' + ((b.askerSv || [])[i] || 1) + ' · ' + n + ' var)</span></div>' +
        '<input id="ok-a-' + i + '" class="girdi kucuk" type="number" inputmode="numeric" min="0" max="' + n + '" value="0"' + (n <= 0 ? ' disabled' : '') + '>' +
        '<button class="btn kucuk" data-i="ordu-tumu" data-t="' + i + '">Tümü</button></div>';
    }
    if ($('ok-birimler')) {
      $('ok-birimler').innerHTML = h;
      if (!$('ok-birimler').__dinlendi && $('ok-birimler').addEventListener) {
        $('ok-birimler').addEventListener('input', orduOzetGuncelle);
        $('ok-birimler').__dinlendi = true;
      }
    }
    orduOzetGuncelle();
    if ($('ordu-kaplama')) $('ordu-kaplama').classList.remove('gizli');
  }

  function orduKapat() {
    if ($('ordu-kaplama')) $('ordu-kaplama').classList.add('gizli');
    orduHedef = null;
  }

  function orduOzetGuncelle() {
    if (!orduHedef) return;
    var b = ben();
    if (!b) return;
    var adet = [0, 0, 0, 0, 0, 0];
    var toplam = 0, atk = 0;
    for (var i = 0; i < 6; i++) {
      var e = $('ok-a-' + i);
      var n = e ? Math.max(0, Math.floor(Number(e.value) || 0)) : 0;
      var m = Number(b.asker[i]) || 0;
      if (n > m) n = m;
      adet[i] = n; toplam += n;
      atk += n * SAB.askerSal[i] * carpan((b.askerSv || [])[i] || 1);
    }
    var dist = 0;
    if (orduHedef.gorev === 'yildiz') { var y = yildiz(Number(orduHedef.hedef)); if (y) dist = mesafe(b.x, b.y, b.z, y.x, y.y, y.z); }
    else if (orduHedef.gorev === 'merkez') dist = mesafe(b.x, b.y, b.z, 0, 0, 0);
    else if (orduHedef.gorev === 'gezegen') { var o = oyuncu(orduHedef.hedef); if (o) dist = mesafe(b.x, b.y, b.z, o.x, o.y, o.z); }
    var ms = toplam > 0 ? yolSuresi(adet, (b.bonus || {}).hiz || 0, dist) : 0;
    if ($('ok-ozet')) {
      $('ok-ozet').innerHTML = '<span>Birlik: <b>' + say(toplam) + '</b></span>' +
        '<span>Saldırı gücü: <b>' + say(Math.round(atk)) + '</b></span>' +
        '<span>Uzaklık: <b>' + Math.round(dist) + '</b></span>' +
        '<span>Yol: <b>' + (toplam > 0 ? sure(ms) : '—') + '</b></span>';
    }
  }

  function orduGonder() {
    if (!orduHedef) return;
    var adet = [];
    var toplam = 0;
    for (var i = 0; i < 6; i++) {
      var e = $('ok-a-' + i);
      var n = e ? Math.max(0, Math.floor(Number(e.value) || 0)) : 0;
      adet.push(n); toplam += n;
    }
    if (toplam <= 0) { toast('En az bir birlik seç', 'uyari'); return; }
    var hedef = (orduHedef.gorev === 'yildiz' || orduHedef.gorev === 'gezegen') ? String(orduHedef.hedef) : '';
    vt('orduYolla', orduHedef.gorev, hedef, JSON.stringify(adet));
    orduKapat();
  }

  // ---------------------------------------------------------------- GÜNCELLEME
  function guncellemeGoster(m) {
    if (!m) return;
    gunc = m;
    if ($('gn-surum')) $('gn-surum').textContent = 'Sürüm ' + (m.ad || '') + ' · kod ' + (m.kod || '');
    if ($('gn-notlar')) $('gn-notlar').textContent = m.notlar || '';
    if ($('gn-cubuk-ic')) $('gn-cubuk-ic').style.width = '0%';
    var bt = $('gn-btn');
    if (bt) { bt.setAttribute('data-i', 'guncelleme-indir'); bt.textContent = 'İndir ve kur'; }
    if ($('gn-durum')) $('gn-durum').textContent = 'Hazır';
    var k = $('guncelleme-kaplama');
    if (k) k.classList.remove('gizli');
  }

  function guncellemeAsama(v) {
    if (!v) return;
    var d = $('gn-durum'), c = $('gn-cubuk-ic'), bt = $('gn-btn');
    if (v.asama === 'indiriliyor') {
      if (c) c.style.width = (v.yuzde >= 0 ? v.yuzde : 5) + '%';
      if (d) d.textContent = 'İndiriliyor… ' + (v.yuzde >= 0 ? v.yuzde + '%' : '');
    } else if (v.asama === 'indirildi') {
      if (c) c.style.width = '100%';
      if (d) d.textContent = 'İndirildi — kurulum açılıyor…';
      if (bt) { bt.setAttribute('data-i', 'guncelleme-kur'); bt.textContent = 'Kur'; }
    } else if (v.asama === 'izin') {
      if (d) d.textContent = v.mesaj || 'İzin gerekiyor…';
      if (bt) { bt.setAttribute('data-i', 'guncelleme-kur'); bt.textContent = 'Kurulumu tekrar dene'; }
    } else if (v.asama === 'kurulum') {
      if (d) d.textContent = 'Kurulum ekranı açıldı — kurunca uygulama yeniden başlar.';
    } else if (v.asama === 'hata') {
      if (d) d.textContent = v.mesaj || 'İndirme hatası';
      if (bt) { bt.setAttribute('data-i', 'guncelleme-indir'); bt.textContent = 'Yeniden dene'; }
    }
  }

  // ============================================================ SEÇİM & İŞLEMLER
  function sekmeSec(s) {
    if (SAYFALAR.indexOf(s) < 0) s = 'gezegen';
    sekme = s;
    cizSekme();
  }

  function secimYap(t) {
    secili = t || { tur: '', i: -1 };
    var et = $('secili-etiket');
    if (et) {
      var ad = '';
      if (t.tur === 'yildiz') { var y = yildiz(t.i); ad = y ? y.ad : ''; }
      else if (t.tur === 'merkez') ad = 'Galaktik Merkez';
      else if (t.tur === 'gezegen') ad = oyuncuAd(t.i);
      et.textContent = ad;
    }
    if (sekme !== 'galaksi') sekmeSec('galaksi');
    else cizGalaksi();
    if (S3 && S3.varMi()) S3.guncelle();
  }

  function islemYap(t) {
    if (!t || !t.getAttribute) return false;
    var i = t.getAttribute('data-i');
    if (!i) return false;

    if (i === 'kur') {
      var ad = girdiDeger('k-ad');
      if (!ad) { toast('Gezegen adı gerekli', 'uyari'); return true; }
      vt('kur', ad, renkSecili);
    } else if (i === 'renk') {
      renkSecili = parseInt(t.getAttribute('data-r'), 10) || 0;
      var k = $('k-renkler');
      if (k) k.innerHTML = '';
      kurulumCiz();
    } else if (i === 'sekme') {
      sekmeSec(t.getAttribute('data-s') || 'gezegen');
    } else if (i === 'yukselt') {
      vt('yukselt', parseInt(t.getAttribute('data-b'), 10) || 0);
    } else if (i === 'teklif-ver') {
      teklifGonder();
    } else if (i === 'teklif-kabul') {
      vt('teklifKabul', t.getAttribute('data-id'));
    } else if (i === 'teklif-iptal') {
      vt('teklifIptal', t.getAttribute('data-id'));
    } else if (i === 'sohbet-gonder') {
      sohbetGonder();
    } else if (i === 'pakt-oner-ac') {
      paktAc(t.getAttribute('data-n'), t.getAttribute('data-ad'));
    } else if (i === 'pakt-oner-gonder') {
      if (paktHedef) vt('paktOner', paktHedef, girdiDeger('pk-ad') || 'İttifak');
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
    } else if (i === 'tor-ac') {
      vt('torAc');
      toast('Tor başlatılıyor — bağlanmak 30 saniye sürebilir', 'bilgi');
    } else if (i === 'tor-kapat') {
      vt('torKapat');
    } else if (i === 'baglan') {
      var h = girdiDeger('ag-girdi');
      if (!h) { toast('Davet kodu ya da adres gir', 'uyari'); return true; }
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
    } else if (i === 'guncelleme-indir') {
      vt('guncellemeIndir');
    } else if (i === 'guncelleme-kur') {
      vt('guncellemeKur');
    } else if (i === 'yildiz-sec') {
      secimYap({ tur: 'yildiz', i: parseInt(t.getAttribute('data-y'), 10) || 0 });
    } else if (i === 'merkez-sec') {
      secimYap({ tur: 'merkez', i: -1 });
    } else if (i === 'ordu-ac') {
      var gr = t.getAttribute('data-gorev') || 'yildiz';
      var hd = (gr === 'gezegen') ? t.getAttribute('data-o') : t.getAttribute('data-y');
      orduAc(gr, hd);
    } else if (i === 'ordu-tumu') {
      var tt = parseInt(t.getAttribute('data-t'), 10) || 0;
      var b0 = ben();
      var e0 = $('ok-a-' + tt);
      if (b0 && e0) { e0.value = String(Number(b0.asker[tt]) || 0); orduOzetGuncelle(); }
    } else if (i === 'ordu-gonder') {
      orduGonder();
    } else if (i === 'ordu-iptal') {
      orduKapat();
    } else if (i === 'ordu-geri') {
      vt('orduGeri', t.getAttribute('data-id'));
    } else if (i === 'savas') {
      vt('savas', t.getAttribute('data-id'));
      vt('titret');
    } else if (i === 'asker-sec') {
      seciliAsker = parseInt(t.getAttribute('data-t'), 10) || 0;
      if (S3 && S3.varMi()) S3.askerSec(seciliAsker);
      cizOrdu();
    } else if (i === 'asker-uret') {
      var t1 = parseInt(t.getAttribute('data-t'), 10) || 0;
      var n1 = Math.max(1, Math.floor(Number(girdiDeger('or-adet')) || 1));
      vt('askerUret', (SAB.askerId || [])[t1], n1);
    } else if (i === 'asker-yukselt') {
      var t2 = parseInt(t.getAttribute('data-t'), 10) || 0;
      vt('askerYukselt', (SAB.askerId || [])[t2]);
    } else if (i === 'siralama-mod') {
      siralamaMod = t.getAttribute('data-m') || 'guc';
      cizSiralama();
    } else if (i === 'yakinlas') {
      if (S3 && S3.varMi()) S3.zoom(0.82);
    } else if (i === 'uzaklas') {
      if (S3 && S3.varMi()) S3.zoom(1.22);
    } else {
      return false;
    }
    return true;
  }

  function tiklamaIsle(e) {
    var t = e && e.target;
    var guvenlik = 0;
    while (t && guvenlik++ < 12) {
      if (t.getAttribute && t.getAttribute('data-i')) break;
      t = t.parentNode;
    }
    if (!t || !t.getAttribute) return;
    islemYap(t);
  }

  // ============================================================ BAŞLATMA
  function baslat() {
    if (document.addEventListener) document.addEventListener('click', tiklamaIsle);
    var b = vt('bilgi');
    if (b) { try { bilgi = JSON.parse(b); } catch (e) { } }
    if (bilgi && bilgi.tor) { try { torDurum = JSON.parse(bilgi.tor); } catch (e) { } }
    if (bilgi && bilgi.wifiCihazlar) { try { wifiCihazlar = JSON.parse(bilgi.wifiCihazlar); } catch (e) { } }
    if (bilgi && bilgi.wifiDurum) wifiDurumMetin = String(bilgi.wifiDurum);
    if (bilgi && bilgi.guncelleme) { try { guncellemeGoster(JSON.parse(bilgi.guncelleme)); } catch (e) { } }
    var d = vt('durum');
    if (d) { try { D = JSON.parse(d); ciz(); } catch (e) { } }
    try { if (typeof THREE !== 'undefined') S3.kur(); } catch (e) { }
    if (typeof setInterval === 'function') setInterval(geriSayimlar, 1000);
    if (typeof window !== 'undefined' && window.addEventListener) {
      window.addEventListener('resize', function () { if (S3 && S3.varMi()) S3.boyut(); });
    }
  }

  function geri() {
    if ($('ayar-kaplama') && !$('ayar-kaplama').classList.contains('gizli')) { ayarKapat(); return true; }
    if ($('pakt-kaplama') && !$('pakt-kaplama').classList.contains('gizli')) { paktKapat(); return true; }
    if ($('ordu-kaplama') && !$('ordu-kaplama').classList.contains('gizli')) { orduKapat(); return true; }
    return false;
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
        if (veri && veri.asama) guncellemeAsama(veri);
        else guncellemeGoster(veri);
      } else if (tur === 'wifiDurum') {
        wifiDurumMetin = String(veri || '');
        var wd = $('ag-wifi-durum');
        if (wd) wd.textContent = wifiDurumMetin + (wifiCihazlar.length ? ' · ' + wifiCihazlar.length + ' cihaz' : '');
      } else if (tur === 'wifiListe') {
        wifiCihazlar = veri || [];
        cizWifiListe();
        var wd2 = $('ag-wifi-durum');
        if (wd2) wd2.textContent = wifiDurumMetin + (wifiCihazlar.length ? ' · ' + wifiCihazlar.length + ' cihaz' : '');
      } else if (tur === 'torDurum') {
        torDurum = veri || null;
        if (sekme === 'ag') cizAg();
      }
    },
    geri: geri,
    // test kancaları
    _durum: function () { return D; },
    _sekme: function (s) { sekmeSec(s); },
    _sec: function (tur, i) { secimYap({ tur: tur, i: i }); },
    _tor: function () { return torDurum; },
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
