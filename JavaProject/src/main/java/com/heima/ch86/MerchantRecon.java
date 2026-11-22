/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：86-06
 * 课名：商家对账与差异
 * ------------------------------------------------------------
 * 知识点：
 *   - **商家对账是「平台账 vs 商家账」逐单比对**：**平台按结算口径记、商家按自己的 ERP 记**，**两边都自认为对**——**对账是唯一能发现口径差的地方**。
 *   - **差异只有三类**：**时间性（同额不同日，T+1 入账 vs 商家实时记）、金额性（同单不同额，口径不同）、单边（一方有一方无）**——**分类决定处理路径，不许有第四类**。
 *   - **处理路径要自动化**：**时间性隔日自动核销**，**金额性生成工单挂起该笔**，**单边进挂账清单 T+2 未现就联系商家**——**全靠人工对账的团队规模必然爆炸**。
 *   - **金额性差异九成是口径问题**：**最典型的是「平台承担的券被商家记成自己承担」**，**差的正好是平台补贴金额**——**差异金额本身就是诊断线索**。
 *   - **核销率是财务健康度指标**：**自动核销率低于 90% 说明口径文档或接口有问题**，**先修口径再谈人力**——**差异率是结果，口径是原因**。
 *   - 易错点：对账只比总额不比逐单（总额平了单边账藏着）；时间性差异也人工处理；金额性差异直接调账不改口径；单边差异没人跟进成陈年挂账。
 * ============================================================
 */

package com.heima.ch86;

import java.util.ArrayList;
import java.util.List;

public class MerchantRecon {
    // 一笔订单在两边的记账：平台按结算口径，商家按自己 ERP
    record Entry(String orderId, Long platformFen, Long merchantFen, int platDay, int merchDay) {
    }

    enum DiffType {MATCHED, TIME, AMOUNT, UNILATERAL}

    static final int AUTO_OFFSET_DAYS = 2;    // 时间性差异的自动核销窗口

    static String yuan(Long fen) {
        return fen == null ? "（无）" : String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        List<Entry> entries = List.of(
                new Entry("O1", 12000L, 12000L, 23, 23),
                new Entry("O2", 8500L, 8500L, 23, 23),
                new Entry("O3", 20000L, 20000L, 23, 24),
                new Entry("O4", 6650L, 6650L, 23, 23),
                new Entry("O5", 9000L, 8400L, 23, 23),
                new Entry("O6", 15000L, 15000L, 23, 23),
                new Entry("O7", 4500L, 4500L, 23, 23),
                new Entry("O8", null, 9900L, -1, 23),
                new Entry("O9", 7800L, 7800L, 23, 23),
                new Entry("O10", 13200L, 13200L, 23, 23),
                new Entry("O11", 5900L, 5900L, 23, 25),
                new Entry("O12", 21000L, 21000L, 23, 23));

        System.out.println("【1. 对账模型：平台账（结算口径）vs 商家账（ERP 口径）逐单比对】");
        System.out.println("  比对顺序：单号 join -> 金额比对 -> 日期比对 -> 分类（MATCHED/TIME/AMOUNT/UNILATERAL）");

        System.out.println();
        System.out.println("【2. 逐笔匹配】");
        List<DiffType> types = new ArrayList<>();
        for (Entry e : entries) {
            DiffType t = classify(e);
            types.add(t);
            String note = switch (t) {
                case MATCHED -> "金额与日期一致";
                case TIME -> "同额不同日（差 " + Math.abs(e.platDay() - e.merchDay()) + " 天）-> 隔日自动核销";
                case AMOUNT -> "同单不同额（差 " + yuan(Math.abs(e.platformFen() - e.merchantFen())) + "）-> 工单挂起";
                case UNILATERAL -> "单边：平台无此笔（商家可能记了未发货单）-> 挂账清单";
            };
            System.out.printf("  %-4s 平台 %9s（%s日）  商家 %9s（%s日）  ->  %s%n",
                    e.orderId(), yuan(e.platformFen()),
                    e.platDay() < 0 ? "-" : String.valueOf(e.platDay()),
                    yuan(e.merchantFen()), String.valueOf(e.merchDay()), note);
        }

        System.out.println();
        System.out.println("【3. 差异三分类统计：不许有第四类】");
        long matched = types.stream().filter(t -> t == DiffType.MATCHED).count();
        long time = types.stream().filter(t -> t == DiffType.TIME).count();
        long amount = types.stream().filter(t -> t == DiffType.AMOUNT).count();
        long unilateral = types.stream().filter(t -> t == DiffType.UNILATERAL).count();
        System.out.printf("  一致 %d 笔、时间性 %d 笔、金额性 %d 笔、单边 %d 笔（共 %d 笔）%n",
                matched, time, amount, unilateral, entries.size());

        System.out.println();
        System.out.println("【4. 处理规则表：分类决定路径】");
        String[][] rules = {
                {"时间性", "差 <= " + AUTO_OFFSET_DAYS + " 天同额", "隔日自动核销，不进人工队列"},
                {"金额性", "同单不同额", "工单挂起该笔打款，先查口径（最常见：平台券被商家记成自己承担）"},
                {"单边", "一方有一方无", "挂账清单，T+2 未现联系商家（本例商家把未发货单也记了）"},
                {"一致", "金额日期全对", "直接核销"}};
        for (String[] r : rules) {
            System.out.printf("  %-4s %-14s %s%n", r[0], r[1], r[2]);
        }
        System.out.printf("  O5 差 %s 元：正是 86-01 里那张平台券（平台承担 6.00）的口径差——差异金额就是诊断线索%n",
                yuan(600L));

        System.out.println();
        System.out.println("【5. 核销率：财务健康度指标】");
        long autoCleared = matched + time;
        System.out.printf("  自动核销 %d / %d = %.1f%%（一致 + 时间性）；人工 %d 笔（金额性 + 单边）%n",
                autoCleared, entries.size(), autoCleared * 100.0 / entries.size(), amount + unilateral);
        System.out.println("  自动核销率 < 90% 先修口径与接口，而不是加人对——差异率是结果，口径才是原因。");
    }

    static DiffType classify(Entry e) {
        if (e.platformFen() == null || e.merchantFen() == null) {
            return DiffType.UNILATERAL;
        }
        if (!e.platformFen().equals(e.merchantFen())) {
            return DiffType.AMOUNT;
        }
        if (Math.abs(e.platDay() - e.merchDay()) > 0) {
            return DiffType.TIME;
        }
        return DiffType.MATCHED;
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给 O5 的商家侧改成 84.00 元并在下一周期改为 90.00 元，设计「差异更正」的记法，说明已核销的差异被推翻时怎么回滚。
 * 2. 把时间性自动核销窗口从 2 天改成 0 天，重算核销率，说明窗口太紧会把正常 T+1 差异全推进人工队列。
 * 3. 思考题：单边差异里商家坚持自己是对的（有发货凭证）——仲裁依据应该看哪份数据？平台单边缺笔通常是什么 bug 造成的？
 * ============================================================
 */
