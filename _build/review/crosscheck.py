# -*- coding: utf-8 -*-
"""Cross-check: exercise forward-reference violations, crossref map sanity, 3-way consistency, links."""
import os, re, io, json, collections

ROOT = r"JavaProject/src/main/java/com/heima"
NOTES = r"黑马Java课程笔记"
OUT = "_build/review"

def rd(p):
    return io.open(p, encoding="utf-8").read()

chapters = json.load(io.open(os.path.join(OUT, "inventory.json"), encoding="utf-8"))["chapters"]

# ---------- 1) keyword first-teach vs exercise use ----------
KEYWORDS = {
    "StringBuilder": r"StringBuilder",
    "ArrayList": r"ArrayList",
    "HashMap|Map接口": r"\bMap\b|HashMap|put\(|getOrDefault",
    "HashSet|Set": r"\bHashSet\b|\bSet\b|LinkedHashSet|TreeSet",
    "Collections工具": r"\bCollections\b",
    "Stream": r"\bStream\b|\.stream\(\)|Collectors",
    "泛型": r"泛型|<[A-Z]\w*>",
    "Lambda": r"Lambda|->\s|lambda",
    "异常try-catch": r"try\s*\(|catch\s*\(|throws\b|throw new",
    "BigDecimal": r"BigDecimal",
    "包装类Integer": r"\bInteger\b|\.parseInt|自动装箱|包装类",
    "Random": r"\bRandom\b|nextInt\(",
    "多线程Thread": r"\bThread\b|多线程|synchronized|线程池|Runnable",
    "IO/File": r"\bFile\b|FileReader|FileWriter|BufferedReader|InputStream|OutputStream|Files\.|IO流",
    "递归": r"递归",
    "正则": r"正则|matches\(|split\(\"|replaceAll\(|Pattern\.compile",
    "日期时间API": r"LocalDate|LocalDateTime|DateTimeFormatter|ZonedDateTime|Instant\b",
    "接口interface": r"\binterface\b|接口",
    "继承extends": r"\bextends\b|继承",
    "抽象类": r"抽象类|abstract\s+(class|void)",
    "多态instanceof": r"instanceof|多态",
    "枚举enum": r"\benum\b|枚举",
    "static": r"\bstatic\b",
    "equals/hashCode重写": r"equals|hashCode",
    "Comparator/Comparable": r"Comparator|Comparable",
    "二维数组": r"二维数组|\[\]\[\]|new int\[\d+\]\[\d+\]",
    "字符串方法": r"\.length\(\)|\.charAt|\.substring|\.indexOf|\.split\(",
    "JSON": r"\bJSON\b|JSON\.toJSON|Gson|Jackson|ObjectMapper",
    "HTTP客户端": r"HttpURLConnection|HttpClient|HttpClientTask|URL\(",
    "MySQL/SQL": r"\bSQL\b|MySQL|SELECT|INSERT INTO|jdbc",
    "网络Socket": r"\bSocket\b|ServerSocket|DatagramSocket",
    "反射": r"反射|\.getClass\(\)|Class<|getDeclaredField|Field\b",
    "注解@": r"注解|@\w+",
    "Optional": r"Optional",
    "record": r"\brecord\b",
    "var": r"\bvar\s+\w+\s*=",
    "switch表达式": r"switch\s*\(",
    " Objects工具": r"\bObjects\b\.",
    "Arrays工具": r"\bArrays\b\.",
    "可变参数": r"可变参数|\.\.\.\s*\)",
}

kp_first = {}   # keyword -> first chapter where it appears in 知识点
any_first = {}  # keyword -> first chapter where it appears anywhere (kp/title/ex)

for ch in range(2, 93):
    c = chapters[str(ch)]
    kp_all = " ".join(l["kp"] + " " + l["title"] for l in c["lessons"])
    ex_all = " ".join(" ".join(l["ex_items"]) + " " + l["comp"] for l in c["lessons"])
    for name, pat in KEYWORDS.items():
        if re.search(pat, kp_all) and name not in kp_first:
            kp_first[name] = ch
        if (re.search(pat, kp_all) or re.search(pat, ex_all)) and name not in any_first:
            any_first[name] = ch

print("== first appearance in 知识点 (chapter) ==")
for name in KEYWORDS:
    print(f"  {name}: kp_first={kp_first.get(name,'-')} any_first={any_first.get(name,'-')}")

print()
print("== forward-reference violations (used in exercise/综合题 BEFORE taught in 知识点) ==")
viol = collections.defaultdict(list)
for ch in range(2, 93):
    c = chapters[str(ch)]
    ex_all = " ".join(" ".join(l["ex_items"]) + " " + l["comp"] for l in c["lessons"])
    for name, pat in KEYWORDS.items():
        teach = kp_first.get(name)
        if teach is not None and teach > ch and re.search(pat, ex_all):
            viol[(ch, name)].append(teach)
for (ch, name), t in sorted(viol.items()):
    print(f"  ch{ch:02d} 练习用到 [{name}] 但该知识点首次讲授在 ch{t[0]}")

# ---------- 2) crossref map checks ----------
sys_map = {}
exec(io.open("_build/_refmap.py", encoding="utf-8").read(), {}, sys_map)
REFMAP = sys_map["REFMAP"]
print()
print("== crossref direction checks ==")
bad = []
for ch, m in REFMAP.items():
    for num, _ in m["up"]:
        if int(num) >= ch:
            bad.append((ch, "up>=self", num))
    for num, _ in m["down"]:
        if int(num) <= ch:
            bad.append((ch, "down<=self", num))
print("  direction violations:", bad if bad else "none")

# symmetry: A.down contains B <-> B.up contains A  (only among ch15+, since REFMAP covers 15..92)
asym = []
for ch, m in REFMAP.items():
    ups = {n for n, _ in m["up"]}
    downs = {n for n, _ in m["down"]}
    for b in downs:
        if int(b) in REFMAP and str(ch) not in {n for n, _ in REFMAP[int(b)]["up"]}:
            asym.append((ch, "->down", b, "but B.up lacks A"))
    for a in ups:
        if int(a) in REFMAP and str(ch) not in {n for n, _ in REFMAP[int(a)]["down"]}:
            asym.append((ch, "<-up", a, "but A.down lacks B"))
print("  asymmetries:", len(asym))
for a in asym[:40]:
    print("   ", a)

# ---------- 3) three-way consistency: java file comp block vs chapter README vs notes md ----------
print()
print("== three-way comprehensive-exercise consistency ==")
def comp_of_readme(rtxt):
    m = re.search(r"## 本章综合练习(.*?)(?=\n## |\Z)", rtxt, re.S)
    return m.group(1).strip() if m else ""

def comp_of_notes(ntxt):
    m = re.search(r"## 本章综合练习(.*?)(?=\n## |\Z)", ntxt, re.S)
    return m.group(1).strip() if m else ""

diffs = []
for ch in range(2, 93):
    c = chapters[str(ch)]
    # java comp text
    jl = [l for l in c["lessons"] if l["comp_len"] > 0]
    java_txt = jl[0]["comp"] if jl else ""
    rm_txt = comp_of_readme(rd(os.path.join(ROOT, f"ch{ch:02d}", "README.md")))
    note_files = [f for f in os.listdir(NOTES) if f.startswith(f"第{ch:02d}章") and f.endswith(".md")]
    nt_txt = comp_of_notes(rd(os.path.join(NOTES, note_files[0]))) if note_files else ""
    def norm(s):
        s = re.sub(r"\s+", "", s)
        s = s.replace("[ ]", "").replace("- [ ]", "").replace("**", "")
        s = re.sub(r"【(场景|任务|验收清单|呼应)】", "", s)
        s = re.sub(r"\d+\.", "", s)
        return s
    jn, rn, nn = norm(java_txt), norm(rm_txt), norm(nt_txt)
    tag = []
    if jn[:200] != rn[:200]: tag.append("java≠readme")
    if jn[:200] != nn[:200]: tag.append("java≠notes")
    if tag:
        diffs.append((ch, tag, len(jn), len(rn), len(nn)))
print("  chapters with mismatch:", diffs if diffs else "none")

# ---------- 4) README crossref vs REFMAP vs notes 本章关联 ----------
print()
print("== 本章关联 three-way check (README vs REFMAP vs notes) ==")
mism = []
for ch in range(15, 93):
    m = REFMAP[ch]
    c = chapters[str(ch)]
    rm_up = c["up"]
    rm_down = c["down"]
    def nums_from(s):
        return set(re.findall(r"第(\d+)章", s)) if s else set()
    rm_up_n = nums_from(rm_up); rm_down_n = nums_from(rm_down)
    ref_up_n = {n for n, _ in m["up"]}; ref_down_n = {n for n, _ in m["down"]}
    if rm_up_n != ref_up_n or rm_down_n != ref_down_n:
        mism.append((ch, "readme", sorted(rm_up_n ^ ref_up_n), sorted(rm_down_n ^ ref_down_n)))
    note_files = [f for f in os.listdir(NOTES) if f.startswith(f"第{ch:02d}章") and f.endswith(".md")]
    if note_files:
        nt = rd(os.path.join(NOTES, note_files[0]))
        nm = re.search(r"## 本章关联(.*?)(?=\n## |\Z)", nt, re.S)
        if nm:
            blk = nm.group(1)
            nt_up_n = nums_from(re.search(r"承接自[:：](.+)", blk).group(1)) if re.search(r"承接自[:：](.+)", blk) else set()
            nt_down_n = nums_from(re.search(r"铺垫[:：](.+)", blk).group(1)) if re.search(r"铺垫[:：](.+)", blk) else set()
            if nt_up_n != ref_up_n or nt_down_n != ref_down_n:
                mism.append((ch, "notes", sorted(nt_up_n ^ ref_up_n), sorted(nt_down_n ^ ref_down_n)))
        else:
            mism.append((ch, "notes-missing-section", [], []))
print("  mismatches:", mism if mism else "none")

# ---------- 5) link validity in chapter READMEs ----------
print()
print("== broken relative links in chapter READMEs ==")
broken = []
for ch in range(2, 93):
    rp = os.path.join(ROOT, f"ch{ch:02d}", "README.md")
    if not os.path.exists(rp):
        broken.append((ch, "README missing")); continue
    base = os.path.dirname(rp)
    for target in re.findall(r"\]\(([^)#\s]+\.?(?:java|md)?)\)", rd(rp)):
        if target.startswith("http"): continue
        t = target.replace("%E7", "")  # keep raw
        p = os.path.normpath(os.path.join(base, target))
        if not os.path.exists(p):
            broken.append((ch, target))
print("  broken:", broken if broken else "none")
