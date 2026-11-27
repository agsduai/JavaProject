/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 85-01
 * 课名：安全库存与补货点计算
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】按日均销量、提前期、需求波动与服务水平计算安全库存与补货点，再结合在库与在途算出建议补货量，输出每一步公式与结果。
 *   - 【考核点】安全库存公式、补货点、在途扣减、服务水平 Z 值
 *   - 【易错点】安全库存漏乘 √提前期；补货量不扣在途；服务水平与 Z 值对应错
 *   - 【提示】安全库存 = Z × σ × √LT；补货点 = 日均销量 × LT + 安全库存；补货量 = 目标库存 - 在库 - 在途
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

public class ReplenishmentPoint {
    public static void main(String[] args) {
        double dailySales = 120;
        double leadTimeDays = 7;
        double demandSigma = 30;
        double serviceLevelZ = 1.65;
        double targetDays = 30;

        double safetyStock = serviceLevelZ * demandSigma * Math.sqrt(leadTimeDays);
        double reorderPoint = dailySales * leadTimeDays + safetyStock;
        System.out.printf("安全库存：%.0f 件（Z=%.2f，σ=%.0f，√LT=%.2f）%n",
                safetyStock, serviceLevelZ, demandSigma, Math.sqrt(leadTimeDays));
        System.out.printf("补货点：%.0f 件（日均 %.0f × 提前期 %.0f + 安全库存 %.0f）%n",
                reorderPoint, dailySales, leadTimeDays, safetyStock);

        double onHand = 600;
        double onOrder = 200;
        double targetStock = dailySales * targetDays;
        double orderQty = Math.max(0, targetStock - onHand - onOrder);
        System.out.printf("在库 %.0f，在途 %.0f，目标库存 %.0f（%.0f 天）%n",
                onHand, onOrder, targetStock, targetDays);
        System.out.printf("建议补货量：%.0f 件%n", orderQty);
        System.out.println("结论：补货点到了才下单，补货量补到目标库存；在途必须扣掉，否则重复下单");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把服务水平从 95% 提到 99%（Z=2.33），重算安全库存与补货点，说明服务水平与库存成本的取舍。
 * 2. 增加“促销系数”：大促期间日均销量 ×1.8、σ ×1.5，重算补货点，说明为什么大促前要提前备货。
 * 3. 挑战：实现“多仓补货”：总仓到分仓的调拨与分仓自身补货，说明“两本库存账”如何对账。
 * ============================================================
 */
