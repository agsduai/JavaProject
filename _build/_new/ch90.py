# -*- coding: utf-8 -*-
"""第90章生成器：从 ch90 的 11 个 Java 源提取 知识点/示例代码/课后练习，
生成 黑马Java课程笔记/第90章-跨境电商与多币种交易设计.md 与 ch90/README.md，
保证笔记与源码内容同源一致（与 ch81~ch89 的工作流相同）。"""
import os
import re

ROOT = r"D:\Javalianxi"
PKG = os.path.join(ROOT, "JavaProject", "src", "main", "java", "com", "heima", "ch90")
NOTES = os.path.join(ROOT, "黑马Java课程笔记")

LESSONS = [
    ("90-01", "出海全景与多币种基础", "CurrencyBasics.java"),
    ("90-02", "汇率机制与换算精度", "ExchangeRate.java"),
    ("90-03", "跨境税费计算", "TaxCalc.java"),
    ("90-04", "个人年度限额与三单对碰", "QuotaLimit.java"),
    ("90-05", "清关申报状态机", "DeclareState.java"),
    ("90-06", "国际物流与 ETA 分位", "IntlLogistics.java"),
    ("90-07", "多币种结算与汇差归属", "SettlementFx.java"),
    ("90-08", "跨境退货与汇差损失", "CrossBorderReturn.java"),
    ("90-09", "出海合规与上架校验", "ComplianceCheck.java"),
    ("90-10", "多币种报表与汇兑损益", "MultiCurrencyReport.java"),
    ("90-11", "综合案例：一笔跨境订单全链路", "CrossBorderCase.java"),
]

INTRO = ("跨境把「一笔国内订单」变成「跨币种、跨税制、跨海关、跨物流的一段旅程」：多币定价、汇率锁定、"
         "综合税、个人限额、三单对碰、清关申报、国际段位、汇差归属，任何一段出错都是海关退单或资损。"
         "本章按「出海全景与多币种基础 → 汇率机制与换算精度 → 跨境税费 → 个人限额与三单对碰 → 申报状态机"
         " → 国际物流 ETA 分位 → 多币种结算与汇差归属 → 跨境退货 → 出海合规 → 多币种报表 → 一笔跨境订单"
         "全链路案例」的顺序讲，与 83 章定价、84 章物流、86 章结算、89 章会员以引用衔接。所有示例仍是纯 JDK："
         "最小单位整数与万分之一汇率整数、JPY 零小数与 KWD 三位小数、心理定价档位 $27.99、换算链往返误差 "
         "0.10 元（0.05%）、两档汇率（中间价定价/结算收 1% 点差）、综合税 9.1% 与化妆品 19.6%、限额内 91 元 "
         "vs 一般贸易 243 元的 2.7 倍、年度限额 26000 元剩余校验、三单对碰身份证退单、申报状态机五单流转、"
         "P50 11 天 P90 14 天的分位承诺、锁定汇率下汇差损益五档（平台赚 5.13 到亏 7.69）、退款原币原路、"
         "五道合规闸门、下单快照折算与月末重估的未实现汇兑损益 7404.76 元、三层口径一串快照，全部真实运行。")

CASE_TITLE = "综合题：跨境中台的订单全链路落地"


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
    code = re.sub(r"^\s*package\s+com\.heima\.ch90;\s*\n", "", code)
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
    text = read(os.path.join(PKG, "CrossBorderCase.java"))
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

    md = ["# 第90章 跨境电商与多币种交易设计", "", INTRO, ""]
    for no, title, filename in LESSONS:
        bullets, code, exercises = parse_lesson(filename)
        md += ["### %s %s" % (no, title), "", "**知识点**"]
        md += bullets
        md += ["", "**示例代码**", "```java", code, "```", "", "**课后练习**"]
        md += exercises
        md += [""]
    md += build_case_md(scene, tasks, checks)
    md_path = os.path.join(NOTES, "第90章-跨境电商与多币种交易设计.md")
    with open(md_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(md).rstrip() + "\n")

    readme = ["# 跨境电商与多币种交易设计（com.heima.ch90）", "",
              "`package com.heima.ch90`", "",
              "| 编号 | 课名 | 文件 |", "| --- | --- | --- |"]
    for no, title, filename in LESSONS:
        readme.append("| %s | %s | [%s](%s) |" % (no, title, filename, filename))
    readme += ["", "> 练习题在每课文件末尾的注释块中，无参考答案。", ""]
    readme += build_case_md(scene, tasks, checks)
    readme += ["", "> 同一道题也写在 [CrossBorderCase.java](CrossBorderCase.java) "
               "文件末尾的注释块中，无参考答案；完整笔记见 "
               "[第90章-跨境电商与多币种交易设计.md](../../../../../../../黑马Java课程笔记/"
               "第90章-跨境电商与多币种交易设计.md) 的「本章综合练习」一节。", ""]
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
