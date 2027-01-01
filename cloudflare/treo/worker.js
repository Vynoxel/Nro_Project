// Worker nro-treo: trang điều khiển tools/treo-ca-nhan mở được từ xa, chỉ cho chủ máy (khoá trong cloudflare.json, ở đây chỉ có mã băm KHOA_HASH).
// treo.py tự nối ra POST /may để gửi tình trạng và lấy lệnh; việc đăng nhập và treo vẫn ở máy chạy treo.py. Triển khai: bash deploy.sh
import { DurableObject } from 'cloudflare:workers';
import html from './index.html';
import mapsText from './maps_web.json';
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
    if (path === '/maps') return json(mapsText);
    return env.MAY.get(env.MAY.idFromName('chu')).fetch(request);
  },
};

export class May extends DurableObject {
  lenh = null; // {luc, ...}: chỉ trong bộ nhớ vì có mật khẩu, máy treo lấy là xoá
  xem = 0;

  async fetch(request) {
    const path = new URL(request.url).pathname, now = Date.now();
    if (this.lenh && now - this.lenh.luc > 60000) this.lenh = null;
    if (request.method === 'POST') {
      const than = await request.text();
      if (than.length > 200000) return json({ kq: 'quá lớn' }, 413);
      let o;
      try { o = JSON.parse(than || '{}'); } catch { return json({ kq: 'dữ liệu sai' }, 400); }
      if (path === '/may') {
        await this.ctx.storage.put({ tt: o.tt, ls: o.ls, luc: now });
        const l = this.lenh;
        this.lenh = null;
        return json({ lenh: l && { viec: l.viec, cf: l.cf }, xem: now - this.xem < 20000 });
      }
      if (path === '/chay' || path === '/dung') {
        const luc = await this.ctx.storage.get('luc');
        if (!luc || now - luc > 45000) return json({ kq: 'máy treo chưa bật, hãy chạy python treo.py trên máy đó trước' });
        this.lenh = { luc: now, viec: path.slice(1), cf: path === '/chay' ? o : null };
        this.xem = now;
        return json({ kq: 'ok' });
      }
    } else if (path === '/tt') {
      this.xem = now;
      const s = await this.ctx.storage.get(['tt', 'luc']), tt = s.get('tt');
      return json(tt ? { ...tt, cach: Math.round((now - s.get('luc')) / 1000), cho: !!this.lenh } : { chua: true });
    } else if (path === '/lichsu') return json(await this.ctx.storage.get('ls') || []);
    return json({}, 404);
  }
}
