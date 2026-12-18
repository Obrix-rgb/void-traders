/* Void Traders 2.0 — arayüz duman testi (bağımlılıksız mini DOM, node ile çalışır).
   Kullanım: node tools/ui_test.js   (three.js yüklenmez; 3B sahne devre dışı kalır) */
'use strict';
const fs = require('fs');
const vm = require('vm');
const path = require('path');

const kok = path.join(__dirname, '..');
let gecen = 0, kalan = 0;
function ok(kosul, ad) {
  if (kosul) { gecen++; console.log('  gecti: ' + ad); }
  else { kalan++; console.log('  KALDI: ' + ad); }
}

// ---------------- sahte DOM ----------------
function Dugum(id, siniflar) {
  const sinif = new Set((siniflar || '').split(/\s+/).filter(Boolean));
  const din = {};
  const oz = {};
  const el = {
    id: id || null,
    innerHTML: '',
    textContent: '',
    value: '',
    width: 0, height: 0,
    clientWidth: 380, clientHeight: 240,
    scrollTop: 0, scrollHeight: 1200,
    style: {},
    parentNode: null,
    getContext() { return null; },
    addEventListener(ad, f) { (din[ad] = din[ad] || []).push(f); },
    removeEventListener() {},
    getAttribute(a) { return a in oz ? oz[a] : null; },
    setAttribute(a, v) { oz[a] = String(v); },
    getBoundingClientRect() { return { left: 0, top: 0, width: 380, height: 240 }; },
  };
  Object.defineProperty(el, 'className', {
    get: () => Array.from(sinif).join(' '),
    set: (v) => { sinif.clear(); String(v).split(/\s+/).filter(Boolean).forEach((x) => sinif.add(x)); }
  });
  el.classList = {
    add: (c) => sinif.add(c),
    remove: (c) => sinif.delete(c),
    contains: (c) => sinif.has(c),
    toggle: (c, z) => {
      const a = z === undefined ? !sinif.has(c) : !!z;
      if (a) sinif.add(c); else sinif.delete(c);
      return a;
    }
  };
  el.__din = din;
  return el;
}

const dugumler = new Map();
const html = fs.readFileSync(path.join(kok, 'app', 'assets', 'ui', 'index.html'), 'utf8');
{
  const re = /<[a-zA-Z][^>]*>/g;
  let m;
  while ((m = re.exec(html))) {
    const etiket = m[0];
    const idM = /id="([^"]+)"/.exec(etiket);
    if (!idM) continue;
    const sinifM = /class="([^"]*)"/.exec(etiket);
    dugumler.set(idM[1], Dugum(idM[1], sinifM ? sinifM[1] : ''));
  }
}

function idleriTara(h) {
  if (!h) return;
  const re = /<[^>]*\bid="([^"]+)"[^>]*>/g;
  let m;
  while ((m = re.exec(h))) {
    if (!dugumler.has(m[1])) dugumler.set(m[1], Dugum(m[1], ''));
  }
}

const body = Dugum('body', 'kurulum-modu');
const documentStub = {
  readyState: 'complete',
  body: body,
  documentElement: body,
  getElementById: (id) => dugumler.get(id) || null,
  createElement: () => Dugum(null, ''),
  addEventListener: (ad, f) => { (body.__din['doc_' + ad] = body.__din['doc_' + ad] || []).push(f); },
  querySelectorAll: () => [],
};

// ---------------- VT köprüsü sahtesi ----------------
const cagrilar = [];
function kayit(ad) {
  return function () {
    const a = Array.prototype.slice.call(arguments);
    cagrilar.push([ad].concat(a));
    return null;
  };
}
const VT = {};
['kur', 'adDegistir', 'galaksiDegistir', 'baglan', 'yukselt', 'askerUret', 'askerYukselt',
  'orduYolla', 'orduGeri', 'savas', 'teklifVer', 'teklifKabul', 'teklifIptal', 'sohbet',
  'paktOner', 'paktKabul', 'paktRet', 'paktBoz', 'torAc', 'torKapat', 'wifiTarama', 'wifiBaglan',
  'wifiKes', 'guncellemeDenetle', 'guncellemeIndir', 'guncellemeKur', 'titret', 'kopyala'
].forEach((ad) => { VT[ad] = kayit(ad); });
function cagri(ad) { for (let i = cagrilar.length - 1; i >= 0; i--) if (cagrilar[i][0] === ad) return cagrilar[i]; return null; }

// ---------------- örnek dünya ----------------
const SABIT = {
  gunMs: 600000, yilGun: 24, korumaGun: 7, haracGun: 1, haracOran: 0.2, hucumSonGun: 2, maxSeviye: 25,
  kaynakAd: ['Cevher', 'Buz', 'Yakıt', 'Plazma', 'Kristal'],
  binaAd: ['Maden', 'Buz Kapanı', 'Yakıt Arıtıcı', 'Plazma Toplayıcı', 'Kristal Lab.', 'Depo', 'Kışla', 'Kale'],
  binaAna: [0, 1, 2, 3, 4, 0, 0, 0], binaYan: [2, 0, 1, 2, 3, 1, 2, 4],
  tabanFiyat: [2, 3, 5, 9, 16],
  askerId: ['lejyon', 'nisanci', 'muhafiz', 'yikici', 'akinci', 'komando'],
  askerAd: ['Lejyoner', 'Nişancı', 'Muhafız', 'Yıkıcı', 'Akıncı', 'Komando'],
  askerKisa: ['Lej', 'Niş', 'Muh', 'Yık', 'Akı', 'Kom'],
  askerOzelAd: ['Kalkan Duvarı', 'İlk Vuruş', 'Siper', 'Kuşatma', 'Yıldırım', 'Baskın'],
  askerOzel: ['a', 'b', 'c', 'd', 'e', 'f'],
  askerSal: [10, 18, 6, 22, 9, 26], askerSav: [12, 5, 22, 10, 6, 18], askerHiz: [50, 45, 35, 25, 90, 60],
  askerKredi: [120, 170, 150, 280, 100, 450],
  askerMalzeme: [[30, 15, 0, 0, 0], [20, 0, 25, 10, 0], [45, 25, 0, 0, 0], [60, 0, 40, 20, 5], [15, 10, 25, 0, 0], [40, 30, 20, 35, 20]],
  askerKisla: [1, 2, 2, 3, 2, 5], askerMaden: [0.15, 0.05, 0.1, 0.45, 0.05, 0.2], askerMaxSv: 10,
  turAd: ['Kırmızı Cüce', 'Sarı Yıldız', 'Mavi Dev', 'Beyaz Cüce', 'Nötron Yıldızı', 'İkili Yıldız'],
  turKisa: ['K. Cüce', 'Sarı', 'Mavi Dev', 'Beyaz Cüce', 'Nötron', 'İkili'],
  turBonus: ['Kaynak üretimi +%6', 'Kredi geliri +%10', 'Saldırı gücü +%8', 'Savunma gücü +%8', 'Ordu hızı +%12', 'Maden üretimi +%15'],
  turDeger: [0.06, 0.1, 0.08, 0.08, 0.12, 0.15],
  turRenk: ['#ff7b6b', '#ffd166', '#8ab4ff', '#e8f0ff', '#c084fc', '#ffa94d'],
  merkezBonus: ['Tüm kaynak üretimi +%25', 'Ordu saldırı gücü +%15'],
  yildizSayisi: 40, donguSaat: [5, 10, 20]
};

function ornekYildizlar() {
  const l = [];
  for (let i = 0; i < 40; i++) {
    l.push({
      i: i, ad: 'Yildiz-' + i, sistem: 'Yildiz-' + i + ' Sistemi',
      x: (i - 20) * 3, y: 0, z: ((i * 7) % 40 - 20) * 2,
      tur: i % 6, maden: i % 5, zenginlik: 1 + (i % 3), savunma: 200 + (i % 4) * 20,
      sahip: i === 3 ? 'a1b2c3d4e5f6a7b8' : '', korumaBitis: i === 4 ? Date.now() + 600000 : 0,
      benim: i === 3, gezegenler: ['Yildiz-' + i + ' I'],
      stok: i === 3 ? 1664 : 0, teslim: i === 3 ? 120 : 0,
      donguBas: i === 3 ? Date.now() - 600000 : 0,
      donguMs: (1 + (i % 3)) === 1 ? 18000000 : ((1 + (i % 3)) === 2 ? 36000000 : 72000000)
    });
  }
  return l;
}

function dunya(kurulu, ek) {
  const simdi = Date.now();
  const d = {
    ben: { id: 'a1b2c3d4e5f6a7b8', ad: 'Aurelia', galaksi: 'Nebula-1234', renk: 0, port: 41888, dis: null, onion: '', davet: 'VT1.ornek', surum: '2.0.0', kod: 20000, kurulu: kurulu, yerel: ['192.168.1.10:41888'] },
    oyuncular: kurulu ? [
      { id: 'a1b2c3d4e5f6a7b8', ad: 'Aurelia', renk: 0, kredi: 3204, kaynak: [512, 468, 370, 240, 180], bina: [2, 3, 1, 1, 1, 1, 2, 1], asker: [17, 4, 2, 0, 0, 0], askerSv: [2, 1, 1, 1, 1, 1], sonTs: simdi, kap: 900, oran: [48, 72, 24, 24, 24], gelir: 12, toplamBina: 12, servet: 4990, guc: 412, yildizSayisi: 1, cevrimici: true, ben: true, paktlar: [], x: 10, y: 0, z: 5, bonus: { kaynak: 0.06, kredi: 0, saldiri: 0, savunma: 0, hiz: 0, maden: 0 }, merkez: false, haracAlan: '', haracBitis: 0 },
      { id: 'b2c3d4e5f6a7b8c9', ad: 'Borealis', renk: 2, kredi: 2809, kaynak: [674, 500, 500, 300, 200], bina: [1, 1, 1, 1, 1, 1, 1, 1], asker: [12, 0, 0, 0, 0, 0], askerSv: [1, 1, 1, 1, 1, 1], sonTs: simdi, kap: 900, oran: [24, 24, 24, 24, 24], gelir: 11, toplamBina: 8, servet: 2600, guc: 300, yildizSayisi: 0, cevrimici: true, ben: false, paktlar: [], x: -30, y: 0, z: 20, bonus: {}, merkez: false, haracAlan: '', haracBitis: 0 }
    ] : [],
    yildizlar: kurulu ? ornekYildizlar() : [],
    merkez: { ad: 'Galaktik Merkez', sahip: '', korumaBitis: 0, fetihTs: 0, savunma: 3000, benim: false },
    ordular: kurulu ? [
      { id: 'o1', sahip: 'a1b2c3d4e5f6a7b8', sahipAd: 'Aurelia', hedefAd: 'Yildiz-4', adet: [20, 0, 0, 0, 0, 0], toplam: 20, gorev: 'yildiz', yildiz: 4, hedef: '', durum: 'bekliyor', kalkisTs: simdi - 120000, varisTs: simdi - 1000, benim: true },
      { id: 'o3', sahip: 'a1b2c3d4e5f6a7b8', sahipAd: 'Aurelia', hedefAd: 'Yildiz-3', adet: [30, 0, 0, 0, 0, 0], toplam: 30, gorev: 'yildiz', yildiz: 3, hedef: '', durum: 'konuslu', kalkisTs: simdi - 900000, varisTs: simdi - 800000, konuslTs: simdi - 800000, konuslBitis: simdi + 3600000, benim: true },
      { id: 'o2', sahip: 'b2c3d4e5f6a7b8c9', sahipAd: 'Borealis', hedefAd: 'Galaktik Merkez', adet: [5, 0, 0, 0, 0, 0], toplam: 5, gorev: 'merkez', yildiz: -1, hedef: '', durum: 'yolda', kalkisTs: simdi - 1000, varisTs: simdi + 300000, benim: false }
    ] : [],
    zaman: { ilkKur: simdi - 3600000, simdi: simdi, gun: 3, yil: 1, yilGun: 3, hucumAcik: false, hucumSonraki: simdi + 3600000 },
    paktlar: [], teklifler: [
      { t: 'teklif', id: 'of1', ts: simdi, n: 'b2c3d4e5f6a7b8c9', ad: 'Borealis', ver: { kredi: 0, r: [100, 0, 0, 0, 0] }, al: { kredi: 250, r: [0, 0, 0, 0, 0] }, bitis: simdi + 420000 }
    ],
    sohbet: [
      { t: 'sohbet', id: 's1', ts: simdi - 120000, n: 'b2c3d4e5f6a7b8c9', ad: 'Borealis', m: 'Kristal kimde var?' },
      { t: 'sohbet', id: 's2', ts: simdi - 60000, n: 'a1b2c3d4e5f6a7b8', ad: 'Aurelia', m: 'Bende 180' }
    ],
    esler: [{ n: 'b2c3d4e5f6a7b8c9', ad: 'Borealis', ip: '192.168.1.22', port: 41888, yon: 'gelen', tor: false, son: simdi }],
    bekleyen: { kabuller: [], imzalar: [], paktlar: [] },
    akis: [{ ts: simdi - 5000, tur: 'yukselt', metin: 'Aurelia · Maden sv. 2' },
      { ts: simdi - 60000, tur: 'fetih', metin: 'Aurelia · Yildiz-3 yıldızını ele geçirdi' }],
    olaySayisi: 12, saat: simdi, sabitler: SABIT
  };
  if (ek) Object.keys(ek).forEach((k) => { d[k] = ek[k]; });
  return d;
}

// ---------------- çalışma alanı ----------------
const sandbox = {
  console, document: documentStub, VT,
  setTimeout, clearTimeout, setInterval: () => 0, clearInterval: () => {},
  performance: { now: () => Date.now() },
  requestAnimationFrame: () => 1, cancelAnimationFrame: () => {},
  devicePixelRatio: 2, innerWidth: 800, innerHeight: 400,
  addEventListener: () => {},
  JSON, Math, Date, Number, String, Array, parseInt, isNaN, RegExp, Object, Boolean, parseFloat
};
sandbox.window = sandbox;
vm.createContext(sandbox);
vm.runInContext(fs.readFileSync(path.join(kok, 'app', 'assets', 'ui', 'uygulama.js'), 'utf8'), sandbox, { filename: 'uygulama.js' });

const V = sandbox.__vt;
ok(!!V && typeof V.olay === 'function', 'window.__vt.olay tanımlı');
ok(typeof V.geri === 'function', 'window.__vt.geri tanımlı');
ok((body.__din.doc_click || []).length === 1, 'gövdeye tek tıklama dinleyicisi bağlandı');

// ---- kurulum modu ----
V.olay('dunya', dunya(false));
ok(body.classList.contains('kurulum-modu'), 'kurulu değilken kurulum modu');
ok((dugumler.get('k-renkler').innerHTML.match(/data-i="renk"/g) || []).length === 8, '8 renk seçeneği üretildi');
dugumler.get('k-ad').value = 'Aurelia';
cagrilar.length = 0;
V._islem('kur');
ok((cagri('kur') || [])[1] === 'Aurelia', 'kur düğmesi VT.kur("Aurelia", renk) çağırdı');

// ---- kurulu dünya ----
V.olay('dunya', dunya(true));
ok(!body.classList.contains('kurulum-modu'), 'kurulu olunca kurulum modu kapanır');
ok(dugumler.get('ust-gezegen').textContent === 'Aurelia', 'üst barda gezegen adı');
ok(dugumler.get('gz-ad').textContent === 'Aurelia', 'gezegen adı kartta');
ok(dugumler.get('ust-kaynaklar').innerHTML.indexOf('3.204') >= 0, 'üst barda kredi binlik ayraçla');
ok(dugumler.get('gz-kaynaklar').innerHTML.indexOf('Cevher') >= 0, 'kaynak kartları çizildi');
ok((dugumler.get('gz-binalar').innerHTML.match(/data-i="yukselt"/g) || []).length === 8, '8 bina satırı var');
ok(dugumler.get('gz-binalar').innerHTML.indexOf('Kışla') >= 0 && dugumler.get('gz-binalar').innerHTML.indexOf('Kale') >= 0, 'Kışla ve Kale listelendi');
ok(dugumler.get('gz-ozet').innerHTML.indexOf('Askerî güç') >= 0, 'özet kutuları var');
cagrilar.length = 0;
V._islem('yukselt', { 'data-b': '6' });
ok((cagri('yukselt') || [])[1] === 6, 'Yükselt düğmesi VT.yukselt(6) çağırıyor');

// ---- galaksi ----
V._islem('sekme', { 'data-s': 'galaksi' });
ok(!dugumler.get('sayfa-galaksi').classList.contains('gizli'), 'galaksi sayfası açıldı');
ok(dugumler.get('nav-galaksi').classList.contains('aktif'), 'alt menüde galaksi aktif');
ok(dugumler.get('gl-merkez').innerHTML.indexOf('Galaktik Merkez') >= 0, 'galaktik merkez kartı var');
ok(dugumler.get('gl-merkez').innerHTML.indexOf('HÜCUM PENCERESİ') >= 0 || dugumler.get('gl-merkez').innerHTML.indexOf('Koruma') >= 0, 'merkez hücum durumu gösterildi');
ok((dugumler.get('gl-liste').innerHTML.match(/data-i="yildiz-sec"/g) || []).length === 40, '40 yıldız listelendi');
ok(dugumler.get('gl-liste').innerHTML.indexOf('senin') >= 0, 'sahipli yıldız "senin" rozetiyle');

cagrilar.length = 0;
V._islem('yildiz-sec', { 'data-y': '5' });
ok(!dugumler.get('gl-secili').classList.contains('gizli'), 'yıldız seçilince detay kartı açıldı');
ok(dugumler.get('gl-secili').innerHTML.indexOf('Yildiz-5') >= 0, 'seçili yıldız detayı doğru');
ok(dugumler.get('gl-secili').innerHTML.indexOf('Ordu gönder') >= 0, 'ordu gönder düğmesi var');

// sahipli yıldız: maden stoğu, teslim ve kalış sayacı
V._islem('yildiz-sec', { 'data-y': '3' });
var sd = dugumler.get('gl-secili').innerHTML;
ok(sd.indexOf('Maden stoğu') >= 0 && sd.indexOf('1.664') >= 0, 'yıldız kartında maden stoğu gösterildi');
ok(sd.indexOf('Teslim bekliyor') >= 0 && sd.indexOf('120') >= 0, 'teslim bekleyen stok gösterildi');
ok(sd.indexOf('eve dönüş') >= 0, 'konuşlu ordunun eve dönüş sayacı gösterildi');
ok(dugumler.get('gl-liste').innerHTML.indexOf('stok 1.664') >= 0, 'yıldız listesinde stok rozeti var');
ok(dugumler.get('or-detay') !== null, 'ordu paneli hazır');

// ordu gönderme kaplaması
V._islem('ordu-ac', { 'data-gorev': 'yildiz', 'data-y': '5' });
ok(!dugumler.get('ordu-kaplama').classList.contains('gizli'), 'ordu kaplaması açıldı');
ok((dugumler.get('ok-birimler').innerHTML.match(/id="ok-a-/g) || []).length === 6, '6 birlik satırı var');
ok(dugumler.get('ok-ozet').innerHTML.indexOf('Yol') >= 0, 'yol süresi özeti');
idleriTara(dugumler.get('ok-birimler').innerHTML);
dugumler.get('ok-a-0').value = '5';
cagrilar.length = 0;
V._islem('ordu-gonder');
const oy = cagri('orduYolla');
ok(!!oy && oy[1] === 'yildiz' && oy[2] === '5' && oy[3] === '[5,0,0,0,0,0]', 'VT.orduYolla("yildiz","5","[5,0,...]") çağrıldı: ' + (oy || []).join('|'));
ok(dugumler.get('ordu-kaplama').classList.contains('gizli'), 'gönderince kaplama kapandı');

// ---- ordu sekmesi ----
V._islem('sekme', { 'data-s': 'ordu' });
idleriTara(dugumler.get('or-detay').innerHTML);
ok((dugumler.get('or-askerler').innerHTML.match(/data-i="asker-sec"/g) || []).length === 6, '6 asker kartı var');
ok(dugumler.get('or-detay').innerHTML.indexOf('Lejyoner') >= 0, 'asker detayı Lejyoner');
ok(dugumler.get('or-detay').innerHTML.indexOf('Kalkan Duvarı') >= 0, 'özel güç adı gösterildi');
ok(dugumler.get('or-ordular').innerHTML.indexOf('Saldır') >= 0, 'hedefteki ordu için Saldır düğmesi var');
ok(dugumler.get('or-ordular').innerHTML.indexOf('Geri çağır') >= 0, 'Geri çağır düğmesi var');
ok(dugumler.get('or-ordular').innerHTML.indexOf('konuşlu') >= 0 && dugumler.get('or-ordular').innerHTML.indexOf('sonra eve döner') >= 0,
  'konuşlu ordu satırında eve dönüş sayacı var');
cagrilar.length = 0;
V._islem('savas', { 'data-id': 'o1' });
ok((cagri('savas') || [])[1] === 'o1', 'Saldır düğmesi VT.savas("o1") çağırdı');
V._islem('asker-sec', { 'data-t': '2' });
idleriTara(dugumler.get('or-detay').innerHTML);
ok(dugumler.get('or-detay').innerHTML.indexOf('Muhafız') >= 0, 'asker seçimi değişti: Muhafız');
dugumler.get('or-adet').value = '3';
cagrilar.length = 0;
V._islem('asker-uret', { 'data-t': '2' });
const au = cagri('askerUret');
ok(!!au && au[1] === 'muhafiz' && au[2] === 3, 'VT.askerUret("muhafiz", 3) çağrıldı: ' + (au || []).join('|'));
V._islem('asker-yukselt', { 'data-t': '2' });
ok((cagri('askerYukselt') || [])[1] === 'muhafiz', 'VT.askerYukselt("muhafiz") çağrıldı');

// ---- pazar ----
V._islem('sekme', { 'data-s': 'pazar' });
ok(dugumler.get('pz-teklifler').innerHTML.indexOf('Borealis') >= 0, 'teklif listelendi');
ok(dugumler.get('pz-teklifler').innerHTML.indexOf('Kabul') >= 0, 'Kabul düğmesi var');
dugumler.get('tv-0').value = '50';
dugumler.get('ta-kredi').value = '200';
cagrilar.length = 0;
V._islem('teklif-ver');
ok(!!cagri('teklifVer'), 'VT.teklifVer çağrıldı');

// ---- sıralama ----
V._islem('sekme', { 'data-s': 'siralama' });
ok(dugumler.get('sr-liste').innerHTML.indexOf('Aurelia') >= 0, 'sıralamada oyuncu var');
ok(dugumler.get('sr-liste').innerHTML.indexOf('Güç') >= 0, 'askerî güç gösterildi');
ok(dugumler.get('sr-akis').innerHTML.indexOf('ele geçirdi') >= 0, 'akış listelendi');
V._islem('siralama-mod', { 'data-m': 'servet' });
ok(dugumler.get('sr-liste').innerHTML.indexOf('Servet') >= 0, 'servet sıralaması çizildi');

// ---- ağ ----
V._islem('sekme', { 'data-s': 'ag' });
ok(dugumler.get('ag-davet').textContent === 'VT1.ornek', 'davet kodu gösterildi');
ok(dugumler.get('ag-esler').innerHTML.indexOf('Borealis') >= 0, 'eş listesi var');
ok(dugumler.get('ag-tor-btn').getAttribute('data-i') === 'tor-ac', 'Tor düğmesi "başlat"');
V.olay('torDurum', { calisiyor: true, hazir: true, onion: 'abcd1234.onion', sure: 12, hata: '', gunluk: [] });
ok(dugumler.get('ag-tor').innerHTML.indexOf('abcd1234.onion') >= 0, 'Tor onion adresi gösterildi');
ok(dugumler.get('ag-tor-btn').getAttribute('data-i') === 'tor-kapat', 'Tor düğmesi "kapat" oldu');
cagrilar.length = 0;
V._islem('tor-kapat');
ok(!!cagri('torKapat'), 'VT.torKapat çağrıldı');
dugumler.get('ag-girdi').value = 'VT2.xyz';
V._islem('baglan');
ok((cagri('baglan') || [])[1] === 'VT2.xyz', 'VT.baglan("VT2.xyz") çağrıldı');

// ---- sohbet ----
V._islem('sekme', { 'data-s': 'sohbet' });
ok(dugumler.get('sh-liste').innerHTML.indexOf('Kristal kimde var?') >= 0, 'sohbet mesajı listelendi');
dugumler.get('sh-girdi').value = 'selam';
cagrilar.length = 0;
V._islem('sohbet-gonder');
ok((cagri('sohbet') || [])[1] === 'selam', 'VT.sohbet("selam") çağrıldı');

// ---- güncelleme ----
V.olay('guncelleme', { kod: 20010, ad: '2.0.1', url: 'https://github.com/x/y/releases/download/v2.0.1/VoidTraders-2.0.1.apk', sha256: 'abc', notlar: 'Düzeltmeler', imza: 'x' });
ok(!dugumler.get('guncelleme-kaplama').classList.contains('gizli'), 'güncelleme kaplaması açıldı');
ok(dugumler.get('gn-surum').textContent.indexOf('2.0.1') >= 0, 'sürüm yazıldı');
V.olay('guncelleme', { asama: 'indiriliyor', yuzde: 42 });
ok(dugumler.get('gn-cubuk-ic').style.width === '42%', 'indirme çubuğu %42');
V.olay('guncelleme', { asama: 'indirildi', yuzde: 100 });
ok(dugumler.get('gn-btn').getAttribute('data-i') === 'guncelleme-kur', 'indirilince düğme "Kur" oldu');
cagrilar.length = 0;
V._islem('guncelleme-kur');
ok(!!cagri('guncellemeKur'), 'VT.guncellemeKur çağrıldı');
V.olay('guncelleme', { asama: 'izin', mesaj: 'İzin gerekiyor' });
ok(dugumler.get('gn-durum').textContent.indexOf('İzin') >= 0, 'izin mesajı gösterildi');
cagrilar.length = 0;
V._islem('guncelleme-indir');
ok(!!cagri('guncellemeIndir'), 'VT.guncellemeIndir çağrıldı');

// ---- bilgi / geri ----
V.olay('bilgi', { seviye: 'uyari', metin: 'Test mesajı' });
ok(dugumler.get('toast').textContent === 'Test mesajı', 'toast mesajı gösterildi');
V._islem('ayarlar');
ok(!dugumler.get('ayar-kaplama').classList.contains('gizli'), 'ayarlar açıldı');
ok(V.geri() === true, 'geri tuşu ayarları kapattı');
ok(dugumler.get('ayar-kaplama').classList.contains('gizli'), 'ayarlar kapandı');
ok(V.geri() === false, 'açık kaplama yokken geri false');

console.log();
console.log('SONUC: ' + gecen + ' gecti, ' + kalan + ' kaldi');
if (kalan > 0) process.exit(1);
