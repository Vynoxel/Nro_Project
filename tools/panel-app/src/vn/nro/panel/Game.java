package vn.nro.panel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import static vn.nro.panel.Ui.*;

/** Khối giao diện kiểu game: thẻ viền cam phát sáng, khung đầu trang nền lửa + nhân vật game + chữ tiêu đề nổi. */
final class Game {
    private Game() {
    }

    /** Hiệu ứng giao diện (tàn lửa bay, chuyển màn): tắt ở Cài đặt cho máy yếu. */
    static boolean fx() {
        return a.getSharedPreferences("panel", Context.MODE_PRIVATE).getBoolean("fx", true);
    }

    /** Nền thẻ có viền cam phát sáng: 2 lớp viền mờ ngoài + thẻ viền cam bên trong (thẻ lùi vào 3dp). */
    static LayerDrawable glow(int fill, float r) {
        GradientDrawable o1 = shape(0, r + 3), o2 = shape(0, r + 1.5f), in = shape(fill, r);
        o1.setStroke(dp(1.5f), (PRI & 0x00ffffff) | 0x1f000000);
        o2.setStroke(dp(1.5f), (PRI & 0x00ffffff) | 0x45000000);
        in.setStroke(Math.max(1, dp(1.2f)), (PRI & 0x00ffffff) | 0xb4000000);
        LayerDrawable l = new LayerDrawable(new android.graphics.drawable.Drawable[]{o1, o2, in});
        l.setLayerInset(1, dp(1.5f), dp(1.5f), dp(1.5f), dp(1.5f));
        l.setLayerInset(2, dp(3), dp(3), dp(3), dp(3));
        return l;
    }

    /** Thẻ viền cam phát sáng, chữ tiêu đề + chữ / nút bên phải (null = không có). */
    static LinearLayout box(String title, View right) {
        LinearLayout c = col();
        c.setBackground(glow(S1, 18));
        c.setPadding(dp(17), dp(14), dp(17), dp(16));
        if (title != null) {
            LinearLayout h = row();
            h.addView(text(title, 17, ON, true), lp(0, H, 1));
            if (right != null) {
                h.addView(right);
            }
            LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(W, H);
            hl.bottomMargin = dp(10);
            c.addView(h, hl);
        }
        return c;
    }

    /** Chữ cam "Xem tất cả ›" bấm được. */
    static TextView link(String s, final Runnable r) {
        TextView t = text(s + "  ›", 13.5f, PRI, true);
        t.setPadding(dp(6), dp(4), 0, dp(4));
        t.setOnClickListener(v -> r.run());
        return t;
    }

    /** Nhãn trạng thái có chấm: "Online" xanh, "Offline" xám... */
    static TextView status(String s, int color) {
        TextView t = text(s, 13.5f, color, true);
        GradientDrawable d = shape(color, 99);
        d.setSize(dp(9), dp(9));
        t.setCompoundDrawablesWithIntrinsicBounds(d, null, null, null);
        t.setCompoundDrawablePadding(dp(7));
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    /** Dòng thông tin: biểu tượng cam, nhãn, giá trị bên phải. */
    static TextView info(LinearLayout p, String icon, String k, CharSequence v) {
        LinearLayout r = row();
        r.setPadding(0, dp(8), 0, dp(8));
        r.addView(ic(icon, PRI, 20));
        TextView kt = text(k, 15, ON, false);
        kt.setPadding(dp(12), 0, dp(8), 0);
        r.addView(kt, lp(0, H, 1));
        TextView vt = text(v, 15, ON, true);
        r.addView(vt);
        p.addView(r);
        return vt;
    }

    /** Ô chức năng vuông: biểu tượng cam to, nhãn dưới (lưới chức năng nhanh). */
    static LinearLayout tile(String icon, String label, final Runnable click) {
        LinearLayout t = col();
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(4), dp(14), dp(4), dp(12));
        t.setMinimumHeight(dp(92));
        GradientDrawable g = shape(S2, 14);
        g.setStroke(Math.max(1, dp(1)), LINE);
        t.setBackground(press(g));
        t.addView(ic(icon, PRI, 32));
        TextView l = text(label, 13, ON, false);
        l.setGravity(Gravity.CENTER);
        l.setMaxLines(2);
        add(t, l, 8);
        t.setOnClickListener(v -> click.run());
        return t;
    }

    /** Nút cam chuyển màu bo 14 (Tham gia, Lưu cài đặt...). */
    static LinearLayout cta(String label, String icon, Runnable click) {
        LinearLayout b = btn(label, icon, FILL, click);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PRI, PRI2});
        g.setCornerRadius(dp(14));
        b.setBackground(press(g));
        return b;
    }

    // ---------------------------------------------------------------- khung đầu trang

    /** Chữ tiêu đề kiểu game: nghiêng, đậm, tô vàng → cam, viền tối. */
    static final class Title extends TextView {
        final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

        Title(Context c, String s, float sp) {
            super(c);
            setText(s);
            setTextSize(sp);
            setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD_ITALIC));
            setShadowLayer(dp(6), 0, 0, 0xaaff7a00);
            setIncludeFontPadding(false);
            setPadding(dp(2), dp(2), dp(6), dp(2));
        }

        @Override
        protected void onDraw(Canvas c) { // vẽ thẳng bằng layout: viền tối rồi chữ tô vàng → cam
            android.text.Layout l = getLayout();
            if (l == null) {
                super.onDraw(c);
                return;
            }
            Paint p = getPaint();
            c.save();
            c.translate(getCompoundPaddingLeft(), getExtendedPaddingTop());
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(4.5f));
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(0xff2a1100);
            l.draw(c);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xffffffff);
            p.setShader(new LinearGradient(0, 0, 0, l.getHeight(), new int[]{0xfffff3a0, 0xffffb21f, 0xffff6a00}, null, Shader.TileMode.CLAMP));
            l.draw(c);
            p.setShader(null);
            c.restore();
        }
    }

    /** Nền lửa: tối than chì, quầng cam sau nhân vật, vệt lửa chéo, tàn lửa bay lên. */
    static final class Fire extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final boolean anim = fx();
        final float fx; // vị trí quầng sáng theo bề ngang (0..1)
        int t;

        Fire(Context c, float fx) {
            super(c);
            this.fx = fx;
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            p.setShader(new LinearGradient(0, 0, w, h, new int[]{0xff2b1207, 0xff1a0f0a, 0xff0d1016}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new RadialGradient(w * fx, h * 0.55f, Math.max(w, h) * 0.55f, new int[]{0xccff7a00, 0x55ff4d00, 0x00000000}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            // vệt lửa chéo
            for (int i = 0; i < 5; i++) {
                float x0 = w * (0.15f + i * 0.2f) + (t * 0.6f + i * 37) % 30;
                Path f = new Path();
                f.moveTo(x0, h);
                f.quadTo(x0 + w * 0.05f, h * 0.55f, x0 + w * 0.14f, h * (0.15f + 0.08f * (i % 3)));
                f.quadTo(x0 + w * 0.08f, h * 0.6f, x0 + w * 0.06f, h);
                f.close();
                p.setShader(new LinearGradient(0, h, 0, 0, 0x66ff8a1f, 0x00ff5a00, Shader.TileMode.CLAMP));
                c.drawPath(f, p);
            }
            p.setShader(null);
            // tàn lửa
            for (int i = 0; i < 22; i++) {
                float sp = 0.6f + (i * 7 % 5) * 0.25f;
                float y = h - ((t * sp * 3 + i * 53) % (h + 20));
                float x = (i * 97 % 100) / 100f * w + (float) Math.sin((t + i * 13) / 9f) * dp(6);
                p.setColor(i % 3 == 0 ? 0xddffd27a : 0xbbff8a1f);
                c.drawCircle(x, y, dp(i % 4 == 0 ? 1.8f : 1.1f), p);
            }
            if (anim && isShown()) {
                t++;
                postInvalidateDelayed(70);
            }
        }
    }

    /**
     * Khung đầu trang: nền lửa, nhân vật / boss của game (art) ở bên phải, chữ tiêu đề nổi và nhãn phụ bên trái.
     * art = null: vẽ viên ngọc rồng 4 sao.
     */
    static FrameLayout banner(String title, String sub, View art) {
        FrameLayout h = new FrameLayout(a);
        h.setBackground(glow(0xff120c08, 20));
        h.setPadding(dp(3), dp(3), dp(3), dp(3));
        FrameLayout in = new FrameLayout(a);
        GradientDrawable clip = shape(0xff120c08, 18);
        in.setBackground(clip);
        in.setClipToOutline(true);
        in.addView(new Fire(a, 0.72f), new FrameLayout.LayoutParams(W, W));
        View pic = art != null ? art : new Ball(a);
        FrameLayout.LayoutParams al = new FrameLayout.LayoutParams(dp(170), dp(170), Gravity.END | Gravity.BOTTOM);
        al.rightMargin = dp(art != null ? -6 : 12);
        al.bottomMargin = art != null ? -dp(6) : dp(5);
        if (art == null) {
            al.width = al.height = dp(120);
            al.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
            al.leftMargin = dp(14);
        }
        in.addView(pic, al);
        LinearLayout t = col();
        t.setGravity(art == null ? Gravity.END : Gravity.START);
        t.setPadding(art == null ? dp(130) : dp(16), 0, art == null ? dp(16) : dp(150), dp(16));
        t.addView(new Title(a, title, 30));
        if (sub != null) {
            TextView s = text(sub, 14, 0xfffff1e0, true);
            GradientDrawable g = shape(0xcc140b05, 99);
            g.setStroke(Math.max(1, dp(1)), 0x99ff922e);
            s.setBackground(g);
            s.setPadding(dp(14), dp(5), dp(14), dp(6));
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(H, H);
            sl.topMargin = dp(6);
            t.addView(s, sl);
        }
        FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(W, H, Gravity.BOTTOM);
        in.addView(t, tl);
        h.addView(in, new FrameLayout.LayoutParams(W, dp(176)));
        return h;
    }

    /** Nhân vật / boss của game (theo trang phục) vẽ to trên khung đầu trang, nền trong suốt. */
    static Stage hero(final int[] outfit) {
        Stage s = new Stage(a, 46, 46, 600, (c, t, w, h) -> {
            Stage.character(c, outfit, w / 2, h - 3);
        });
        s.bg = 0x00000001; // khác 0 để không vẽ cảnh trời đất, gần như trong suốt
        return s;
    }

    /** Viên ngọc rồng 4 sao phát sáng (khi không có nhân vật để vẽ). */
    static final class Ball extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Ball(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), cx = w / 2, cy = getHeight() / 2f, r = Math.min(w, getHeight()) * 0.42f;
            p.setShader(new RadialGradient(cx, cy, r * 1.25f, 0x88ff8a1f, 0x00ff8a1f, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r * 1.25f, p);
            p.setShader(new RadialGradient(cx - r * 0.35f, cy - r * 0.4f, r * 1.4f, new int[]{0xffffe08a, 0xfffb9a1e, 0xffd9620a}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r, p);
            p.setShader(null);
            p.setColor(0x99ffffff);
            c.drawCircle(cx - r * 0.38f, cy - r * 0.42f, r * 0.2f, p);
            p.setColor(0xffd92b1f);
            float o = r * 0.3f;
            c.drawPath(Home.Orb.star(cx - o, cy - o * 0.7f, r * 0.2f), p);
            c.drawPath(Home.Orb.star(cx + o, cy - o * 0.7f, r * 0.2f), p);
            c.drawPath(Home.Orb.star(cx - o, cy + o * 0.8f, r * 0.2f), p);
            c.drawPath(Home.Orb.star(cx + o, cy + o * 0.8f, r * 0.2f), p);
        }
    }

    // ---------------------------------------------------------------- Cài đặt

    /** Cài đặt app: giao diện, tuỳ chọn (thông báo, âm thanh, hiệu ứng), thông tin. */
    static final class Settings extends Screen {
        Settings() {
            super("more", "Cài đặt", true);
        }

        @Override
        void build(LinearLayout m) {
            final android.content.SharedPreferences pr = a.prefs;
            LinearLayout th = row();
            th.addView(ic("star", PRI, 22));
            TextView tt = text("Giao diện", 17, ON, true);
            tt.setPadding(dp(10), 0, 0, 0);
            th.addView(tt);
            add(m, th, 8);
            LinearLayout c = row();
            c.setBackground(glow(S1, 16));
            c.setPadding(dp(14), dp(12), dp(14), dp(12));
            FrameLayout pv = new FrameLayout(a);
            pv.setBackground(shape(0xff120c08, 10));
            pv.setClipToOutline(true);
            pv.addView(new Fire(a, 0.5f), new FrameLayout.LayoutParams(W, W));
            pv.addView(new Ball(a), new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER));
            c.addView(pv, new LinearLayout.LayoutParams(dp(96), dp(58)));
            LinearLayout ct = col();
            ct.addView(text("Chủ đề", 15.5f, ON, true));
            ct.addView(text("Gaming Dark", 13.5f, SUB, false));
            LinearLayout.LayoutParams cl = lp(0, H, 1);
            cl.leftMargin = dp(14);
            c.addView(ct, cl);
            c.addView(ic("chev", PRI, 22));
            add(m, c, 10);

            sec(m, "Tuỳ chọn");
            LinearLayout op = list(S1);
            op.addView(sw("Thông báo hệ thống", "Báo về điện thoại khi AI thầy dạy bot, lỗi, cài model", "notify", false, pr));
            op.addView(sw("Âm thanh thông báo", "Tắt thì thông báo hiện im lặng", "sound", true, pr));
            op.addView(sw("Hiệu ứng giao diện", "Tàn lửa bay, chuyển màn; tắt cho máy yếu", "fx", true, pr));
            m.addView(op);

            LinearLayout ih = row();
            ih.addView(ic("cpu", PRI, 22));
            TextView it = text("Thông tin", 17, ON, true);
            it.setPadding(dp(10), 0, 0, 0);
            ih.addView(it);
            add(m, ih, 24);
            LinearLayout inf = list(S1);
            inf.setPadding(dp(16), dp(4), dp(16), dp(4));
            kv(inf, "Phiên bản", MainActivity.version(a));
            kv(inf, "Máy chủ", MainActivity.host());
            kv(inf, "Nhà phát triển", "NRO Project");
            add(m, inf, 10);
            add(m, cta("Lưu cài đặt", "check", () -> {
                toast("Đã lưu cài đặt");
                a.recreate();
            }), 22);
        }

        /** Dòng có công tắc, lưu ngay vào máy (khoá k). */
        View sw(String title, String sub, final String k, boolean def, final android.content.SharedPreferences pr) {
            final android.widget.Switch s = new android.widget.Switch(a);
            s.setChecked("notify".equals(k) ? AiNotify.on(a) : pr.getBoolean(k, def));
            android.content.res.ColorStateList th = new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{0xffffffff, 0xffc9cdd2});
            android.content.res.ColorStateList tr = new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{PRI, S3});
            s.setThumbTintList(th);
            s.setTrackTintList(tr);
            s.setOnCheckedChangeListener((v, on) -> {
                if ("notify".equals(k)) {
                    AiNotify.set(a, on);
                } else {
                    pr.edit().putBoolean(k, on).apply();
                }
            });
            LinearLayout r = li(null, title, sub, s, () -> s.toggle());
            return r;
        }
    }
}
