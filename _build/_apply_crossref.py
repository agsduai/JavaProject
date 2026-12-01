# -*- coding: utf-8 -*-
"""为 ch15~ch92 补「前后呼应」：读取 _refmap.py，做 3 类幂等插入。

三类落地（均由同一张 REFMAP 驱动）：
  1. 知识点内「关联」标记 —— 每章第 01 课（java 头注释 + 笔记 md 的 NN-01 知识点列表）
  2. 本章末尾「本章关联」小节 —— 笔记 md + 章节 README
  3. 综合练习「呼应」一句话 —— 末课 java + 笔记 md + 章节 README

约束：只动 ch15~ch92，绝不触碰 ch02/ch03；只增注释/文本，不改任何示例代码。
"""

import io
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from _refmap import REFMAP  # noqa: E402

JAVA_DIR = os.path.join(ROOT, "JavaProject", "src", "main", "java", "com", "heima")
NOTE_DIR = os.path.join(ROOT, "黑马Java课程笔记")

# 第NN章 -> 笔记 md 文件名（注意第 40/57 章标题含字母，需精确匹配）
NOTE_INDEX = {}
for _name in os.listdir(NOTE_DIR):
    _m = re.match(r"第(\d+)章-", _name)
    if _m and _name.endswith(".md"):
        NOTE_INDEX[int(_m.group(1))] = _name


def fmt_up(up):
    if not up:
        return "无（本章为新篇起点）"
    return "、".join(f"第{n}章 {name}" for n, name in up)


def fmt_down(down):
    if not down:
        return "无（本章为收官章）"
    return "、".join(f"第{n}章 {name}" for n, name in down)


def read_text(path):
    with io.open(path, "r", encoding="utf-8", newline="") as f:
        return f.read()


def write_text(path, text):
    with io.open(path, "w", encoding="utf-8", newline="") as f:
        f.write(text)


def lesson_files(readme_path):
    """从章节 README 课程表取首课/末课文件名（课程表顺序才是权威顺序）。"""
    pat = re.compile(
        r"^\|\s*\d+-\d+\s*\|\s*[^|]*\|\s*\[([A-Za-z_][A-Za-z0-9_]*)\.java\]\([^)]*\)\s*\|"
    )
    rows = []
    with io.open(readme_path, "r", encoding="utf-8", newline="") as f:
        for line in f:
            m = pat.match(line)
            if m:
                rows.append(m.group(1))
    if not rows:
        raise RuntimeError(f"README 课程表为空: {readme_path}")
    return rows[0] + ".java", rows[-1] + ".java"


# ---------------------------------------------------------------- 表单 1
def apply_form1_java(path, up_text, down_text):
    """java 首课头注释 知识点 块末尾追加「关联」bullet。"""
    text = read_text(path)
    lines = text.split("\n")
    # 定位 知识点 块：` * 知识点：` 到下一个 ` * ===...===`
    start = None
    for i, ln in enumerate(lines):
        if ln.strip().startswith("*") and "知识点：" in ln:
            start = i
            break
    if start is None:
        raise RuntimeError(f"未找到知识点块: {path}")
    end = None
    for j in range(start + 1, len(lines)):
        if lines[j].startswith(" * ==="):
            end = j
            break
    if end is None:
        raise RuntimeError(f"知识点块未闭合: {path}")
    # 幂等：块内已含「关联：承接」则跳过（只看块内，避免误判示例代码）
    if any("关联：承接" in lines[j] for j in range(start + 1, end)):
        return False
    # 块内最后一个 bullet
    last_bullet = None
    for j in range(start + 1, end):
        if re.match(r"^\s*\*\s+-\s", lines[j]):
            last_bullet = j
    if last_bullet is None:
        raise RuntimeError(f"知识点块内无 bullet: {path}")
    indent = lines[last_bullet][: lines[last_bullet].index("-")]
    new_line = f"{indent}- 关联：承接{up_text}；为{down_text}铺路。"
    lines.insert(last_bullet + 1, new_line)
    write_text(path, "\n".join(lines))
    return True


def apply_form1_md(path, up_text, down_text):
    """笔记 md NN-01 知识点列表末尾追加「关联」bullet。"""
    text = read_text(path)
    lines = text.split("\n")
    # 第一个 `### ` 即 NN-01 小节
    sec = None
    for i, ln in enumerate(lines):
        if ln.startswith("### "):
            sec = i
            break
    if sec is None:
        raise RuntimeError(f"未找到 NN-01 小节: {path}")
    # 知识点列表：`**知识点**` 到下一个 `**` 标题
    kp = None
    for i in range(sec, len(lines)):
        if lines[i].strip() == "**知识点**":
            kp = i
            break
    if kp is None:
        raise RuntimeError(f"未找到知识点列表: {path}")
    nxt = None
    for j in range(kp + 1, len(lines)):
        if lines[j].startswith("**") and j > kp + 1:
            nxt = j
            break
    if nxt is None:
        raise RuntimeError(f"知识点列表未闭合: {path}")
    # 幂等：列表内已含「关联：承接」则跳过（只看列表内）
    if any("关联：承接" in lines[j] for j in range(kp + 1, nxt)):
        return False
    last_bullet = None
    for j in range(kp + 1, nxt):
        if lines[j].startswith("- "):
            last_bullet = j
    if last_bullet is None:
        raise RuntimeError(f"知识点列表内无 bullet: {path}")
    indent = lines[last_bullet][: lines[last_bullet].index("-")]
    new_line = f"{indent}- 关联：承接{up_text}；为{down_text}铺路。"
    lines.insert(last_bullet + 1, new_line)
    write_text(path, "\n".join(lines))
    return True


# ---------------------------------------------------------------- 表单 2
def apply_form2(path, up_text, down_text, echo):
    """文件末尾追加「## 本章关联」三行。"""
    text = read_text(path)
    if "## 本章关联" in text:
        return False
    block = (
        "## 本章关联\n"
        f"- 承接自：{up_text}\n"
        f"- 铺垫：{down_text}\n"
        f"- 呼应：{echo}"
    )
    text = text.rstrip("\n") + "\n\n" + block + "\n"
    write_text(path, text)
    return True


# ---------------------------------------------------------------- 表单 3
def apply_form3_java(path, echo):
    """末课 java 综合练习注释块，【任务】前插「【呼应】」。"""
    text = read_text(path)
    if "【呼应】" in text:
        return False
    lines = text.split("\n")
    # 综合练习块内唯一的 ` * 【任务】` 行
    for i, ln in enumerate(lines):
        if ln.strip() == "* 【任务】":
            lines.insert(i, f" * 【呼应】{echo}")
            write_text(path, "\n".join(lines))
            return True
    raise RuntimeError(f"未找到综合练习【任务】行: {path}")


def apply_form3_md(path, echo):
    """md/README 综合练习，**任务** 前插「**呼应**」段落。"""
    text = read_text(path)
    if "**呼应**" in text:
        return False
    lines = text.split("\n")
    for i, ln in enumerate(lines):
        if ln.strip() == "**任务**":
            lines[i:i] = ["**呼应**", "", echo, ""]
            write_text(path, "\n".join(lines))
            return True
    raise RuntimeError(f"未找到 **任务** 行: {path}")


def main():
    report = []
    for ch in range(15, 95):
        entry = REFMAP[ch]
        up_text = fmt_up(entry["up"])
        down_text = fmt_down(entry["down"])
        echo = entry["echo"]

        ch_dir = os.path.join(JAVA_DIR, f"ch{ch}")
        readme = os.path.join(ch_dir, "README.md")
        note = os.path.join(NOTE_DIR, NOTE_INDEX[ch])
        first, last = lesson_files(readme)
        first_java = os.path.join(ch_dir, first)
        last_java = os.path.join(ch_dir, last)

        actions = []
        if apply_form1_java(first_java, up_text, down_text):
            actions.append("java首课-关联")
        if apply_form1_md(note, up_text, down_text):
            actions.append("md首课-关联")
        if apply_form2(note, up_text, down_text, echo):
            actions.append("md尾-本章关联")
        if apply_form2(readme, up_text, down_text, echo):
            actions.append("README尾-本章关联")
        if apply_form3_java(last_java, echo):
            actions.append("java末课-呼应")
        if apply_form3_md(note, echo):
            actions.append("md末课-呼应")
        if apply_form3_md(readme, echo):
            actions.append("README末课-呼应")

        report.append((ch, first, last, actions))

    total = 0
    for ch, first, last, actions in report:
        if actions:
            total += len(actions)
        print(f"ch{ch:02d} 首={first:<28} 末={last:<28} 动作={','.join(actions) or '-'}")
    print(f"\n共 {total} 处插入（80 章 × 最多 7 处）。")

    # 自检：REFMAP 必须覆盖 78 章
    missing = [n for n in range(15, 95) if n not in REFMAP]
    if missing:
        print(f"[警告] REFMAP 缺少章节: {missing}")
    else:
        print("自检：REFMAP 覆盖 ch15~ch94 共 80 章 [OK]")


if __name__ == "__main__":
    main()
