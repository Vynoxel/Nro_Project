package vn.nro.offline;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Màn chính: trạng thái server trong máy, nút CHƠI mở game DragonBoy (bản trỏ 127.0.0.1), nút tắt server. */
public final class MainActivity extends Activity {
    static final String GAME = "com.hunghero.boysss"; // client DragonBoy bản kết nối 127.0.0.1:14445
    static final int BG = 0xff0b0f14, S1 = 0xff141a22, S2 = 0xff1b2430, ON = 0xfff4f6f8, SUB = 0xff9aa7b5, PRI = 0xffff922e, PRI2 = 0xffff6b00, OK = 0xff5fd6a0, BAD = 0xffff7b8e;
    float den;
    TextView status, line, play, power;
    View dot;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        den = getResources().getDisplayMetrics().density;
        LinearLayout m = new LinearLayout(this);
        m.setOrientation(LinearLayout.VERTICAL);
        m.setPadding(dp(16), dp(16), dp(16), dp(24));
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        sv.addView(m);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView lg = new android.widget.ImageView(this);
        lg.setImageResource(getResources().getIdentifier("ic_launcher", "mipmap", getPackageName()));
        top.addView(lg, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout tt = new LinearLayout(this);
        tt.setOrientation(LinearLayout.VERTICAL);
        tt.setPadding(dp(12), 0, 0, 0);
        tt.addView(text("NRO Offline", 22, ON, true));
        tt.addView(text("Chơi một mình, server chạy ngay trong máy", 12.5f, SUB, false));
        top.addView(tt);
        m.addView(top);

        FrameLayout banner = new FrameLayout(this);
        banner.setBackground(round(0xff120c08, 20, PRI));
        banner.setPadding(dp(2), dp(2), dp(2), dp(2));
        FrameLayout in = new FrameLayout(this);
        in.setBackground(round(0xff120c08, 18, 0));
        in.setClipToOutline(true);
        in.addView(new Fire(this), new FrameLayout.LayoutParams(-1, -1));
        TextView t = new TextView(this);
        t.setText("NGỌC RỒNG\nOFFLINE");
        t.setTextSize(30);
        t.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD_ITALIC));
        t.setTextColor(0xffffc04a);
        t.setShadowLayer(dp(8), 0, 0, 0xddff6a00);
        t.setPadding(dp(18), 0, 0, dp(16));
        in.addView(t, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM));
        banner.addView(in, new FrameLayout.LayoutParams(-1, dp(170)));
        add(m, banner, 16);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(S1, 18, PRI));
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout sr = new LinearLayout(this);
        sr.setGravity(Gravity.CENTER_VERTICAL);
        sr.addView(text("Máy chủ trong máy", 17, ON, true), new LinearLayout.LayoutParams(0, -2, 1));
        dot = new View(this);
        sr.addView(dot, new LinearLayout.LayoutParams(dp(9), dp(9)));
        status = text("", 14, SUB, true);
        status.setPadding(dp(7), 0, 0, 0);
        sr.addView(status);
        card.addView(sr);
        line = text("", 14, SUB, false);
        add(card, line, 10);
        add(m, card, 16);

        play = button("CHƠI", true, this::play);
        add(m, play, 20);
        power = button("Khởi động server", false, this::power);
        add(m, power, 12);

        TextView note = text("Lần đầu cần mạng để tải dữ liệu game (khoảng 900 MB) và tạo database, mất vài phút. Sau đó chơi không cần mạng.\n\n"
                + "Cần cài thêm game DragonBoy bản kết nối 127.0.0.1. Vào game bấm Đổi tài khoản, đăng nhập tài khoản 1 (hoặc 11, 111), mật khẩu 1.\n\n"
                + "Server tự lưu người chơi khi bấm Tắt server.", 13, SUB, false);
        note.setBackground(round(S2, 14, 0));
        note.setPadding(dp(14), dp(12), dp(14), dp(12));
        add(m, note, 20);
        setContentView(sv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ServerService.listener = this::show;
        show(ServerService.state, ServerService.lastLine);
    }

    @Override
    protected void onPause() {
        ServerService.listener = null;
        super.onPause();
    }

    void show(int st, String l) {
        boolean ready = st == ServerService.READY, busy = st == ServerService.BUSY;
        int c = ready ? OK : busy ? PRI : st == ServerService.ERROR ? BAD : SUB;
        status.setText(ready ? "Đang chạy" : busy ? "Đang bật" : st == ServerService.ERROR ? "Lỗi" : "Đã tắt");
        status.setTextColor(c);
        dot.setBackground(round(c, 99, 0));
        line.setText(l == null || l.isEmpty() ? "Bấm Khởi động server, hoặc CHƠI để bật rồi vào game." : l);
        power.setText(ready || busy ? "Tắt server" : "Khởi động server");
        play.setAlpha(busy ? 0.5f : 1f);
    }

    boolean wantPlay;

    void play() {
        if (ServerService.state == ServerService.READY) {
            Intent i = getPackageManager().getLaunchIntentForPackage(GAME);
            if (i == null) {
                line.setText("Chưa cài game DragonBoy (bản 127.0.0.1). Cài game rồi bấm CHƠI lại.");
                return;
            }
            startActivity(i);
            return;
        }
        if (ServerService.state != ServerService.BUSY) {
            ServerService.start(this);
        }
        line.setText("Đang bật server, xong sẽ mở game...");
        wantPlay = true;
        ServerService.listener = (st, l) -> {
            show(st, l);
            if (st == ServerService.READY && wantPlay) {
                wantPlay = false;
                play();
            }
        };
    }

    void power() {
        int st = ServerService.state;
        if (st == ServerService.READY || st == ServerService.BUSY) {
            ServerService.stop(this);
        } else {
            ServerService.start(this);
        }
    }

    // ---------------------------------------------------------------- giao diện

    int dp(float v) {
        return Math.round(v * den);
    }

    TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) {
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        return t;
    }

    GradientDrawable round(int fill, float r, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(r));
        if (stroke != 0) {
            g.setStroke(Math.max(1, dp(1.2f)), (stroke & 0x00ffffff) | 0xb4000000);
        }
        return g;
    }

    TextView button(String s, boolean main, final Runnable r) {
        TextView b = text(s, main ? 20 : 15.5f, main ? 0xff1b1007 : PRI, true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(main ? 60 : 50));
        if (main) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PRI, PRI2});
            g.setCornerRadius(dp(16));
            b.setBackground(g);
            b.setLetterSpacing(0.1f);
        } else {
            b.setBackground(round(S1, 16, PRI));
        }
        b.setOnClickListener(v -> r.run());
        return b;
    }

    static <T extends View> T add(LinearLayout p, T v, int top) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2);
        l.topMargin = Math.round(top * v.getResources().getDisplayMetrics().density);
        p.addView(v, l);
        return v;
    }

    /** Nền lửa + ngọc rồng 4 sao (giống khung đầu trang app quản trị). */
    static final class Fire extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float den;
        int t;

        Fire(android.content.Context c) {
            super(c);
            den = c.getResources().getDisplayMetrics().density;
        }

        int dp(float v) {
            return Math.round(v * den);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            p.setShader(new LinearGradient(0, 0, w, h, new int[]{0xff2b1207, 0xff1a0f0a, 0xff0d1016}, null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new RadialGradient(w * 0.75f, h * 0.5f, w * 0.5f, new int[]{0xccff7a00, 0x44ff4d00, 0}, new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            float cx = w * 0.76f, cy = h * 0.48f, r = h * 0.3f;
            p.setShader(new RadialGradient(cx - r * 0.35f, cy - r * 0.4f, r * 1.4f, new int[]{0xffffe08a, 0xfffb9a1e, 0xffd9620a}, new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, r, p);
            p.setShader(null);
            p.setColor(0xffd92b1f);
            float o = r * 0.3f;
            for (float[] d : new float[][]{{-o, -o * 0.7f}, {o, -o * 0.7f}, {-o, o * 0.8f}, {o, o * 0.8f}}) {
                star(c, cx + d[0], cy + d[1], r * 0.2f);
            }
            for (int i = 0; i < 20; i++) {
                float y = h - ((t * (0.6f + (i % 5) * 0.25f) * 3 + i * 53) % (h + 20));
                p.setColor(i % 3 == 0 ? 0xddffd27a : 0xbbff8a1f);
                c.drawCircle((i * 97 % 100) / 100f * w, y, dp(i % 4 == 0 ? 1.8f : 1.1f), p);
            }
            t++;
            if (isShown()) {
                postInvalidateDelayed(70);
            }
        }

        void star(Canvas c, float x, float y, float rr) {
            android.graphics.Path s = new android.graphics.Path();
            for (int i = 0; i < 10; i++) {
                double an = Math.PI / 2 + i * Math.PI / 5;
                float q = i % 2 == 0 ? rr : rr * 0.45f;
                float px = x + (float) (Math.cos(an) * q), py = y - (float) (Math.sin(an) * q);
                if (i == 0) {
                    s.moveTo(px, py);
                } else {
                    s.lineTo(px, py);
                }
            }
            s.close();
            c.drawPath(s, p);
        }
    }
}
