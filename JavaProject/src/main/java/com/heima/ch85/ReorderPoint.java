/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：85-05
 * 课名：补货点与补货量
 * ------------------------------------------------------------
 * 知识点：
 *   - **补货点 ROP = 日均需求 × 补货周期 + 安全库存**：**库存（含在途）跌破 ROP 就必须下单**——**前半段撑过周期，后半段抗波动**，**少了任何一段都会断货**。
 *   - **触发判断必须含在途**：**现有 300 + 在途 100 = 400 已经下单还没到**，**不看在途会重复下单**，**只看现有会漏下单**——**在途就是已经发出去的补货**。
 *   - **补货量 = 目标水位 − 现有 − 在途**：**目标水位 = ROP + 日均 × 采购间隔**，**正好覆盖「一个周期 + 一个间隔」**，**订多了压资金，订少了天天触发**。
 *   - **EOQ 是「订货成本 vs 持有成本」的平衡点**：**EOQ = √(2DS/H)**，**单越少次越少固定成本越省、但库存越压越多**——**EOQ 给的是参考批量，不是强制值**。
 *   - **EOQ 与水位量要一起看**：**水位量 312 远小于 EOQ 1208**，**按 EOQ 订省固定成本但压资金，按水位订贴需求但下单频繁**——**折中方案是 MOQ 与整数托之间的现实约束**。
 *   - 易错点：ROP 忘加安全库存；在途算两次（既当库存又当补货量扣减）；EOQ 用「年销量」却配「月持有成本」单位不一致；边界差 1 件也触发导致补货风暴。
 * ============================================================
 */

package com.heima.ch85;

import java.util.List;

public class ReorderPoint {
    record Sku(String id, String name, double daily, double ss, int leadDays,
               long onHand, long onOrder, long moq, double orderCost, double holdCost) {
        double rop() {
            return daily * leadDays + ss;
        }

        double target(double intervalDays) {
            return rop() + daily * intervalDays;
        }

        double eoq() {
            double annualDemand = daily * 365;
            return Math.sqrt(2 * annualDemand * orderCost / holdCost);
        }
    }

    static final int INTERVAL = 7;        // 采购间隔（天）：两次下单之间

    public static void main(String[] args) {
        List<Sku> skus = List.of(
                new Sku("A", "冷鲜牛乳", 40, 22, 4, 150, 0, 300, 150, 3),
                new Sku("B", "保温杯", 12, 8, 6, 95, 20, 200, 150, 2),
                new Sku("C", "洗衣液", 120, 45, 3, 300, 100, 500, 150, 3));

        System.out.println("【1. 参数与公式：ROP = 日均 × 补货周期 + 安全库存】");
        System.out.printf("  %-4s %-8s %8s %8s %8s %8s %8s%n",
                "SKU", "名称", "日均", "安全库存", "周期L", "现有", "在途");
        for (Sku s : skus) {
            System.out.printf("  %-4s %-8s %8.0f %8.0f %8d %8d %8d%n",
                    s.id(), s.name(), s.daily(), s.ss(), s.leadDays(), s.onHand(), s.onOrder());
        }

        System.out.println();
        System.out.println("【2. 逐 SKU 算补货点】");
        for (Sku s : skus) {
            System.out.printf("  %-4s ROP = %.0f × %d + %.0f = %.0f 件%n",
                    s.id(), s.daily(), s.leadDays(), s.ss(), s.rop());
        }

        System.out.println();
        System.out.println("【3. 触发判断：现有 + 在途 vs ROP（在途是已下单未到）】");
        for (Sku s : skus) {
            long position = s.onHand() + s.onOrder();
            boolean hit = position < s.rop();
            System.out.printf("  %-4s %d + %d = %d 件 %s ROP %.0f -> %s%n",
                    s.id(), s.onHand(), s.onOrder(), position,
                    position < s.rop() ? "<" : ">=", s.rop(),
                    hit ? "触发补货" : "不触发（在途顶住了）");
        }
        System.out.println("  SKU-C 只差 5 件：400 < 405 触发——边界触发是正常的，差 1 件也是缺 1 件；");
        System.out.println("  真正要防的是「触发后立刻又触发」的补货风暴，靠的是目标水位一次订够一个间隔。");

        System.out.println();
        System.out.println("【4. 补货量 = 目标水位 - 现有 - 在途（目标水位 = ROP + 日均 × 采购间隔）】");
        for (Sku s : skus) {
            double rop = s.rop();
            double target = s.target(INTERVAL);
            long position = s.onHand() + s.onOrder();
            long qty = position < rop ? (long) Math.ceil(target - position) : 0;
            if (qty > 0) {
                System.out.printf("  %-4s 目标水位 = %.0f + %.0f × %d = %.0f；订货 = %.0f - %d = %d 件（MOQ %d，%s）%n",
                        s.id(), rop, s.daily(), INTERVAL, target, target, position, qty, s.moq(),
                        qty >= s.moq() ? "满足" : "不足，需并单或调整");
            } else {
                System.out.printf("  %-4s 未触发，本期不下单%n", s.id());
            }
        }

        System.out.println();
        System.out.println("【5. EOQ 参考批量：订货成本与持有成本的平衡点】");
        for (Sku s : skus) {
            System.out.printf("  %-4s 年需求 %.0f 件，单次订货成本 %.0f 元，持有 %.1f 元/件/年 -> EOQ = √(2DS/H) = %.0f 件%n",
                    s.id(), s.daily() * 365, s.orderCost(), s.holdCost(), s.eoq());
        }
        System.out.println("  SKU-A 水位量 312 vs EOQ 1208：按 EOQ 订，一年下单 12 次省固定成本，但平均库存多压约 450 件；");
        System.out.println("  按水位订贴需求、资金压力小，代价是下单频繁。EOQ 是参考，MOQ、整托、供应商折扣才是现实约束。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 SKU-C 的在途从 100 改成 110，验证 410 >= 405 不触发，说明「在途顶住」省下的这张采购单值多少催单成本。
 * 2. 给 SKU-A 的供应商加「满 1000 件单价降 5%」，重算 312 与 1208 两种订法的总价，说明什么时候值得为折扣多压库存。
 * 3. 思考题：边界触发（差 5 件）如果每小时扫一次就会天天下单——批量窗口、最小订货间隔、触发阈值三种防风暴手段各有什么代价？
 * ============================================================
 */
