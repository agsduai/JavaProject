# -*- coding: utf-8 -*-
"""第86章生成器：从 ch86 的 11 个 Java 源提取 知识点/示例代码/课后练习，
生成 黑马Java课程笔记/第86章-商家结算与平台账务设计.md 与 ch86/README.md，
保证笔记与源码内容同源一致（与 ch81~ch85 的工作流相同）。"""
import os
import re

ROOT = r"D:\Javalianxi"
PKG = os.path.join(ROOT, "JavaProject", "src", "main", "java", "com", "heima", "ch86")
NOTES = os.path.join(ROOT, "黑马Java课程笔记")

LESSONS = [
    ("86-01", "结算全景与四种钱", "SettlementOverview.java"),
    ("86-02", "佣金计算与费率阶梯", "CommissionCalc.java"),
    ("86-03", "优惠成本分摊", "SubsidySplit.java"),
    ("86-04", "售后与结算冲抵", "SettlementClawback.java"),
    ("86-05", "结算单生成与账期", "SettlementBill.java"),
    ("86-06", "商家对账与差异", "MerchantRecon.java"),
    ("86-07", "提现与风控", "WithdrawRisk.java"),
    ("86-08", "发票与结算凭证", "InvoiceFlow.java"),
    ("86-09", "资金安全三道闸", "SettlementGuard.java"),
    ("86-10", "结算报表与经营指标", "SettlementMetrics.java"),
    ("86-11", "综合案例：一个结算周期的全链路", "SettlementCase.java"),
]

INTRO = ("结算把「用户付了钱」变成「商家拿到钱、平台留下钱」的一段账：佣金、服务费、补贴、售后冲抵、"
         "结算单、提现、发票，任何一环算错都是真金白银的资损或者商家客诉。第 51 章解决「渠道 -> 平台」"
         "的钱，本章解决「平台 -> 商家」的钱，与第 83 章的优惠成本、84 章的售后退款正好衔接成完整闭环。"
         "本章按「结算全景与四种钱 → 佣金计算与费率阶梯 → 优惠成本分摊 → 售后与结算冲抵 → 结算单生成"
         "与账期 → 商家对账与差异 → 提现与风控 → 发票与结算凭证 → 资金安全三道闸 → 结算报表与经营指标 "
         "→ 一个结算周期全链路案例」的顺序讲。所有示例仍是纯 JDK：守恒式「用户实付 = 商家实收 + 平台净收」"
         "在单笔/单商家/全局三层验证、三种券承担口径的分配对比、分段递进佣金 11120 元夹在两种全额口径之间、"
         "最大余额法把商家承担的 20 元摊成 8.33/6.25/5.42 且与佣金基数同源、四科目售后冲抵与补贴追回、"
         "半额追回的 1 分尾差进取整科目、逐行 vs 整单的佣金口径差、结算单状态机与负结算挂账、对账三分类"
         "自动核销 83.3%、提现风控打分 30/45/40/75 四档、发票蓝红守恒 6.10 元、三道闸串联与可提余额守恒、"
         "take rate 7.00% 到 −13.00% 的下钻，全部真实运行。")

CASE_TITLE = "综合题：结算中台的半月周期落地"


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
    code = re.sub(r"^\s*package\s+com\.heima\.ch86;\s*\n", "", code)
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
    text = read(os.path.join(PKG, "SettlementCase.java"))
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

    md = ["# 第86章 商家结算与平台账务设计", "", INTRO, ""]
    for no, title, filename in LESSONS:
        bullets, code, exercises = parse_lesson(filename)
        md += ["### %s %s" % (no, title), "", "**知识点**"]
        md += bullets
        md += ["", "**示例代码**", "```java", code, "```", "", "**课后练习**"]
        md += exercises
        md += [""]
    md += build_case_md(scene, tasks, checks)
    md_path = os.path.join(NOTES, "第86章-商家结算与平台账务设计.md")
    with open(md_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(md).rstrip() + "\n")

    readme = ["# 商家结算与平台账务设计（com.heima.ch86）", "",
              "`package com.heima.ch86`", "",
              "| 编号 | 课名 | 文件 |", "| --- | --- | --- |"]
    for no, title, filename in LESSONS:
        readme.append("| %s | %s | [%s](%s) |" % (no, title, filename, filename))
    readme += ["", "> 练习题在每课文件末尾的注释块中，无参考答案。", ""]
    readme += build_case_md(scene, tasks, checks)
    readme += ["", "> 同一道题也写在 [SettlementCase.java](SettlementCase.java) "
               "文件末尾的注释块中，无参考答案；完整笔记见 "
               "[第86章-商家结算与平台账务设计.md](../../../../../../../黑马Java课程笔记/"
               "第86章-商家结算与平台账务设计.md) 的「本章综合练习」一节。", ""]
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
