# -*- coding: utf-8 -*-
"""Deep audit: 1) 课号/README consistency 2) duplicate exercises 3) parallel smoke run."""
import io, os, re, sys, subprocess, hashlib, collections
from concurrent.futures import ThreadPoolExecutor

ROOT = r"D:\Javalianxi"
SRC = os.path.join(ROOT, "JavaProject", "src", "main", "java", "com", "heima")
CP = os.path.join(ROOT, "_build", "review", "out")
JAVA = r"C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot\bin\java.exe"

STDIN_FEED = "\n".join(
    ["3", "2", "5", "100", "alice", "1", "2", "3", "50", "u1", "9001",
     "6900", "PAID", "7", "25", "abc", "0", "-1", "999", "done"] * 3) + "\n"

def read(p):
    return io.open(p, encoding="utf-8", errors="replace").read()

# ---------- 1) 课号 audit ----------
print("== 1) 课号连续性 & README 行对应 ==")
num_re = re.compile(r"课号：\s*(\d+)-(\d+)")
problems = []
for d in sorted(os.listdir(SRC)):
    if not re.fullmatch(r"ch\d+", d):
        continue
    ch = int(d[2:])
    dh = os.path.join(SRC, d)
    nums = []
    for f in os.listdir(dh):
        if f.endswith(".java"):
            m = num_re.search(read(os.path.join(dh, f)))
            if not m:
                problems.append((d, f, "无课号"))
            elif int(m.group(1)) != ch:
                problems.append((d, f, "章号不符 %s" % m.group(0)))
            else:
                nums.append(int(m.group(2)))
    n = len(nums)
    dup = [k for k, v in collections.Counter(nums).items() if v > 1]
    if dup:
        problems.append((d, "-", "重复课号 %s" % dup))
    missing = sorted(set(range(1, n + 1)) - set(nums))
    if missing:
        problems.append((d, "-", "缺课号 %s" % missing))
    # README rows vs file 课号
    rp = os.path.join(dh, "README.md")
    if os.path.exists(rp):
        rows = set()
        for m in re.finditer(r"\| (\d+)-(\d+) \|", read(rp)):
            if int(m.group(1)) == ch:
                rows.add(int(m.group(2)))
        if rows and rows != set(nums):
            problems.append((d, "README", "行号集与文件课号差 %s" % (rows ^ set(nums))))
print("  problems:", problems if problems else "none")

# ---------- 2) duplicate exercises ----------
print("== 2) 练习题/综合练习重复检测 ==")
ex_map = collections.defaultdict(list)
for d in sorted(os.listdir(SRC)):
    if not re.fullmatch(r"ch\d+", d):
        continue
    dh = os.path.join(SRC, d)
    for f in sorted(os.listdir(dh)):
        if not f.endswith(".java"):
            continue
        t = read(os.path.join(dh, f))
        ex = re.search(r"课后练习题（无参考答案）\n \* -{5,}\n(.*?)\n \* ={5,}", t, re.S)
        if ex:
            for line in ex.group(1).splitlines():
                line = re.sub(r"^\s*\*\s?", "", line).strip()
                if re.match(r"^\d+\.", line) and len(line) > 15:
                    key = hashlib.md5(re.sub(r"\s", "", line).encode()).hexdigest()
                    ex_map[key].append("%s/%s" % (d, f))
dups = {k: v for k, v in ex_map.items() if len(v) > 1}
print("  exact-duplicate exercise items:", len(dups))
for k, v in list(dups.items())[:20]:
    print("   ", v)

# ---------- 3) smoke ----------
print("== 3) 全量冒烟（并行 8）==")
classes = []
for root, dirs, files in os.walk(SRC):
    rel = os.path.relpath(root, SRC).replace("\\", "/")
    pkg = "com.heima." + rel.replace("/", ".") if rel != "." else "com.heima"
    for f in sorted(files):
        if f.endswith(".java") and "static void main" in read(os.path.join(root, f)):
            classes.append(pkg + "." + f[:-5])
classes.sort()
print("  classes:", len(classes), flush=True)

def run(cls):
    try:
        r = subprocess.run([JAVA, "-Dstdout.encoding=UTF-8", "-cp", CP, cls],
                           input=STDIN_FEED.encode("utf-8"), capture_output=True, timeout=20)
        return cls, r.returncode, r.stderr.decode("utf-8", errors="replace")
    except subprocess.TimeoutExpired:
        return cls, "TIMEOUT", ""

fails, timeouts, ok = [], [], 0
with ThreadPoolExecutor(max_workers=8) as pool:
    for i, (cls, code, err) in enumerate(pool.map(run, classes)):
        if code == "TIMEOUT":
            timeouts.append(cls)
        elif code != 0:
            fails.append((cls, err[:600]))
        else:
            ok += 1
        if (i + 1) % 100 == 0:
            print("  progress %d/%d ok=%d fail=%d timeout=%d" % (i + 1, len(classes), ok, len(fails), len(timeouts)), flush=True)

print("SMOKE pass=%d fail=%d timeout=%d total=%d" % (ok, len(fails), len(timeouts), len(classes)))
if timeouts:
    print("TIMEOUTS:")
    for c in timeouts:
        print("  " + c)
if fails:
    print("FAILS:")
    for cls, msg in fails:
        print("=" * 60)
        print(cls)
        print(msg)
