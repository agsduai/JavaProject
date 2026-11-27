/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 83-01
 * 课名：优惠叠加与互斥求最优
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】给定满减券与立减券，按“同类型互斥、不同类型可叠加”的规则求出最优优惠组合：比较单张最优与叠加后的实付，输出明细与最终金额，并保证优惠不超过订单金额。
 *   - 【考核点】优惠规则建模、互斥与叠加、最优组合、上限保护
 *   - 【易错点】把所有券简单相加（忽略互斥）；优惠超过订单金额；只算折扣率不算实付
 *   - 【提示】先按类型分组取该类型最大优惠，再把各类型相加，最后用 min(总额, 订单金额) 做保护
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;

public class PromotionStackingSolver {
    record EntCoupon(String name, String type, long thresholdFen, long discountFen) {
    }

    static long discountOf(long amountFen, EntCoupon coupon) {
        return amountFen >= coupon.thresholdFen() ? coupon.discountFen() : 0;
    }

    public static void main(String[] args) {
        long amountFen = 20_000;
        List<EntCoupon> coupons = List.of(
                new EntCoupon("满100减20", "满减", 10_000, 2_000),
                new EntCoupon("满200减50", "满减", 20_000, 5_000),
                new EntCoupon("立减10", "立减", 0, 1_000));

        String bestSingleName = "不用券";
        long bestSingle = 0;
        for (EntCoupon coupon : coupons) {
            long discount = discountOf(amountFen, coupon);
            if (discount > bestSingle) {
                bestSingle = discount;
                bestSingleName = coupon.name();
            }
        }
        System.out.println("单张最优：" + bestSingleName + "，优惠 " + bestSingle + " 分");

        List<String> bestByType = new ArrayList<>();
        List<Long> discountByType = new ArrayList<>();
        for (String type : List.of("满减", "立减")) {
            EntCoupon best = null;
            long bestValue = 0;
            for (EntCoupon coupon : coupons) {
                if (!type.equals(coupon.type())) {
                    continue;
                }
                long value = discountOf(amountFen, coupon);
                if (value > bestValue) {
                    bestValue = value;
                    best = coupon;
                }
            }
            if (best != null && bestValue > 0) {
                bestByType.add(best.name());
                discountByType.add(bestValue);
            }
        }

        long stacked = 0;
        for (long value : discountByType) {
            stacked += value;
        }
        stacked = Math.min(stacked, amountFen);
        System.out.println("叠加（同类型取最优）：" + bestByType + "，优惠 " + stacked + " 分");
        System.out.println("实付：" + (amountFen - stacked) + " 分（原价 " + amountFen + " 分）");
        System.out.println("保护：优惠总额不超过订单金额，避免负数实付与财务对不平");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 增加“折扣券按百分比”的类型（如 9 折、8.5 折），与满减券叠加时按“先折扣后满减”的顺序计算，说明顺序为什么会影响结果。
 * 2. 实现“券过期与门槛校验”：过期券不参与、未达门槛不参与，并输出每张券的可用/不可用原因。
 * 3. 挑战：实现“最优组合搜索”：券数量不超过 10 张时枚举所有组合（考虑互斥），与贪心结果对比，说明贪心在什么情况下不是最优。
 * ============================================================
 */
