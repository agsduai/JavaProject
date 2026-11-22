# -*- coding: utf-8 -*-
"""第89章生成器：从 ch89 的 11 个 Java 源提取 知识点/示例代码/课后练习，
生成 黑马Java课程笔记/第89章-会员体系与用户成长设计.md 与 ch89/README.md，
保证笔记与源码内容同源一致（与 ch81~ch88 的工作流相同）。"""
import os
import re

ROOT = r"D:\Javalianxi"
PKG = os.path.join(ROOT, "JavaProject", "src", "main", "java", "com", "heima", "ch89")
NOTES = os.path.join(ROOT, "黑马Java课程笔记")

LESSONS = [
    ("89-01", "会员体系全景与等级模型", "MemberTier.java"),
    ("89-02", "成长值算法与保级", "GrowthPoint.java"),
    ("89-03", "会员权益矩阵与核销", "MemberBenefit.java"),
    ("89-04", "积分体系：三本账与过期清算", "PointsLedger.java"),
    ("89-05", "RFM 分层与用户分箱", "RfmLayer.java"),
    ("89-06", "用户生命周期状态机", "LifecycleState.java"),
    ("89-07", "流失预警与挽留", "ChurnAlert.java"),
    ("89-08", "触达通道与合并频控", "TouchFrequency.java"),
    ("89-09", "会员运营的效果评估", "MemberRoi.java"),
    ("89-10", "会员数据报表与价值分层", "MemberMetrics.java"),
    ("89-11", "综合案例：双 11 会员冲刺", "MemberCase.java"),
]

INTRO = ("会员是把「一次性交易」变成「长期关系」的一套分层运营机器：等级、成长值、权益、积分、RFM 分层、"
         "生命周期、流失预警、触达频控，任何一段被薅穿，权益就成了负资产。本章按「会员全景与等级模型 → "
         "成长值算法与保级 → 权益矩阵与核销 → 积分三本账与过期清算 → RFM 分层 → 生命周期状态机 → 流失预警"
         "与挽留 → 触达频控 → 效果评估 → 价值报表 → 双 11 会员冲刺案例」的顺序讲，与 83 章营销、82 章实验、"
         "86 章结算互相咬合。所有示例仍是纯 JDK：五级阶梯判定与保级观察期、行为分按日封顶 50（12 个月 "
         "9087 分金卡、滚动窗口滑出第 1 月剩 8237）、权益核销幂等键防重（页面重试不扣次数）、积分 FIFO 批次"
         "过期清算且「获得 2160 = 可用 960 + 消耗 500 + 过期 700」严格守恒、抵扣上限 50% 防积分白嫖、"
         "RFM 打分分箱六用户落入五层（重要挽留 U5 高价值 60 天未购）、生命周期状态机含召回边（召回成本 30 元"
         "vs 获客 120 元）、加权滑动窗口流失预警（U3 持续衰减预警分 57% 高危）、触达三把尺把 12 条计划变成 "
         "9 条实发（拦截 1 合并 2）、表面 ROI 6.33 vs 增量 ROI 1.20 的 5.3 倍虚高与 LTV 视角、等级金字塔与"
         "价值金字塔倒挂（渗透率 38.5% 贡献 GMV 81.5%），全部真实运行。")

CASE_TITLE = "综合题：会员中台的大促冲刺落地"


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
    code = re.sub(r"^\s*package\s+com\.heima\.ch89;\s*\n", "", code)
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
    text = read(os.path.join(PKG, "MemberCase.java"))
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

    md = ["# 第89章 会员体系与用户成长设计", "", INTRO, ""]
    for no, title, filename in LESSONS:
        bullets, code, exercises = parse_lesson(filename)
        md += ["### %s %s" % (no, title), "", "**知识点**"]
        md += bullets
        md += ["", "**示例代码**", "```java", code, "```", "", "**课后练习**"]
        md += exercises
        md += [""]
    md += build_case_md(scene, tasks, checks)
    md_path = os.path.join(NOTES, "第89章-会员体系与用户成长设计.md")
    with open(md_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(md).rstrip() + "\n")

    readme = ["# 会员体系与用户成长设计（com.heima.ch89）", "",
              "`package com.heima.ch89`", "",
              "| 编号 | 课名 | 文件 |", "| --- | --- | --- |"]
    for no, title, filename in LESSONS:
        readme.append("| %s | %s | [%s](%s) |" % (no, title, filename, filename))
    readme += ["", "> 练习题在每课文件末尾的注释块中，无参考答案。", ""]
    readme += build_case_md(scene, tasks, checks)
    readme += ["", "> 同一道题也写在 [MemberCase.java](MemberCase.java) "
               "文件末尾的注释块中，无参考答案；完整笔记见 "
               "[第89章-会员体系与用户成长设计.md](../../../../../../../黑马Java课程笔记/"
               "第89章-会员体系与用户成长设计.md) 的「本章综合练习」一节。", ""]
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
