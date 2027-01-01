// Worker nro-treo: treo up đệ tử chạy hẳn trên Cloudflare, chỉ cho chủ máy (khoá trong cloudflare.json, ở đây chỉ có mã băm KHOA_HASH).
// Triển khai: bash deploy.sh (đưa bản mới lên sẽ khởi động lại phiên đang treo)
import { DurableObject } from 'cloudflare:workers';
import html from './index.html';
import { Treo, MAPS, dsMap } from './bot.js';
import dau from './dau.png';

const CHUNG = { 'x-content-type-options': 'nosniff', 'x-frame-options': 'DENY', 'referrer-policy': 'no-referrer', 'x-robots-tag': 'noindex' };
const json = (o, status = 200) => new Response(typeof o === 'string' ? o : JSON.stringify(o), { status, headers: { ...CHUNG, 'content-type': 'application/json; charset=utf-8', 'cache-control': 'no-store' } });

async function dungKhoa(k, env) {
  if (!k || !env.KHOA_HASH) return false;
  const h = new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(k)));
  return [...h].map(b => b.toString(16).padStart(2, '0')).join('') === env.KHOA_HASH;
}

export default {
  async fetch(request, env) {
    const path = new URL(request.url).pathname;
    if (path === '/') return new Response(html, { headers: { ...CHUNG, 'content-type': 'text/html; charset=utf-8', 'cache-control': 'no-cache',
      'content-security-policy': "default-src 'self'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'" } });
    if (path === '/dau.png') return new Response(dau, { headers: { ...CHUNG, 'content-type': 'image/png', 'cache-control': 'public, max-age=86400' } });
    if (!await dungKhoa(request.headers.get('x-khoa'), env)) return json({ kq: 'sai khoá' }, 403);
    if (path === '/maps') return json(dsMap());
    // Cloudflare giữ phiên đang treo ở bản cũ sau khi đưa bản mới: gửi kèm mã bản để nó tự khởi động lại
    const than = request.method === 'POST' ? await request.text() : undefined;
    const gui = () => env.MAY.get(env.MAY.idFromName('chu')).fetch(new Request(request.url, { method: request.method, body: than, headers: { 'x-ban': env.BAN?.id || '' } }));
    try { return await gui(); } catch { return gui(); } // lần đầu lỗi vì vừa khởi động lại
  },
};

const NHIP = 20000; // alarm giữ cho Cloudflare không tắt chương trình khi không ai mở trang

export class May extends DurableObject {
  treo = null;

  constructor(ctx, env) {
    super(ctx, env);
    ctx.blockConcurrencyWhile(async () => { // Cloudflare vừa khởi động lại giữa phiên treo
      const s = await ctx.storage.get(['phien', 'cf', 'tt', 'ls']), phien = s.get('phien');
      this.cu = { tt: s.get('tt'), ls: s.get('ls') || [] };
      if (!phien) return;
      if (s.get('cf')) return this.bat({ nguong: 0.2, ...s.get('cf') }, { an: 0, anDau: 0, anCuoi: 0, ...phien }, 30);
      this.cu.tt = { ...this.cu.tt, chay: false, loi: true, tt: 'Đã dừng: Cloudflare khởi động lại nên phiên treo bị ngắt. Bấm Bắt đầu lại, chọn "Tự vào lại" nếu muốn lần sau tự treo tiếp' };
      await ctx.storage.delete('phien'); await ctx.storage.put('tt', this.cu.tt);
    });
  }

  bat(cf, phien, cho) {
    const t = this.treo = new Treo(cf, phien, () => this.luu());
    if (phien) t.ls = this.cu.ls;
    t.bat(cho); // chạy tiếp sau khi trả lời; không bao giờ ném lỗi ra ngoài
    return this.ctx.storage.setAlarm(Date.now() + NHIP);
  }

  luu() {
    const t = this.treo, st = this.ctx.storage;
    st.put({ tt: t.trangThai(), ls: t.lichSu() });
    if (t.p.diem?.x != null) st.put('diem', { may: t.may, nv: t.g?.ten, diem: t.p.diem }); // lần sau nhân vật còn ở nhà thì quay lại đây
    if (t.chay) st.put('phien', t.p); else { st.delete(['phien', 'cf']); st.deleteAlarm(); }
  }

  alarm() { if (this.treo?.chay) { this.luu(); return this.ctx.storage.setAlarm(Date.now() + NHIP); } }

  async fetch(request) {
    const path = new URL(request.url).pathname, ban = request.headers.get('x-ban');
    if (ban && this.env.BAN && ban !== this.env.BAN.id && (!this.treo?.chay || await this.ctx.storage.get('cf'))) {
      if (this.treo) { this.luu(); await this.ctx.storage.sync(); }
      this.ctx.abort('đã có bản mới');
    }
    if (request.method === 'POST') {
      let o;
      try { const than = await request.text(); if (than.length > 10000) throw 0; o = JSON.parse(than || '{}'); } catch { return json({ kq: 'dữ liệu sai' }, 400); }
      if (path === '/dung') { if (this.treo) this.treo.dungLai = true; return json({ kq: 'ok' }); }
      if (path !== '/chay') return json({}, 404);
      if (this.treo?.chay) return json({ kq: 'đang treo rồi' });
      const cf = { host: String(o.host || '').trim(), port: Number(o.port), user: String(o.user || ''), pass: String(o.pass || ''), map: o.map === null ? null : Number(o.map),
        nguong: Number(o.nguong ?? 0.2), dungGio: Number(o.dungGio || 0), dungSm: Number(o.dungSm || 0),
        xinDau: o.xinDau === true, phu: o.xinDau === true && Array.isArray(o.phu) ? o.phu.map(a => ({ user: String(a?.user || ''), pass: String(a?.pass || '') })) : [] };
      if (!/^[a-zA-Z0-9.-]{3,100}$/.test(cf.host) || !(cf.port > 0 && cf.port < 65536) || !cf.user || !cf.pass || (cf.map !== null && !MAPS[cf.map])
        || !(cf.nguong >= 0.05 && cf.nguong <= 0.9) || !(cf.dungGio >= 0) || !(cf.dungSm >= 0)) return json({ kq: 'thiếu hoặc sai thông tin' });
      // tối đa 5 acc phụ: Cloudflare chỉ cho 6 kết nối cùng lúc
      if (cf.phu.length > 5 || cf.phu.some(a => !a.user || !a.pass)) return json({ kq: 'acc cho đậu thiếu tài khoản hoặc mật khẩu (tối đa 5 acc)' });
      if (new Set([cf.user, ...cf.phu.map(a => a.user)]).size <= cf.phu.length) return json({ kq: 'có acc bị nhập trùng' });
      const cu = await this.ctx.storage.get('diem') || this.cu.tt;
      if (cu?.diem?.x != null && cu.may === `${cf.host}:${cf.port}`) cf.diemCu = { nv: cu.nv, diem: cu.diem };
      await this.ctx.storage.delete(['phien', 'cf']);
      if (o.nho === true) await this.ctx.storage.put('cf', cf); // chủ tài khoản chọn "Tự vào lại": giữ tới khi dừng
      await this.bat(cf);
      return json({ kq: 'ok' });
    }
    if (path === '/tt') return json(this.treo ? this.treo.trangThai() : this.cu.tt?.nk ? this.cu.tt : { nk: [], tin: [] });
    if (path === '/lichsu') return json(this.treo ? this.treo.lichSu() : this.cu.ls);
    return json({}, 404);
  }
}
