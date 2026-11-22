/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：85-07
 * 课名：在途管理与到货预约
 * ------------------------------------------------------------
 * 知识点：
 *   - **在途分三段记账**：**已下单未发、运输在途、到货在途**，**每一段都有自己的「应完成日」**——**在途不是一笔总数，是一个流动的管道**。
 *   - **逾期预警按「应完成日 + 缓冲」算**：**缓冲 2 天是给供应商和干线留的余地**，**过线就预警催办**——**等真正断货再催，已经晚了两天**。
 *   - **ASN（发货通知）在收货前就要核对**：**ASN 数量与 PO 不一致说明供应商短装/错发**，**提前发现才能提前补单**，**到货才发现只能干等**。
 *   - **短装差异要有阈值**：**差 4% 与差 0.4% 是两种处理**：**超阈值生成差异单、PO 转部分交货并索赔**，**小差异记档放行**——**一刀切会淹没在差异单里**。
 *   - **收货要预约槽位**：**卸货口每小时产能有限**，**按件数限容**，**超容改约**——**供应商卡着截单时间扎堆到货，预约制度就是排队论的现实版**。
 *   - 易错点：在途只记一笔总数不分段；预警按 ETA 当天而不是加缓冲；ASN 核对放在收货后；槽位按「车数」不限件数；在途账本与 PO 未关闭量不对账。
 * ============================================================
 */

package com.heima.ch85;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class InTransit {
    record PoLine(String id, String supplier, String sku, long qty,
                  String stage, String dueDate) {
    }

    static final DateTimeFormatter D = DateTimeFormatter.ofPattern("MM-dd");
    static final LocalDate NOW = LocalDate.of(2026, 11, 23);
    static final int BUFFER_DAYS = 2;

    public static void main(String[] args) {
        List<PoLine> lines = List.of(
                new PoLine("PO-1", "北岭牧场", "A 冷鲜牛乳", 500, "运输在途", "11-20"),
                new PoLine("PO-2", "华东乳业", "C 洗衣液", 200, "已下单未发", "11-11"),
                new PoLine("PO-3", "南方牧场", "B 保温杯", 300, "到货在途", "11-23"),
                new PoLine("PO-4", "北岭牧场", "A 冷鲜牛乳", 1000, "已下单未发", "11-25"),
                new PoLine("PO-5", "华东乳业", "C 洗衣液", 150, "运输在途", "11-19"),
                new PoLine("PO-6", "南方牧场", "B 保温杯", 400, "运输在途", "11-26"));

        System.out.println("【1. 在途账本：三段管道（扫描时刻 " + D.format(NOW) + "，缓冲 2 天）】");
        System.out.printf("  %-6s %-8s %-12s %6s %-10s %-8s %s%n",
                "单号", "供应商", "SKU", "数量", "阶段", "应完成", "状态");
        for (PoLine l : lines) {
            LocalDate due = LocalDate.parse("2026-" + l.dueDate(), DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            LocalDate deadline = due.plusDays(BUFFER_DAYS);
            long lateDays = NOW.toEpochDay() - deadline.toEpochDay();
            String status = lateDays > 0 ? "逾期 " + lateDays + " 天" : "正常（剩 " + (-lateDays) + " 天）";
            System.out.printf("  %-6s %-8s %-12s %6d %-10s %-8s %s%n",
                    l.id(), l.supplier(), l.sku(), l.qty(), l.stage(), l.dueDate(), status);
        }

        System.out.println();
        System.out.println("【2. 逾期预警：未发的催发货，运输中的催干线，到货的催收货】");
        for (PoLine l : lines) {
            LocalDate deadline = LocalDate.parse("2026-" + l.dueDate(),
                    DateTimeFormatter.ofPattern("yyyy-MM-dd")).plusDays(BUFFER_DAYS);
            if (NOW.toEpochDay() > deadline.toEpochDay()) {
                String action = switch (l.stage()) {
                    case "已下单未发" -> "催供应商发货 + 升级采购群";
                    case "运输在途" -> "问承运商要轨迹 + 评估改调拨兜底";
                    default -> "催收货组插队收货";
                };
                System.out.printf("  %s（%s，%d 件）逾期 -> %s%n", l.id(), l.stage(), l.qty(), action);
            }
        }
        System.out.println("  预警在「断货前 2 天」发出，留出的正是 85-04 里安全库存要撑的时间。");

        System.out.println();
        System.out.println("【3. ASN 核对：PO-1 供应商报装 480 件，PO 要 500 件】");
        long poQty = 500;
        long asnQty = 480;
        long gap = poQty - asnQty;
        double gapPct = gap * 100.0 / poQty;
        System.out.printf("  差 %d 件（%.1f%%），阈值 2%% -> %s%n", gap, gapPct,
                gapPct > 2 ? "超阈值：生成短装差异单，PO 转部分交货，按合同索赔" : "小差异记档放行");
        System.out.printf("  收货修正：按实收 %d 件入账，未关闭量 %d 件（供应商补发或冲销）%n", asnQty, gap);
        System.out.println("  这一步发生在收货前：知道少装 20 件，才有时间让 85-05 的补货计划补一单。");

        System.out.println();
        System.out.println("【4. 收货预约槽位：卸货口每槽限容 600 件】");
        String slotAm = "11-23 10:00-12:00";
        long slotAmUsed = 300;                       // PO-3 已预约
        long po6Qty = 400;
        System.out.printf("  %s 已被 PO-3 预约 %d 件，剩余容量 %d 件%n",
                slotAm, slotAmUsed, 600 - slotAmUsed);
        System.out.printf("  PO-6 想约同一槽：%d 件 > 剩余 %d 件 -> 冲突，改约 14:00-16:00（空槽 %d 件）%n",
                po6Qty, 600 - slotAmUsed, 600);
        System.out.println("  预约按件数限容而不是按车数：一辆 40 尺柜和一辆面包车的卸货工作量差 10 倍。");

        System.out.println();
        System.out.println("【5. 在途守恒：三段之和 == PO 未关闭量】");
        long openTotal = 0;
        long stageOrder = 0;
        long stageShipping = 0;
        long stageDock = 0;
        for (PoLine l : lines) {
            openTotal += l.qty();
            switch (l.stage()) {
                case "已下单未发" -> stageOrder += l.qty();
                case "运输在途" -> stageShipping += l.qty();
                default -> stageDock += l.qty();
            }
        }
        System.out.printf("  已下单未发 %d + 运输在途 %d + 到货在途 %d = %d 件%n",
                stageOrder, stageShipping, stageDock, stageOrder + stageShipping + stageDock);
        System.out.printf("  PO 未关闭量合计 %d 件 -> %s%n", openTotal,
                openTotal == stageOrder + stageShipping + stageDock ? "守恒" : "不守恒");
        System.out.printf("  PO-1 按 ASN 核对修正后：运输在途 480 + 未关闭 20 = %d，仍守恒%n", poQty);
        System.out.println("  在途账本每天与采购单未关闭量对一次——这是 85-11 综合对账里「在途账」的来源。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把缓冲从 2 天改成 4 天，重算预警清单，说明缓冲越大越安全还是越迟钝、不同品类该怎么定。
 * 2. 给 PO-3 加「ASN 已到但实收 295 件」的差异，走一遍差异单流程，说明 5 件的缺口该由谁承担。
 * 3. 思考题：双十一下供应商提前 5 天集中发货，预约槽位全满——临时加开卸货口、让供应商分批发、把货暂存中转仓，三种方案各牺牲什么？
 * ============================================================
 */
