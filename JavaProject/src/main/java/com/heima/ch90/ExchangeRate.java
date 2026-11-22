/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：90-02
 * 课名：汇率机制与换算精度
 * ------------------------------------------------------------
 * 知识点：
 *   - **定价与结算是两档汇率**：**定价用中间价 0.1400**，**结算带点差 1%（0.1386）**——**点差是平台的换汇成本**，**不收点差就是平台替商家扛汇损**。
 *   - **汇率锁定 30 分钟**：**下单时刻锁价，支付超时按新汇率**——**锁定给用户确定性**，**超时不锁给平台控风险**，**两者缺一不可**。
 *   - **多币换算链有往返误差**：**CNY -> USD -> EUR -> CNY 走一圈差 0.31%**——**误差来自两次取整与两次点差**，**定价必须以本位币一次换算**。
 *   - **进位方向是策略**：**结算向商家友好（进位）**、**汇损向平台（舍入）**——**进位方向写死并公示**，**两边都想要就是没有方向**。
 *   - **汇率快照要留痕**：**订单记录「用的哪个快照、哪个方向」**，**对账时才能解释每一分钱**——**快照缺失的汇率纠纷无法仲裁**。
 *   - 易错点：换算链连环换算；点差收在定价端（用户变贵）；锁定无超时；快照不留痕；进位方向双向飘。
 * ============================================================
 */

package com.heima.ch90;

public class ExchangeRate {
    static final int MID_RATE = 1400;              // 中间价 0.1400（万分之一整数）
    static final int RATE_CNY_TO_USD = 1400;       // 与中间价同源（换算链用）
    static final int SPREAD_BPS = 100;             // 结算点差 100 基点 = 1%
    static final int LOCK_MINUTES = 30;

    static String usd(long cents) {
        return String.format("$%.2f", cents / 100.0);
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    // 结算汇率：中间价收 1% 点差（0.1400 -> 0.1386）
    static int settleRate() {
        return MID_RATE * (10000 - SPREAD_BPS) / 10000;
    }

    // USD 美分 -> CNY 分（按给定汇率）
    static long usdCentsToCnyFen(long usdCents, int rate) {
        return usdCents * 10000 / rate;
    }

    public static void main(String[] args) {
        long priceUsd = 2799;                      // $27.99（90-01 的档位价）

        System.out.println("【1. 两档汇率：定价用中间价，结算收点差】");
        System.out.printf("  中间价 0.1400；结算价 = 中间价 × (1 − 1%%) = 0.%d%n", settleRate());
        System.out.println("  点差 1% 是平台换汇成本：收在结算端商家承担，收在定价端用户承担——本例收结算端。");

        System.out.println();
        System.out.println("【2. USD 结算回 CNY：按结算汇率换算】");
        long cnyAtMid = usdCentsToCnyFen(priceUsd, MID_RATE);
        long cnyAtSettle = usdCentsToCnyFen(priceUsd, settleRate());
        System.out.printf("  %s 按中间价 0.1400 = %s；按结算价 0.%d = %s；点差收入 %s%n",
                usd(priceUsd), yuan(cnyAtMid), settleRate(), yuan(cnyAtSettle),
                yuan(cnyAtMid - cnyAtSettle));
        System.out.println("  商家拿结算价换算的钱，点差归平台——汇率成本有明确归属。");

        System.out.println();
        System.out.println("【3. 换算链的往返误差：CNY -> USD -> EUR -> CNY】");
        long start = 19900;
        int rateCnyEur = 910;                           // 1 CNY = 0.0910 EUR（同一套万分之一整数）
        long toUsd = start * RATE_CNY_TO_USD / 10000;   // -> 2786 美分
        long toEur = toUsd * rateCnyEur / RATE_CNY_TO_USD;   // -> 1810 欧分
        long back = toEur * 10000 / rateCnyEur;         // -> 回 CNY 分
        long diff = back - start;
        System.out.printf("  %s -> %s（USD）-> %d 欧分（EUR）-> 回到 %s 元，往返误差 %s%.2f 元（%.2f%%）%n",
                yuan(start), usd(toUsd), toEur, yuan(back),
                diff >= 0 ? "+" : "", Math.abs(diff) / 100.0, Math.abs(diff) * 100.0 / start);
        System.out.println("  误差来自两次取整——定价必须从本位币一次换出，绝不连环换算。");

        System.out.println();
        System.out.println("【4. 汇率锁定 30 分钟：下单锁价、超时重算】");
        int[] flows = {1400, 1386, 1428};              // 锁定时刻 / 结算时刻 / 超时重算时刻
        for (int i = 0; i < flows.length; i++) {
            String tag = i == 0 ? "下单锁定" : i == 1 ? "支付成功（30 分钟内）" : "超时重算（42 分钟后）";
            System.out.printf("  %-16s 汇率 0.%d -> %s%n", tag, flows[i],
                    usd(priceUsd * 10000 / flows[i]));
        }
        System.out.println("  锁定期内汇率波动与用户无关；超时重算保护平台——锁定与超时是一对，缺一不可。");

        System.out.println();
        System.out.println("【5. 快照留痕：对账能解释每一分钱】");
        System.out.println("  订单表记录：rate_snapshot=1400、direction=CNY_TO_USD、lock_expire=30min、settle_rate=1386；");
        System.out.println("  没有快照的汇率纠纷无法仲裁——留痕是对账的前提（86-06 同原则）。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把点差从 1% 改成 0.5%，重算商家结算额与平台点差收入，说明点差定价的市场约束（高了商家走人）。
 * 2. 把换算链改成 CNY -> EUR -> JPY -> CNY，用不同汇率集重算往返误差，验证误差与链长正相关。
 * 3. 思考题：锁定 30 分钟内汇率暴涨 5%，平台该按锁定价履约还是给用户重算选择？两种选择的资损与体验怎么权衡？
 * ============================================================
 */
