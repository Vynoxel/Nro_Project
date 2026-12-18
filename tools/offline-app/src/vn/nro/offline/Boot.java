package vn.nro.offline;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * Màn mở đầu của bản gộp (game + server trong một APK): bật server ngầm, xong thì mở thẳng màn game.
 * Lần đầu hiện tiến độ chuẩn bị (giải nén, tải dữ liệu, tạo database); các lần sau chỉ chờ server lên.
 */
public final class Boot extends Activity {
    static final String GAME = "com.blue.dragonball.MainActivity"; // Activity gốc của client DragonBoy
    TextView line;
    TextView retry;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (ServerService.state == ServerService.READY) { // server đang chạy (quay lại app): vào game ngay
            game();
            return;
        }
        float d = getResources().getDisplayMetrics().density;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xff0b0f14);
        MainActivity.Fire fire = new MainActivity.Fire(this);
        root.addView(fire, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        TextView t = new TextView(this);
        t.setText("NGỌC RỒNG OFFLINE");
        t.setTextSize(30);
        t.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD_ITALIC));
        t.setTextColor(0xffffc04a);
        t.setShadowLayer(8 * d, 0, 0, 0xddff6a00);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Math.round(12 * d), 0, Math.round(12 * d), 0); // chữ nghiêng tràn mép: chừa lề
        c.addView(t, new LinearLayout.LayoutParams(-2, -2));
        ProgressBar pb = new ProgressBar(this);
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(Math.round(36 * d), Math.round(36 * d));
        pl.topMargin = Math.round(18 * d);
        c.addView(pb, pl);
        line = new TextView(this);
        line.setTextColor(0xffe8e2da);
        line.setTextSize(14);
        line.setGravity(Gravity.CENTER);
        line.setPadding(Math.round(24 * d), Math.round(12 * d), Math.round(24 * d), 0);
        c.addView(line);
        retry = new TextView(this);
        retry.setText("Thử lại");
        retry.setTextColor(0xff1b1007);
        retry.setTextSize(16);
        retry.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xffff922e, 0xffff6b00});
        g.setCornerRadius(14 * d);
        retry.setBackground(g);
        retry.setPadding(Math.round(28 * d), Math.round(10 * d), Math.round(28 * d), Math.round(10 * d));
        retry.setVisibility(android.view.View.GONE);
        retry.setOnClickListener(v -> {
            retry.setVisibility(android.view.View.GONE);
            ServerService.start(this);
        });
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
        rl.topMargin = Math.round(14 * d);
        c.addView(retry, rl);
        root.addView(c, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        ServerService.start(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ServerService.listener = (st, l) -> {
            if (st == ServerService.READY) {
                game();
            } else if (line != null) {
                line.setText(st == ServerService.ERROR ? l + "\nKiểm tra mạng (lần đầu cần tải dữ liệu) rồi bấm Thử lại." : l);
                retry.setVisibility(st == ServerService.ERROR ? android.view.View.VISIBLE : android.view.View.GONE);
            }
        };
        if (ServerService.state == ServerService.READY) {
            game();
        } else if (line != null) {
            line.setText(ServerService.lastLine == null || ServerService.lastLine.isEmpty() ? "Đang chuẩn bị..." : ServerService.lastLine);
        }
    }

    @Override
    protected void onPause() {
        ServerService.listener = null;
        super.onPause();
    }

    boolean opened;

    void game() {
        if (opened) {
            return;
        }
        opened = true;
        startActivity(new Intent().setClassName(getPackageName(), GAME));
        finish();
    }
}
