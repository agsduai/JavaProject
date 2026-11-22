# -*- coding: utf-8 -*-
"""第84章生成器：从 ch84 的 11 个 Java 源提取 知识点/示例代码/课后练习，
生成 黑马Java课程笔记/第84章-订单履约与仓储物流系统设计.md 与 ch84/README.md，
保证笔记与源码内容同源一致（与 ch81~ch83 的工作流相同）。"""
import os
import re

ROOT = r"D:\Javalianxi"
PKG = os.path.join(ROOT, "JavaProject", "src", "main", "java", "com", "heima", "ch84")
NOTES = os.path.join(ROOT, "黑马Java课程笔记")

LESSONS = [
    ("84-01", "履约全景与订单拆单", "OrderSplit.java"),
    ("84-02", "寻仓路由与库存分配", "WarehouseRouting.java"),
    ("84-03", "波次生成与拣货路径", "WavePicking.java"),
    ("84-04", "包装计费与运费模板", "FreightCalc.java"),
    ("84-05", "承运商路由与时效承诺", "CarrierEta.java"),
    ("84-06", "电子面单与地址结构化", "WaybillAddress.java"),
    ("84-07", "轨迹回传与节点合并", "TrackMerge.java"),
    ("84-08", "签收验证与虚假签收识别", "DeliveryProof.java"),
    ("84-09", "逆向退货与优惠扣回", "ReturnRefund.java"),
    ("84-10", "履约 SLA 与超时干预", "FulfillmentSla.java"),
    ("84-11", "综合案例：双十一订单履约全链路", "FulfillmentCase.java"),
]

INTRO = ("履约是把「用户付了钱」变成「用户收到货」的一段路：拆单、寻仓、波次拣货、运费、面单、"
         "干线、派送、签收、逆向，任何一环出错都是真金白银的赔付和客诉。本章按「履约全景与拆单 → "
         "寻仓路由与库存分配 → 波次生成与拣货路径 → 包装计费与运费模板 → 承运商路由与时效承诺 → "
         "电子面单与地址结构化 → 轨迹回传与节点合并 → 签收验证与虚假签收识别 → 逆向退货与优惠扣回 → "
         "履约 SLA 与超时干预 → 双十一履约全链路案例」的顺序讲。所有示例仍是纯 JDK：同仓合并与温层"
         "强制拆单、最大余额法把父单优惠摊到子单且严格守恒、一维走廊按位号排序把 156 步拣货压到 40 步、"
         "体积重把 1.8kg 羽绒被按 24kg 计费、周日顺延的 ETA 推演与 90 分位承诺时效、逐级上下文解析重名"
         "的「朝阳区」与 Luhn 校验位抓错号、乱序轨迹按等级单调合并与跳级嫌疑解除、批量点签虚假签收打分"
         "与证据链、门槛失效的优惠扣回守恒、按超时倍数排序的干预队列，全部真实运行。")

CASE_TITLE = "综合题：双十一订单履约中台落地"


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
    code = re.sub(r"^\s*package\s+com\.heima\.ch84;\s*\n", "", code)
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
    text = read(os.path.join(PKG, "FulfillmentCase.java"))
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

    md = ["# 第84章 订单履约与仓储物流系统设计", "", INTRO, ""]
    for no, title, filename in LESSONS:
        bullets, code, exercises = parse_lesson(filename)
        md += ["### %s %s" % (no, title), "", "**知识点**"]
        md += bullets
        md += ["", "**示例代码**", "```java", code, "```", "", "**课后练习**"]
        md += exercises
        md += [""]
    md += build_case_md(scene, tasks, checks)
    md_path = os.path.join(NOTES, "第84章-订单履约与仓储物流系统设计.md")
    with open(md_path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(md).rstrip() + "\n")

    readme = ["# 订单履约与仓储物流系统设计（com.heima.ch84）", "",
              "`package com.heima.ch84`", "",
              "| 编号 | 课名 | 文件 |", "| --- | --- | --- |"]
    for no, title, filename in LESSONS:
        readme.append("| %s | %s | [%s](%s) |" % (no, title, filename, filename))
    readme += ["", "> 练习题在每课文件末尾的注释块中，无参考答案。", ""]
    readme += build_case_md(scene, tasks, checks)
    readme += ["", "> 同一道题也写在 [FulfillmentCase.java](FulfillmentCase.java) "
               "文件末尾的注释块中，无参考答案；完整笔记见 "
               "[第84章-订单履约与仓储物流系统设计.md](../../../../../../../黑马Java课程笔记/"
               "第84章-订单履约与仓储物流系统设计.md) 的「本章综合练习」一节。", ""]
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
