/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：86-09
 * 课名：资金安全三道闸
 * ------------------------------------------------------------
 * 知识点：
 *   - **打款之前有三道闸串联**：**赔付准备金（每笔计提 1% 攒池，赔付从池里出）、异常冻结（退款率/投诉触发，人工解冻）、提现限额（单笔 ≤ 余额 80% 且 ≤ 可提余额）**——**三道闸是串联电路，任何一道拦住都出不去**。
 *   - **准备金是商家的钱不是平台的**：**计提进池、赔付扣池、离场返还**——**科目记成平台收入，清算时会多出笔说不清的钱**。
 *   - **冻结必须可解释、可解冻**：**触发条件（退款率 > 30%、投诉立案）写进规则**，**解冻走人工复核留痕**——**冻结不可怕，说不清为什么冻结才可怕**。
 *   - **可提余额 = 总余额 − 冻结 − 准备金占用**：**三项扣减缺一项，限额闸就成了摆设**——**可提余额是三道闸联动的结果，不是一个字段**。
 *   - **闸的顺序不能换**：**先风控（86-07）、再余额、再限额**——**任何一道放行都不能替另一道背书**。
 *   - 易错点：准备金进了平台收入；冻结没有触发证据；限额只看一笔不看累计；解冻不留痕；三道闸并行执行导致顺序不确定。
 * ============================================================
 */

package com.heima.ch86;

public class SettlementGuard {
    static final double RESERVE_RATE = 0.01;       // 准备金计提比例 1%
    static final double WITHDRAW_CAP = 0.80;       // 单笔提现 ≤ 余额 80%
    static final double FREEZE_REFUND_RATE = 0.30; // 退款率 > 30% 触发冻结

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        System.out.println("【1. 三道闸总览：串联电路，任何一道拦住都出不去】");
        System.out.println("  闸 1 赔付准备金：每笔成交计提 1% 攒池，赔付从池扣，商家离场返还");
        System.out.println("  闸 2 异常冻结：退款率 > 30% 或投诉立案 -> 冻结余额，人工复核解冻");
        System.out.println("  闸 3 提现限额：单笔 <= 余额 80% 且 <= 可提余额");

        System.out.println();
        System.out.println("【2. 闸 1 赔付准备金：计提、赔付、池余额】");
        long weekSales = 3_000_000L;               // 本周成交 3.00 万元
        long accrual = Math.round(weekSales * RESERVE_RATE);
        long poolBefore = 1_500_000L;              // 历史池余额 1.50 万
        long poolAfterAccrual = poolBefore + accrual;
        System.out.printf("  本周成交 %s 元 -> 计提 %s 元，池 %s -> %s 元%n",
                yuan(weekSales), yuan(accrual), yuan(poolBefore), yuan(poolAfterAccrual));
        long compensate = 20_000L;                 // 一笔客诉赔付 200.00 元
        long poolAfterPay = poolAfterAccrual - compensate;
        System.out.printf("  客诉赔付 %s 元 -> 池 %s 元（准备金是商家的钱，赔付只是提前用它）%n",
                yuan(compensate), yuan(poolAfterPay));

        System.out.println();
        System.out.println("【3. 闸 2 异常冻结：触发要带证据，解冻要留痕】");
        double refundRate = 0.35;
        long totalBalance = 3_000_000L;            // 商家 B 总余额 3.00 万
        boolean freeze = refundRate > FREEZE_REFUND_RATE;
        long frozen = freeze ? 2_000_000L : 0;
        System.out.printf("  商家 B 退款率 %.0f%% > %.0f%% -> 冻结 %s 元（证据：近 7 天 142 单退 50 单）%n",
                refundRate * 100, FREEZE_REFUND_RATE * 100, yuan(frozen));
        System.out.println("  解冻：人工复核订单实情（非欺诈）-> 留痕解冻 -> 恢复可提；冻结不可怕，说不清才可怕");

        System.out.println();
        System.out.println("【4. 闸 3 提现限额：80% 限额 + 可提余额双校验】");
        long reserveHold = 30_000L;                // 准备金占用 300.00 元
        long withdrawable = totalBalance - frozen - reserveHold;
        long cap = Math.round(totalBalance * WITHDRAW_CAP);
        System.out.printf("  可提余额 = 总余额 %s - 冻结 %s - 准备金占用 %s = %s 元%n",
                yuan(totalBalance), yuan(frozen), yuan(reserveHold), yuan(withdrawable));
        System.out.printf("  80%% 限额 = %s 元%n", yuan(cap));
        long[] asks = {2_500_000L, 800_000L};
        for (long ask : asks) {
            boolean pass = ask <= cap && ask <= withdrawable;
            String why = "";
            if (ask > cap) {
                why = "超 80% 限额";
            }
            if (ask > withdrawable) {
                why = why.isEmpty() ? "超可提余额" : why + " 且超可提余额";
            }
            System.out.printf("  提现 %s 元 -> %s%n", yuan(ask),
                    pass ? "通过（<= 限额且 <= 可提）" : "拦截（" + why + "）");
        }

        System.out.println();
        System.out.println("【5. 三闸联动：一个结算周期的资金全貌】");
        System.out.printf("  总余额 %s = 可提 %s + 冻结 %s + 准备金占用 %s -> %s%n",
                yuan(totalBalance), yuan(withdrawable), yuan(frozen), yuan(reserveHold),
                totalBalance == withdrawable + frozen + reserveHold ? "守恒" : "不守恒");
        System.out.println("  顺序：86-07 风控打分 -> 余额校验 -> 80% 限额 -> 打款；三道闸串联，任何一道放行都不替另一道背书。");
        System.out.println("  闸拦下的每一笔都要有证据与出口：申诉、解冻、补提——拦得住也放得开，才是完整的风控。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把准备金比例改成 2%、封顶 500 元/周，重算池余额，说明封顶保护的是什么商家。
 * 2. 给冻结加「累计冻结超总余额 50% 自动升级风控组」，设计触发场景并验证。
 * 3. 思考题：80% 限额挡住了「大促后商家集中提现备货」的正常需求——限额能不能按商家信用分层？分层数据从哪来？
 * ============================================================
 */
