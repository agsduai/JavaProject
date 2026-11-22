# -*- coding: utf-8 -*-
"""第85章生成器：从 ch85 的 11 个 Java 源提取 知识点/示例代码/课后练习，
生成 黑马Java课程笔记/第85章-库存中心与供应链补货设计.md 与 ch85/README.md，
保证笔记与源码内容同源一致（与 ch81~ch84 的工作流相同）。"""
import os
import re

ROOT = r"D:\Javalianxi"
PKG = os.path.join(ROOT, "JavaProject", "src", "main", "java", "com", "heima", "ch85")
NOTES = os.path.join(ROOT, "黑马Java课程笔记")

LESSONS = [
    ("85-01", "供应链全景与两本库存账", "InventoryLedger.java"),
    ("85-02", "库存同步与账实一致", "StockSync.java"),
    ("85-03", "ABC 分类与库存健康", "AbcHealth.java"),
    ("85-04", "需求预测与安全库存", "DemandForecast.java"),
    ("85-05", "补货点与补货量", "ReorderPoint.java"),
    ("85-06", "采购单与供应商协同", "PurchaseOrder.java"),
    ("85-07", "在途管理与到货预约", "InTransit.java"),
    ("85-08", "收货质检与上架", "ReceivingQc.java"),
    ("85-09", "调拨与库存平衡", "StockTransfer.java"),
    ("85-10", "库存持有成本与补货预算", "InventoryCost.java"),
    ("85-11", "综合案例：大促后补货闭环", "ReplenishCase.java"),
]

INTRO = ("补货是把「库存被卖掉了」变成「库存被补回来」的一条链：两本账、同步校准、ABC 分类、"
         "需求预测、安全库存、补货点、采购、在途、收货质检、调拨，任何一环算错都是压资金或者断货。"
         "本章按「供应链全景与两本库存账 → 库存同步与账实一致 → ABC 分类与库存健康 → 需求预测与"
         "安全库存 → 补货点与补货量 → 采购单与供应商协同 → 在途管理与到货预约 → 收货质检与上架 → "
         "调拨与库存平衡 → 库存持有成本与补货预算 → 大促后补货闭环案例」的顺序讲，与第 84 章「货怎么"
         "出去」互补成完整的一条供应链。所有示例仍是纯 JDK：可售恒等式（实物−预占−占用）三处校验、"
         "版本号单调合并复现旧版本复活与重复推送、版本空洞触发全量校准并留差异账、帕累托把 12 个 "
         "SKU 切成 A5/B3/C4、MA7 与 EWMA 用同一窗口的 MAE 对比出 3.57 对 4.24、SS = z·σ·√L 真算 "
         "15 件与服务水平三档价格、ROP 触发的边界案例（差 5 件）、MOQ 与份额上限打架的两个方案、"
         "GB/T 2828.1 式抽样表 Ac/Re 判定、拒收批全检挽回 98.5% 好货、调拨守恒与缺口搬家、持有成本 "
         "18%/年与补货预算优先分，全部真实运行。")

CASE_TITLE = "综合题：大促后的补货中台落地"


def read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def clean(line):
    """' *   - xxx' / ' * 1. xxx' / ' * [ ] xxx' -> '- xxx' / '1. xxx' / '[ ] xxx'"""
    return line.strip().lstrip("*").strip()


def parse_lesson(filename):
    text = read(os.path.join(PKG, filename))
    # 知识点 bullets：header 注释里 " * 知识点：" 与 " * ====" 之间的 " *   - " 行
    m = re.search(r"\* 知识点：\n(.*?)\n \* =+", text, re.S)
    bullets = []
    for line in m.group(1).split("\n"):
        s = clean(line)
        if s.startswith("- "):
            bullets.append(s)
    # 示例代码：header "*/" 之后、第一个尾注 "/*" 之前，去掉 package 行
    after_header = text[text.index("*/") + 2:]
    ex_idx = after_header.index("\n/*")
    code = after_header[:ex_idx]
    code = re.sub(r"^\s*package\s+com\.heima\.ch85;\s*\n", "", code)
    lines = code.split("\n")
    while lines and lines[0].strip() == "":
        lines.pop(0)
    code = "\n".join(lines).rstrip()
    # 课后练习
    m2 = re.search(r"课后练习题（无参考答案）\n(.*?)\n \* =+", after_header[ex_idx:], re.S)
    exercises = []
    for line in m2.group(1).split("\n"):
        s = clean(line)
        if re.match(r"\d+\. ", s):
            exercises.append(s)
    return bullets, code, exercises


def parse_comprehensive():
    text = read(os.path.join(PKG, "ReplenishCase.java"))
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

    md = ["# 第85章 库存中心与供应链补货设计", "", INTRO, ""]
    for no, title, filename in LESSONS:
        bullets, code, exercises = parse_lesson(filename)
        md += ["### %s %s" % (no, title), "", "**知识点**"]
        md += bullets
        md += ["", "**示例代码**", "```java", code, "```", "", "**课后练习**"]
        md += exercises
        md += [""]
    md += build_case_md(scene, tasks, checks)
    md_path = os.path.join(NOTES, "第85章-库存中心与供应链补货设计.md")
    with open(md_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(md).rstrip() + "\n")

    readme = ["# 库存中心与供应链补货设计（com.heima.ch85）", "",
              "`package com.heima.ch85`", "",
              "| 编号 | 课名 | 文件 |", "| --- | --- | --- |"]
    for no, title, filename in LESSONS:
        readme.append("| %s | %s | [%s](%s) |" % (no, title, filename, filename))
    readme += ["", "> 练习题在每课文件末尾的注释块中，无参考答案。", ""]
    readme += build_case_md(scene, tasks, checks)
    readme += ["", "> 同一道题也写在 [ReplenishCase.java](ReplenishCase.java) "
               "文件末尾的注释块中，无参考答案；完整笔记见 "
               "[第85章-库存中心与供应链补货设计.md](../../../../../../../黑马Java课程笔记/"
               "第85章-库存中心与供应链补货设计.md) 的「本章综合练习」一节。", ""]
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
