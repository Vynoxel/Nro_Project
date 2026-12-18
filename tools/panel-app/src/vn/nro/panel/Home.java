package vn.nro.panel;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import static vn.nro.panel.Ui.*;

/** Tổng quan máy chủ: trạng thái, chỉ số trực tiếp có biểu đồ, thao tác nhanh, hệ thống, top, người online. */
final class Home extends Screen {
    static final int POLL_MS = 5000; // 120 mẫu x 5 giây = 10 phút trên biểu đồ
    TextView[] val = new TextView[4], sub = new TextView[4];
    TextView heroDesc, onl, upt, st;
    static final int[] GOKU = {101, 65, 66}; // trang phục boss "Gôku" của game, vẽ trên khung đầu trang
    Chart[] charts = new Chart[3];

    Home() {
        super("home", "Trang chủ", false);
    }

    @Override
    String sub() {
        return MainActivity.host();
    }

    @Override
    void build(final LinearLayout m) {
        final LinearLayout box = col();
        m.addView(box);
        LinearLayout sk = card();
        sk.addView(skeleton(3));
        box.addView(sk);
        get("stats", box, r -> {
            JSONObject s = (JSONObject) r;
            box.removeAllViews();
            box.addView(Game.banner("NRO PROJECT", "Panel v" + MainActivity.version(a), Game.hero(GOKU)));

            LinearLayout inf = Game.box("Thông tin máy chủ", st = Game.status("Online", OK));
            onl = Game.info(inf, "users", "Online hiện tại", "—");
            Game.info(inf, "trophy", "Tổng người chơi", fmt(s.optDouble("players")));
            Game.info(inf, "bot", "Bot online", fmt(s.optDouble("botsOnline")));
            upt = Game.info(inf, "event", "Thời gian hoạt động", "—");
            add(box, inf, 14);

            LinearLayout fn = Game.box("Chức năng nhanh", Game.link("Tất cả", () -> a.tab("more")));
            LinearLayout g = row();
            String[][] q = {{"users", "Người chơi", "players"}, {"boss", "Boss", "bosses"}, {"event", "Sự kiện", "events"}, {"gear", "Cài đặt", ""}};
            for (int i = 0; i < q.length; i++) {
                final String k = q[i][2];
                LinearLayout.LayoutParams l = lp(0, H, 1);
                l.leftMargin = i == 0 ? 0 : dp(8);
                g.addView(Game.tile(q[i][0], q[i][1], () -> {
                    if (k.isEmpty()) {
                        a.open(new Game.Settings());
                    } else {
                        a.tab(k);
                    }
                }), l);
            }
            fn.addView(g);
            add(box, fn, 14);

            LinearLayout qa = Game.box("Thao tác nhanh", null);
            LinearLayout ql = list(S2);
            ql.addView(li(lead("save"), "Lưu tất cả", "Lưu dữ liệu người đang online", chev(), () -> More.save(this)));
            ql.addView(li(lead("bell"), "Thông báo", "Gửi thông báo và quà cho cả server", chev(), () -> a.open(new More.Notify())));
            ql.addView(li(lead("event"), "Nạp lại sự kiện", "Đọc lại bảng season_event", chev(), () -> act("season/cmd", Api.o("cmd", "reload"), null, null)));
            ql.addView(li(lead("store"), "Nạp lại cửa hàng", "Áp dụng các sửa đổi cửa hàng", chev(), () -> act("shop/reload", Api.o(), "Đã nạp lại cửa hàng", null)));
            ql.addView(li(lead("shield"), "Gỡ chặn IP", "Gỡ mọi IP đang bị chống DDoS chặn", chev(), () -> act("ddos/unban", Api.o(), null, null)));
            ql.addView(li(lead("power"), "Bảo trì", "Đếm ngược rồi tắt server", chev(), () -> a.open(new More.Maint())));
            qa.addView(ql);
            add(box, qa, 14);

            sec(box, "Tài nguyên");
            kpis(box);
            update(s, true);
            add(box, text("Biểu đồ: 10 phút gần nhất, đo trong lúc mở ứng dụng.", 11.5f, SUB, false), 8).setPadding(dp(4), 0, 0, 0);

            sec(box, "Hệ thống");
            LinearLayout c = card();
            kv(c, "Tài khoản", fmt(s.optDouble("accounts")));
            kv(c, "Nhân vật", fmt(s.optDouble("players")));
            kv(c, "Luồng xử lý", fmt(s.optDouble("threads")));
            kv(c, "Khởi động lúc", s.optString("startedAt"));
            JSONArray se = s.optJSONArray("seasons");
            LinearLayout ev = row();
            ev.setPadding(0, dp(7), 0, dp(7));
            ev.addView(text("Sự kiện", 14, SUB, false), lp(0, H, 1));
            LinearLayout tags = col();
            tags.setGravity(Gravity.END);
            for (int i = 0; se != null && i < se.length(); i++) {
                LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(H, H);
                l.topMargin = i == 0 ? 0 : dp(4);
                tags.addView(tag(se.optString(i), 3), l);
            }
            if (tags.getChildCount() == 0) {
                tags.addView(text("Không có", 14, ON, true));
            }
            ev.addView(tags);
            c.addView(ev);
            box.addView(c);

            sec(box, "Top sức mạnh");
            final LinearLayout top = list(S1);
            top.addView(skeleton(3));
            box.addView(top);
            get("tops?kind=power", top, t -> {
                JSONArray L = (JSONArray) t;
                top.removeAllViews();
                for (int i = 0; i < Math.min(5, L.length()); i++) {
                    JSONObject p = L.getJSONObject(i);
                    top.addView(pRow(this, p, "Hạng " + (i + 1) + "  ·  #" + p.optInt("id"), sh(p.optDouble("point")) + " SM"));
                }
                if (L.length() == 0) {
                    top.addView(empty("Chưa có"));
                }
            });

            sec(box, "Đang online");
            final LinearLayout on = list(S1);
            on.addView(skeleton(2));
            box.addView(on);
            get("players?online=1", on, t -> {
                JSONArray L = (JSONArray) t;
                on.removeAllViews();
                for (int i = 0; i < Math.min(15, L.length()); i++) {
                    JSONObject p = L.getJSONObject(i);
                    on.addView(pRow(this, p, "#" + p.optInt("id"), p.optString("map")));
                }
                if (L.length() == 0) {
                    on.addView(empty("Chưa có ai online"));
                }
            });

            every(POLL_MS, () -> get("stats", x -> update((JSONObject) x, true)));
        });
    }

    static String greet() {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return h < 11 ? "Chào buổi sáng" : h < 14 ? "Chào buổi trưa" : h < 18 ? "Chào buổi chiều" : "Chào buổi tối";
    }

    /** Khung chào: nền hồng → tím nhạt, nhãn trạng thái, lời chào, mô tả; hình ngọc rồng tự vẽ ở góc phải. */
    void hero(LinearLayout box, JSONObject s) {
        boolean maint = s.optBoolean("maintenance");
        android.widget.FrameLayout h = new android.widget.FrameLayout(a);
        h.setBackground(heroBg(22));
        h.setClipToOutline(true);
        lift(h);
        h.addView(new Orb(a), new android.widget.FrameLayout.LayoutParams(dp(132), dp(132), Gravity.TOP | Gravity.END));
        LinearLayout t = col();
        t.setPadding(dp(18), dp(16), dp(104), dp(18));
        LinearLayout chip = row();
        chip.setBackground(shape(S1, 99));
        chip.setPadding(dp(10), dp(5), dp(12), dp(5));
        chip.addView(dot(maint ? WARN : OK, !maint));
        TextView st = text(maint ? "Đang bảo trì" : "Đang chạy", 12.5f, maint ? WARN : OK, true);
        st.setPadding(dp(6), 0, 0, 0);
        chip.addView(st);
        t.addView(chip, new LinearLayout.LayoutParams(H, H));
        add(t, text(greet(), 23, ON, true), 12);
        heroDesc = add(t, text("", 13.5f, SUB, false), 6);
        h.addView(t, new android.widget.FrameLayout.LayoutParams(W, H));
        box.addView(h);
        heroText(s);
    }

    void heroText(JSONObject s) {
        long up = s.optLong("uptimeSec");
        heroDesc.setText(s.optString("server", "NRO") + " đang có " + fmt(s.optDouble("online")) + " người chơi online · chạy liên tục "
                + (up / 86400 > 0 ? up / 86400 + " ngày " : "") + up % 86400 / 3600 + " giờ " + up % 3600 / 60 + " phút.");
    }

    /** Ngọc rồng 3 sao trên quỹ đạo, vài ngôi sao lấp lánh. */
    static final class Orb extends View {
        final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        Orb(android.content.Context c) {
            super(c);
        }

        static android.graphics.Path star(float cx, float cy, float r) {
            android.graphics.Path s = new android.graphics.Path();
            for (int i = 0; i < 10; i++) {
                double an = Math.PI / 2 + i * Math.PI / 5;
                float rr = i % 2 == 0 ? r : r * 0.45f;
                float x = cx + (float) (Math.cos(an) * rr), y = cy - (float) (Math.sin(an) * rr);
                if (i == 0) {
                    s.moveTo(x, y);
                } else {
                    s.lineTo(x, y);
                }
            }
            s.close();
            return s;
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), cx = w * 0.56f, cy = w * 0.48f, d = w / 132f;
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(1.4f * d);
            p.setColor((PRI & 0x00ffffff) | 0x66000000);
            c.save();
            c.rotate(-16, cx, cy);
            c.drawOval(cx - 70 * d, cy - 26 * d, cx + 70 * d, cy + 26 * d, p);
            c.restore();
            p.setColor(dark ? 0x669aa6ff : 0x666f7fe8);
            p.setPathEffect(new android.graphics.DashPathEffect(new float[]{4 * d, 6 * d}, 0));
            c.drawCircle(cx, cy, 46 * d, p);
            p.setPathEffect(null);
            p.setStyle(android.graphics.Paint.Style.FILL);
            p.setColor(0xff000000); // shader dùng alpha của bút: bỏ độ trong của nét quỹ đạo
            p.setShader(new android.graphics.RadialGradient(cx - 10 * d, cy - 11 * d, 40 * d, new int[]{0xffffd45c, 0xfff99a1e, 0xffe0700c}, new float[]{0f, 0.55f, 1f}, android.graphics.Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, 27 * d, p);
            p.setShader(null);
            p.setColor(0x8cffffff);
            c.drawCircle(cx - 10 * d, cy - 11 * d, 6 * d, p);
            p.setColor(0xffe2412f);
            c.drawPath(star(cx - 7 * d, cy - 2 * d, 6 * d), p);
            c.drawPath(star(cx + 8 * d, cy - 2 * d, 6 * d), p);
            c.drawPath(star(cx + 0.5f * d, cy + 11 * d, 6 * d), p);
            p.setColor(PRI);
            c.drawPath(star(cx - 46 * d, cy - 36 * d, 6 * d), p);
            c.drawPath(star(cx + 50 * d, cy + 38 * d, 4.5f * d), p);
            p.setColor(0xff7fb2ff);
            c.drawCircle(cx - 62 * d, cy + 22 * d, 4.5f * d, p);
        }
    }

    void kpis(LinearLayout box) {
        String[] label = {"Người online", "Bộ nhớ", "Tải CPU", "Boss"};
        int[] color = {PRI, dark ? 0xff9aa6ff : 0xff6f7fe8, OK};
        View[] cells = new View[4];
        for (int i = 0; i < 4; i++) {
            LinearLayout k = card();
            k.setPadding(dp(14), dp(12), dp(14), dp(12));
            k.addView(line(label[i], 12.5f, SUB, false));
            val[i] = line("—", 24, ON, true);
            add(k, val[i], 4);
            sub[i] = line("", 12, SUB, false);
            k.addView(sub[i]);
            if (i < 3) {
                charts[i] = new Chart(color[i]);
                LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(W, dp(34));
                cl.topMargin = dp(8);
                k.addView(charts[i], cl);
            } else {
                View sp = new View(a);
                LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(W, dp(34));
                cl.topMargin = dp(8);
                k.addView(sp, cl);
            }
            cells[i] = k;
        }
        ((LinearLayout.LayoutParams) grid(box, 2, cells).getLayoutParams()).topMargin = dp(10);
    }

    void update(JSONObject s, boolean sample) {
        double used = s.optDouble("memUsedMb", 0), max = s.optDouble("memMaxMb", 0), cpu = s.optDouble("cpuLoad", -1);
        float ram = max > 0 ? (float) (used * 100 / max) : 0;
        if (sample) {
            Chart.Live.add((float) s.optDouble("online"), ram, (float) Math.max(0, cpu));
        }
        if (onl != null) {
            long up = s.optLong("uptimeSec");
            boolean mt = s.optBoolean("maintenance");
            onl.setText(fmt(s.optDouble("online")) + " / " + fmt(s.optDouble("maxPlayer")));
            upt.setText((up / 86400 > 0 ? up / 86400 + "n " : "") + up % 86400 / 3600 + "g " + up % 3600 / 60 + "p");
            st.setText(mt ? "Bảo trì" : "Online");
            st.setTextColor(mt ? WARN : OK);
        }
        val[0].setText(fmt(s.optDouble("online")));
        sub[0].setText("tối đa " + fmt(s.optDouble("maxPlayer")));
        val[1].setText(Math.round(ram) + "%");
        sub[1].setText(fmt(used) + " / " + fmt(max) + " MB");
        val[1].setTextColor(ram >= 90 ? BAD : ram >= 75 ? WARN : ON);
        val[2].setText(cpu < 0 ? "—" : String.format(VI, "%.2f", cpu));
        sub[2].setText("trung bình · " + s.optInt("cpus") + " nhân");
        val[3].setText(fmt(s.optDouble("bosses")));
        sub[3].setText(fmt(s.optDouble("botsOnline")) + " bot online");
        for (int i = 0; i < 3; i++) {
            charts[i].set(Chart.Live.get(i));
        }
    }

    /** Dòng người chơi, bấm mở chi tiết. */
    static View pRow(final Screen s, JSONObject p, String sub, String right) {
        final int id = p.optInt("id");
        return li(av(p.optInt("avatar", -1), "users", 40), p.optString("name"), sub, rt(right), () -> s.a.open(new Players.Player(id)));
    }
}
