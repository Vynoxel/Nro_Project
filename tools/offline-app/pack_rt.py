# Gói runtime gọn cho app offline: Java 21 + MariaDB + thư viện cần (theo NEEDED của ELF), từ prefix Termux đã giải nén.
import sys, os, shutil, subprocess, zipfile
pre, out = sys.argv[1], sys.argv[2]   # pre = .../data/data/com.termux/files/usr ; out = file zip
J = "lib/jvm/java-21-openjdk"
keep = [J + "/bin/java", J + "/conf", J + "/lib", J + "/legal", J + "/release",
        "bin/mariadbd", "bin/mariadb",
        "share/mariadb/english", "share/mariadb/charsets",
        "share/mariadb/mariadb_system_tables.sql", "share/mariadb/mariadb_system_tables_data.sql", "share/mariadb/mariadb_performance_tables.sql"]
skip_in_jdk = ("src.zip", "ct.sym")
files = []
for k in keep:
    p = os.path.join(pre, k)
    if os.path.isdir(p):
        for r, d, fs in os.walk(p):
            for f in fs:
                if f not in skip_in_jdk:
                    files.append(os.path.relpath(os.path.join(r, f), pre))
    elif os.path.exists(p):
        files.append(k)
def needed(path):
    try:
        o = subprocess.run(["readelf", "-d", path], capture_output=True, text=True).stdout
    except Exception:
        return []
    return [l.split("[")[1].split("]")[0] for l in o.splitlines() if "(NEEDED)" in l]
system = {"libc.so", "libm.so", "libdl.so", "liblog.so", "libandroid.so", "libz.so"}  # của Android (libz.so.1 thì lấy từ Termux)
libs, todo = set(), [os.path.join(pre, f) for f in files]
jdklib = os.path.join(pre, J, "lib")
while todo:
    f = todo.pop()
    for n in needed(f):
        if n in system or n in libs:
            continue
        cand = os.path.join(pre, "lib", n)
        if os.path.exists(cand):
            libs.add(n); todo.append(os.path.realpath(cand))
        elif not (os.path.exists(os.path.join(jdklib, n)) or os.path.exists(os.path.join(jdklib, "server", n))):
            print("không thấy", n, "cho", os.path.basename(f))
z = zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED)
tot = 0
for f in files:
    real = os.path.realpath(os.path.join(pre, f)); z.write(real, f); tot += os.path.getsize(real)
for n in sorted(libs):
    real = os.path.realpath(os.path.join(pre, "lib", n)); z.write(real, "lib/" + n); tot += os.path.getsize(real)
z.close()
print(len(files), "file +", len(libs), "thư viện:", " ".join(sorted(libs)))
print("gốc", tot // 1048576, "MB -> zip", os.path.getsize(out) // 1048576, "MB")
