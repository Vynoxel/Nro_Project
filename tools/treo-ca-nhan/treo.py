#!/usr/bin/env python3
"""Treo up đệ tử cho 1 tài khoản của chính mình. Chạy: python3 treo.py  rồi mở http://127.0.0.1:8123
Trang điều khiển chỉ nghe trên máy này; mật khẩu chỉ nằm trong bộ nhớ, không ghi ra file."""
import collections, json, os, socket, struct, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PHIEN_BAN = 'j2me|2.4.6'
WEB_PORT = 8123
NGUONG = 0.2        # HP / KI / thể lực đệ dưới mức này thì cho ăn đậu
GOI_LON = {-32, -66, -74, 11, -67, -87, 66, 12}   # gói có độ dài 3 byte
DAU = {13, 60, 61, 62, 63, 64, 65, 352, 523, 595, 1715}
CAPSULE = (194, 193)
NPC_DAU_THAN = 4
MAPS = {int(k): v for k, v in json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'maps.json'), encoding='utf-8')).items()}


class Dung(Exception):
    """Dừng hẳn, báo lý do cho chủ tài khoản."""


class MatKetNoi(Exception):
    pass


class Doc:
    def __init__(self, d): self.d, self.p = d, 0
    def _u(self, f):
        v = struct.unpack_from('>' + f, self.d, self.p)[0]; self.p += struct.calcsize('>' + f); return v
    def b(self): return self._u('b')
    def ub(self): return self._u('B')
    def h(self): return self._u('h')
    def i(self): return self._u('i')
    def q(self): return self._u('q')
    def s(self):
        n = self._u('H')
        if self.p + n > len(self.d): raise ValueError('chuỗi quá dài')
        v = self.d[self.p:self.p + n].decode('utf-8', 'replace'); self.p += n; return v


def chuoi(s): e = s.encode(); return struct.pack('>H', len(e)) + e


def doc_do(r, fid, fpr):
    """1 ô đồ -> (id, số lượng) hoặc None nếu ô trống."""
    i = r.h()
    if i == -1: return None
    sl = r.i(); r.s(); r.s()
    for _ in range(r.ub()): r._u(fid); r._u(fpr)
    return i, sl


def doc_tui(d):
    """Gói -36: các bản client khác nhau ở cỡ mã / giá trị chỉ số, lấy cách đọc vừa khít độ dài gói."""
    for fid, fpr in (('h', 'i'), ('B', 'i'), ('h', 'h'), ('B', 'h')):
        try:
            r = Doc(d); r.b(); t = [doc_do(r, fid, fpr) for _ in range(r.ub())]
            if r.p == len(d): return t, (fid, fpr)
        except (struct.error, ValueError): pass
    raise ValueError('không đọc được túi đồ')


def duong_di(tu, den):
    """Danh sách map phải qua (đi bộ bằng cổng), None nếu không tới được."""
    truoc, q = {tu: None}, collections.deque([tu])
    while q:
        m = q.popleft()
        if m == den:
            kq = []
            while truoc[m] is not None: kq.append(m); m = truoc[m]
            return kq[::-1]
        for c in MAPS.get(m, {}).get('cong', []):
            if c[7] in MAPS and c[7] not in truoc: truoc[c[7]] = m; q.append(c[7])
    return None


class Game:
    """1 kết nối: gửi / nhận gói và giữ trạng thái đọc được."""

    def __init__(self, host, port):
        self.sk = socket.create_connection((host, port), timeout=15); self.sk.settimeout(None)
        self.key = None; self.kr = self.kw = 0; self.khoa = threading.Lock(); self.dut = None
        self.map = None; self.lan_map = 0; self.hp = self.hpmax = 1; self.tui = []; self.kieu = ('h', 'i')
        self.hanh_tinh = 0; self.ten = ''; self.co_nv = False; self.chet = False; self.sm = 0
        self.de = None; self.cay = None; self.menu_cay = None; self.capsule = None
        self.captcha = False; self.tin = collections.deque(maxlen=40); self.hop_thoai = None
        self.gui(-27); cmd, d = self._nhan()
        if cmd != -27: raise Dung('Máy chủ không trả lời như mong đợi')
        k = [d[1]]
        for i in range(1, d[0]): k.append(d[1 + i] ^ k[-1])
        self.key = bytes(k)
        threading.Thread(target=self._vong, daemon=True).start()

    def gui(self, cmd, d=b''):
        with self.khoa:
            o = struct.pack('>bH', cmd, len(d)) + d
            if self.key:
                n = len(self.key); o = bytes(x ^ self.key[(self.kw + i) % n] for i, x in enumerate(o)); self.kw = (self.kw + len(o)) % n
            try: self.sk.sendall(o)
            except OSError as e: self.dut = self.dut or str(e)

    def _lay(self, n):
        b = b''
        while len(b) < n:
            c = self.sk.recv(n - len(b))
            if not c: raise EOFError('máy chủ ngắt kết nối')
            b += c
        if self.key:
            k = len(self.key); b = bytes(x ^ self.key[(self.kr + i) % k] for i, x in enumerate(b)); self.kr = (self.kr + n) % k
        return b

    def _nhan(self):
        cmd = struct.unpack('b', self._lay(1))[0]
        if self.key and cmd in GOI_LON:
            k = len(self.key); raw = b''   # 3 byte độ dài: trừ 128 trước rồi mới giải khoá
            while len(raw) < 3:
                c = self.sk.recv(3 - len(raw))
                if not c: raise EOFError('máy chủ ngắt kết nối')
                raw += c
            x = [((v + 128) & 255) ^ self.key[(self.kr + i) % k] for i, v in enumerate(raw)]; self.kr = (self.kr + 3) % k
            return cmd, self._lay(x[0] | x[1] << 8 | x[2] << 16)
        return cmd, self._lay(struct.unpack('>H', self._lay(2))[0])

    def _vong(self):
        try:
            while True:
                cmd, d = self._nhan()
                try: self._xu_ly(cmd, d)
                except (struct.error, ValueError, IndexError) as e: self.tin.append('Không đọc được gói %d: %s' % (cmd, e))
        except Exception as e: self.dut = self.dut or str(e) or type(e).__name__

    def _xu_ly(self, cmd, d):
        r = Doc(d)
        if cmd == -24:
            m = {'id': r.ub()}; [r.b() for _ in range(4)]
            m.update(ten=r.s(), khu=r.b(), x=r.h(), y=r.h(), cong=[], quai=[])
            for _ in range(r.ub()): m['cong'].append([r.h(), r.h(), r.h(), r.h(), r.b(), r.b(), r.s()])
            for _ in range(r.ub()):
                [r.b() for _ in range(5)]; r.h(); r.b(); r.q(); r.b(); r.q(); m['quai'].append((r.h(), r.h())); [r.b() for _ in range(3)]
            self.map = m; self.lan_map += 1; self.chet = False; self.gui(-39)
        elif cmd == -30:
            s = r.b()
            if s == 0: r.i(); r.b(); self.hanh_tinh = r.b(); r.h(); self.ten = r.s(); r.b(); r.b(); self.sm = r.q(); self.co_nv = True
            elif s == 5: self.hp = r.q()
        elif cmd == -42: [r.i() for _ in range(3)]; self.hpmax = max(1, r.q()); r.q(); self.hp = r.q()
        elif cmd == -36:
            if r.b() == 0: self.tui, self.kieu = doc_tui(d)
        elif cmd == -107 and r.b() == 2:
            r.h(); [doc_do(r, *self.kieu) for _ in range(r.ub())]
            v = dict(hp=r.q(), hpmax=r.q(), mp=r.q(), mpmax=r.q()); r.q()
            v.update(ten=r.s(), cap=r.s(), sm=r.q(), tn=r.q(), tt=r.b(), tl=r.h(), tlmax=r.h(), luc=time.time()); self.de = v
        elif cmd == -34:
            s = r.b()
            if s == 0: r.h(); r.s(); r.h(); r.h(); r.b(); c = r.h(); self.cay = (c, r.h())
            elif s == 1:
                m = []
                while r.p < len(d): m.append(r.s())
                self.menu_cay = m
            elif s == 2 and self.cay: self.cay = (r.h(), self.cay[1])
        elif cmd == -91:
            self.capsule = [(r.s(), r.s())[0] for _ in range(r.ub())]
        elif cmd == -17: self.chet = True; self.hp = 0
        elif cmd == -85: self.captcha = True
        elif cmd == -26: self.hop_thoai = r.s(); self.tin.append(self.hop_thoai)
        elif cmd == -25: self.tin.append(r.s())
        elif cmd == -28 and r.b() == 4: self.gui(-28, b'\x0d')   # tải xong dữ liệu: xin vào map

    def so(self, ids): return sum(o[1] for o in self.tui if o and o[0] in ids)
    def nha(self): return 21 + self.hanh_tinh


class Treo:
    def __init__(self):
        self.luong = None; self.g = None; self.dung = threading.Event()
        self.tt = 'Chưa chạy'; self.nk = collections.deque(maxlen=60); self.bat_dau = self.sm0 = None; self.diem = None; self.chuyen = 0

    def ghi(self, s):
        self.tt = s; self.nk.appendleft(time.strftime('%H:%M:%S ') + s); print(s, flush=True)

    def chay(self, cf):
        if self.luong and self.luong.is_alive(): return 'Đang treo rồi'
        self.dung.clear(); self.diem = None; self.sm0 = None; self.chuyen = 0; self.bat_dau = time.time()
        self.luong = threading.Thread(target=self._chay, args=(cf,), daemon=True); self.luong.start(); return 'ok'

    def _chay(self, cf):
        try:
            while True:
                luc = time.time()
                try: self._phien(cf)
                except (MatKetNoi, OSError) as e:
                    # vừa vào lại đã rớt: có thể chủ tài khoản đang chơi, không tranh nhau đăng nhập
                    if self.diem is None or time.time() - luc < 180: raise Dung('Mất kết nối: %s' % e)
                    self.ghi('Mất kết nối (%s), 60 giây nữa vào lại' % e); self._dong(); self.ngu(60, False)
        except Dung as e: self.ghi('Đã dừng: %s' % e)
        except Exception as e: self.ghi('Đã dừng do lỗi: %s: %s' % (type(e).__name__, e))
        finally: self._dong(); cf.clear()

    def _dong(self):
        if self.g:
            try: self.g.sk.close()
            except OSError: pass

    def ngu(self, s, mang=True):
        het = time.time() + s
        while True:
            if self.dung.wait(min(.1, max(0, het - time.time()))): raise Dung('anh bấm Dừng')
            if mang and self.g.captcha: raise Dung('game hiện captcha. Vào game nhập captcha, xong bấm Bắt đầu lại')
            if mang and self.g.dut: raise MatKetNoi(self.g.dut)
            if time.time() >= het: return

    def cho(self, dk, s):
        het = time.time() + s
        while time.time() < het:
            if dk(): return True
            self.ngu(.1)
        return bool(dk())

    def _phien(self, cf):
        g = None
        self.ghi('Đang đăng nhập %s:%d' % (cf['host'], cf['port']))
        g = self.g = Game(cf['host'], cf['port'])
        g.gui(-29, b'\x02\x01\x01\x00' + struct.pack('>ii', 320, 240) + b'\x00\x01' + chuoi(PHIEN_BAN))
        g.gui(-29, b'\x00' + chuoi(cf['user']) + chuoi(cf['pass']))
        if not self.cho(lambda: (g.map and g.co_nv) or (g.hop_thoai and not g.co_nv), 40) or not g.map:
            raise Dung('không vào được game. %s' % (g.hop_thoai or 'Máy chủ không gửi dữ liệu nhân vật (có thể khác phiên bản %s)' % PHIEN_BAN))
        self.ghi('Đã vào game: %s, %s khu %d' % (g.ten, g.map['ten'], g.map['khu'])); self.ngu(1)
        self.xem_de(True)
        if self.diem is None:   # lần đầu: chốt chỗ treo
            self.sm0 = g.de['sm']; m = g.map
            if cf['map'] is None:
                if m['id'] == g.nha(): raise Dung('nhân vật đang ở nhà, hãy chọn map treo hoặc ra chỗ cần treo rồi thoát game')
                self.diem = dict(id=m['id'], ten=m['ten'], khu=m['khu'], x=m['x'], y=m['y'])
            else: self.diem = dict(id=cf['map'], ten=MAPS[cf['map']]['ten'], khu=None, x=None, y=None)
        self.ra_cho_treo()
        while True:
            self.ngu(3)
            if g.chet:
                self.ghi('Sư phụ bị hạ, về nhà'); n = g.lan_map; g.gui(-15)
                if not self.cho(lambda: g.lan_map > n, 15): raise Dung('không về nhà được sau khi bị hạ')
                self.lay_dau(); self.ra_cho_treo(); continue
            if g.map['id'] != self.diem['id']: self.ra_cho_treo()
            de = self.xem_de()
            if de['tt'] not in (2, 4): g.gui(-108, b'\x02')   # bảo đệ tử tấn công
            doi = de['hp'] > 0 and any(de[a] < de[a + 'max'] * NGUONG for a in ('hp', 'mp', 'tl')) or g.hp < g.hpmax * NGUONG
            if not doi: continue
            if g.so(DAU) > 0: self.dung_do(DAU)
            else:
                self.ghi('Hết đậu, về nhà lấy'); self.ve_nha(); self.lay_dau(); self.ra_cho_treo()

    def xem_de(self, dau=False):
        g = self.g; t = time.time(); g.gui(-107, b'\x00')
        if not self.cho(lambda: g.de and g.de['luc'] >= t, 10) and (dau or time.time() - g.de['luc'] > 60):
            raise Dung('không đọc được thông tin đệ tử (nhân vật chưa có đệ tử, hoặc máy chủ khác phiên bản)')
        return g.de

    def dung_do(self, ids):
        g = self.g; i = next((o[0] for o in g.tui if o and o[0] in ids), None)
        if i is None: return False
        g.gui(-43, struct.pack('>bbbh', 0, 1, -1, i)); return True

    def di(self, x, y):
        """Đi từng bước ngắn như người chơi."""
        m = self.g.map; n = max(1, int(max(abs(x - m['x']), abs(y - m['y'])) / 45)); x0, y0 = m['x'], m['y']
        for k in range(1, n + 1):
            if self.g.map is not m: return
            m['x'], m['y'] = round(x0 + (x - x0) * k / n), round(y0 + (y - y0) * k / n)
            self.g.gui(-7, struct.pack('>bhh', 1 if y != y0 else 0, m['x'], m['y'])); self.ngu(.12)

    def qua_cong(self, den):
        g = self.g; m = g.map; mau = next(c for c in MAPS[m['id']]['cong'] if c[7] == den)
        c = next((c for c in m['cong'] if c[6].strip().lower() == mau[0].strip().lower()), None)
        if c is None: raise Dung('%s không có cổng sang %s' % (m['ten'], mau[0]))
        for _ in range(3):
            n = g.lan_map; self.di((c[0] + c[2]) // 2, c[3]); g.gui(-33 if c[5] else -23)
            if self.cho(lambda: g.lan_map > n, 6): self.ngu(1); return
        raise Dung('không qua được cổng sang %s: %s' % (mau[0], g.tin[-1] if g.tin else ''))

    def bay(self, chon):
        """Dùng capsule, chon(tên) chọn dòng. False nếu không có capsule / không có dòng đó."""
        g = self.g; g.capsule = None
        if not self.dung_do(CAPSULE) or not self.cho(lambda: g.capsule is not None, 8): return False
        i = next((i for i, t in enumerate(g.capsule) if chon(t)), None)
        if i is None: return False
        n = g.lan_map; g.gui(-91, struct.pack('b', i)); return self.cho(lambda: g.lan_map > n, 15)

    def den_map(self, den, ten):
        g = self.g
        duong = duong_di(g.map['id'], den)
        if duong is None or len(duong) > 2:
            cu = ten.strip().lower()
            if self.bay((lambda t: t == 'Về nhà') if den == g.nha() else (lambda t: t.split(':')[-1].strip().lower() == cu)): self.ngu(1)
        for _ in range(40):
            if g.map['id'] == den: return
            duong = duong_di(g.map['id'], den)
            if duong is None: break
            self.qua_cong(duong[0])
        raise Dung('không đi tới %s được: cần capsule (193 / 194) trong hành trang, hoặc chọn map đi bộ được từ nhà' % ten)

    def ve_nha(self): self.den_map(self.g.nha(), MAPS[self.g.nha()]['ten']); self.chuyen += 1

    def ra_cho_treo(self):
        g, d = self.g, self.diem
        if g.map['id'] != d['id']: self.ghi('Ra %s' % d['ten']); self.den_map(d['id'], d['ten'])
        if d['x'] is None:   # map chọn từ danh sách: đứng cạnh con quái ở giữa map
            q = sorted(g.map['quai'])
            if not q: raise Dung('%s không có quái' % d['ten'])
            d.update(khu=g.map['khu'], x=q[len(q) // 2][0], y=q[len(q) // 2][1])
        if d['khu'] != g.map['khu']:
            n = g.lan_map; self.ngu(5); g.gui(21, struct.pack('b', d['khu']))
            if not self.cho(lambda: g.lan_map > n, 6): self.ghi('Khu %d đầy, treo ở khu %d' % (d['khu'], g.map['khu']))
        self.di(d['x'], d['y']); g.gui(-108, b'\x02')
        self.ghi('Đang treo ở %s khu %d, còn %d đậu' % (g.map['ten'], g.map['khu'], g.so(DAU)))

    def lay_dau(self):
        """Thu hoạch cây đậu thần ở nhà. Chỉ bấm khi mục đầu là "Thu hoạch": không bao giờ bấm mục tốn ngọc."""
        g = self.g
        while True:
            g.cay = None; g.gui(-34, b'\x02')
            if not self.cho(lambda: g.cay, 10): raise Dung('không thấy cây đậu thần ở nhà')
            co, toi_da = g.cay; truoc = g.so(DAU)
            if co > 0:
                g.menu_cay = None; g.gui(-34, b'\x01'); self.cho(lambda: g.menu_cay, 8)
                if not g.menu_cay or not g.menu_cay[0].lower().startswith('thu'): raise Dung('cây đậu thần đang nâng cấp, không thu hoạch được')
                g.gui(22, struct.pack('bbb', NPC_DAU_THAN, 0, 0)); self.cho(lambda: g.so(DAU) > truoc, 5)
            n = g.so(DAU)
            if n >= max(1, toi_da // 2) or (n and n == truoc and co): break   # đủ dùng, hoặc túi đã đầy đậu
            self.tt = 'Ở nhà chờ cây ra đậu (có %d, cây %d/%d)' % (n, g.cay[0], toi_da); self.ngu(30)
        self.ghi('Đã lấy đậu: %d viên' % g.so(DAU))

    def trang_thai(self):
        g, de = self.g, self.g and self.g.de; chay = bool(self.luong and self.luong.is_alive())
        return dict(chay=chay, tt=self.tt, nk=list(self.nk), phut=int((time.time() - self.bat_dau) / 60) if chay else 0, chuyen=self.chuyen,
                    nv=g and g.ten, map=g and g.map and '%s khu %d' % (g.map['ten'], g.map['khu']), hp=g and [g.hp, g.hpmax], dau=g and g.so(DAU),
                    de=de, tang=de['sm'] - self.sm0 if de and self.sm0 is not None else 0, tin=list(g.tin)[-5:][::-1] if g else [])


TRANG = '''<!doctype html><html lang=vi><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1"><title>Treo đệ tử</title>
<style>body{font:16px/1.5 system-ui,sans-serif;max-width:640px;margin:0 auto;padding:16px;background:#14171c;color:#e8eaed}
label{display:block;margin:10px 0 4px}input,select,button{font:inherit;width:100%;box-sizing:border-box;padding:10px;border-radius:8px;border:1px solid #4a5261;background:#1e232b;color:inherit}
.h{display:flex;gap:10px}.h>*{flex:1}button{background:#e07b1a;border:0;color:#14171c;font-weight:600;margin-top:14px}#d{background:#3a4250;color:#e8eaed}
table{width:100%;border-collapse:collapse;margin:14px 0}td{padding:6px 0;border-bottom:1px solid #2c333e}td:last-child{text-align:right}#tt{margin:16px 0;font-weight:600}pre{white-space:pre-wrap;font-size:13px;color:#b4bbc6}</style>
<h1>Treo đệ tử</h1><form id=f><div class=h><div><label for=host>Máy chủ (IP / tên miền)</label><input id=host list=ds required><datalist id=ds></datalist></div><div style="flex:.5"><label for=port>Cổng</label><input id=port type=number value=14445 required></div></div>
<label for=user>Tài khoản</label><input id=user autocomplete=username required><label for=pass>Mật khẩu</label><input id=pass type=password autocomplete=current-password required>
<label for=map>Chỗ treo</label><select id=map><option value="">Chỗ nhân vật đang đứng lúc đăng nhập</option></select><div class=h><button>Bắt đầu</button><button type=button id=d>Dừng</button></div></form>
<div id=tt role=status></div><table id=b></table><pre id=nk></pre><script>
const $=i=>document.getElementById(i),so=n=>Number(n||0).toLocaleString('vi');
for(let i=1;i<15;i++)ds.append(new Option('','dragon'+i+'.teamobi.com'));
for(const i of['host','port','user'])$(i).value=localStorage[i]||$(i).value;
const post=(u,o)=>fetch(u,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(o||{})}).then(r=>r.json());
f.onsubmit=async e=>{e.preventDefault();for(const i of['host','port','user'])localStorage[i]=$(i).value;const r=await post('/chay',{host:host.value.trim(),port:+port.value,user:user.value,pass:pass.value,map:map.value?+map.value:null});if(r.kq!='ok')alert(r.kq);ve()};
d.onclick=()=>post('/dung').then(ve);
fetch('/maps').then(r=>r.json()).then(m=>{for(const [h,l] of Object.entries(m)){const g=document.createElement('optgroup');g.label='Đi bộ từ '+h;for(const [i,t] of l)g.append(new Option(t,i));map.append(g)}});
async function ve(){let s;try{s=await(await fetch('/tt')).json()}catch{$('tt').textContent='Chương trình treo.py đã tắt';return}
$('tt').textContent=s.tt;const r=[];if(s.nv){r.push(['Nhân vật',s.nv],['Đang ở',s.map||''],['HP sư phụ',so(s.hp[0])+' / '+so(s.hp[1])],['Đậu còn',s.dau]);if(s.de)r.push(['Sức mạnh đệ tử',so(s.de.sm)],['Đệ tử tăng được',so(s.tang)],['HP đệ tử',so(s.de.hp)+' / '+so(s.de.hpmax)],['KI đệ tử',so(s.de.mp)+' / '+so(s.de.mpmax)],['Thể lực đệ tử',so(s.de.tl)+' / '+so(s.de.tlmax)]);r.push(['Đã treo',s.phut+' phút'],['Số lần về lấy đậu',s.chuyen])}
b.replaceChildren(...r.map(x=>{const t=document.createElement('tr');for(const v of x)t.insertCell().textContent=v;return t}));nk.textContent=s.nk.join('\\n')+(s.tin.length?'\\n\\nTin từ game:\\n'+s.tin.join('\\n'):'')}
ve();setInterval(ve,2000)</script></html>'''

TREO = Treo()


class Web(BaseHTTPRequestHandler):
    def log_message(self, *a): pass

    def tra(self, o, kieu='application/json', ma=200):
        b = (o if isinstance(o, str) else json.dumps(o, ensure_ascii=False)).encode()
        self.send_response(ma); self.send_header('Content-Type', kieu + '; charset=utf-8'); self.send_header('Content-Length', str(len(b)))
        self.send_header('Cache-Control', 'no-store'); self.send_header('X-Frame-Options', 'DENY'); self.end_headers(); self.wfile.write(b)

    def hop_le(self):   # chặn trang web lạ trong trình duyệt gọi vào
        ok = self.headers.get('Host', '') in ('127.0.0.1:%d' % WEB_PORT, 'localhost:%d' % WEB_PORT)
        if not ok: self.tra({'kq': 'từ chối'}, ma=403)
        return ok

    def do_GET(self):
        if not self.hop_le(): return
        if self.path == '/': self.tra(TRANG, 'text/html')
        elif self.path == '/tt': self.tra(TREO.trang_thai())
        elif self.path == '/maps':
            self.tra({MAPS[h]['ten']: [(i, MAPS[i]['ten']) for i in sorted(MAPS) if i not in (21, 22, 23) and duong_di(h, i)] for h in (21, 22, 23)})
        else: self.tra({}, ma=404)

    def do_POST(self):
        if not self.hop_le(): return
        if self.headers.get('Content-Type') != 'application/json': return self.tra({'kq': 'từ chối'}, ma=403)
        try: o = json.loads(self.rfile.read(min(int(self.headers.get('Content-Length', 0)), 10000)) or '{}')
        except ValueError: return self.tra({'kq': 'dữ liệu sai'}, ma=400)
        if self.path == '/dung': TREO.dung.set(); return self.tra({'kq': 'ok'})
        try:
            cf = dict(host=str(o['host']), port=int(o['port']), user=str(o['user']), map=None if o['map'] is None else int(o['map'])); cf['pass'] = str(o['pass'])
            if cf['map'] is not None and cf['map'] not in MAPS: raise ValueError
        except (KeyError, TypeError, ValueError): return self.tra({'kq': 'thiếu hoặc sai thông tin'}, ma=400)
        self.tra({'kq': TREO.chay(cf)})


def tu_kiem():
    do = struct.pack('>hi', 13, 5) + chuoi('') * 2 + b'\x01'
    for fid, fpr in ('hi', 'Bi', 'hh', 'Bh'):
        t, _ = doc_tui(b'\x00\x02' + do + struct.pack('>' + fid + fpr, 48, 100) + b'\xff\xff'); assert t == [(13, 5), None]
    assert duong_di(21, 1) == [0, 1] and duong_di(1, 21) == [0, 21] and duong_di(21, 105) is None
    print('tự kiểm ok')


if __name__ == '__main__':
    if '--kiem' in sys.argv: tu_kiem(); sys.exit()
    print('Mở http://127.0.0.1:%d' % WEB_PORT, flush=True)
    ThreadingHTTPServer(('127.0.0.1', WEB_PORT), Web).serve_forever()
