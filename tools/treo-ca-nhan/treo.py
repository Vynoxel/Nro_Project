#!/usr/bin/env python3
"""Treo up đệ tử cho 1 tài khoản của chính mình. Chạy: python3 treo.py  rồi mở http://127.0.0.1:8123
Trang điều khiển chỉ nghe trên máy này; mật khẩu chỉ nằm trong bộ nhớ, không ghi ra file.
Bản chạy hẳn trên Cloudflare (không cần máy nào bật): cloudflare/treo/bot.js."""
import collections, json, os, socket, struct, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PHIEN_BAN = 'j2me|2.4.6'
WEB_PORT = 8123
GOI_LON = {-32, -66, -74, 11, -67, -87, 66, 12}   # gói có độ dài 3 byte
DAU = {13, 60, 61, 62, 63, 64, 65, 352, 523, 595, 1715}
CAPSULE = (194, 193)
NPC_DAU_THAN = 4
THU_MUC = os.path.dirname(os.path.abspath(__file__))
with open(os.path.join(THU_MUC, 'maps.json'), encoding='utf-8') as _f: MAPS = {int(k): v for k, v in json.load(_f).items()}


class Dung(Exception):
    """Dừng hẳn, báo lý do cho chủ tài khoản."""


class Xong(Dung):
    """Tới mốc tự dừng, không phải lỗi."""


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


KIEU = (('h', 'i'), ('B', 'i'), ('h', 'h'), ('B', 'h'))


def doc_tui(d):
    """Gói -36: các bản client khác nhau ở cỡ mã / giá trị chỉ số, lấy cách đọc vừa khít độ dài gói."""
    for fid, fpr in KIEU:
        try:
            r = Doc(d); r.b(); t = [doc_do(r, fid, fpr) for _ in range(r.ub())]
            if r.p == len(d): return t, (fid, fpr)
        except (struct.error, ValueError): pass
    raise ValueError('không đọc được túi đồ')


def doc_tui_nhan_vat(r):
    """Túi đồ trong gói nhân vật (-30/0), r đang ở sau tên: đúng cách đọc thì đồ mặc, túi, rương đều hợp lệ. None nếu không đọc được."""
    p0 = r.p
    for k in KIEU:
        try:
            r.p = p0 + 2 + 8 + 2 + 2 + 1; n = r.ub(); r.p += 2 * n + 8 + 4 + 4   # cờ, sức mạnh, hành tinh, kỹ năng, vàng / ngọc
            _, tui, _ = [[doc_do(r, *k) for _ in range(r.ub())] for _ in range(3)]
            if all(o is None or o[0] >= 0 and o[1] >= 0 for o in tui): return tui, k
        except (struct.error, ValueError): pass
    return None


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
        self.map = None; self.lan_map = 0; self.hp = self.hpmax = 1; self.tui = []; self.co_tui = False; self.kieu = ('h', 'i')
        self.hanh_tinh = 0; self.ten = ''; self.co_nv = False; self.chet = False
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
            if s == 0: r.i(); r.b(); self.hanh_tinh = r.b(); r.h(); self.ten = r.s(); self.co_nv = True; t = doc_tui_nhan_vat(r)
            elif s == 5: self.hp = r.q()
            if s == 0 and t: (self.tui, self.kieu), self.co_tui = t, True
        elif cmd == -42: [r.i() for _ in range(3)]; self.hpmax = max(1, r.q()); r.q(); self.hp = r.q()
        elif cmd == -36:
            s = r.b()
            if s == 0: self.tui, self.kieu = doc_tui(d); self.co_tui = True
            elif s == 2:   # chỉ đổi số lượng 1 ô
                i, sl = r.ub(), r.i()
                if i < len(self.tui) and self.tui[i]: self.tui[i] = (self.tui[i][0], sl) if sl > 0 else None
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
        elif cmd == -28 and r.b() == 4: self.gui(-28, b'\x0d'); self.gui(-38)   # như client: sẵn sàng + tải xong, máy chủ mới gửi nhân vật

    def so(self, ids): return sum(o[1] for o in self.tui if o and o[0] in ids)
    def nha(self): return 21 + self.hanh_tinh


class Treo:
    def __init__(self):
        self.luong = None; self.g = None; self.dung = threading.Event()
        self.tt = 'Chưa chạy'; self.nk = collections.deque(maxlen=60); self.bat_dau = self.sm0 = None; self.diem = None; self.chuyen = 0; self.loi = False; self.may = ''; self.nguong = 0.2; self.an = []
        self.ls = collections.deque(maxlen=5760)   # [giây, sức mạnh đệ], 15 giây 1 mốc: đủ 24 giờ

    def ghi(self, s):
        self.tt = s; self.nk.appendleft(time.strftime('%H:%M:%S ') + s); print(s, flush=True)

    def chay(self, cf):
        if self.luong and self.luong.is_alive(): return 'Đang treo rồi'
        self.dung.clear(); self.diem = None; self.sm0 = None; self.chuyen = 0; self.bat_dau = time.time(); self.loi = False; self.an = []; self.nguong = cf['nguong']; self.ls.clear(); self.may = '%s:%d' % (cf['host'], cf['port'])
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
        except Dung as e: self.loi = not self.dung.is_set() and not isinstance(e, Xong); self.ghi('Đã dừng: %s' % e)
        except Exception as e: self.loi = True; self.ghi('Đã dừng do lỗi: %s: %s' % (type(e).__name__, e))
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
        g.gui(-29, b'\x00' + chuoi(cf['user']) + chuoi(cf['pass']) + chuoi(PHIEN_BAN.split('|')[1]) + b'\x00')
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
            if cf['dungGio'] and time.time() - self.bat_dau >= cf['dungGio'] * 3600: raise Xong('đã treo đủ %g giờ' % cf['dungGio'])
            if cf['dungSm'] and g.de['sm'] >= cf['dungSm'] * 1e6: raise Xong('đệ tử đã đạt %g triệu sức mạnh' % cf['dungSm'])
            if g.chet:
                self.ghi('Sư phụ bị hạ, về nhà'); n = g.lan_map; g.gui(-15)
                if not self.cho(lambda: g.lan_map > n, 15): raise Dung('không về nhà được sau khi bị hạ')
                self.lay_dau(); self.ra_cho_treo(); continue
            if g.map['id'] != self.diem['id']: self.ra_cho_treo()
            de = self.xem_de()
            if de['tt'] not in (2, 4): g.gui(-108, b'\x02')   # bảo đệ tử tấn công
            doi = de['hp'] > 0 and any(de[a] < de[a + 'max'] * self.nguong for a in ('hp', 'mp', 'tl')) or g.hp < g.hpmax * self.nguong
            if not doi or not g.co_tui: continue   # chưa biết túi có gì thì khoan về nhà
            if g.so(DAU) > 0: self.dung_do(DAU); self.an.append(time.time())
            else:
                self.ghi('Hết đậu, về nhà lấy'); self.ve_nha(); self.lay_dau(); self.ra_cho_treo()

    def xem_de(self, dau=False):
        g = self.g; t = time.time(); g.gui(-107)
        if not self.cho(lambda: g.de and g.de['luc'] >= t, 10) and (dau or time.time() - g.de['luc'] > 60):
            raise Dung('không đọc được thông tin đệ tử (nhân vật chưa có đệ tử, hoặc máy chủ khác phiên bản)')
        if not self.ls or time.time() - self.ls[-1][0] >= 15: self.ls.append((int(time.time()), g.de['sm']))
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
            cu = m['y']; m['x'], m['y'] = round(x0 + (x - x0) * k / n), round(y0 + (y - y0) * k / n)
            self.g.gui(-7, struct.pack('>bhh', 1, m['x'], m['y']) if m['y'] != cu else struct.pack('>bh', 0, m['x'])); self.ngu(.12)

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
            ve_nha = lambda t: t == 'Về nhà'
            if self.bay(ve_nha if den == g.nha() else lambda t: t.split(':')[-1].strip().lower() == cu): self.ngu(1)
            elif duong is None and den != g.nha() and self.bay(ve_nha): self.ngu(1)   # capsule không có map đó: về nhà rồi đi bộ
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
        g, chay = self.g, bool(self.luong and self.luong.is_alive()); m, de = g and g.map, g and g.de
        return dict(chay=chay, loi=self.loi, tt=self.tt, nk=list(self.nk), giay=int(time.time() - self.bat_dau) if chay else 0, chuyen=self.chuyen, may=self.may,
                    nv=g and g.ten, hp=g and [g.hp, g.hpmax], dau=g and g.so(DAU), capsule=bool(g and g.so(CAPSULE)), de=de, nguong=self.nguong, an=len(self.an),
                    duDau=int((self.an[-1] - self.an[0]) / (len(self.an) - 1) * g.so(DAU)) if g and len(self.an) >= 3 else None,
                    tang=de['sm'] - self.sm0 if de and self.sm0 is not None else 0, tin=list(g.tin)[::-1] if g else [],
                    map=m and dict(id=m['id'], ten=m['ten'], khu=m['khu'], x=m['x'], y=m['y'], quai=m['quai'], cong=[[c[0], c[1], c[2], c[3], c[6]] for c in m['cong']]),
                    diem=self.diem)

    def lich_su(self):
        l = list(self.ls); b = max(1, len(l) // 300)
        return l[:-1][::b] + l[-1:]


TINH = {'/': ('index.html', 'text/html; charset=utf-8'), '/dau.png': ('dau.png', 'image/png')}
TREO = Treo()


def ds_map():
    return {MAPS[h]['ten']: [(i, MAPS[i]['ten']) for i in sorted(MAPS) if i not in (21, 22, 23) and duong_di(h, i)] for h in (21, 22, 23)}


def bat_dau(o):
    """Kiểm tra thiết lập từ trang web rồi treo. Trả 'ok' hoặc lý do."""
    try:
        cf = dict(host=str(o['host']), port=int(o['port']), user=str(o['user']), map=None if o['map'] is None else int(o['map'])); cf['pass'] = str(o['pass'])
        cf.update(nguong=float(o.get('nguong') or 0.2), dungGio=float(o.get('dungGio') or 0), dungSm=float(o.get('dungSm') or 0))
        if not (0.05 <= cf['nguong'] <= 0.9 and cf['dungGio'] >= 0 and cf['dungSm'] >= 0): raise ValueError
        if cf['map'] is not None and cf['map'] not in MAPS: raise ValueError
    except (KeyError, TypeError, ValueError): return 'thiếu hoặc sai thông tin'
    return TREO.chay(cf)


class Web(BaseHTTPRequestHandler):
    def log_message(self, *a): pass

    def tra(self, o, kieu='application/json; charset=utf-8', ma=200):
        b = o if isinstance(o, bytes) else json.dumps(o, ensure_ascii=False).encode()
        self.send_response(ma); self.send_header('Content-Type', kieu); self.send_header('Content-Length', str(len(b)))
        self.send_header('Cache-Control', 'no-store'); self.send_header('X-Frame-Options', 'DENY'); self.end_headers(); self.wfile.write(b)

    def hop_le(self):   # chặn trang web lạ trong trình duyệt gọi vào
        ok = self.headers.get('Host', '') in ('127.0.0.1:%d' % WEB_PORT, 'localhost:%d' % WEB_PORT)
        if not ok: self.tra({'kq': 'từ chối'}, ma=403)
        return ok

    def do_GET(self):
        if not self.hop_le(): return
        if self.path in TINH:
            ten, kieu = TINH[self.path]
            with open(os.path.join(THU_MUC, 'web', ten), 'rb') as f: self.tra(f.read(), kieu)
        elif self.path == '/tt': self.tra(TREO.trang_thai())
        elif self.path == '/lichsu': self.tra(TREO.lich_su())
        elif self.path == '/maps':
            self.tra(ds_map())
        else: self.tra({}, ma=404)

    def do_POST(self):
        if not self.hop_le(): return
        if self.headers.get('Content-Type') != 'application/json': return self.tra({'kq': 'từ chối'}, ma=403)
        try: o = json.loads(self.rfile.read(min(int(self.headers.get('Content-Length', 0)), 10000)) or '{}')
        except ValueError: return self.tra({'kq': 'dữ liệu sai'}, ma=400)
        if self.path == '/dung': TREO.dung.set(); return self.tra({'kq': 'ok'})
        self.tra({'kq': bat_dau(o)})


def tu_kiem():
    do = struct.pack('>hi', 13, 5) + chuoi('') * 2 + b'\x01'
    for fid, fpr in ('hi', 'Bi', 'hh', 'Bh'):
        t, _ = doc_tui(b'\x00\x02' + do + struct.pack('>' + fid + fpr, 48, 100) + b'\xff\xff'); assert t == [(13, 5), None]
    assert duong_di(21, 1) == [0, 1] and duong_di(1, 21) == [0, 21] and duong_di(21, 105) is None
    g = object.__new__(Game); g.tui = [(13, 5), None]
    g._xu_ly(-36, struct.pack('>bbi', 2, 0, 4)); assert g.so(DAU) == 4
    g._xu_ly(-36, struct.pack('>bbi', 2, 0, 0)); g._xu_ly(-36, struct.pack('>bbi', 2, 1, 3)); assert g.so(DAU) == 0
    g.hanh_tinh = 0; nv = struct.pack('>bibbh', 0, 1, 0, 2, 5) + chuoi('abc') + struct.pack('>bbqhhb', 0, 0, 9, 0, 0, 2) + struct.pack('>b2hqii', 2, 7, 8, 1, 2, 3)
    g._xu_ly(-30, nv + b'\x01\xff\xff' + b'\x02' + do + struct.pack('>hi', 48, 100) + b'\xff\xff' + b'\x00' + b'\x00' * 30)
    assert g.co_tui and g.so(DAU) == 5 and g.hanh_tinh == 2
    print('tự kiểm ok')


if __name__ == '__main__':
    if '--kiem' in sys.argv: tu_kiem(); sys.exit()
    print('Mở http://127.0.0.1:%d' % WEB_PORT, flush=True)
    ThreadingHTTPServer(('127.0.0.1', WEB_PORT), Web).serve_forever()
