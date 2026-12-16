/* Void Traders — arayüz duman testi (bağımlılıksız mini DOM, node ile çalışır).
   Kullanım: node tools/ui_test.js */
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

// ---------------- sahte canvas bağlamı ----------------
function ctxYap() {
  const hedef = { canvas: null };
  return new Proxy(hedef, {
    get(t, p) {
      if (p in t) return t[p];
      if (typeof p === 'string' && p.indexOf('create') === 0) {
        return function () { return { addColorStop() {} }; };
      }
      return function () {};
    },
    set(t, p, v) { t[p] = v; return true; }
  });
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
    width: 0,
    height: 0,
    clientWidth: 380,
    clientHeight: 240,
    scrollTop: 0,
    scrollHeight: 1200,
    style: {},
    getContext() { if (!el.__ctx) el.__ctx = ctxYap(); return el.__ctx; },
    addEventListener(ad, f) { (din[ad] = din[ad] || []).push(f); },
    removeEventListener() {},
    getAttribute(a) { return a in oz ? oz[a] : null; },
    setAttribute(a, v) { oz[a] = String(v); },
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

// statik id'leri ve sınıflarını topla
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

const body = Dugum('body', '');
const documentStub = {
  readyState: 'complete',
  body: body,
  documentElement: body,
  getElementById: (id) => dugumler.get(id) || null,
  createElement: (t) => Dugum(null, ''),
  addEventListener: () => {},
  querySelectorAll: () => [],
};

// ---------------- VT köprüsü sahtesi ----------------
const cagrilar = [];
function cagriAdlari() { return cagrilar.map((c) => c[0]); }
function cagri(ad) { return cagrilar.find((c) => c[0] === ad); }
function kayit(ad) {
  return function () {
    const a = Array.prototype.slice.call(arguments);
    cagrilar.push([ad].concat(a));
    return null;
  };
}
const VT = {};
['kur', 'adDegistir', 'galaksiDegistir', 'baglan', 'yukselt', 'teklifVer', 'teklifKabul',
  'teklifIptal', 'sohbet', 'paktOner', 'paktKabul', 'paktRet', 'paktBoz', 'portAc',
  'wifiTarama', 'wifiBaglan', 'wifiKes', 'guncellemeDenetle', 'guncellemeAc', 'titret',
  'kopyala'].forEach((ad) => { VT[ad] = kayit(ad); });

let baslangicDurumu = { ben: { id: 'a1b2c3d4e5f6a7b8', ad: 'Aurelia', galaksi: 'Nebula-1234', renk: 0, port: 41888, dis: null, davet: 'VT1.ornek', surum: '1.0.0', kod: 10000, kurulu: false, yerel: ['192.168.1.10:41888'] }, dugumler: [], paktlar: [], teklifler: [], sohbet: [], esler: [], bekleyen: { kabuller: [], imzalar: [], paktlar: [] }, akis: [], olaySayisi: 0, saat: Date.now() };
VT.durum = () => JSON.stringify(baslangicDurumu);
VT.bilgi = () => JSON.stringify({ surum: '1.0.0', kod: 10000, wifiIzin: false, wifiDurum: 'Hazır', wifiCihazlar: '[]' });

// ---------------- çalışma alanı ----------------
let kareHakki = 6;
const sandbox = {
  console,
  document: documentStub,
  VT,
  setTimeout, clearTimeout, setInterval, clearInterval,
  performance: { now: () => Date.now() },
  requestAnimationFrame: function (f) { if (kareHakki-- > 0) f(16); return 1; },
  cancelAnimationFrame: function () {},
  devicePixelRatio: 2,
  innerWidth: 400, innerHeight: 800,
  addEventListener: () => {},
  JSON, Math, Date, Number, String, Array, parseInt, isNaN, RegExp, Object, Boolean,
};
sandbox.window = sandbox;
vm.createContext(sandbox);
const js = fs.readFileSync(path.join(kok, 'app', 'assets', 'ui', 'uygulama.js'), 'utf8');
vm.runInContext(js, sandbox, { filename: 'uygulama.js' });

const V = sandbox.__vt;
ok(!!V && typeof V.olay === 'function', 'window.__vt.olay tanımlı');
ok(typeof V.geri === 'function', 'window.__vt.geri tanımlı');
ok(documentStub.body.__din.click && documentStub.body.__din.click.length === 1, 'gövdeye tek tıklama dinleyicisi bağlandı');

const kurulum = dugumler.get('ekran-kurulum');
const ana = dugumler.get('ekran-ana');
ok(!kurulum.classList.contains('gizli'), 'kurulu değilken kurulum ekranı görünür');
ok(ana.classList.contains('gizli'), 'kurulu değilken ana ekran gizli');
ok((dugumler.get('k-renkler').innerHTML.match(/data-i="renk"/g) || []).length === 8, '8 renk seçeneği üretildi');

// ---------------- kurulu dünya durumu ----------------
function dunya(oz) {
  const simdi = Date.now();
  const temel = {
    ben: { id: 'a1b2c3d4e5f6a7b8', ad: 'Aurelia', galaksi: 'Nebula-1234', renk: 0, port: 41888, dis: '88.10.20.30:41888', davet: 'VT1.davetkodu', surum: '1.0.0', kod: 10000, kurulu: true, yerel: ['192.168.1.10:41888'] },
    dugumler: [
      { id: 'a1b2c3d4e5f6a7b8', ad: 'Aurelia', renk: 0, kredi: 3204, kaynak: [512, 468, 370, 240, 180], bina: [2, 3, 1, 1, 1, 1], sonTs: simdi, kap: 900, oran: [48, 72, 24, 24, 24], gelir: 12, toplamBina: 9, servet: 3204 + 512 * 2 + 468 * 3 + 370 * 5 + 240 * 9 + 180 * 16, cevrimici: true, ben: true, paktlar: ['Yıldız Paktı'] },
      { id: 'b2c3d4e5f6a7b8c9', ad: 'Borealis', renk: 2, kredi: 2809, kaynak: [674, 500, 500, 300, 200], bina: [1, 1, 1, 1, 1, 1], sonTs: simdi, kap: 900, oran: [24, 24, 24, 24, 24], gelir: 9, toplamBina: 6, servet: 2600, cevrimici: true, ben: false, paktlar: ['Yıldız Paktı'] },
      { id: 'c3d4e5f6a7b8c9d0', ad: 'Cygnus', renk: 4, kredi: 3450, kaynak: [550, 500, 500, 300, 200], bina: [1, 1, 1, 1, 1, 1], sonTs: simdi, kap: 900, oran: [24, 24, 24, 24, 24], gelir: 9, toplamBina: 6, servet: 5000, cevrimici: false, ben: false, paktlar: [] }
    ],
    paktlar: [{ id: 'p1', a: 'a1b2c3d4e5f6a7b8', b: 'b2c3d4e5f6a7b8c9', ad: 'Yıldız Paktı', renk: 3, ts: simdi - 60000, bozuk: false, bozTs: 0 }],
    teklifler: [
      { t: 'teklif', id: 'o1', ts: simdi, n: 'b2c3d4e5f6a7b8c9', ad: 'Borealis', ver: { kredi: 0, r: [100, 0, 0, 0, 0] }, al: { kredi: 250, r: [0, 0, 0, 0, 0] }, bitis: simdi + 420000 },
      { t: 'teklif', id: 'o2', ts: simdi, n: 'a1b2c3d4e5f6a7b8', ad: 'Aurelia', ver: { kredi: 0, r: [0, 0, 0, 0, 40] }, al: { kredi: 700, r: [0, 0, 0, 0, 0] }, bitis: simdi + 300000 }
    ],
    sohbet: [
      { t: 'sohbet', id: 's1', ts: simdi - 120000, n: 'b2c3d4e5f6a7b8c9', ad: 'Borealis', m: 'Kristal kimde var?' },
      { t: 'sohbet', id: 's2', ts: simdi - 60000, n: 'a1b2c3d4e5f6a7b8', ad: 'Aurelia', m: 'Bende 180 <kaldı>' }
    ],
    esler: [{ n: 'b2c3d4e5f6a7b8c9', ad: 'Borealis', ip: '192.168.1.22', port: 41888, yon: 'gelen', son: simdi }],
    bekleyen: {
      kabuller: [{ id: 'k1', oid: 'o9', hedef: 'c3d4e5f6a7b8c9d0', ad: 'Cygnus', ts: simdi }],
      imzalar: [],
      paktlar: [{ id: 'pk9', yon: 'gelen', karsi: 'c3d4e5f6a7b8c9d0', karsiAd: 'Cygnus', ad: 'Üçlü Pakt', ts: simdi }]
    },
    akis: [
      { ts: simdi - 5000, tur: 'yukselt', metin: 'Aurelia · Maden sv. 2' },
      { ts: simdi - 120000, tur: 'ticaret', metin: 'Aurelia ↔ Borealis: 100 Cevher ↔ 250 ₡' }
    ],
    olaySayisi: 12,
    saat: simdi
  };
  if (oz) Object.keys(oz).forEach((k) => { temel[k] = oz[k]; });
  return temel;
}

V.olay('dunya', dunya());
ok(kurulum.classList.contains('gizli'), 'kurulu olunca kurulum gizlenir');
ok(!ana.classList.contains('gizli'), 'kurulu olunca ana ekran görünür');
ok(dugumler.get('ust-galaksi').textContent.indexOf('Nebula-1234') === 0, 'üst barda galaksi adı: ' + dugumler.get('ust-galaksi').textContent);
ok(dugumler.get('gz-ad').textContent === 'Aurelia', 'gezegen adı hero başlığında');
ok(dugumler.get('gz-kaynaklar').innerHTML.indexOf('Cevher') >= 0 && dugumler.get('gz-kaynaklar').innerHTML.indexOf('+48/dk') >= 0, 'kaynak kartları üretimle çizildi');
ok(dugumler.get('gz-servet').innerHTML.indexOf('3.204') >= 0, 'kredi binlik ayraçla yazıldı');
ok((dugumler.get('gz-binalar').innerHTML.match(/data-i="yukselt"/g) || []).length === 6, '6 bina satırı ve yükselt düğmeleri var');
ok(dugumler.get('gz-binalar').innerHTML.indexOf('Maden') >= 0 && dugumler.get('gz-binalar').innerHTML.indexOf('Sv. 2') >= 0, 'Maden sv.2 görünüyor');
ok(dugumler.get('gz-uyeler').innerHTML.indexOf('1 eş bağlı') >= 0, 'hero rozetinde eş sayısı');
ok(dugumler.get('gz-uyeler').innerHTML.indexOf('Yıldız Paktı') >= 0, 'hero rozetinde ittifak');

// yükselt tıklaması
cagrilar.length = 0;
V._islem('yukselt', { 'data-b': '1' });
ok(cagrilar.length === 1 && cagrilar[0][0] === 'yukselt' && cagrilar[0][1] === 1, 'Yükselt düğmesi VT.yukselt(1) çağırıyor');

// ---------------- pazar ----------------
V._sekme('pazar');
ok(dugumler.get('sayfa-pazar').classList.contains('gizli') === false, 'pazar sayfası açıldı');
ok(dugumler.get('nav-pazar').classList.contains('aktif') && !dugumler.get('nav-gezegen').classList.contains('aktif'), 'alt menüde pazar aktif');
const pzT = dugumler.get('pz-teklifler').innerHTML;
ok(pzT.indexOf('Borealis') >= 0 && pzT.indexOf('Kabul et') >= 0, 'başkasının teklifi Kabul et düğmesiyle listelendi');
ok(pzT.indexOf('Aurelia (sen)') >= 0 && pzT.indexOf('İptal et') >= 0, 'kendi teklifin İptal et düğmesiyle listelendi');
ok(pzT.indexOf('100 Cevher') >= 0 && pzT.indexOf('250 ₡') >= 0, 'teklif miktarları okunur yazıldı');
ok(dugumler.get('pz-bekleyen').innerHTML.indexOf('Cygnus teklifini kabul etti') >= 0, 'bekleyen kabul işlemi gösterildi');
ok(dugumler.get('pz-teklifler').innerHTML.indexOf('kalan 7 dk') >= 0 || dugumler.get('pz-teklifler').innerHTML.indexOf('kalan 6 dk') >= 0, 'teklif kalan süresi gösterildi');

// teklif formu
dugumler.get('tv-0').value = '50';
dugumler.get('ta-kredi').value = '200';
dugumler.get('tv-kredi').value = '0';
dugumler.get('ta-0').value = '0';
cagrilar.length = 0;
V._islem('teklif-ver');
const tvCall = cagri('teklifVer');
ok(!!tvCall, 'teklif formu VT.teklifVer çağırdı');
if (tvCall) {
  const ver = JSON.parse(tvCall[1]);
  const al = JSON.parse(tvCall[2]);
  ok(ver.r[0] === 50 && ver.kredi === 0, 'verilen miktar doğru: ' + tvCall[1]);
  ok(al.kredi === 200 && al.r[0] === 0, 'istenen miktar doğru: ' + tvCall[2]);
}
ok(dugumler.get('tv-0').value === '' && dugumler.get('ta-kredi').value === '', 'form gönderimden sonra temizlendi');

// boş teklif engeli
cagrilar.length = 0;
V._islem('teklif-ver');
ok(cagriAdlari().indexOf('teklifVer') < 0, 'boş teklif gönderilmedi');
ok(dugumler.get('toast').textContent.indexOf('sıfır olamaz') >= 0, 'boş teklif için uyarı toastı');

// kabul / iptal
cagrilar.length = 0;
V._islem('teklif-kabul', { 'data-id': 'o1' });
V._islem('teklif-iptal', { 'data-id': 'o2' });
ok(!!cagri('teklifKabul') && cagri('teklifKabul')[1] === 'o1', 'Kabul et VT.teklifKabul(o1) çağırdı');
ok(!!cagri('teklifIptal') && cagri('teklifIptal')[1] === 'o2', 'İptal et VT.teklifIptal(o2) çağırdı');

// ---------------- galaksi ----------------
V._sekme('galaksi');
const gl = dugumler.get('gl-siralama').innerHTML;
const iCygnus = gl.indexOf('Cygnus');
const iAurelia = gl.indexOf('Aurelia');
ok(iCygnus >= 0 && iAurelia >= 0, 'sıralamada gezegenler var');
ok(dugumler.get('gl-siralama').innerHTML.indexOf('₡ servet') >= 0, 'servet sütunu var');
ok(gl.indexOf('İttifak') >= 0, 'ittifaksız gezegende İttifak düğmesi var');
ok(gl.indexOf('data-i="pakt-oner-ac" data-n="c3d4e5f6a7b8c9d0"') >= 0, 'İttifak düğmesi doğru düğümü hedefliyor');
ok(gl.indexOf('İttifak') >= 0 && gl.indexOf('data-n="b2c3d4e5f6a7b8c9"') < 0, 'zaten müttefik olan gezegende İttifak düğmesi yok');
const gp = dugumler.get('gl-paktlar').innerHTML;
ok(gp.indexOf('Yıldız Paktı') >= 0 && gp.indexOf('data-i="pakt-boz"') >= 0, 'aktif ittifak ve Boz düğmesi var');
ok(gp.indexOf('Gelen öneri') >= 0 && gp.indexOf('Kabul et') >= 0 && gp.indexOf('Reddet') >= 0, 'gelen ittifak önerisi kabul/red düğmeleriyle');
ok(dugumler.get('gl-akis').innerHTML.indexOf('100 Cevher') >= 0, 'galaksi akışı listelendi');

cagrilar.length = 0;
V._islem('pakt-kabul', { 'data-id': 'pk9' });
ok(!!cagri('paktKabul') && cagri('paktKabul')[1] === 'pk9', 'İttifak kabulü VT.paktKabul(pk9)');
cagrilar.length = 0;
V._islem('pakt-boz', { 'data-id': 'p1' });
ok(!!cagri('paktBoz') && cagri('paktBoz')[1] === 'p1', 'İttifak bozma VT.paktBoz(p1)');

// ittifak önerisi kaplaması
V._islem('pakt-oner-ac', { 'data-n': 'c3d4e5f6a7b8c9d0', 'data-ad': 'Cygnus' });
ok(!dugumler.get('pakt-kaplama').classList.contains('gizli'), 'ittifak kaplaması açıldı');
ok(dugumler.get('pk-baslik').textContent.indexOf('Cygnus') >= 0, 'kaplama başlığında hedef adı');
dugumler.get('pk-ad').value = 'Üçlü Pakt';
cagrilar.length = 0;
V._islem('pakt-oner-gonder');
ok(!!cagri('paktOner') && cagri('paktOner')[1] === 'c3d4e5f6a7b8c9d0' && cagri('paktOner')[2] === 'Üçlü Pakt', 'VT.paktOner(hedef, ad) çağrıldı: ' + JSON.stringify(cagri('paktOner')));
ok(dugumler.get('pakt-kaplama').classList.contains('gizli'), 'öneri sonrası kaplama kapandı');

// ---------------- ağ ----------------
V._sekme('ag');
ok(dugumler.get('ag-davet').textContent === 'VT1.davetkodu', 'davet kodu gösterildi');
ok(dugumler.get('ag-adresler').innerHTML.indexOf('192.168.1.10:41888') >= 0, 'yerel adres listelendi');
ok(dugumler.get('ag-adresler').innerHTML.indexOf('88.10.20.30:41888') >= 0, 'dış adres listelendi');
ok(dugumler.get('ag-esler').innerHTML.indexOf('Borealis') >= 0 && dugumler.get('ag-esler').innerHTML.indexOf('192.168.1.22:41888') >= 0, 'eş listesi dolu');
ok(dugumler.get('ag-es-adet').textContent === '1 eş', 'eş adedi yazıldı');

cagrilar.length = 0;
V._islem('davet-kopyala');
ok(!!cagri('kopyala') && cagri('kopyala')[1] === 'VT1.davetkodu', 'kopyala VT.kopyala(davet)');
cagrilar.length = 0;
V._islem('port-ac');
ok(!!cagri('portAc'), 'UPnP düğmesi VT.portAc çağırdı');
cagrilar.length = 0;
dugumler.get('ag-girdi').value = 'VT1.baskadavet';
V._islem('baglan');
ok(!!cagri('baglan') && cagri('baglan')[1] === 'VT1.baskadavet', 'bağlan VT.baglan(davet) çağırdı');
ok(dugumler.get('ag-girdi').value === '', 'bağlan girdisi temizlendi');

cagrilar.length = 0;
V._islem('wifi-tara');
ok(!!cagri('wifiTarama'), 'Wi‑Fi Direct tarama çağrıldı');
V.olay('wifiDurum', 'Taranıyor…');
ok(dugumler.get('ag-wifi-durum').textContent === 'Taranıyor…', 'wifi durum metni güncellendi');
V.olay('wifiListe', [{ mac: 'AA:BB:CC:DD:EE:FF', ad: 'Galaxy S23', durum: 'uygun' }]);
ok(dugumler.get('ag-wifi-liste').innerHTML.indexOf('Galaxy S23') >= 0 && dugumler.get('ag-wifi-liste').innerHTML.indexOf('data-mac="AA:BB:CC:DD:EE:FF"') >= 0, 'wifi cihaz listesi çizildi');
cagrilar.length = 0;
V._islem('wifi-baglan', { 'data-mac': 'AA:BB:CC:DD:EE:FF' });
ok(!!cagri('wifiBaglan') && cagri('wifiBaglan')[1] === 'AA:BB:CC:DD:EE:FF', 'wifi bağlan MAC ile çağrıldı');

// ---------------- sohbet ----------------
V._sekme('sohbet');
const sh = dugumler.get('sh-liste').innerHTML;
ok(sh.indexOf('Kristal kimde var?') >= 0, 'sohbet mesajı listelendi');
ok(sh.indexOf('Bende 180 &lt;kaldı&gt;') >= 0, 'sohbet mesajı HTML kaçışlı yüzdürüldü');
ok(sh.indexOf('sh-mesaj ben') >= 0, 'kendi mesajı ayrı sınıfla');
dugumler.get('sh-girdi').value = 'Merhaba galaksi';
cagrilar.length = 0;
V._islem('sohbet-gonder');
ok(!!cagri('sohbet') && cagri('sohbet')[1] === 'Merhaba galaksi', 'VT.sohbet mesajı gönderildi');
ok(dugumler.get('sh-girdi').value === '', 'sohbet girdisi temizlendi');

// ---------------- ayarlar ----------------
cagrilar.length = 0;
V._islem('ayarlar');
ok(!dugumler.get('ayar-kaplama').classList.contains('gizli'), 'ayarlar kaplaması açıldı');
ok(dugumler.get('ay-ad').value === 'Aurelia' && dugumler.get('ay-galaksi').value === 'Nebula-1234', 'ayar alanları dolu');
ok(dugumler.get('ay-bilgi').textContent.indexOf('v1.0.0') >= 0, 'ayarlarda sürüm bilgisi');
dugumler.get('ay-ad').value = 'Aurelia-2';
dugumler.get('ay-galaksi').value = 'Nebula-9999';
V._islem('ayar-kaydet');
ok(cagrilar.some((c) => c[0] === 'adDegistir' && c[1] === 'Aurelia-2'), 'VT.adDegistir çağrıldı');
ok(cagrilar.some((c) => c[0] === 'galaksiDegistir' && c[1] === 'Nebula-9999'), 'VT.galaksiDegistir çağrıldı');
ok(dugumler.get('ayar-kaplama').classList.contains('gizli'), 'kayıttan sonra ayarlar kapandı');
cagrilar.length = 0;
V._islem('ayarlar');
V._islem('guncelleme-denetle');
ok(cagrilar.some((c) => c[0] === 'guncellemeDenetle'), 'güncelleme denetimi çağrıldı');
V._islem('ayar-kapat');

// ---------------- bilgi toast ----------------
V.olay('bilgi', { seviye: 'uyari', metin: 'Yetersiz Kristal' });
ok(dugumler.get('toast').textContent === 'Yetersiz Kristal', 'toast metni yazıldı');
ok(dugumler.get('toast').className.indexOf('uyari') >= 0 && dugumler.get('toast').className.indexOf('acik') >= 0, 'toast uyarı sınıfıyla görünür');
V.olay('bilgi', { seviye: 'iyi', metin: 'Ticaret tamamlandı' });
ok(dugumler.get('toast').className.indexOf('iyi') >= 0, 'toast iyi sınıfı');

// ---------------- zorunlu güncelleme ----------------
ok(V._durum() !== null, 'durum hâlâ bellekte');
V.olay('guncelleme', { kod: 10001, ad: '1.0.1', url: 'https://github.com/Obrix-rgb/void-traders/releases/download/v1.0.1/VoidTraders-1.0.1.apk', notlar: '• Düzeltmeler\n• Yeni özellikler', zorunlu: true });
ok(!dugumler.get('guncelleme-kaplama').classList.contains('gizli'), 'zorunlu güncelleme kaplaması açıldı');
ok(dugumler.get('gn-notlar').textContent.indexOf('Düzeltmeler') >= 0, 'sürüm notları gösterildi');
ok(dugumler.get('gn-surum').textContent.indexOf('1.0.1') >= 0, 'sürüm adı gösterildi');
ok(V.geri() === true, 'güncelleme kaplaması açıkken geri tuşu kaplamayı kapatmaz');
ok(!dugumler.get('guncelleme-kaplama').classList.contains('gizli'), 'güncelleme kaplaması hâlâ açık');
cagrilar.length = 0;
V._islem('guncelleme-ac');
ok(!!cagri('guncellemeAc'), 'GitHub indirme düğmesi VT.guncellemeAc çağırdı');

// ---------------- geri davranışı (kaplama yokken) ----------------
dugumler.get('guncelleme-kaplama').classList.add('gizli'); // yeni sürüm kurulmuş gibi
V.olay('dunya', dunya());
V._sekme('pazar');
ok(V.geri() === true, 'pazardayken geri → gezegene döndü');
ok(!dugumler.get('sayfa-gezegen').classList.contains('gizli'), 'gezegen sayfası görünür');

// ---------------- kur(kurulum) eylemi ----------------
dugumler.get('k-ad').value = '';
cagrilar.length = 0;
V._islem('kur');
ok(cagriAdlari().indexOf('kur') < 0, 'boş adla kur çağrılmadı');
dugumler.get('k-ad').value = 'Yeni Dünya';
cagrilar.length = 0;
V._islem('renk', { 'data-r': '3' });
V._islem('kur');
ok(!!cagri('kur') && cagri('kur')[1] === 'Yeni Dünya' && cagri('kur')[2] === 3, 'VT.kur(ad, renk) çağrıldı: ' + JSON.stringify(cagri('kur')));

// ---------------- geri: kaplama yokken gezegen sekmesi ----------------
V.olay('dunya', dunya());
V._sekme('gezegen');
ok(V.geri() === false, 'gezegen sekmesinde geri → uygulamadan çıkış');

// ---------------- kaplamalar açıkken geri ----------------
V._islem('ayarlar');
ok(V.geri() === true && dugumler.get('ayar-kaplama').classList.contains('gizli'), 'ayarlar açıkken geri ayarları kapatır');
V._islem('pakt-oner-ac', { 'data-n': 'c3d4e5f6a7b8c9d0', 'data-ad': 'Cygnus' });
ok(V.geri() === true && dugumler.get('pakt-kaplama').classList.contains('gizli'), 'ittifak kaplaması açıkken geri kapatır');
V._sekme('pazar');
V.olay('guncelleme', { kod: 10001, ad: '1.0.1', url: 'https://github.com/Obrix-rgb/void-traders/releases/download/v1.0.1/VoidTraders-1.0.1.apk', notlar: 'x', zorunlu: true });
ok(V.geri() === true && !dugumler.get('guncelleme-kaplama').classList.contains('gizli'), 'güncelleme kaplaması geri ile kapanmaz');

// ---------------- boş dünya (tek oyuncu) ----------------
V.olay('dunya', dunya({
  dugumler: [dunya().dugumler[0]],
  paktlar: [], teklifler: [], sohbet: [], esler: [],
  bekleyen: { kabuller: [], imzalar: [], paktlar: [] }, akis: []
}));
V._sekme('pazar');
ok(dugumler.get('pz-teklifler').innerHTML.indexOf('Açık teklif yok') >= 0, 'boş pazarda açıklama kutusu');
ok(dugumler.get('pz-bekleyen').innerHTML.indexOf('bekleyen işlem yok') >= 0, 'boş bekleyen açıklaması');
V._sekme('galaksi');
ok(dugumler.get('gl-paktlar').innerHTML.indexOf('Henüz ittifak yok') >= 0, 'boş ittifak açıklaması');
V._sekme('ag');
ok(dugumler.get('ag-esler').innerHTML.indexOf('Henüz kimse bağlanmadı') >= 0, 'boş eş açıklaması');
V._sekme('sohbet');
ok(dugumler.get('sh-liste').innerHTML.indexOf('Henüz mesaj yok') >= 0, 'boş sohbet açıklaması');

console.log();
console.log('SONUC: ' + gecen + ' gecti, ' + kalan + ' kaldi');
if (kalan > 0) process.exit(1);
