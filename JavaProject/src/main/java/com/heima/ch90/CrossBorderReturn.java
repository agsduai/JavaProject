/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：90-08
 * 课名：跨境退货与汇差损失
 * ------------------------------------------------------------
 * 知识点：
 *   - **跨境退货的税是沉没成本**：**已完税商品退运要海关核销**，**税款在核销后可退但流程长**——**税不是不退，是「退得慢」**。
 *   - **退款币种是用户原币**：**用户付 USD 就退 USD**——**按 CNY 退款再让用户换汇是体验灾难**。
 *   - **退款汇差归属要定死**：**下单到退款之间汇率波动产生的差额**，**默认平台承担**——**让用户承担汇差，差评率立涨**。
 *   - **退货去向三选一**：**海外仓二次销售（最优）、本地销毁（快但亏）、寄回国内（成本最高）**——**按商品价值与残值率决策**。
 *   - **退运与退款是两条线**：**货物线（退运核销）与资金线（原币退款）并行**，**互不阻塞**——**等退运完成再退款，用户等两周**。
 *   - 易错点：退款按 CNY 算再换 USD；汇差让用户承担；税款当沉没成本不申请核销退税；退货去向一刀切寄回国内；两条线串行阻塞。
 * ============================================================
 */

package com.heima.ch90;

public class CrossBorderReturn {
    static final int LOCK_RATE = 1400;             // 下单锁定 0.1400

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    static String usd(long cents) {
        return String.format("$%.2f", cents / 100.0);
    }

    static long toCnyFen(long usdCents, int rate) {
        return usdCents * 10000 / rate;
    }

    public static void main(String[] args) {
        long payUsd = 2799;                        // 用户支付 $27.99
        long receivedCny = toCnyFen(payUsd, LOCK_RATE);   // 平台按锁定汇率收到 19992 分

        System.out.println("【1. 退款币种：用户付什么退什么】");
        System.out.printf("  用户支付 %s -> 退款 %s（原币原路），不按 CNY 折算再换回%n",
                usd(payUsd), usd(payUsd));
        System.out.println("  按 CNY 退款再换 USD：两道汇率两道手续费，用户体验与成本双输。");

        System.out.println();
        System.out.println("【2. 退款汇差归属：平台承担（结算日三种汇率）】");
        int[] rates = {1350, 1400, 1450};
        for (int rate : rates) {
            long refundOut = toCnyFen(payUsd, rate);
            long pnl = receivedCny - refundOut;
            System.out.printf("  退款日汇率 0.%d -> 平台退款支出 %s 元，汇差损益 %s 元（%s）%n",
                    rate, yuan(refundOut), yuan(Math.abs(pnl)),
                    pnl >= 0 ? "平台赚" : "平台亏");
        }
        System.out.println("  收到 199.92、退款支出随汇率浮动：差额进「汇兑损益」科目，默认平台承担——");
        System.out.println("  让用户承担汇差的平台，差评率立涨：跨境退款体验是信任的最后一公里。");

        System.out.println();
        System.out.println("【3. 税款：核销后可退，但流程慢】");
        long taxFen = 9100;                        // 已缴综合税 91 元
        System.out.println("  退运核销后可申请退税（周期 30~90 天）——税不是不退，是退得慢：");
        System.out.printf("  已缴税 %s 元，核销退税 91.00 元（60 天到账），与用户退款（T+3）并行不阻塞%n",
                yuan(taxFen));
        System.out.println("  货物线（退运核销）与资金线（原币退款）并行：等核销完再退款，用户等两周。");

        System.out.println();
        System.out.println("【4. 退货去向三选一：按价值与残值决策】");
        long resaleValue = 1500;                   // 海外仓二次销售残值 $15
        long destroyCost = 300;                    // 本地销毁成本 $3
        long shipBackCost = 1200;                  // 寄回国内运费 $12
        System.out.printf("  海外仓转售 +%s | 本地销毁 -%s | 寄回国内 -%s -> 商品价值低于寄回成本时销毁更优%n",
                usd(resaleValue), usd(destroyCost), usd(shipBackCost));
        System.out.println("  低价值商品本地销毁 + 高价值商品海外仓转售：决策函数 = 残值 − 处置成本，逐单调参。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 设计退货去向决策函数（商品价值、残值率、三选一成本），验证 3 类商品的决策结果。
 * 2. 给退税核销加「批量申报」逻辑（30 天攒一批），对比逐单申报与批量申报的人力成本。
 * 3. 思考题：汇差默认平台承担——如果 USD 单月波动 10%，平台是涨价、加收汇差保险费，还是改用浮动退款？三种方案的客诉预测。
 * ============================================================
 */
