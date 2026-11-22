# -*- coding: utf-8 -*-
"""第92章生成器：从 ch92 的 11 个 Java 源提取 知识点/示例代码/课后练习，
生成 黑马Java课程笔记/第92章-用户画像与标签系统设计.md 与 ch92/README.md，
保证笔记与源码内容同源一致（与 ch81~ch91 的工作流相同）。"""
import os
import re

ROOT = r"D:\Javalianxi"
PKG = os.path.join(ROOT, "JavaProject", "src", "main", "java", "com", "heima", "ch92")
NOTES = os.path.join(ROOT, "黑马Java课程笔记")

LESSONS = [
    ("92-01", "画像全景与标签分类", "ProfileOverview.java"),
    ("92-02", "标签元数据与枚举字典", "TagMeta.java"),
    ("92-03", "用户 ID 映射与跨端统一（OneID）", "OneIdMapping.java"),
    ("92-04", "行为标签滚动统计（近 N 天窗口）", "BehaviorWindow.java"),
    ("92-05", "兴趣标签衰减与 TF-IDF 加权", "InterestDecay.java"),
    ("92-06", "生命周期标签状态机", "LifecycleState.java"),
    ("92-07", "实时标签与状态可恢复", "RealTimeTag.java"),
    ("92-08", "标签宽表与稀疏存储", "ProfileWideTable.java"),
    ("92-09", "倒排索引与人群圈选", "InvertedIndex.java"),
    ("92-10", "位图与人群包压缩", "BitmapCrowd.java"),
    ("92-11", "用户画像平台实战串联", "ProfileCase.java"),
]

INTRO = ("用户画像是「把用户是谁」算成可圈选、可投放的标签：从标签字典、OneID 归并、滚动窗口、"
         "兴趣衰减到状态机、实时增量、宽表与倒排、位图人群包，一环扣一环。42 章看系统指标、91 章看"
         "产品行为，本章把行为沉淀成「用户长什么样」，与 89 章会员分层、88 章客服画像、90 章跨境多端"
         "互为上下游。本章按「画像全景与标签分类 → 标签元数据与枚举字典 → OneID 归并 → 行为标签滚动"
         "统计 → 兴趣衰减与 TF-IDF → 生命周期状态机 → 实时标签与状态可恢复 → 宽表与稀疏存储 → 倒排"
         "索引与人群圈选 → 位图与人群包压缩 → 用户画像平台实战串联」的顺序讲。所有示例仍是纯 JDK："
         "四类标签分口加工、字典白名单拦下 gender=男性/age=999、并查集归并多端 ID 且弱关联（设备指纹）"
         "低于门槛不误并、环形数组滚动近 30 天窗口（35 天每天 3 次后 = 90 次）、半衰期 30 天 + IDF 抑制"
         "让「胶片相机」反超大众类目「手机」、生命周期状态机拦截 ACTIVE→RECALLED 非法迁移、实时标签"
         "幂等防重放 + 快照可恢复、宽表 map 稀疏存储省 997 个空列、倒排 AND/OR/NOT 圈选可解释、位图"
         "AND/OR/NOT 一条指令算 64 人、端到端圈出「杭州女性活跃用户」，全部真实运行。")

CASE_TITLE = "综合题：高价值女性用户的精准人群包落地"


def read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def clean(line):
    """' *   - xxx' / ' * 1. xxx' / ' * [ ] xxx' -> '- xxx' / '1. xxx' / '[ ] xxx'"""
    return line.strip().lstrip("*").strip()


def parse_lesson(filename):
    text = read(os.path.join(PKG, filename))
    m = re.search(r"\* 知识点：\n(.*?)\n \* =+", text, re.S)
    bullets = []
    for line in m.group(1).split("\n"):
        s = clean(line)
        if s.startswith("- "):
            bullets.append(s)
    after_header = text[text.index("*/") + 2:]
    ex_idx = after_header.index("\n/*")
    code = after_header[:ex_idx]
    code = re.sub(r"^\s*package\s+com\.heima\.ch92;\s*\n", "", code)
    lines = code.split("\n")
    while lines and lines[0].strip() == "":
        lines.pop(0)
    code = "\n".join(lines).rstrip()
    m2 = re.search(r"课后练习题（无参考答案）\n(.*?)\n \* =+", after_header[ex_idx:], re.S)
    exercises = []
    for line in m2.group(1).split("\n"):
        s = clean(line)
        if re.match(r"\d+\. ", s):
            exercises.append(s)
    return bullets, code, exercises


def parse_comprehensive():
    text = read(os.path.join(PKG, "ProfileCase.java"))
    block = text[text.index("本章综合练习（无参考答案）"):]
    scene = clean(re.search(r"【场景】\n \* (.+)", block).group(1))
    tasks = []
    for line in re.search(r"【任务】\n(.*?)\n \* 【验收清单】", block, re.S).group(1).split("\n"):
        s = clean(line)
        if re.match(r"\d+\. ", s):
            tasks.append(s)
    checks = []
    for line in re.search(r"【验收清单】\n(.*?)\n \* =+", block, re.S).group(1).split("\n"):
        s = clean(line)
        if s.startswith("[ ] "):
            checks.append("- " + s)
    return scene, tasks, checks


def build_case_md(scene, tasks, checks):
    out = ["## 本章综合练习", "", "### " + CASE_TITLE, "", "**场景**", "", scene, "", "**任务**"]
    out += tasks
    out += ["", "**验收清单**"]
    out += checks
    return out


def main():
    scene, tasks, checks = parse_comprehensive()

    md = ["# 第92章 用户画像与标签系统设计", "", INTRO, ""]
    for no, title, filename in LESSONS:
        bullets, code, exercises = parse_lesson(filename)
        md += ["### %s %s" % (no, title), "", "**知识点**"]
        md += bullets
        md += ["", "**示例代码**", "```java", code, "```", "", "**课后练习**"]
        md += exercises
        md += [""]
    md += build_case_md(scene, tasks, checks)
    md_path = os.path.join(NOTES, "第92章-用户画像与标签系统设计.md")
    with open(md_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(md).rstrip() + "\n")

    readme = ["# 用户画像与标签系统设计（com.heima.ch92）", "",
              "`package com.heima.ch92`", "",
              "| 编号 | 课名 | 文件 |", "| --- | --- | --- |"]
    for no, title, filename in LESSONS:
        readme.append("| %s | %s | [%s](%s) |" % (no, title, filename, filename))
    readme += ["", "> 练习题在每课文件末尾的注释块中，无参考答案。", ""]
    readme += build_case_md(scene, tasks, checks)
    readme += ["", "> 同一道题也写在 [ProfileCase.java](ProfileCase.java) "
               "文件末尾的注释块中，无参考答案；完整笔记见 "
               "[第92章-用户画像与标签系统设计.md](../../../../../../../黑马Java课程笔记/"
               "第92章-用户画像与标签系统设计.md) 的「本章综合练习」一节。", ""]
    readme_path = os.path.join(PKG, "README.md")
    with open(readme_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(readme))

    md_lines = "\n".join(md).count("\n") + 1
    print("md  = %s (%d 行)" % (md_path, md_lines))
    print("readme = %s (%d 行)" % (readme_path, "\n".join(readme).count("\n") + 1))
    for no, title, filename in LESSONS:
        bullets, code, exercises = parse_lesson(filename)
        print("  %s %-24s 知识点 %d 条, 代码 %4d 行, 练习 %d 题"
              % (no, title, len(bullets), code.count("\n") + 1, len(exercises)))


if __name__ == "__main__":
    main()
