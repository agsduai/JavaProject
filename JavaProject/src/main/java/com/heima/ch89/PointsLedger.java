/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：89-04
 * 课名：积分体系：三本账与过期清算
 * ------------------------------------------------------------
 * 知识点：
 *   - **积分是「可以花的钱」**：**获取、消耗、过期三本账**，**守恒式只有一条：获得 = 可用 + 已消耗 + 已过期**——**与 86-01 的资金守恒同一思想**。
 *   - **过期按批次 FIFO 清算**：**积分按获得时间分批，12 个月滚动过期**，**先获得的先过期**——**不按批次清算的过期，账永远对不平**。
 *   - **获取有倍率**：**金卡 1.2 倍、铂金 1.5 倍（与 89-01 等级联动）**，**倍率进配置**——**倍率是会员权益的一部分，也是积分通胀的源头**。
 *   - **消耗有上限**：**单笔订单积分抵扣不超过应付的 50%**——**不设上限的积分抵扣 = 免费购物漏洞**（与 83 章券上限同理）。
 *   - **过期前要提醒**：**批次过期前 30 天推送**——**积分过期是用户感知最强的「损失」，提醒能同时降客诉与升消费**。
 *   - 易错点：过期不分批次（一刀切清零客诉爆炸）；消耗不设上限；倍率乱发通胀；三本账不守恒；退款扣积分与过期清算打架。
 * ============================================================
 */

package com.heima.ch89;

import java.util.ArrayList;
import java.util.List;

public class PointsLedger {
    static final double EARN_RATE_GOLD = 1.2;      // 金卡积分倍率
    static final int EXPIRE_MONTHS = 12;
    static final long REDEEM_CAP_RATE = 50;        // 积分抵扣上限：应付的 50%

    // 一批积分：获得月份、面值、剩余
    record Batch(String month, long granted, long remaining) {
    }

    public static void main(String[] args) {
        List<Batch> batches = new ArrayList<>();
        // 消费 1000 元 × 金卡 1.2 倍 = 1200 分；800 元 × 1.2 = 960 分
        long jan = Math.round(100000 / 100.0 * EARN_RATE_GOLD);
        long jun = Math.round(80000 / 100.0 * EARN_RATE_GOLD);
        batches.add(new Batch("1 月", jan, jan));
        batches.add(new Batch("6 月", jun, jun));

        System.out.println("【1. 积分获取：消费 × 等级倍率】");
        for (Batch b : batches) {
            System.out.printf("  %s：消费对应积分 +%d 分（金卡 %.1f 倍）%n", b.month(), b.granted(), EARN_RATE_GOLD);
        }
        long granted = jan + jun;

        System.out.println();
        System.out.println("【2. 消耗：FIFO 扣减最早批次，单笔抵扣上限 50%】");
        long redeem = 500;                          // 5 元抵扣
        long payable = 20000;                       // 订单应付 200 元
        long cap = payable * REDEEM_CAP_RATE / 100;
        long actualRedeem = Math.min(redeem, cap);
        System.out.printf("  本笔申请抵扣 %d 分（应付 %s 元，上限 50%% = %d 分）-> 实际抵扣 %d 分%n",
                redeem, yuan(payable), cap, actualRedeem);
        // FIFO 扣 1 月批次
        Batch janBatch = batches.get(0);
        batches.set(0, new Batch(janBatch.month(), janBatch.granted(), janBatch.remaining() - actualRedeem));
        // 上限约束的独立演示：10 元订单申请抵 800 分 -> 上限只有 500 分
        long smallPayable = 1000;
        long smallApply = 800;
        long smallActual = Math.min(smallApply, smallPayable * REDEEM_CAP_RATE / 100);
        System.out.printf("  上限生效演示：10.00 元订单申请抵 800 分 -> 上限 50%% = %d 分 -> 只抵 %d 分（防积分白嫖）%n",
                smallPayable * REDEEM_CAP_RATE / 100, smallActual);

        System.out.println();
        System.out.println("【3. 过期清算：1 月批次满 12 个月，剩余部分过期】");
        Batch expiredBatch = batches.get(0);
        batches.set(0, new Batch(expiredBatch.month(), expiredBatch.granted(), 0));
        long expired = expiredBatch.remaining();
        System.out.printf("  1 月批次剩余 %d 分过期作废（FIFO：先获得的先过期）；6 月批次不动%n", expired);

        System.out.println();
        System.out.println("【4. 三本账守恒：获得 = 可用 + 已消耗 + 已过期】");
        long available = 0;
        for (Batch b : batches) {
            available += b.remaining();
        }
        System.out.printf("  获得 %d = 可用 %d + 已消耗 %d + 已过期 %d -> %s%n",
                granted, available, actualRedeem, expired,
                granted == available + actualRedeem + expired ? "守恒" : "不守恒");

        System.out.println();
        System.out.println("【5. 过期提醒与退款扣回】");
        System.out.println("  1 月批次过期前 30 天推送「700 分即将过期」——提醒同时降低客诉与提升消费；");
        System.out.println("  退款扣积分：按退款比例扣回积分，扣不动时（已消耗）转欠款户——退款与过期清算不打架才叫闭环。");
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增 3 月批次 +500 分，重演消耗与过期清算，验证三本账在多批次下仍守恒。
 * 2. 把抵扣上限从 50% 提到 100%，设计一个「积分白嫖」场景说明上限为什么必须存在。
 * 3. 思考题：退款发生在积分过期之后——扣回的积分从哪里出？欠款户与直接清零各自的客诉风险是什么？
 * ============================================================
 */
