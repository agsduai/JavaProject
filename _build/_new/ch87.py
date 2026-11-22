# -*- coding: utf-8 -*-
"""第87章生成器：从 ch87 的 11 个 Java 源提取 知识点/示例代码/课后练习，
生成 黑马Java课程笔记/第87章-评价体系与信任系统设计.md 与 ch87/README.md，
保证笔记与源码内容同源一致（与 ch81~ch86 的工作流相同）。"""
import os
import re

ROOT = r"D:\Javalianxi"
PKG = os.path.join(ROOT, "JavaProject", "src", "main", "java", "com", "heima", "ch87")
NOTES = os.path.join(ROOT, "黑马Java课程笔记")

LESSONS = [
    ("87-01", "评价全景与生命周期", "ReviewLifecycle.java"),
    ("87-02", "评价文本质量过滤", "ReviewFilter.java"),
    ("87-03", "评价排序：Wilson 下界", "WilsonRank.java"),
    ("87-04", "评分均值：贝叶斯平均", "BayesianAverage.java"),
    ("87-05", "标签抽取与评价统计", "ReviewTags.java"),
    ("87-06", "刷单识别：行为特征打分", "ReviewBehavior.java"),
    ("87-07", "刷单团伙识别：连通分量", "FraudClique.java"),
    ("87-08", "商家信任分与处罚联动", "MerchantTrust.java"),
    ("87-09", "差评预警与舆情升级", "ReviewAlert.java"),
    ("87-10", "评价数据的产品化应用", "ReviewReuse.java"),
    ("87-11", "综合案例：新品评价全链路", "ReviewCase.java"),
]

INTRO = ("评价是把「用过的人说了什么」变成「还没买的人敢不敢买」的一段信任链：生命周期、文本过滤、"
         "排序、均值、标签、刷单识别、团伙打击、信任分、差评预警，任何一段被水军突破，商品页就是假的。"
         "本章按「评价全景与生命周期 → 文本质量过滤 → Wilson 下界排序 → 贝叶斯平均 → 标签抽取与统计 → "
         "行为特征打分 → 团伙连通分量 → 商家信任分与处罚联动 → 差评预警与舆情升级 → 评价数据三出口 → "
         "新品评价全链路案例」的顺序讲，与第 83 章的防刷限购、84 章的签收验证、86 章的商家结算互相咬合。"
         "所有示例仍是纯 JDK：状态机白名单拒绝三类非法迁移、LCS 动态规划抓模板复用（T4 全文复制只得 35 分"
         "进机审、T7 截断复制叠加过短 65 分拦截）、Wilson 下界把 5 条 100% 好评压到 0.5655 排在 540 条 "
         "92.6% 之后、贝叶斯平均把 2 条评价的 5.00 分拉回 4.33、标签抽取的否定语境排除（「物流有点慢」不打"
         "「物流快」）与时效加权、秒评 40 分的行为特征三档判级、并查集把 12 个账号连出 3 人与 5 人两个团伙、"
         "信任分 100→22 的扣分流水与 9 周恢复、滑动窗口差评告警第 15 条触发与舆情工单第 23 条触发并行、"
         "三出口口径一致性校验、新品 30 条评价的漏斗与评价账守恒（30 = 3+6+1+20）、排序分 0.7438→0.6396 "
         "挤掉 14% 水分，全部真实运行。")

CASE_TITLE = "综合题：评价中台的大促洪峰落地"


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
    code = re.sub(r"^\s*package\s+com\.heima\.ch87;\s*\n", "", code)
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
    text = read(os.path.join(PKG, "ReviewCase.java"))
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

    md = ["# 第87章 评价体系与信任系统设计", "", INTRO, ""]
    for no, title, filename in LESSONS:
        bullets, code, exercises = parse_lesson(filename)
        md += ["### %s %s" % (no, title), "", "**知识点**"]
        md += bullets
        md += ["", "**示例代码**", "```java", code, "```", "", "**课后练习**"]
        md += exercises
        md += [""]
    md += build_case_md(scene, tasks, checks)
    md_path = os.path.join(NOTES, "第87章-评价体系与信任系统设计.md")
    with open(md_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(md).rstrip() + "\n")

    readme = ["# 评价体系与信任系统设计（com.heima.ch87）", "",
              "`package com.heima.ch87`", "",
              "| 编号 | 课名 | 文件 |", "| --- | --- | --- |"]
    for no, title, filename in LESSONS:
        readme.append("| %s | %s | [%s](%s) |" % (no, title, filename, filename))
    readme += ["", "> 练习题在每课文件末尾的注释块中，无参考答案。", ""]
    readme += build_case_md(scene, tasks, checks)
    readme += ["", "> 同一道题也写在 [ReviewCase.java](ReviewCase.java) "
               "文件末尾的注释块中，无参考答案；完整笔记见 "
               "[第87章-评价体系与信任系统设计.md](../../../../../../../黑马Java课程笔记/"
               "第87章-评价体系与信任系统设计.md) 的「本章综合练习」一节。", ""]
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
