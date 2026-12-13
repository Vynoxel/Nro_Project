// Cloudflare Worker: trang chủ người chơi (data/web/index.html) + chuyển tiếp /api/*, /icon/* về server game (lib/proxy.js).
// Triển khai: bash deploy_worker.sh (xem docs/HUONG_DAN_WEB_CLOUDFLARE_SEPAY.md). Biến: BACKEND_URL, PROXY_KEY.
import { proxy } from './proxy.js';
import html from './index.html';
// ảnh giao diện (data/web/assets) đóng gói kèm worker; assets_index.js do deploy_worker.sh tự tạo theo thư mục ảnh
import ASSETS from './assets_index.js';
const TYPES = { png: 'image/png', gif: 'image/gif', jpg: 'image/jpeg', webp: 'image/webp' };

const HEADERS = {
  'content-type': 'text/html; charset=utf-8',
  'cache-control': 'no-cache',
  'x-content-type-options': 'nosniff',
  'x-frame-options': 'DENY',
  'referrer-policy': 'strict-origin-when-cross-origin',
};

export default {
  async fetch(request, env) {
    const path = new URL(request.url).pathname;
    if (path.startsWith('/api/') || path.startsWith('/icon/') || path.startsWith('/callback/')) return proxy({ request, env }); // callback: webhook payOS, cổng thẻ cào
    if (path.startsWith('/update/')) return update(request, env, path);
    if (path.startsWith('/assets/')) {
      const name = path.slice(8), data = Object.hasOwn(ASSETS, name) ? ASSETS[name] : null;
      if (!data) return new Response('Not found', { status: 404 });
      return new Response(data, { headers: { 'content-type': TYPES[name.split('.').pop()] || 'application/octet-stream',
        'cache-control': 'public, max-age=86400', 'x-content-type-options': 'nosniff' } });
    }
    return new Response(html, { headers: HEADERS });
  },
};

// cap_nhat.bat tải bản mới qua đây khi repo riêng tư: /update/<update-manifest | main | mã commit>/<đường dẫn file>, /update/zip/<mã commit>.
// Token GitHub (secret GH_TOKEN, chỉ đọc) chỉ nằm trên Cloudflare; máy tải phải gửi đúng khoá chung UPDATE_KEY.
async function update(request, env, path) {
  if (!env.UPDATE_KEY || request.headers.get('x-update-key') !== env.UPDATE_KEY) return new Response('Forbidden', { status: 403 });
  const z = path.match(/^\/update\/zip\/([0-9a-f]{40})$/); // máy mới: cả nhánh 1 file zip (1 lượt gọi thay cho ~80.000 file)
  const m = z ? null : path.match(/^\/update\/(update-manifest|main|[0-9a-f]{40})\/(.+)$/); // main: bản mới nhất (Termux lấy bộ tải / lệnh cài)
  if (!z && (!m || m[2].split('/').some(s => s === '' || s === '.' || s === '..'))) return new Response('Not found', { status: 404 });
  const headers = { 'user-agent': 'nro-update' };
  if (env.GH_TOKEN) headers.authorization = 'token ' + env.GH_TOKEN;
  const res = await fetch(z ? `https://codeload.github.com/Eng77-gif/Nro_Project/zip/${z[1]}`
    : `https://raw.githubusercontent.com/Eng77-gif/Nro_Project/${m[1]}/${m[2]}`, { headers });
  return new Response(res.body, { status: res.status, headers: { 'content-type': 'application/octet-stream', 'cache-control': 'no-store' } });
}
