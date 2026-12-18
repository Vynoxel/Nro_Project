# Tải gói Termux (và mọi gói phụ thuộc) cho 1 kiến trúc, giải nén vào thư mục prefix.
#   python3 fetch_rt.py aarch64 /tmp/rt-aarch64 openjdk-21 mariadb   (x86_64 cho trình giả lập)
import sys, re, os, subprocess, urllib.request
arch, out = sys.argv[1], sys.argv[2]
want = sys.argv[3:]
base = "https://packages.termux.dev/apt/termux-main/"
idx = urllib.request.urlopen(f"{base}dists/stable/main/binary-{arch}/Packages").read().decode("utf-8").split("\n\n")
pk = {}
for b in idx:
    d = {}
    for l in b.splitlines():
        if ": " in l and not l.startswith(" "):
            k, v = l.split(": ", 1); d[k] = v
    if "Package" in d: pk[d["Package"]] = d
seen, todo = [], list(want)
skip = {"termux-tools", "termux-am", "dash", "bash", "coreutils", "procps", "sed", "grep", "findutils", "gawk", "debianutils", "dos2unix", "diffutils", "less", "mksh"}
while todo:
    n = todo.pop()
    if n in seen or n in skip: continue
    if n not in pk: print("thiếu", n); continue
    seen.append(n)
    for dep in re.split(r",\s*", pk[n].get("Depends", "")):
        dep = dep.split("|")[0].strip().split(" ")[0]
        if dep: todo.append(dep)
os.makedirs(out, exist_ok=True)
deb = out + "/../debs-" + arch; os.makedirs(deb, exist_ok=True)
tot = 0
for n in seen:
    f = deb + "/" + os.path.basename(pk[n]["Filename"])
    if not os.path.exists(f): urllib.request.urlretrieve(base + pk[n]["Filename"], f)
    tot += os.path.getsize(f)
    subprocess.run(f"cd {deb} && rm -rf x && mkdir x && cd x && ar x ../{os.path.basename(f)} && tar xf data.tar.* -C {out}", shell=True, check=True)
print(len(seen), "gói,", tot // 1048576, "MB nén:", " ".join(sorted(seen)))
