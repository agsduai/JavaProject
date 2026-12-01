# -*- coding: utf-8 -*-
"""Build an inventory of chapters, lessons, exercises and cross-references."""
import os
import re
import json
import sys

ROOT = r"D:\Javalianxi\JavaProject\src\main\java\com\heima"
OUT = r"D:\Javalianxi\_build\review"

def read(p):
    with open(p, encoding="utf-8") as f:
        return f.read()

chapters = {}
for d in sorted(os.listdir(ROOT)):
    if not re.fullmatch(r"ch\d\d", d):
        continue
    ch = int(d[2:])
    dh = os.path.join(ROOT, d)
    files = [f for f in os.listdir(dh) if f.endswith(".java")]
    lessons = []
    for f in files:
        p = os.path.join(dh, f)
        txt = read(p)
        num = re.search(r"课号：\s*([\w\-]+)", txt)
        title = re.search(r"课名：\s*(.+)", txt)
        kp = re.search(r"知识点：\n(.*?)\n \* ={5,}", txt, re.S)
        kp_text = ""
        if kp:
            lines = []
            for line in kp.group(1).splitlines():
                line = line.strip()
                if line.startswith("*"):
                    line = line[1:].strip()
                if line:
                    lines.append(line)
            kp_text = " ".join(lines)
        # exercises
        ex = re.search(r"课后练习题（无参考答案）\n \* -{5,}\n(.*?)\n \* ={5,}", txt, re.S)
        ex_items = []
        if ex:
            for line in ex.group(1).splitlines():
                line = line.strip()
                if line.startswith("*"):
                    line = line[1:].strip()
                if re.match(r"^\d+\.", line):
                    ex_items.append(line)
        comp = re.search(r"本章综合练习（无参考答案）\n \* -{5,}\n(.*?)\n \* ={5,}", txt, re.S)
        comp_text = ""
        if comp:
            comp_text = re.sub(r"^\s*\*\s?", "", comp.group(1), flags=re.M).strip()
        lessons.append(dict(
            file=f,
            num=(num.group(1).strip() if num else ""),
            title=(title.group(1).strip() if title else ""),
            kp=kp_text,
            ex_count=len(ex_items),
            ex_items=ex_items,
            comp_len=len(comp_text),
            comp=comp_text,
        ))
    # README
    rp = os.path.join(dh, "README.md")
    rtxt = read(rp) if os.path.exists(rp) else ""
    head = re.search(r"^# (.+)$", rtxt, re.M)
    rows = re.findall(r"\| (\d\d-\d\d) \| (.+?) \| \[(.+?)\]", rtxt)
    up = re.search(r"^## 本章关联\n- 承接自：(.+)$", rtxt, re.M)
    down = re.search(r"^## 本章关联\n- 承接自：.+\n- 铺垫：(.+)$", rtxt, re.M)
    echo = re.search(r"^## 本章关联\n- 承接自：.+\n- 铺垫：.+\n- 呼应：(.+)$", rtxt, re.M)
    chapters[ch] = dict(
        title=(head.group(1).strip() if head else ""),
        lessons=lessons,
        n_lessons=len(files),
        n_rows=len(rows),
        rows=[list(r) for r in rows],
        has_readme=bool(rtxt),
        up=(up.group(1).strip() if up else ""),
        down=(down.group(1).strip() if down else ""),
        echo=(echo.group(1).strip() if echo else ""),
    )

# practice
practice = []
pdir = os.path.join(ROOT, "practice")
for sub in sorted(os.listdir(pdir)):
    sd = os.path.join(pdir, sub)
    if not os.path.isdir(sd):
        continue
    for f in sorted(os.listdir(sd)):
        if not f.endswith(".java"):
            continue
        txt = read(os.path.join(sd, f))
        num = re.search(r"课号：\s*([\w\-]+)", txt)
        title = re.search(r"课名：\s*(.+)", txt)
        kp = re.search(r"知识点：\n(.*?)\n \* ={5,}", txt, re.S)
        kp_text = ""
        if kp:
            kp_text = " ".join(l.strip().lstrip("*").strip() for l in kp.group(1).splitlines() if l.strip().lstrip("*").strip())
        practice.append(dict(pkg=sub, file=f, num=(num.group(1).strip() if num else ""),
                             title=(title.group(1).strip() if title else ""), kp=kp_text))

with open(os.path.join(OUT, "inventory.json"), "w", encoding="utf-8") as f:
    json.dump(dict(chapters={str(k): v for k, v in chapters.items()}, practice=practice),
              f, ensure_ascii=False, indent=1)

# summary
print("chapters", len(chapters), "lessons", sum(c["n_lessons"] for c in chapters.values()))
print("practice", len(practice))
print("chapter,lessons,rows,up_targets,down_targets")
for k, c in sorted(chapters.items()):
    print(f'{k:02d},{c["n_lessons"]},{c["n_rows"]},{len(c["up"].split("、")) if c["up"] else 0},{len(c["down"].split("、")) if c["down"] else 0}')
