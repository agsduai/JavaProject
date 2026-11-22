/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：90-07
 * 课名：多币种结算与汇差归属
 * ------------------------------------------------------------
 * 知识点：
 *   - **用户付 USD，商家收 CNY**：**平台站在中间承接汇率风险**——**锁定承诺的代价是「汇差损益归平台」**。
 *   - **商家按锁定汇率结算**：**下单时快照 0.1400**，**结算时不管市场汇率怎么走都按快照**——**商家的确定性是跨境平台的卖点**。
 *   - **汇差损益三场景**：**USD 贬值平台赚（结汇换更多 CNY 不需要）、USD 升值平台亏**——**损益进「汇兑损益」科目独立记账（86 章分账纪律）**。
 *   - **风险敞口要按日平掉**：**平台持有的未结算 USD 敞口每天用远期锁汇对冲**——**敞口越大，一次汇率黑天鹅的损失越大**。
 *   - **对账要双向**：**渠道美元流水 ↔ 平台 USD 账 ↔ 商家 CNY 结算单**，**换算链每一步有快照**——**三本账跨币种对平才叫结算完成**。
 *   - 易错点：按结算日汇率给商家结算（确定性承诺破产）；汇差混进佣金；敞口不对冲；跨币种对账只用单一汇率；点差与汇差混科目。
 * ============================================================
 */

package com.heima.ch90;

public class SettlementFx {
    static final int LOCK_RATE = 1400;             // 下单锁定 0.1400（万分之一）

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    // USD 美分 -> CNY 分：按「1 CNY = rate/10000 USD」换算
    static long toCnyFen(long usdCents, int rate) {
        return usdCents * 10000 / rate;
    }

    public static void main(String[] args) {
        long payUsd = 2799;                        // 用户支付 $27.99

        System.out.println("【1. 锁定承诺：商家按下单汇率结算】");
        long merchantByLock = toCnyFen(payUsd, LOCK_RATE);
        System.out.printf("  用户付 %s，锁定 0.1400 -> 商家结算 %s 元（无论结算日汇率怎么走）%n",
                usd(payUsd), yuan(merchantByLock));

        System.out.println();
        System.out.println("【2. 汇率波动的损益归属（结算日真实汇率）】");
        int[] settleRates = {1365, 1386, 1400, 1428, 1456};
        for (int rate : settleRates) {
            long platformReceive = toCnyFen(payUsd, rate);
            long fxPnl = platformReceive - merchantByLock;
            System.out.printf("  结算汇率 0.%d -> 平台结汇 %s 元，汇差损益 %s 元（%s）%n",
                    rate, yuan(platformReceive), yuan(Math.abs(fxPnl)),
                    fxPnl >= 0 ? "平台赚" : "平台亏");
        }
        System.out.println("  USD 贬值（汇率变小）平台赚、升值平台亏——锁定承诺把汇率风险从商家转移给平台。");

        System.out.println();
        System.out.println("【3. 敞口管理：未结算 USD 按日对冲】");
        long openUsd = 8_400_000L;                 // 未结算美元敞口 8.4 万美元
        double blackSwan = 0.05;                   // 黑天鹅：USD 单日贬值 5%
        long exposureLoss = Math.round(openUsd * 10000 / LOCK_RATE * blackSwan);
        System.out.printf("  敞口 %.0f 美元，USD 贬值 %.0f%% -> 潜在损失 %s 元 -> 用远期锁汇对冲掉 80%%%n",
                openUsd / 100.0, blackSwan * 100, yuan(exposureLoss));
        System.out.println("  敞口 = 已收款未结算的美元池——按日平掉 80%，留 20% 应付正常波动，黑天鹅才不致命。");

        System.out.println();
        System.out.println("【4. 科目纪律：汇差独立记账】");
        System.out.println("  汇兑损益是独立科目，不进佣金、不进补贴——混科目会让 86-10 的 take rate 全部失真；");
        System.out.println("  三方对账：渠道美元流水 ↔ 平台美元账 ↔ 商家人民币结算单，每一步换算都有快照。");
    }

    static String usd(long cents) {
        return String.format("$%.2f", cents / 100.0);
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增「商家可选浮动结算」（按结算日汇率，点差减半），设计选择界面并对比两种模式在波动月的商家实收。
 * 2. 把敞口对冲比例从 80% 改成 100%，重算黑天鹅损失，说明 100% 对冲的成本（远期点差）与收益的权衡。
 * 3. 思考题：锁定承诺让平台成为「汇率保险公司」——有没有办法用定价（点差动态化）把风险转回市场？
 * ============================================================
 */
