package vn.nro.offline;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/**
 * Dịch vụ chạy nền có thông báo: giữ server sống khi người chơi chuyển sang game.
 * Lần đầu: giải nén runtime → tải dữ liệu game → tạo database; các lần sau chỉ bật MariaDB + server game.
 */
public final class ServerService extends Service {
    static final String STOP = "vn.nro.offline.STOP";
    static final int READY = 2, BUSY = 1, OFF = 0, ERROR = 3;

    interface Listener {
        void on(int state, String line);
    }

    static Listener listener;
    static int state = OFF;
    static String lastLine = "";
    static Server server;
    static final Handler UI = new Handler(Looper.getMainLooper());
    PowerManager.WakeLock wake;

    static void post(final int st, final String line) {
        state = st;
        if (line != null) {
            lastLine = line;
        }
        UI.post(() -> {
            if (listener != null) {
                listener.on(state, lastLine);
            }
        });
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && STOP.equals(i.getAction())) {
            new Thread(() -> {
                post(BUSY, "Đang lưu và tắt server...");
                if (server != null) {
                    server.stop();
                }
                post(OFF, "Server đã tắt.");
                stopForeground(true);
                stopSelf();
            }).start();
            return START_NOT_STICKY;
        }
        startForeground(1, note("Đang khởi động server..."));
        if (state == BUSY || state == READY) {
            return START_STICKY;
        }
        if (wake == null) {
            wake = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nro:server");
            wake.acquire();
        }
        post(BUSY, "Chuẩn bị...");
        new Thread(this::run, "nro-start").start();
        return START_STICKY;
    }

    void run() {
        if (server == null) {
            server = new Server(this);
        }
        Server.Log log = s -> post(BUSY, s);
        try {
            if (!server.runtimeReady()) {
                server.installRuntime(log);
            }
            if (!server.serverReady()) {
                server.downloadServer(log);
            } else if (!Server.listening(Server.GAME_PORT)) {
                server.update(log); // có mạng thì lấy file server mới (không mạng thì bỏ qua)
            }
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mi);
            long ram = mi.totalMem >> 20;
            server.config(ram);
            if (!server.dbReady()) {
                server.initDb(log);
            }
            server.startDb(log);
            server.startGame(log, ram);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(1, note("Đang chơi · thế giới game chạy trong máy"));
            post(READY, "Server sẵn sàng. Bấm CHƠI để vào game.");
        } catch (Throwable e) {
            post(ERROR, "Lỗi: " + e.getMessage());
            if (server != null) {
                server.stop();
            }
        }
    }

    Notification note(String text) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel("srv", "Server NRO", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "srv");
        } else {
            b = new Notification.Builder(this);
        }
        Intent li = getPackageManager().getLaunchIntentForPackage(getPackageName()); // app riêng: màn server; bản gộp: vào game
        PendingIntent open = PendingIntent.getActivity(this, 0, li != null ? li : new Intent(), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this, ServerService.class).setAction(STOP), PendingIntent.FLAG_IMMUTABLE);
        b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Ngọc Rồng Offline").setContentText(text).setContentIntent(open).setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Lưu và thoát", stop).build());
        return b.build();
    }

    /** Người chơi vuốt tắt app: lưu người chơi rồi tắt thế giới game (không chạy nền tiêu pin). */
    @Override
    public void onTaskRemoved(Intent root) {
        new Thread(() -> {
            if (server != null) {
                server.stop();
            }
            post(OFF, "Đã lưu và tắt.");
            stopForeground(true);
            stopSelf();
        }).start();
        super.onTaskRemoved(root);
    }

    @Override
    public void onDestroy() {
        if (wake != null && wake.isHeld()) {
            wake.release();
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    static void start(Context c) {
        Intent i = new Intent(c, ServerService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            c.startForegroundService(i);
        } else {
            c.startService(i);
        }
    }

    static void stop(Context c) {
        c.startService(new Intent(c, ServerService.class).setAction(STOP));
    }
}
