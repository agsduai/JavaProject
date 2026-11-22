/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：90-10
 * 课名：多币种报表与汇兑损益
 * ------------------------------------------------------------
 * 知识点：
 *   - **多币种报表先分账再折算**：**USD 收入、CNY 结出、汇兑损益三列分开**——**把所有币种折成一个数再算，汇兑损益就藏进业务数字里**。
 *   - **折算口径只有一种并写死**：**交易按下单快照折算**，**月末重估按期末汇率调差额**——**两种口径混用，报表永远对不平**。
 *   - **汇兑损益是「已实现」与「未实现」两层**：**已结算的汇差是已实现**，**持有中敞口的估值变化是未实现**——**两层分开披露**，**混在一起无法审计**。
 *   - **三方对账跨币种**：**渠道美元流水 ↔ 平台美元账 ↔ 海关申报人民币税基**，**每一层换算有快照**——**海关口径的税基用申报日汇率**。
 *   - **报表要有币种维度下钻**：**点开 USD 收入就是逐笔 USD 流水**——**多币种报表的每一格都要能回放到原始币种**。
 *   - 易错点：全币种折成 CNY 再汇总；已实现与未实现混列；申报税基与交易口径混用；对账无币种维度；月末重估漏敞口。
 * ============================================================
 */

package com.heima.ch90;

public class MultiCurrencyReport {
    static final int LOCK_RATE = 1400;
    static final int MONTH_END_RATE = 1350;        // 月末重估汇率（USD 贬值）

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        // 本月 USD 收入 1000 笔 × $27.99
        long usdRevenueCents = 1000 * 2799L;
        long bookedCny = usdRevenueCents * 10000 / LOCK_RATE;      // 按下单快照折算
        long revaluedCny = usdRevenueCents * 10000 / MONTH_END_RATE;   // 月末重估
        long realizedFx = 0;                       // 本月已结算部分汇差（90-07）
        long unrealizedFx = revaluedCny - bookedCny;

        System.out.println("【1. 分账报表：USD / CNY / 汇兑损益三列分开】");
        System.out.printf("  USD 收入：%s（1000 笔 × $27.99）%n", String.format("$%,.2f", usdRevenueCents / 100.0));
        System.out.printf("  折算 CNY（下单快照 0.1400）：%s 元%n", yuan(bookedCny));
        System.out.printf("  月末重估（0.1350）：%s 元 -> 未实现汇兑损益 %s 元%n",
                yuan(revaluedCny), yuan(unrealizedFx));
        System.out.printf("  已实现汇兑损益（90-07 已结算部分）：%s 元%n", yuan(realizedFx));
        System.out.println("  三列分开展示：业务数字（GMV）与财务数字（汇兑损益）永不混算。");

        System.out.println();
        System.out.println("【2. 折算口径写死：下单快照折算 + 月末重估差额】");
        System.out.println("  交易发生 -> 按下单快照折算入账；月末 -> 按期末汇率重估敞口差额进「未实现汇兑损益」；");
        System.out.println("  结算完成 -> 差额从「未实现」转「已实现」——口径漂移一个版本，全年报表对不平。");

        System.out.println();
        System.out.println("【3. 三方对账：渠道 / 海关 / 商家】");
        long customsTaxBase = bookedCny;           // 海关申报税基按申报日快照
        long merchantSettle = bookedCny * (10000 - 100) / 10000;   // 商家按结算价（点差 1%）
        System.out.printf("  渠道美元流水 %s == 平台美元账 %s -> %s%n",
                String.format("$%,.2f", usdRevenueCents / 100.0),
                String.format("$%,.2f", usdRevenueCents / 100.0), "一致");
        System.out.printf("  海关税基（申报日快照）%s 元 == 订单折算 %s 元 -> %s%n",
                yuan(customsTaxBase), yuan(bookedCny), "一致");
        System.out.printf("  商家结算 %s 元 = 平台折算 %s − 点差 %s -> %s%n",
                yuan(merchantSettle), yuan(bookedCny), yuan(bookedCny - merchantSettle), "一致");
        System.out.println("  三方对账各自口径不同（渠道 USD / 海关申报日 CNY / 商家结算价 CNY）——");
        System.out.println("  口径不同没关系，关键是每一层的换算快照都留痕（90-02 第 5 节）。");

        System.out.println();
        System.out.println("【4. 币种维度下钻】");
        System.out.println("  点开 USD 收入 1 万笔 -> 逐笔流水（订单号、快照汇率、结算状态）；");
        System.out.println("  点开汇兑损益 -> 已实现（逐笔结算差额）+ 未实现（敞口重估）——");
        System.out.println("  每一格都能回放原始币种，多币种报表才可信。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增 EUR 收入列（90-02 换算链），重算三列分账报表，验证 EUR 敞口的月末重估。
 * 2. 给月末重估加「只重估未结算敞口」，对比全量重估的差异，说明已结算部分为什么不参与重估。
 * 3. 思考题：汇兑损益转正（USD 升值）时报表变好看——财务说这是「赚的」，业务说这是「锁定价差」——口径怎么定？
 * ============================================================
 */
