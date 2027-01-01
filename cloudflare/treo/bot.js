// Bot treo up đệ tử cho 1 tài khoản của chính mình, chạy trong Durable Object (bản đầy đủ; tools/treo-ca-nhan/treo.py là bản chạy tại máy, không có acc cho đậu, xin đậu, tàu vũ trụ).
import { connect } from 'cloudflare:sockets';
import mapsText from './maps.json';

export const MAPS = JSON.parse(mapsText);
const PHIEN_BAN = 'j2me|2.4.6', NPC_DAU_THAN = 4;
const GOI_LON = new Set([-32, -66, -74, 11, -67, -87, 66, 12]); // gói có độ dài 3 byte
const DAU = [13, 60, 61, 62, 63, 64, 65, 352, 523, 595, 1715], CAPSULE = [194, 193];
/** Trạm tàu vũ trụ: map -> [NPC lái tàu, x, y, tên hành tinh trong menu]. */
const TRAM = { 24: [10, 516, 336, 'trái đất'], 25: [11, 348, 336, 'namếc'], 26: [12, 228, 336, 'xayda'] };
const utf = new TextEncoder(), giai = new TextDecoder();
const gio = () => new Date(Date.now() + 7 * 3600e3).toISOString().slice(11, 19); // giờ Việt Nam

export class Dung extends Error {} // dừng hẳn, báo lý do
class Xong extends Dung {} // tới mốc tự dừng, không phải lỗi
class TuChoi extends Error {} // máy chủ không cho vào (thông báo của game)
class RotMang extends Error {} // đang chơi thì mất kết nối
class KhongNoi extends Error {} // chưa nối được tới máy chủ (bảo trì, mạng)

class Doc {
  constructor(d) { this.d = d; this.v = new DataView(d.buffer, d.byteOffset, d.byteLength); this.p = 0; }
  b() { return this.v.getInt8(this.p++); }
  ub() { return this.v.getUint8(this.p++); }
  h() { this.p += 2; return this.v.getInt16(this.p - 2); }
  i() { this.p += 4; return this.v.getInt32(this.p - 4); }
  q() { this.p += 8; return Number(this.v.getBigInt64(this.p - 8)); }
  s() {
    const n = this.v.getUint16(this.p); this.p += 2;
    if (this.p + n > this.d.length) throw new RangeError('chuỗi quá dài');
    this.p += n; return giai.decode(this.d.subarray(this.p - n, this.p));
  }
  lap(n, f) { const l = []; for (let i = 0; i < n; i++) l.push(f()); return l; }
}

const hex = d => [...d].map(x => x.toString(16).padStart(2, '0')).join('');

/** goi('bhis', ...): ghép byte / short / int / chuỗi. */
function goi(kieu, ...a) {
  const o = [];
  [...kieu].forEach((k, j) => {
    const v = a[j];
    if (k === 's') { const e = utf.encode(v); o.push(e.length >> 8, e.length & 255, ...e); }
    else for (let n = { b: 0, h: 8, i: 24 }[k]; n >= 0; n -= 8) o.push((v >> n) & 255);
  });
  return Uint8Array.from(o);
}

function docDo(r, fid, fpr) {
  const id = r.h(); if (id === -1) return null;
  const sl = r.i(); r.s(); r.s(); r.lap(r.ub(), () => { r[fid](); r[fpr](); });
  return [id, sl];
}

const KIEU = [['h', 'i'], ['ub', 'i'], ['h', 'h'], ['ub', 'h']];

/** Gói -36: các bản client khác nhau ở cỡ mã / giá trị chỉ số, lấy cách đọc vừa khít độ dài gói. */
export function docTui(d) {
  for (const k of KIEU) {
    try { const r = new Doc(d); r.b(); const t = r.lap(r.ub(), () => docDo(r, ...k)); if (r.p === d.length) return [t, k]; } catch { /* thử cách khác */ }
  }
  throw new Error('không đọc được túi đồ');
}

/** Túi đồ nằm trong gói nhân vật (-30/0), r đang ở sau tên: đúng cách đọc thì đồ mặc, túi, rương đều hợp lệ. null nếu không đọc được. */
export function docTuiNhanVat(r) {
  const p0 = r.p;
  for (const k of KIEU) {
    try {
      r.p = p0 + 2 + 8 + 2 + 2 + 1; const n = r.ub(); r.p += 2 * n + 8 + 4 + 4; // cờ, sức mạnh, hành tinh, kỹ năng, vàng / ngọc
      const [, tui, ruong] = r.lap(3, () => r.lap(r.ub(), () => { const o = docDo(r, ...k); if (o && (o[0] < 0 || o[1] < 0)) throw new RangeError(); return o; }));
      return [tui, k, ruong];
    } catch { /* thử cách khác */ }
  }
  return null;
}

/** Danh sách map phải qua khi đi bộ bằng cổng, null nếu không tới được. */
export function duongDi(tu, den) {
  const truoc = new Map([[tu, null]]), q = [tu];
  for (const m of q) {
    if (m === den) { const kq = []; for (let x = m; truoc.get(x) !== null; x = truoc.get(x)) kq.unshift(x); return kq; }
    for (const c of MAPS[m]?.cong || []) if (MAPS[c[7]] && !truoc.has(c[7])) { truoc.set(c[7], m); q.push(c[7]); }
  }
  return null;
}

export const dsMap = () => Object.fromEntries([21, 22, 23].map(h => [MAPS[h].ten,
  Object.keys(MAPS).map(Number).filter(i => ![21, 22, 23].includes(i) && duongDi(h, i)).map(i => [i, MAPS[i].ten])]));

/** 1 kết nối: gửi / nhận gói và giữ trạng thái đọc được. */
class Game {
  cacGoi = []; goiHong = null; daTai = new Set();
  key = null; kr = 0; kw = 0; dut = null; map = null; lanMap = 0; hp = 1; hpmax = 1; tui = []; ruong = []; coTui = false; id = 0; bang = null; xin = null; kieu = ['h', 'i']; hanhTinh = 0; ten = ''; coNv = false; chet = false;
  de = null; cay = null; menuCay = null; menuNpc = null; capsule = null; gan = []; captcha = false; tin = []; hopThoai = null; dem = new Uint8Array(0);

  async noi(host, port) {
    try {
      this.sk = connect({ hostname: host, port }); this.sk.closed.catch(() => {});
      this.w = this.sk.writable.getWriter(); this.r = this.sk.readable.getReader();
      let hen; await Promise.race([this.sk.opened, new Promise((_, loi) => { hen = setTimeout(() => loi(new Error('quá 15 giây không trả lời')), 15000); })]).finally(() => clearTimeout(hen));
      this.gui(-27);
      let hen2; const [cmd, d] = await Promise.race([this.nhan(), new Promise((_, loi) => { hen2 = setTimeout(() => loi(new Error('máy chủ không trả lời')), 15000); })]).finally(() => clearTimeout(hen2));
      if (cmd !== -27) throw new Dung('máy chủ không trả lời như mong đợi');
      const k = [d[1]]; for (let i = 1; i < d[0]; i++) k.push(d[1 + i] ^ k[i - 1]);
      this.key = k;
    } catch (e) { this.dong(); throw e instanceof Dung ? e : new KhongNoi(e.message); }
    this.vong();
  }

  dong() { this.dut ||= 'đã đóng'; try { this.sk?.close().catch(() => {}); } catch { /* đã đóng */ } }
  xor(b, lop) { if (this.key) for (let i = 0; i < b.length; i++) { b[i] ^= this.key[this[lop]]; this[lop] = (this[lop] + 1) % this.key.length; } return b; }

  gui(cmd, d = new Uint8Array(0)) {
    if (this.dut) return;
    const o = new Uint8Array(3 + d.length); o.set([cmd & 255, d.length >> 8, d.length & 255]); o.set(d, 3);
    this.w.write(this.xor(o, 'kw')).catch(e => { this.dut ||= e.message; });
  }

  async tho(n) {
    const phan = []; let co = this.dem.length; if (co) phan.push(this.dem);
    while (co < n) { const { value, done } = await this.r.read(); if (done) throw new Error('máy chủ ngắt kết nối'); phan.push(value); co += value.length; }
    let b = phan[0];
    if (phan.length > 1) { b = new Uint8Array(co); let p = 0; for (const x of phan) { b.set(x, p); p += x.length; } }
    this.dem = b ? b.subarray(n) : this.dem; return b ? b.slice(0, n) : new Uint8Array(0);
  }
  async lay(n) { return this.xor(await this.tho(n), 'kr'); }

  async nhan() {
    const cmd = (await this.lay(1))[0] << 24 >> 24;
    if (this.key && GOI_LON.has(cmd)) { const x = this.xor((await this.tho(3)).map(v => v + 128), 'kr'); return [cmd, await this.lay(x[0] | x[1] << 8 | x[2] << 16)]; }
    const n = await this.lay(2); return [cmd, await this.lay(n[0] << 8 | n[1])];
  }

  async vong() {
    try { for (;;) { const [cmd, d] = await this.nhan(); this.soGoi(cmd, d); try { this.xuLy(cmd, d); } catch (e) { this.goiHong ||= { cmd, loi: e.message, dai: d.length, hex: hex(d.subarray(0, 1500)) }; this.them(`Không đọc được gói ${cmd}: ${e.message}`); } } } catch (e) { this.dut ||= e.message; }
  }
  /** Như client: có đủ dữ liệu rồi thì báo sẵn sàng (-28/13) và tải xong (-38), máy chủ mới gửi nhân vật. */
  xinVao() { this.gui(-28, goi('b', 13)); this.gui(-38); }
  /** Chẩn đoán lúc vào game: lệnh, lệnh con, độ dài của các gói đầu tiên. */
  soGoi(cmd, d) { this.gan.push(`${cmd}:${d.length}${cmd === -25 || cmd === -26 || cmd === 94 ? ' ' + giai.decode(d.subarray(2, 90)) : ''}`); this.gan.length > 40 && this.gan.shift(); if (this.cacGoi.length < 80) this.cacGoi.push(`${cmd}${[-28, -29, -30].includes(cmd) ? '/' + d[0] : ''}:${d.length}`); }
  them(s) { this.tin.unshift(s); this.tin.length = Math.min(this.tin.length, 40); }

  xuLy(cmd, d) {
    const r = new Doc(d);
    if (cmd === -24) {
      const m = { id: r.ub() }; r.p += 4; m.ten = r.s(); m.khu = r.b(); m.x = r.h(); m.y = r.h();
      m.cong = r.lap(r.ub(), () => [r.h(), r.h(), r.h(), r.h(), r.b(), r.b(), r.s()]);
      m.quai = r.lap(r.ub(), () => { r.p += 5 + 2 + 1 + 8 + 1 + 8; const q = [r.h(), r.h()]; r.p += 3; return q; });
      this.map = m; this.lanMap++; this.chet = false; this.gui(-39);
    } else if (cmd === -30) {
      const s = r.b();
      if (s === 0) { this.id = r.i(); r.b(); this.hanhTinh = r.b(); r.h(); this.ten = r.s(); this.coNv = true; const t = docTuiNhanVat(r); if (t) { [this.tui, this.kieu, this.ruong] = t; this.coTui = true; } } else if (s === 5) this.hp = r.q();
    } else if (cmd === -42) { r.p += 12; this.hpmax = Math.max(1, r.q()); r.q(); this.hp = r.q(); }
    else if (cmd === -53) this.bang = r.i(); // -1: chưa vào bang
    else if (cmd === -51) { // tin bang; loại 1: xin đậu
      if (r.b() !== 1) return;
      const x = { id: r.i(), ai: r.i() }; r.s(); r.p += 5; this.xin = { ...x, co: r.b(), toiDa: r.b(), luc: Date.now() };
    } else if (cmd === -35) {
      const s = r.b();
      if (s === 0) this.ruong = docTui(d)[0];
      else if (s === 2) { const i = r.ub(), sl = r.i(); if (this.ruong[i]) this.ruong[i] = sl > 0 ? [this.ruong[i][0], sl] : null; }
    } else if (cmd === -36) {
      const s = r.b();
      if (s === 0) { [this.tui, this.kieu] = docTui(d); this.coTui = true; }
      else if (s === 2) { const i = r.ub(), sl = r.i(); if (this.tui[i]) this.tui[i] = sl > 0 ? [this.tui[i][0], sl] : null; } // chỉ đổi số lượng 1 ô
    }
    else if (cmd === -107) {
      if (r.b() !== 2) return;
      r.h(); r.lap(r.ub(), () => docDo(r, ...this.kieu));
      const v = { hp: r.q(), hpmax: r.q(), mp: r.q(), mpmax: r.q() }; r.q();
      this.de = { ...v, ten: r.s(), cap: r.s(), sm: r.q(), tn: r.q(), tt: r.b(), tl: r.h(), tlmax: r.h(), luc: Date.now() };
    } else if (cmd === -34) {
      const s = r.b();
      if (s === 0) { r.h(); r.s(); r.p += 5; this.cay = [r.h(), r.h()]; } else if (s === 1) { const m = []; while (r.p < d.length) m.push(r.s()); this.menuCay = m; } else if (s === 2 && this.cay) this.cay = [r.h(), this.cay[1]];
    } else if (cmd === -91) this.capsule = r.lap(r.ub(), () => { const t = r.s(); r.s(); return t; });
    else if (cmd === 32) { r.h(); r.s(); this.menuNpc = r.lap(r.ub(), () => r.s()); }
    else if (cmd === -17) { this.chet = true; this.hp = 0; }
    else if (cmd === -85) this.captcha = true;
    else if (cmd === -26) { this.hopThoai = r.s(); this.them(this.hopThoai); }
    else if (cmd === -25) this.them(r.s());
    else if (cmd === -87) this.daTai.add('data');
    else if (cmd === -28) { const s = r.b(); this.daTai.add(s); if (s === 4) this.xinVao(); } // có sẵn dữ liệu: xin vào map luôn
  }

  so(ids, kho = this.tui) { return kho.reduce((n, o) => n + (o && ids.includes(o[0]) ? o[1] : 0), 0); }
  nha() { return 21 + this.hanhTinh; }
}

export class Treo {
  chay = true; loi = false; dungLai = false; nk = []; ls = []; g = null;

  /** p: phần cần giữ để treo tiếp sau khi Cloudflare khởi động lại {batDau, sm0, diem, chuyen, an, anDau, anCuoi}. */
  constructor(cf, p, doi) { this.cf = cf; this.may = `${cf.host}:${cf.port}`; this.p = p || { batDau: Date.now(), sm0: null, diem: null, chuyen: 0, an: 0, anDau: 0, anCuoi: 0 }; this.nguong = cf.nguong; this.doi = doi; }

  ghi(s) { this.tt = s; this.nhatKy(s); }
  nhatKy(s) { this.nk.unshift(gio() + ' ' + s); this.nk.length = Math.min(this.nk.length, 60); this.doi(); }

  async bat(cho = 0) {
    let thu = 0, tuChoi = 0;
    try {
      if (cho && this.chu) await this.ngu(cho, false);
      else if (cho) { this.ghi(`Cloudflare vừa khởi động lại, ${cho} giây nữa tự vào game lại`); await this.ngu(cho, false); }
      for (;;) {
        const luc = Date.now();
        try { await this.phien(); } catch (e) {
          if (e instanceof KhongNoi && this.p.diem && ++thu <= 60) this.ghi(`Chưa nối được máy chủ (${e.message}), thử lại sau 60 giây`);
          // vừa vào lại đã rớt: có thể chủ tài khoản đang chơi, không tranh nhau đăng nhập
          else if (e instanceof RotMang && this.p.diem && Date.now() - luc > 180000) { thu = 0; this.ghi(`Mất kết nối (${e.message}), 60 giây nữa vào lại`); }
          // vào lại sau khi rớt: phiên cũ có thể chưa thoát hẳn; sai mật khẩu / bị khoá thì không thử nữa
          else if (e instanceof TuChoi && this.p.diem && !/mật khẩu|khoá|khóa|chính xác/i.test(e.message) && ++tuChoi <= 3) this.ghi(`${e.message}. Thử lại sau 60 giây (${tuChoi}/3)`);
          else throw e;
          this.g.dong(); await this.ngu(60, false);
        }
      }
    } catch (e) {
      this.loi = !this.dungLai && !(e instanceof Xong); this.chay = false; for (const x of this.phu) x.dungLai = true; this.cf = null; this.g?.dong();
      this.ghi('Đã dừng: ' + (e instanceof RotMang || e instanceof KhongNoi ? 'mất kết nối, ' : e instanceof Dung || e instanceof TuChoi ? '' : 'lỗi ') + e.message
        + (e instanceof RotMang && !this.g.coNv ? ` ngay sau khi gửi đăng nhập (gói cuối nhận được: ${this.g.cacGoi.slice(-6).join(', ')})` : ''));
    }
  }

  async ngu(s, mang = true) {
    const het = Date.now() + s * 1000;
    for (;;) {
      await new Promise(r => setTimeout(r, Math.max(0, Math.min(100, het - Date.now()))));
      if (this.dungLai) throw new Dung('anh bấm Dừng');
      if (mang && this.g.captcha) throw new Dung('game hiện captcha. Vào game nhập captcha, xong bấm Bắt đầu lại');
      if (mang && this.g.dut) throw new RotMang(this.g.dut);
      if (Date.now() >= het) return;
    }
  }
  async cho(dk, s) { const het = Date.now() + s * 1000; while (Date.now() < het) { if (dk()) return true; await this.ngu(.1); } return !!dk(); }

  async dangNhap() {
    const { cf } = this; this.ghi(`Đang đăng nhập ${this.may}`);
    const g = this.g = new Game(); await g.noi(cf.host, cf.port);
    g.gui(-29, goi('bbbbiibbs', 2, 1, 1, 0, 320, 240, 0, 1, PHIEN_BAN)); g.gui(-29, goi('bsssb', 0, cf.user, cf.pass, PHIEN_BAN.split('|')[1], 0));
    const xong = () => (g.map && g.coNv) || (g.hopThoai && !g.coNv);
    if (!await this.cho(xong, 10)) { // như client mới cài: tải đủ dữ liệu, skill, item, map rồi mới xin vào
      this.ghi('Máy chủ chưa cho vào map, đang tải dữ liệu game');
      g.gui(-87); for (const x of [6, 7, 8]) g.gui(-28, goi('b', x));
      await this.cho(() => xong() || ['data', 6, 7, 8].every(x => g.daTai.has(x)), 25); g.xinVao(); await this.cho(xong, 15);
    }
    if (g.hopThoai && !g.coNv) throw new TuChoi(`không vào được game. ${g.hopThoai}`);
    if (!g.map || !g.coNv) throw new TuChoi(`không vào được game. Đã qua đăng nhập nhưng ${g.goiHong ? `không đọc được gói ${g.goiHong.cmd}` : 'máy chủ không gửi dữ liệu nhân vật'}`);
    this.ghi(`Đã vào game: ${g.ten}, ${g.map.ten} khu ${g.map.khu}`); await this.ngu(1);
  }

  async phien() {
    const { cf, p } = this; await this.dangNhap();
    const g = this.g; await this.xemDe(true); this.goiPhu();
    if (!p.diem) { // lần đầu: chốt chỗ treo
      const m = g.map; p.sm0 = g.de.sm;
      if (cf.map === null) { if (m.id === g.nha() && cf.diemCu?.nv === g.ten) { p.diem = cf.diemCu.diem; this.ghi(`Nhân vật đang ở nhà, quay lại chỗ treo lần trước: ${p.diem.ten}`); }
        else if (m.id === g.nha()) throw new Dung('nhân vật đang ở nhà, hãy chọn map treo trong danh sách hoặc ra chỗ cần treo rồi thoát game');
        else p.diem = { id: m.id, ten: m.ten, khu: m.khu, x: m.x, y: m.y }; }
      else p.diem = { id: cf.map, ten: MAPS[cf.map].ten, khu: null, x: null, y: null };
    }
    await this.raChoTreo();
    for (;;) {
      await this.ngu(3);
      if (cf.dungGio && Date.now() - p.batDau >= cf.dungGio * 3600e3) throw new Xong(`đã treo đủ ${cf.dungGio} giờ`);
      if (cf.dungSm && g.de.sm >= cf.dungSm * 1e6) throw new Xong(`đệ tử đã đạt ${cf.dungSm.toLocaleString('vi-VN')} triệu sức mạnh`);
      if (g.chet) {
        this.ghi('Sư phụ bị hạ, về nhà'); const n = g.lanMap; g.gui(-15);
        if (!await this.cho(() => g.lanMap > n, 15)) throw new Dung('không về nhà được sau khi bị hạ');
        await this.layDau(); await this.raChoTreo(); continue;
      }
      if (g.map.id !== p.diem.id) await this.raChoTreo();
      const de = await this.xemDe(); if (![2, 4].includes(de.tt)) g.gui(-108, goi('b', 2)); // bảo đệ tử tấn công
      const doi = (de.hp > 0 && ['hp', 'mp', 'tl'].some(a => de[a] < de[a + 'max'] * cf.nguong)) || g.hp < g.hpmax * cf.nguong;
      if (cf.xinDau && g.coTui && g.so(DAU) <= 5) this.xinDau();
      if (!doi || !g.coTui) continue; // chưa biết túi có gì thì khoan về nhà
      if (g.so(DAU) > 0) { this.dungDo(DAU); p.an++; p.anCuoi = Date.now(); p.anDau ||= p.anCuoi; }
      else if (Date.now() - this.lucXin < 20000 || this.choPhu()) continue; // vừa xin, chờ bang cho
      else { this.ghi('Hết đậu, về nhà lấy'); await this.denMap(g.nha(), MAPS[g.nha()].ten); p.chuyen++; await this.layDau(); await this.raChoTreo(); }
    }
  }

  lucXin = 0; lucGoi = 0; phu = []; dangCho = false;

  /** Xin đậu trong bang: game cho 5 phút một lần, mỗi lần tối đa 5 viên. */
  xinDau() {
    const g = this.g;
    if (Date.now() - this.lucXin < 303000 || this.choPhu()) return;
    this.lucXin = Date.now();
    if (!(g.bang >= 0)) { if (!this.daBaoBang) this.ghi('Không xin đậu được: nhân vật chưa vào bang hội'); this.daBaoBang = true; return; }
    this.ghi(`Còn ${g.so(DAU)} đậu, xin đậu trong bang`); g.gui(-51, goi('b', 1));
  }

  /** Acc phụ còn đang vào game: khoan xin, kẻo mất lượt 5 phút (chờ tối đa 90 giây). */
  choPhu() { return Date.now() - this.lucGoi < 90000 && this.phu.some(x => x.chay && !x.sanSang); }

  /** Cho các acc phụ vào game, cách nhau 5 giây. */
  goiPhu() {
    if (this.phu.length || !this.cf.phu?.length) return;
    this.lucGoi = Date.now(); this.phu = this.cf.phu.map(a => new Phu(this, a)); this.phu.forEach((x, i) => x.bat(5 * (i + 1)));
  }

  async xemDe(dau = false) {
    const g = this.g, t = Date.now(); g.gui(-107);
    if (!await this.cho(() => g.de && g.de.luc >= t, 10) && (dau || Date.now() - g.de.luc > 60000)) throw new Dung('không đọc được thông tin đệ tử (nhân vật chưa có đệ tử, hoặc máy chủ khác phiên bản)');
    const c = this.ls[this.ls.length - 1]; // 15 giây 1 mốc; quá 2000 mốc thì bỏ bớt một nửa
    if (!c || Date.now() / 1000 - c[0] >= 15) this.ls.push([Math.floor(Date.now() / 1000), g.de.sm]);
    if (this.ls.length > 2000) this.ls = this.ls.filter((_, i) => i % 2 === 0);
    return g.de;
  }

  dungDo(ids) { const o = this.g.tui.find(x => x && ids.includes(x[0])); if (!o) return false; this.g.gui(-43, goi('bbbh', 0, 1, -1, o[0])); return true; }

  /** Đi từng bước ngắn như người chơi. */
  async di(x, y) {
    const m = this.g.map, x0 = m.x, y0 = m.y, n = Math.max(1, Math.floor(Math.max(Math.abs(x - x0), Math.abs(y - y0)) / 45));
    for (let k = 1; k <= n; k++) {
      if (this.g.map !== m) return;
      const cu = m.y; m.x = Math.round(x0 + (x - x0) * k / n); m.y = Math.round(y0 + (y - y0) * k / n);
      this.g.gui(-7, m.y !== cu ? goi('bhh', 1, m.x, m.y) : goi('bh', 0, m.x)); // như client: y chỉ gửi khi đổi
      await this.ngu(.12);
    }
  }

  async quaCong(den) {
    const g = this.g, m = g.map, mau = MAPS[m.id].cong.find(c => c[7] === den)[0], c = m.cong.find(x => x[6].trim().toLowerCase() === mau.trim().toLowerCase());
    if (!c) throw new Dung(`${m.ten} không có cổng sang ${mau}`);
    for (let i = 0; i < 3; i++) {
      const n = g.lanMap; await this.di((c[0] + c[2]) >> 1, c[3]); g.gui(c[5] ? -33 : -23);
      if (await this.cho(() => g.lanMap > n, 6)) { await this.ngu(1); return; }
    }
    throw new Dung(`không qua được cổng sang ${mau}: ${g.tin[0] || ''}`);
  }

  /** Mở capsule, chọn dòng theo diem(tên) nhỏ nhất (null = không dùng được dòng đó). false nếu không đi được. */
  async bay(diem) {
    const g = this.g, o = g.tui.find(x => x && CAPSULE.includes(x[0])); if (!o) return false;
    for (let lan = 1; ; lan++) {
      g.capsule = null; g.gan = []; this.dungDo([o[0]]);
      if (await this.cho(() => g.capsule, 6)) break;
      this.ghi(`Capsule (còn ${o[1]}) không mở bảng chọn map, lần ${lan}/3. Gói nhận được: ${g.gan.filter(x => !/^(-7|-9|-30|54|44|-5):/.test(x)).slice(0, 12).join(', ') || 'không có'}`);
      if (lan === 3) return false;
      await this.ngu(12); // có thể capsule còn trong thời gian chờ
    }
    const d = g.capsule.map(diem), tot = Math.min(...d.filter(x => x !== null)); if (!Number.isFinite(tot)) return false;
    const n = g.lanMap; g.gui(-91, goi('b', d.indexOf(tot))); return this.cho(() => g.lanMap > n, 15);
  }

  /** Đi tàu vũ trụ từ trạm đang đứng sang trạm den. */
  async diTau(den) {
    const g = this.g, [npc, x, y] = TRAM[g.map.id]; await this.di(x, y); g.menuNpc = null; g.gui(33, goi('h', npc));
    if (!await this.cho(() => g.menuNpc, 6)) throw new Dung(`không mở được tàu vũ trụ ở ${g.map.ten}`);
    const i = g.menuNpc.findIndex(t => t.toLowerCase().includes(TRAM[den][3])), n = g.lanMap;
    if (i < 0 || /vàng|ngọc/i.test(g.menuNpc[i])) throw new Dung(`tàu vũ trụ không có chuyến miễn phí tới ${TRAM[den][3]}: ${g.menuNpc.join(' / ').replace(/\n/g, ' ')}`);
    g.gui(32, goi('hb', npc, i)); if (!await this.cho(() => g.lanMap > n, 15)) throw new Dung('bấm tàu vũ trụ nhưng không bay');
    await this.ngu(1);
  }

  async diBo(den) { // đường ngắn nhất qua các cổng; false nếu giữa chừng hết đường
    for (let i = 0; i < 40; i++) {
      if (this.g.map.id === den) return true;
      const x = duongDi(this.g.map.id, den); if (!x) return false;
      await this.quaCong(x[0]);
    }
    return false;
  }

  /** Gần thì đi bộ, xa thì capsule (xuống map gần đích nhất rồi đi bộ), không được nữa thì tàu vũ trụ. */
  async denMap(den, ten) {
    const g = this.g, d = duongDi(g.map.id, den), cu = ten.trim().toLowerCase();
    if (!d || d.length > 2) {
      const diem = t => {
        const x = t.split(':').pop().trim().toLowerCase();
        if (x === cu || (t === 'Về nhà' && den === g.nha())) return 0;
        const b = (t === 'Về nhà' ? [g.nha()] : Object.keys(MAPS).map(Number).filter(i => MAPS[i].ten.trim().toLowerCase() === x)).map(i => duongDi(i, den)).filter(Boolean).map(l => l.length);
        return b.length && (!d || Math.min(...b) < d.length) ? Math.min(...b) : null;
      };
      if (await this.bay(diem)) await this.ngu(1);
    }
    if (await this.diBo(den)) return;
    const tram = Object.keys(TRAM).map(Number), di = tram.find(t => duongDi(g.map.id, t)), toi = tram.find(t => duongDi(t, den));
    if (di && toi && di !== toi) {
      this.ghi('Đi tàu vũ trụ'); await this.diBo(di); await this.diTau(toi);
      if (await this.diBo(den)) return;
    }
    throw new Dung(`không đi tới ${ten} được: cần capsule (193 / 194) trong hành trang, hoặc chọn map đi bộ được từ nhà`);
  }

  async raChoTreo() {
    const g = this.g, d = this.p.diem;
    if (g.map.id !== d.id) { this.ghi('Ra ' + d.ten); await this.denMap(d.id, d.ten); }
    if (d.x === null) { // map chọn từ danh sách: đứng cạnh con quái ở giữa map
      const q = [...g.map.quai].sort((a, b) => a[0] - b[0]); if (!q.length) throw new Dung(`${d.ten} không có quái`);
      [d.x, d.y] = q[q.length >> 1]; d.khu = g.map.khu;
    }
    if (d.khu !== g.map.khu) { const n = g.lanMap; await this.ngu(5); g.gui(21, goi('b', d.khu)); if (!await this.cho(() => g.lanMap > n, 6)) this.ghi(`Khu ${d.khu} đầy, treo ở khu ${g.map.khu}`); }
    await this.di(d.x, d.y); g.gui(-108, goi('b', 2)); this.ghi(`Đang treo ở ${g.map.ten} khu ${g.map.khu}, còn ${g.so(DAU)} đậu`);
  }

  /** Thu hoạch một lượt, trả [số hạt trên cây trước khi thu, tối đa]. Chỉ bấm khi mục đầu là "Thu hoạch": không bao giờ bấm mục tốn ngọc. */
  async thuHoach() {
    const g = this.g, tong = () => g.so(DAU) + g.so(DAU, g.ruong), truoc = tong();
    g.cay = null; g.gui(-34, goi('b', 2)); if (!await this.cho(() => g.cay, 10)) throw new Dung('không thấy cây đậu thần ở nhà');
    const [co, toiDa] = g.cay;
    if (co > 0) {
      g.menuCay = null; g.gui(-34, goi('b', 1)); await this.cho(() => g.menuCay, 8);
      if (!g.menuCay?.[0]?.toLowerCase().startsWith('thu')) throw new Dung('cây đậu thần đang nâng cấp, không thu hoạch được');
      g.gui(22, goi('bbb', NPC_DAU_THAN, 0, 0)); await this.cho(() => tong() > truoc, 5);
    }
    return [co, toiDa];
  }

  /** Ở nhà tới khi đủ đậu. */
  async layDau() {
    const g = this.g;
    for (;;) {
      const truoc = g.so(DAU), [co, toiDa] = await this.thuHoach();
      const n = g.so(DAU); if (n >= Math.max(1, toiDa >> 1) || (n && n === truoc && co)) break; // đủ dùng, hoặc túi đã đầy đậu
      this.tt = `Ở nhà chờ cây ra đậu (có ${n}, cây ${g.cay[0]}/${toiDa})`; await this.ngu(30);
    }
    this.ghi(`Đã lấy đậu: ${g.so(DAU)} viên`);
  }

  trangThai() {
    const { g, p } = this, m = g?.map, de = g?.de || null;
    return { chay: this.chay, loi: this.loi, tt: this.tt || '', nk: this.nk, giay: this.chay ? Math.floor((Date.now() - p.batDau) / 1000) : 0, chuyen: p.chuyen, may: this.may,
      nv: g?.ten || null, hp: g && [g.hp, g.hpmax], dau: g && g.so(DAU), capsule: !!g && g.so(CAPSULE) > 0, de, nguong: this.nguong, an: p.an,
      // số đậu còn lại đủ cho bao nhiêu giây, tính theo nhịp ăn từ đầu phiên
      duDau: g && p.an >= 3 ? Math.round((p.anCuoi - p.anDau) / 1000 / (p.an - 1) * g.so(DAU)) : null, tang: de && p.sm0 !== null ? de.sm - p.sm0 : 0, tin: g?.tin || [],
      map: m ? { id: m.id, ten: m.ten, khu: m.khu, x: m.x, y: m.y, quai: m.quai, cong: m.cong.map(c => [c[0], c[1], c[2], c[3], c[6]]) } : null, diem: p.diem,
      phu: this.phu.map(x => ({ ten: x.g?.ten || x.tk, tt: x.tt, chay: x.chay, loi: x.loi, dau: x.g ? x.g.so(DAU) + x.g.so(DAU, x.g.ruong) : 0, cho: x.daCho })),
      chanDoan: g && { goi: g.cacGoi, hong: g.goiHong } };
  }
  lichSu() { const l = this.ls, b = Math.max(1, Math.floor(l.length / 300)); return l.filter((_, i) => i % b === 0 || i === l.length - 1); }
}

/** Acc phụ: đứng ở nhà, thu hoạch đậu cất vào rương, acc chính xin trong bang thì cho. Không cho người khác. */
class Phu extends Treo {
  daCho = 0;

  constructor(chu, acc) { super({ host: chu.cf.host, port: chu.cf.port, map: null, ...acc }, null, () => {}); this.chu = chu; this.tk = acc.user.slice(0, 3) + '***'; }

  ghi(s) { const ten = this.g?.ten || this.tk; if (s !== this.tt) this.chu.nhatKy(`[${ten}] ${s}`); this.tt = s; }

  async phien() {
    await this.dangNhap(); this.p.diem ||= { id: -1 }; // đã vào được một lần: rớt thì vào lại
    const { g, chu } = this;
    if (!(g.bang >= 0)) throw new Dung('chưa vào bang hội nên không cho đậu được');
    if (chu.g.bang !== null && chu.g.bang !== g.bang) throw new Dung('khác bang với acc chính nên không cho đậu được');
    await this.denMap(g.nha(), MAPS[g.nha()].ten);
    for (let hai = 0, xong = null; ;) {
      if (Date.now() - hai > 60000) { hai = Date.now(); await this.thuHoach(); await this.catRuong(); this.sanSang = true; this.tt = `Ở nhà, có ${g.so(DAU, g.ruong)} đậu trong rương`; }
      await this.ngu(1);
      if (g.chet) { const n = g.lanMap; g.gui(-15); await this.cho(() => g.lanMap > n, 15); }
      const x = g.xin; // mỗi lần có người cho, máy chủ gửi lại tin này với số đã nhận
      if (!x || x.ai !== chu.g.id || x === xong || chu.dangCho || x.co >= x.toiDa || Date.now() - x.luc > 60000) continue;
      xong = x; const truoc = g.so(DAU, g.ruong);
      if (!truoc) { this.ghi('Acc chính xin đậu nhưng rương đã hết'); continue; }
      chu.dangCho = true; // lần lượt từng acc, để biết chắc viên nào của ai
      try {
        await this.ngu(1); g.gui(-54, goi('i', x.id));
        if (!await this.cho(() => (g.xin !== x && g.xin.co > x.co) || g.so(DAU, g.ruong) < truoc, 4)) continue;
        if (g.so(DAU, g.ruong) === truoc) { const o = g.ruong.find(v => v && DAU.includes(v[0])); o[1]--; } // máy chủ không báo lại rương
        this.daCho++; this.ghi(`Đã cho acc chính đậu (tổng ${this.daCho} viên)`);
      } finally { chu.dangCho = false; }
    }
  }

  /** Cất đậu trong hành trang vào rương, vì game chỉ lấy đậu trong rương để cho. */
  async catRuong() {
    const g = this.g;
    for (let i = 0; i < 5; i++) {
      const o = g.tui.findIndex(x => x && DAU.includes(x[0])); if (o < 0) return;
      const truoc = g.so(DAU); g.gui(-40, goi('bb', 1, o)); if (!await this.cho(() => g.so(DAU) < truoc, 4)) return; // rương đầy
    }
  }
}
