package vn.nro.offline;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Server NRO chạy ngay trong điện thoại: Java 21 + MariaDB bản Android (assets/rt.zip, lấy từ gói Termux) giải nén vào
 * thư mục app, file server tải một lần qua Cloudflare Worker, database tạo từ sql/team2026.sql.
 * Mọi đường dẫn nằm trong thư mục riêng của app, không cần Termux hay quyền bộ nhớ.
 */
final class Server {
    static final String WORKER = "https://nro-web.dov77471.workers.dev/update";
    static final String KEY = "GBWqj7ptB_fj8MPWnnPf3Yg61_ssu6AP"; // khoá chung tải bản cập nhật (giống cap_nhat.bat)
    static final int DB_PORT = 3307; // khác 3306 để không đụng MariaDB của Termux nếu máy có cài
    static final int GAME_PORT = 14445;
    static final String RT_VER = "1"; // tăng khi đổi rt.zip để app giải nén lại
    // thư mục / file trong repo không cần để chạy server
    static final String[] SKIP_DIR = {"src/", "tools/", "client/", "lib/", "nbproject/", "docs/", "preview/", "cloudflare/", "out_files/", ".github/", "data/web/", "data/panel/app/"};
    static final String[] SKIP_END = {".md", ".bat", ".exe", ".sh", ".enc", ".docx", ".xlsx"};

    interface Log {
        void line(String s);
    }

    final Context c;
    final File base, rt, srv, db, tmp;
    Process maria, java;

    Server(Context c) {
        this.c = c;
        // thư mục riêng app_nro: game DragonBoy (bản gộp) xoá sạch file trong files/ khi tải dữ liệu, không đụng tới đây
        base = c.getDir("nro", Context.MODE_PRIVATE);
        rt = new File(base, "rt");
        srv = new File(base, "srv");
        db = new File(base, "db");
        tmp = new File(base, "tmp");
    }

    File jdk() {
        return new File(rt, "lib/jvm/java-21-openjdk");
    }

    boolean runtimeReady() {
        return RT_VER.equals(read(new File(rt, ".ver")));
    }

    boolean serverReady() {
        return new File(srv, "20.jar").exists() && new File(srv, ".ok").exists();
    }

    boolean dbReady() {
        return new File(db, ".ok").exists();
    }

    // ---------------------------------------------------------------- 1. runtime

    void installRuntime(Log log) throws IOException {
        log.line("Giải nén Java 21 + MariaDB...");
        delete(rt);
        rt.mkdirs();
        try (ZipInputStream z = new ZipInputStream(c.getAssets().open("rt.zip"))) {
            ZipEntry e;
            byte[] buf = new byte[1 << 16];
            int n = 0;
            while ((e = z.getNextEntry()) != null) {
                File f = new File(rt, e.getName());
                if (!f.getCanonicalPath().startsWith(rt.getCanonicalPath() + File.separator)) {
                    continue; // tên lạ trỏ ra ngoài thư mục
                }
                if (e.isDirectory()) {
                    f.mkdirs();
                    continue;
                }
                f.getParentFile().mkdirs();
                try (OutputStream o = new FileOutputStream(f)) {
                    int r;
                    while ((r = z.read(buf)) > 0) {
                        o.write(buf, 0, r);
                    }
                }
                String p = e.getName();
                if (p.startsWith("bin/") || p.endsWith("/bin/java") || p.endsWith("jspawnhelper")) {
                    f.setExecutable(true, true);
                }
                if (++n % 50 == 0) {
                    log.line("Giải nén runtime: " + n + " file");
                }
            }
        }
        write(new File(rt, ".ver"), RT_VER);
        log.line("Runtime xong.");
    }

    // ---------------------------------------------------------------- 2. file server (tải một lần qua Worker)

    static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setRequestProperty("x-update-key", KEY);
        h.setRequestProperty("User-Agent", "nro-offline");
        h.setConnectTimeout(20000);
        h.setReadTimeout(60000);
        if (h.getResponseCode() != 200) {
            throw new IOException("Máy chủ tải trả lỗi " + h.getResponseCode());
        }
        return h;
    }

    /** Danh sách file bản mới nhất: dòng đầu "# mã commit", sau đó "mã blob TAB cỡ TAB đường dẫn". */
    static String manifest() throws IOException {
        HttpURLConnection h = open(WORKER + "/update-manifest/manifest.txt");
        try (InputStream in = h.getInputStream()) {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            copy(in, o);
            String m = o.toString("UTF-8");
            if (!m.startsWith("# ") || m.indexOf('\n') != 42) {
                throw new IOException("Danh sách file không đúng dạng");
            }
            return m;
        } finally {
            h.disconnect();
        }
    }

    static String shaOf(String manifest) {
        return manifest.substring(2, 42);
    }

    /** đường dẫn -> mã blob (bỏ file server không cần). */
    static java.util.HashMap<String, String> blobs(String manifest) {
        java.util.HashMap<String, String> m = new java.util.HashMap<String, String>();
        for (String l : manifest.split("\n")) {
            String[] f = l.split("\t", 3);
            if (f.length == 3 && !skip(f[2])) {
                m.put(f[2], f[0]);
            }
        }
        return m;
    }

    /**
     * Mở app mà có mạng: cập nhật file server đã đổi (so danh sách file đã lưu lúc cài với bản mới nhất), không tải lại cả gói.
     * Máy cài trước khi có danh sách lưu (.manifest): chỉ thay 20.jar. Không có mạng thì bỏ qua, chơi bản đang có.
     */
    void update(Log log) {
        try {
            String m = manifest(), sha = shaOf(m), cur = read(new File(srv, ".ok"));
            if (cur == null || sha.equals(cur.trim())) {
                return;
            }
            java.util.HashMap<String, String> now = blobs(m);
            String old = read(new File(srv, ".manifest"));
            List<String> need = new ArrayList<String>();
            if (old == null) {
                need.add("20.jar");
            } else {
                java.util.HashMap<String, String> was = blobs(old);
                for (java.util.Map.Entry<String, String> e : now.entrySet()) {
                    if (!e.getValue().equals(was.get(e.getKey())) && !e.getKey().equals("Config.properties")) {
                        need.add(e.getKey());
                    }
                }
            }
            int k = 0;
            for (String p : need) {
                log.line("Cập nhật " + (++k) + "/" + need.size() + ": " + p);
                StringBuilder u = new StringBuilder(WORKER + "/" + sha);
                for (String seg : p.split("/")) {
                    u.append('/').append(URLEncoder.encode(seg, "UTF-8").replace("+", "%20"));
                }
                File f = new File(srv, p), t = new File(srv, p + ".tai");
                f.getParentFile().mkdirs();
                HttpURLConnection h = open(u.toString());
                try (InputStream in = h.getInputStream(); OutputStream o = new FileOutputStream(t)) {
                    copy(in, o);
                } finally {
                    h.disconnect();
                }
                if (!t.renameTo(f)) {
                    throw new IOException("Không ghi được " + p);
                }
            }
            write(new File(srv, ".manifest"), m);
            write(new File(srv, "VERSION"), sha.substring(0, 9));
            write(new File(srv, ".ok"), sha);
            if (!need.isEmpty()) {
                log.line("Đã cập nhật " + need.size() + " file.");
            }
        } catch (Exception e) {
            // không có mạng / Worker lỗi: chơi bản đang có
        }
    }

    static boolean skip(String p) {
        if (p.equals("Dockerfile") || p.equals("build.xml") || p.equals("manifest.mf") || (p.startsWith(".") && p.indexOf('/') < 0)) {
            return true;
        }
        for (String d : SKIP_DIR) {
            if (p.startsWith(d)) {
                return true;
            }
        }
        for (String e : SKIP_END) {
            if (p.endsWith(e)) {
                return true;
            }
        }
        return false;
    }

    void downloadServer(Log log) throws IOException {
        download(srv, log);
    }

    /** Tải file zip cả nhánh qua Worker, giải nén phần server cần vào srv (giữ Config.properties của máy). */
    static void download(File srv, Log log) throws IOException {
        String man = manifest(), sha = shaOf(man);
        log.line("Tải dữ liệu game (khoảng 900 MB, chỉ một lần)...");
        File keep = new File(srv, "Config.properties");
        String cfg = keep.exists() ? read(keep) : null;
        new File(srv, ".ok").delete();
        srv.mkdirs();
        HttpURLConnection h = open(WORKER + "/zip/" + sha);
        long got = 0, last = 0;
        int files = 0;
        byte[] buf = new byte[1 << 16];
        try (CountingStream in = new CountingStream(h.getInputStream()); ZipInputStream z = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                String name = e.getName();
                int i = name.indexOf('/');
                String p = i < 0 ? "" : name.substring(i + 1); // bỏ thư mục gốc "Nro_Project-<mã>/"
                if (p.isEmpty() || e.isDirectory() || skip(p)) {
                    continue;
                }
                File f = new File(srv, p);
                if (!f.getCanonicalPath().startsWith(srv.getCanonicalPath() + File.separator)) {
                    continue;
                }
                f.getParentFile().mkdirs();
                try (OutputStream o = new FileOutputStream(f)) {
                    int r;
                    while ((r = z.read(buf)) > 0) {
                        o.write(buf, 0, r);
                    }
                }
                files++;
                if (in.n - last > 8 << 20) {
                    last = in.n;
                    log.line("Đã tải " + (in.n >> 20) + " MB · " + files + " file");
                }
            }
            got = in.n;
        } finally {
            h.disconnect();
        }
        if (cfg != null) {
            write(keep, cfg); // giữ cấu hình máy này
        }
        write(new File(srv, "VERSION"), sha.substring(0, 9));
        write(new File(srv, ".manifest"), man); // lần sau chỉ tải file đổi (update)
        write(new File(srv, ".ok"), sha);
        log.line("Tải xong " + (got >> 20) + " MB, " + files + " file.");
    }

    /** Config.properties cho máy này: database cổng riêng, panel chỉ mở trong máy, tắt web người chơi. */
    void config(long ramMb) throws IOException {
        File f = new File(srv, "Config.properties");
        Properties p = new Properties();
        File def = new File(srv, "Config.default.properties");
        try (InputStream in = new FileInputStream(f.exists() ? f : def)) {
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        p.setProperty("database.host", "127.0.0.1");
        p.setProperty("database.port", String.valueOf(DB_PORT));
        p.setProperty("database.user", "root");
        p.setProperty("database.pass", "");
        p.setProperty("panel.host", "127.0.0.1");
        p.setProperty("web.enable", "false");
        try (OutputStream o = new FileOutputStream(f)) {
            p.store(new java.io.OutputStreamWriter(o, StandardCharsets.UTF_8), "NRO Offline");
        }
    }

    // ---------------------------------------------------------------- 3. database

    List<String> mariaCmd() {
        List<String> l = new ArrayList<String>();
        l.add(new File(rt, "bin/mariadbd").getPath());
        l.add("--no-defaults");
        l.add("--basedir=" + rt.getPath());
        l.add("--datadir=" + db.getPath());
        l.add("--lc-messages-dir=" + new File(rt, "share/mariadb").getPath());
        l.add("--character-sets-dir=" + new File(rt, "share/mariadb/charsets").getPath());
        l.add("--tmpdir=" + tmp.getPath());
        l.add("--innodb-buffer-pool-size=48M");
        l.add("--skip-name-resolve");
        l.add("--performance-schema=OFF");
        return l;
    }

    ProcessBuilder pb(List<String> cmd, File dir) {
        ProcessBuilder b = new ProcessBuilder(cmd).directory(dir).redirectErrorStream(true);
        b.environment().put("LD_LIBRARY_PATH", new File(rt, "lib").getPath());
        b.environment().put("TMPDIR", tmp.getPath());
        b.environment().put("HOME", base.getPath());
        return b;
    }

    void initDb(Log log) throws Exception {
        log.line("Tạo database...");
        delete(db);
        db.mkdirs();
        tmp.mkdirs();
        List<String> cmd = mariaCmd();
        cmd.add("--bootstrap");
        Process p = pb(cmd, base).redirectOutput(new File(base, "boot.log")).start();
        try (OutputStream o = p.getOutputStream()) {
            o.write("create database if not exists mysql;\nuse mysql;\nSET @auth_root_socket=NULL;\n".getBytes(StandardCharsets.UTF_8));
            for (String f : new String[]{"mariadb_system_tables.sql", "mariadb_performance_tables.sql", "mariadb_system_tables_data.sql"}) {
                copy(new FileInputStream(new File(rt, "share/mariadb/" + f)), o);
            }
            o.write("\ncreate database if not exists team2026;\n".getBytes(StandardCharsets.UTF_8));
        }
        if (p.waitFor() != 0) {
            throw new IOException("Tạo bảng hệ thống lỗi, xem boot.log");
        }
        startDb(log);
        log.line("Nạp dữ liệu game...");
        String sql = read(new File(srv, "sql/team2026.sql"));
        // MariaDB 13 của Termux báo "Foreign key constraint is incorrectly formed" khi 1 bảng có 2 khoá ngoại (item_shop_option):
        // bỏ khoá ngoại, giữ index thường (game không dựa vào khoá ngoại)
        sql = sql.replaceAll("(?m)^[ \\t]*CONSTRAINT `[^`]+` FOREIGN KEY[^\\n]*\\n", "").replaceAll(",(\\s*\\n\\))", "$1");
        List<String> c2 = client();
        c2.add("team2026");
        Process m = pb(c2, base).redirectOutput(new File(base, "import.log")).start();
        try (OutputStream o = m.getOutputStream()) {
            o.write(sql.getBytes(StandardCharsets.UTF_8));
        }
        if (m.waitFor() != 0) {
            throw new IOException("Nạp dữ liệu lỗi: " + tail(new File(base, "import.log")));
        }
        write(new File(db, ".ok"), "1");
        log.line("Database xong.");
    }

    List<String> client() {
        List<String> l = new ArrayList<String>();
        l.add(new File(rt, "bin/mariadb").getPath());
        l.add("--no-defaults");
        l.add("-uroot");
        l.add("-h127.0.0.1");
        l.add("-P" + DB_PORT);
        l.add("--protocol=tcp");
        return l;
    }

    // ---------------------------------------------------------------- 4. chạy

    static boolean listening(int port) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", port), 400);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    void startDb(Log log) throws Exception {
        if (listening(DB_PORT)) {
            return;
        }
        tmp.mkdirs();
        List<String> cmd = mariaCmd();
        cmd.add("--port=" + DB_PORT);
        cmd.add("--bind-address=127.0.0.1");
        cmd.add("--socket=@nro_offline_db"); // socket ảo: không cần file socket (SELinux có máy chặn)
        maria = pb(cmd, base).redirectOutput(new File(base, "db.log")).start();
        for (int i = 0; i < 240 && !listening(DB_PORT); i++) {
            if (!alive(maria)) {
                throw new IOException("MariaDB dừng: " + tail(new File(base, "db.log")));
            }
            Thread.sleep(500);
        }
        if (!listening(DB_PORT)) {
            throw new IOException("MariaDB không mở cổng " + DB_PORT);
        }
        log.line("MariaDB đã chạy.");
    }

    void startGame(Log log, long ramMb) throws Exception {
        if (listening(GAME_PORT)) {
            return;
        }
        int xmx = ramMb <= 3000 ? 384 : ramMb <= 6000 ? 640 : 1024;
        List<String> cmd = new ArrayList<String>();
        cmd.add(new File(jdk(), "bin/java").getPath());
        cmd.add("-Xmx" + xmx + "m");
        cmd.add("-XX:+UseSerialGC");
        cmd.add("-XX:TieredStopAtLevel=1"); // máy yếu: biên dịch nhanh, đỡ nóng
        cmd.add("-Dfile.encoding=UTF-8");
        cmd.add("-Djava.io.tmpdir=" + tmp.getPath());
        cmd.add("-jar");
        cmd.add("20.jar");
        new File(srv, "logs").mkdirs();
        java = pb(cmd, srv).redirectOutput(new File(base, "server.log")).start();
        log.line("Đang khởi động server game (lần đầu có thể 1 - 3 phút)...");
        for (int i = 0; i < 1200 && !listening(GAME_PORT); i++) {
            if (!alive(java)) {
                throw new IOException("Server game dừng: " + tail(new File(base, "server.log")));
            }
            Thread.sleep(500);
        }
        if (!listening(GAME_PORT)) {
            throw new IOException("Server game chưa mở cổng " + GAME_PORT);
        }
        log.line("Server game sẵn sàng.");
    }

    /**
     * Tắt: server game trước (tự lưu người chơi khi nhận tín hiệu), rồi MariaDB.
     * Tiến trình app có thể đã khởi động lại (game tự khởi động lại sau khi tải dữ liệu) nên không còn giữ Process:
     * khi đó tìm server game theo dòng lệnh trong /proc và tắt MariaDB bằng lệnh shutdown.
     */
    void stop() {
        if (java != null) {
            end(java);
        } else {
            for (int pid : pids("20.jar")) {
                android.os.Process.sendSignal(pid, 15); // SIGTERM: server lưu người chơi rồi thoát
            }
        }
        waitClosed(GAME_PORT);
        if (maria != null) {
            end(maria);
        } else if (listening(DB_PORT)) {
            try {
                List<String> c = client();
                c.add("-e");
                c.add("shutdown");
                pb(c, base).redirectOutput(new File(tmp, "stop.log")).start().waitFor();
            } catch (Exception ignored) {
            }
            waitClosed(DB_PORT);
        }
        java = maria = null;
    }

    static void end(Process p) {
        p.destroy(); // SIGTERM: java chạy bước lưu khi tắt, MariaDB đóng sạch
        for (int i = 0; i < 60 && alive(p); i++) {
            sleep(500);
        }
        if (alive(p)) {
            p.destroyForcibly();
        }
    }

    static void waitClosed(int port) {
        for (int i = 0; i < 60 && listening(port); i++) {
            sleep(500);
        }
    }

    static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    /** Mã tiến trình (cùng app) có dòng lệnh chứa s. */
    static List<Integer> pids(String s) {
        List<Integer> l = new ArrayList<Integer>();
        File[] ps = new File("/proc").listFiles();
        for (int i = 0; ps != null && i < ps.length; i++) {
            String n = ps[i].getName();
            if (!n.matches("\\d+")) {
                continue;
            }
            String cmd = read(new File(ps[i], "cmdline"));
            if (cmd != null && cmd.contains(s) && cmd.contains("java")) {
                l.add(Integer.parseInt(n));
            }
        }
        return l;
    }

    static boolean alive(Process p) {
        try {
            p.exitValue();
            return false;
        } catch (IllegalThreadStateException e) {
            return true;
        }
    }

    // ---------------------------------------------------------------- tiện ích

    static void copy(InputStream in, OutputStream o) throws IOException {
        try (InputStream i = in) {
            byte[] b = new byte[1 << 16];
            int r;
            while ((r = i.read(b)) > 0) {
                o.write(b, 0, r);
            }
        }
    }

    static String read(File f) {
        try (InputStream in = new FileInputStream(f)) {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            copy(in, o);
            return o.toString("UTF-8");
        } catch (IOException e) {
            return null;
        }
    }

    static void write(File f, String s) throws IOException {
        f.getParentFile().mkdirs();
        try (OutputStream o = new FileOutputStream(f)) {
            o.write(s.getBytes(StandardCharsets.UTF_8));
        }
    }

    static String tail(File f) {
        String s = read(f);
        if (s == null) {
            return "";
        }
        s = s.trim();
        return s.length() > 600 ? s.substring(s.length() - 600) : s;
    }

    static void delete(File f) {
        File[] l = f.listFiles();
        if (l != null) {
            for (File x : l) {
                delete(x);
            }
        }
        f.delete();
    }

    /** Đếm số byte đã đọc (tiến độ tải). */
    static final class CountingStream extends java.io.FilterInputStream {
        long n;

        CountingStream(InputStream in) {
            super(in);
        }

        @Override
        public int read() throws IOException {
            int r = super.read();
            if (r >= 0) {
                n++;
            }
            return r;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int r = super.read(b, off, len);
            if (r > 0) {
                n += r;
            }
            return r;
        }
    }
}
