# -*- coding: utf-8 -*-
"""第88章生成器：从 ch88 的 11 个 Java 源提取 知识点/示例代码/课后练习，
生成 黑马Java课程笔记/第88章-客服工单与售后服务平台设计.md 与 ch88/README.md，
保证笔记与源码内容同源一致（与 ch81~ch87 的工作流相同）。"""
import os
import re

ROOT = r"D:\Javalianxi"
PKG = os.path.join(ROOT, "JavaProject", "src", "main", "java", "com", "heima", "ch88")
NOTES = os.path.join(ROOT, "黑马Java课程笔记")

LESSONS = [
    ("88-01", "客服全景与工单生命周期", "TicketLifecycle.java"),
    ("88-02", "工单分流：技能组路由", "TicketRouting.java"),
    ("88-03", "排队论与 Erlang C", "ErlangC.java"),
    ("88-04", "坐席排班：覆盖缺口计算", "ShiftPlan.java"),
    ("88-05", "智能客服与机器人分流", "BotTriage.java"),
    ("88-06", "工单 SLA 与升级", "TicketSla.java"),
    ("88-07", "退款工单与自动赔付", "RefundTicketFlow.java"),
    ("88-08", "质检抽检与评分", "SessionQc.java"),
    ("88-09", "满意度与 NPS", "SatisfactionNps.java"),
    ("88-10", "客服数据报表与人效", "SupportMetrics.java"),
    ("88-11", "综合案例：大促后的客服洪峰", "SupportCase.java"),
]

INTRO = ("客服把「出了问题」变成「问题被解决、信任被挽回」的最后一段路：分流、排队、排班、机器人、"
         "SLA、退款、质检、满意度，任何一段堵住，前面六章攒下的体验都清零。本章按「客服全景与工单"
         "生命周期 → 技能组路由 → 排队论与 Erlang C → 坐席排班 → 机器人分流 → 工单 SLA 与升级 → 退款"
         "工单与自动赔付 → 质检抽检 → 满意度与 NPS → 数据报表与人效 → 大促洪峰案例」的顺序讲，与 84 章"
         "履约 SLA、87 章差评舆情互相咬合。所有示例仍是纯 JDK：状态机拒绝「跳过关闭」「升级重置」、"
         "路由表把 8 张工单分成 3 组 3 档优先级、Erlang C 递推算出 6 Erlang 话务下坐席 7/8/9 的等待率 "
         "61.4%/35.7%/19.6% 与 20 秒 SL 反推最小 9 人、双峰曲线逐小时反推排班并补齐 20-22 点缺口、"
         "机器人直转与逼转分开统计（愤怒值 >=2 强转）、SLA 四档扫描与超时 2 倍升级、退款自动审核 4/8 "
         "加超时赔付 10%、机检扣分制 97 分平均与低分优先抽检、CSAT 80% 与 NPS +47 的口径分工、"
         "四组人效与满意度联动诊断、大促周话务 8 倍的三层接力与三本账守恒，全部真实运行。")

CASE_TITLE = "综合题：客服中台的大促洪峰落地"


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
    code = re.sub(r"^\s*package\s+com\.heima\.ch88;\s*\n", "", code)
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
    text = read(os.path.join(PKG, "SupportCase.java"))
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

    md = ["# 第88章 客服工单与售后服务平台设计", "", INTRO, ""]
    for no, title, filename in LESSONS:
        bullets, code, exercises = parse_lesson(filename)
        md += ["### %s %s" % (no, title), "", "**知识点**"]
        md += bullets
        md += ["", "**示例代码**", "```java", code, "```", "", "**课后练习**"]
        md += exercises
        md += [""]
    md += build_case_md(scene, tasks, checks)
    md_path = os.path.join(NOTES, "第88章-客服工单与售后服务平台设计.md")
    with open(md_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(md).rstrip() + "\n")

    readme = ["# 客服工单与售后服务平台设计（com.heima.ch88）", "",
              "`package com.heima.ch88`", "",
              "| 编号 | 课名 | 文件 |", "| --- | --- | --- |"]
    for no, title, filename in LESSONS:
        readme.append("| %s | %s | [%s](%s) |" % (no, title, filename, filename))
    readme += ["", "> 练习题在每课文件末尾的注释块中，无参考答案。", ""]
    readme += build_case_md(scene, tasks, checks)
    readme += ["", "> 同一道题也写在 [SupportCase.java](SupportCase.java) "
               "文件末尾的注释块中，无参考答案；完整笔记见 "
               "[第88章-客服工单与售后服务平台设计.md](../../../../../../../黑马Java课程笔记/"
               "第88章-客服工单与售后服务平台设计.md) 的「本章综合练习」一节。", ""]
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
