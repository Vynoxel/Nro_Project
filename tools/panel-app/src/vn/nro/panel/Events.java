package vn.nro.panel;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

import static vn.nro.panel.Ui.*;

/** Sự kiện: xem đang chạy, bật / tắt / tự động, hẹn ngày, chốt top. */
final class Events extends Screen {
    Events() {
        super("events", "Sự kiện", false);
    }

    @Override
    void actions(LinearLayout bar) {
        bar.addView(a.iconBtn("save", "Nạp lại dữ liệu sự kiện", () -> act("season/cmd", Api.o("cmd", "reload"), null, r -> a.reload())));
    }

    @Override
    void build(final LinearLayout m) {
        m.addView(skeleton(3));
        get("seasons", m, r -> {
            JSONArray L = (JSONArray) r;
            m.removeAllViews();
            m.addView(Game.banner("SỰ KIỆN", "Quản lý sự kiện", null));
            LinearLayout on = section(m, "Đang diễn ra"), main = col(), sub = col();
            for (int i = 0; i < L.length(); i++) {
                JSONObject x = L.getJSONObject(i);
                (x.optBoolean("active") ? on : x.optBoolean("sub") ? sub : main).addView(eventRow(x));
            }
            if (on.getChildCount() == 0) {
                on.addView(empty("Không có sự kiện nào đang chạy"));
            }
            if (main.getChildCount() > 0) {
                sec(m, "Sự kiện theo mùa");
                m.addView(main);
            }
            if (sub.getChildCount() > 0) {
                sec(m, "Sự kiện phụ");
                m.addView(sub);
            }
        });
    }

    static LinearLayout section(LinearLayout m, String title) {
        sec(m, title);
        LinearLayout c = col();
        m.addView(c);
        return c;
    }

    View eventRow(final JSONObject x) {
        boolean on = x.optBoolean("active");
        String w = x.optString("window");
        LinearLayout c = col();
        c.setBackground(Game.glow(S1, 16));
        c.setPadding(dp(3), dp(6), dp(3), dp(16));
        String n = x.optString("name").toLowerCase(VI);
        FrameLayout ic = lead(n.contains("top") || n.contains("đua") ? "trophy" : n.contains("boss") ? "boss" : "event", 0xff1e2633, on ? PRI : SUB);
        ic.setLayoutParams(new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView st = tag(on ? "Đang diễn ra" : "Tắt", on ? 3 : 0);
        if (on) {
            android.graphics.drawable.GradientDrawable g = shape(PRIC, 99);
            g.setStroke(Math.max(1, dp(1)), PRI);
            st.setBackground(g);
            st.setTextColor(PRI);
        }
        c.addView(li(ic, x.optString("name"), "Thời gian: " + (w.isEmpty() ? x.optString("mode") : w), st, null));
        LinearLayout b = Game.cta(on ? "Quản lý sự kiện" : "Xem chi tiết", null, () -> sheet(x));
        b.setMinimumHeight(dp(42));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(W, H);
        bl.leftMargin = dp(82);
        bl.rightMargin = dp(16);
        c.addView(b, bl);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(W, H);
        l.bottomMargin = dp(12);
        c.setLayoutParams(l);
        return c;
    }

    void sheet(final JSONObject x) {
        final int id = x.optInt("id");
        final boolean sub = x.optBoolean("sub");
        LinearLayout b = col();
        LinearLayout tags = row();
        tags.addView(tag(x.optBoolean("active") ? "đang chạy" : "không chạy", x.optBoolean("active") ? 1 : 0));
        tags.addView(Players.Player.gap(tag(x.optString("mode"), 0)));
        b.addView(tags);
        LinearLayout c = col();
        c.setBackground(shape(S2, 12));
        c.setPadding(dp(14), dp(6), dp(14), dp(6));
        kv(c, "Mốc", x.optString("anchor", "—"));
        kv(c, "Diễn ra", x.optString("window", "—"));
        kv(c, "Rơi đồ", fmt(x.optDouble("drops")) + " món");
        kv(c, "Đổi quà", fmt(x.optDouble("exchanges")) + " dòng");
        kv(c, "Đua top", fmt(x.optDouble("tops")) + " bảng");
        add(b, c, 14);
        if (sub) {
            LinearLayout[] t = two(b);
            final TextView from = dateField(t[0], "Bắt đầu", x.optString("from"), false), to = dateField(t[1], "Kết thúc", x.optString("to"), false);
            add(b, btn("Lưu thời gian", null, OUT, () -> cmd("hen " + id + " " + or(from) + " " + or(to))), 12);
        }
        if (sub) {
            btns(b, btn("Bật tay", null, FILL, () -> cmd("bat " + id)), btn("Tắt tay", null, DANGER, () -> cmd("tat " + id)));
        } else {
            btns(b, btn("Bật tay", null, FILL, () -> cmd("bat " + id)), btn("Tắt tay", null, DANGER, () -> cmd("tat " + id)), btn("Tự động", null, TONAL, () -> cmd("tudong " + id)));
        }
        final String top = sub ? (x.optString("name").contains("Quy Lão") ? "chottopql" : null) : "chottop " + id;
        if (top != null) {
            add(b, btn("Chốt top và phát quà", null, OUT, () -> confirm("Chốt top?", "Chốt top " + x.optString("name") + " và phát quà cho người thắng.", "Chốt top", false, () -> cmd(top))), 10);
        }
        add(b, text("Bật tay: chạy ngay bất kể lịch. Tắt tay: dừng ngay. Tự động: theo lịch.", 12.5f, SUB, false), 12);
        Ui.sheet(x.optString("name"), b, false);
    }

    static String or(TextView t) {
        String s = t.getText().toString();
        return s.isEmpty() || s.equals("—") ? "-" : s;
    }

    void cmd(String c) {
        closeAll();
        act("season/cmd", Api.o("cmd", c), null, r -> a.reload());
    }

    /** Ô ngày (yyyy-MM-dd, kèm giờ HH:mm nếu withTime), bấm mở lịch của điện thoại. */
    static TextView dateField(LinearLayout p, String label, String value, final boolean withTime) {
        add(p, text(label, 13, SUB, false), 12);
        final TextView t = input(null, 0);
        t.setFocusable(false);
        t.setText(value == null || value.isEmpty() ? "—" : value);
        t.setGravity(android.view.Gravity.CENTER_VERTICAL);
        t.setOnClickListener(v -> {
            final Calendar c = Calendar.getInstance();
            String s = t.getText().toString();
            try {
                c.set(Integer.parseInt(s.substring(0, 4)), Integer.parseInt(s.substring(5, 7)) - 1, Integer.parseInt(s.substring(8, 10)));
                if (withTime && s.length() >= 16) {
                    c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(s.substring(11, 13)));
                    c.set(Calendar.MINUTE, Integer.parseInt(s.substring(14, 16)));
                }
            } catch (Exception ignored) {
            }
            new DatePickerDialog(Ui.a, (dp, y, mo, d) -> {
                final String day = String.format(VI, "%04d-%02d-%02d", y, mo + 1, d);
                if (!withTime) {
                    t.setText(day);
                    return;
                }
                new TimePickerDialog(Ui.a, (tp, h, mi) -> t.setText(day + " " + String.format(VI, "%02d:%02d", h, mi)),
                        c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show();
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });
        add(p, t, 6);
        return t;
    }
}
