# -*- coding: utf-8 -*-
"""第91章生成器：从 ch91 的 11 个 Java 源提取 知识点/示例代码/课后练习，
生成 黑马Java课程笔记/第91章-用户行为分析与增长洞察设计.md 与 ch91/README.md，
保证笔记与源码内容同源一致（与 ch81~ch90 的工作流相同）。"""
import os
import re

ROOT = r"D:\Javalianxi"
PKG = os.path.join(ROOT, "JavaProject", "src", "main", "java", "com", "heima", "ch91")
NOTES = os.path.join(ROOT, "黑马Java课程笔记")

LESSONS = [
    ("91-01", "行为分析全景与埋点模型", "EventSchema.java"),
    ("91-02", "Session 切分", "SessionSplit.java"),
    ("91-03", "漏斗分析", "FunnelAnalysis.java"),
    ("91-04", "留存分析：Cohort 三角形", "RetentionCohort.java"),
    ("91-05", "UV 统计：HyperLogLog 基数估算", "HyperLogLog.java"),
    ("91-06", "路径分析", "PathAnalysis.java"),
    ("91-07", "行为特征与用户分群", "BehaviorProfile.java"),
    ("91-08", "漏斗异常检测", "FunnelAlert.java"),
    ("91-09", "预聚合与查询性能", "PreAggregate.java"),
    ("91-10", "增长指标体系与北极星", "GrowthMetrics.java"),
    ("91-11", "综合案例：新功能上线的行为分析全链路", "AnalyticsCase.java"),
]

INTRO = ("行为分析回答「用户怎么用」：埋点、会话、漏斗、留存、路径、分群，任何一段数据坏了，"
         "增长决策就在沙子上盖楼。42 章的可观测性看系统指标，本章看产品行为，数据源是埋点不是日志，"
         "与 89 章会员分层、82 章实验、87 章告警互相咬合。本章按「行为分析全景与埋点模型 → Session 切分 "
         "→ 漏斗分析 → 留存 Cohort 三角形 → HyperLogLog 基数估算 → 路径分析 → 行为特征与分群 → 漏斗异常"
         "检测 → 预聚合与查询性能 → 增长指标体系 → 新功能上线全链路案例」的顺序讲。所有示例仍是纯 JDK："
         "schema 白名单校验拦下未知事件名与空 userId（通过率 40% 先修埋点）、30 分钟间隔加跨天双规则切会话"
         "（弹跳会话 33% 单独分析）、四步漏斗 1000→620→310→240 且渠道下钻揭穿合计幻觉（A 32.5% vs B 18.3%）、"
         "cohort 三角形「观察中」缺角与分母纪律、HyperLogLog 1KB 内存估算 2 万 UV（误差 −4.1% 在 1σ 内，"
         "并复现桶号取低位的经典实现坑：1000 UV 估出 89）、首 3 步路径 TopN（70% 主干路径 + 连续搜索的意外"
         "洞察）、行为特征三用户三策略、漏斗异常分级（点击→下单段跌 28.8% 告警、第一动作查埋点）、聚合表"
         "比明细快 170 倍且对平校验、北极星指标横盘时对抗指标恶化（激活率 32%→28%、重开率 3%→6%）的假增长"
         "前兆，全部真实运行。")

CASE_TITLE = "综合题：行为分析中台的新功能上线落地"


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
    code = re.sub(r"^\s*package\s+com\.heima\.ch91;\s*\n", "", code)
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
    text = read(os.path.join(PKG, "AnalyticsCase.java"))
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

    md = ["# 第91章 用户行为分析与增长洞察设计", "", INTRO, ""]
    for no, title, filename in LESSONS:
        bullets, code, exercises = parse_lesson(filename)
        md += ["### %s %s" % (no, title), "", "**知识点**"]
        md += bullets
        md += ["", "**示例代码**", "```java", code, "```", "", "**课后练习**"]
        md += exercises
        md += [""]
    md += build_case_md(scene, tasks, checks)
    md_path = os.path.join(NOTES, "第91章-用户行为分析与增长洞察设计.md")
    with open(md_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(md).rstrip() + "\n")

    readme = ["# 用户行为分析与增长洞察设计（com.heima.ch91）", "",
              "`package com.heima.ch91`", "",
              "| 编号 | 课名 | 文件 |", "| --- | --- | --- |"]
    for no, title, filename in LESSONS:
        readme.append("| %s | %s | [%s](%s) |" % (no, title, filename, filename))
    readme += ["", "> 练习题在每课文件末尾的注释块中，无参考答案。", ""]
    readme += build_case_md(scene, tasks, checks)
    readme += ["", "> 同一道题也写在 [AnalyticsCase.java](AnalyticsCase.java) "
               "文件末尾的注释块中，无参考答案；完整笔记见 "
               "[第91章-用户行为分析与增长洞察设计.md](../../../../../../../黑马Java课程笔记/"
               "第91章-用户行为分析与增长洞察设计.md) 的「本章综合练习」一节。", ""]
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
