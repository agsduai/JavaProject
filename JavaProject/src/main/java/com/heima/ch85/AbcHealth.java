/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：85-03
 * 课名：ABC 分类与库存健康
 * ------------------------------------------------------------
 * 知识点：
 *   - **ABC 分类是帕累托在库存上的应用**：**按年出货金额降序累计，累计 ≤80% 归 A、80%~95% 归 B、其余归 C**——**少数 SKU 贡献大部分金额，管理力度必须分层**。
 *   - **A 类管精度、C 类管清理**：**A 类少而贵，要逐 SKU 盯预测与安全库存**；**C 类多而杂，重点不是管好而是清掉**——**长尾滞销几乎都堆在 C 类**。
 *   - **周转天数 = 平均库存 ÷ 日均出货**：**它把「库存多」翻译成「几天能卖完」**，**是跨品类可比的健康口径**，**绝对件数不可比**。
 *   - **滞销分档要带时间轴**：**<30 天健康、30~90 天缓慢、超过 90 天滞销、超过 180 天呆滞**，**分档决定动作**：**缓慢盯、滞销促、呆滞清**。
 *   - **健康分是一个可汇报的综合口径**：**滞销占比 + A 类超龄扣分合成一个分数**，**周会只看一个数**——**分数掉了一定能定位到是长尾还是大件**。
 *   - 易错点：按 SKU 数量而不是金额分类；周转天数用「期末库存」而不是「平均库存」；分档阈值写死不按品类调整；健康分只算占比不算 A 类超龄；分类一季不变不重算。
 * ============================================================
 */

package com.heima.ch85;

import java.util.ArrayList;
import java.util.List;

public class AbcHealth {
    record Sku(String id, String name, double amountWan, double avgStock, double dailySold) {
        double turnDays() {
            return dailySold <= 0 ? Double.POSITIVE_INFINITY : avgStock / dailySold;
        }
    }

    static String tierOf(double cumShare) {
        if (cumShare <= 0.80) {
            return "A";
        }
        if (cumShare <= 0.95) {
            return "B";
        }
        return "C";
    }

    static String healthBand(double turnDays) {
        if (turnDays < 30) {
            return "健康";
        }
        if (turnDays < 90) {
            return "缓慢";
        }
        if (turnDays <= 180) {
            return "滞销";
        }
        return "呆滞";
    }

    public static void main(String[] args) {
        // 数据已按年出货金额降序排列（ABC 分类的前提）
        List<Sku> skus = List.of(
                new Sku("S01", "冷鲜牛乳", 520, 650, 26),
                new Sku("S02", "常温酸奶", 380, 480, 12),
                new Sku("S03", "洗衣液", 290, 350, 10),
                new Sku("S04", "实木书桌", 210, 500, 8),
                new Sku("S05", "保温杯", 160, 400, 6),
                new Sku("S06", "衬衫", 120, 600, 9),
                new Sku("S07", "牛仔裤", 90, 300, 3),
                new Sku("S08", "手机壳", 70, 260, 2),
                new Sku("S09", "抱枕", 50, 180, 1.5),
                new Sku("S10", "羽绒被", 35, 220, 0.8),
                new Sku("S11", "纪念摆件", 25, 150, 0.5),
                new Sku("S12", "挂历", 10, 90, 1));

        double total = 0;
        for (Sku s : skus) {
            total += s.amountWan();
        }
        System.out.println("【1. 12 个 SKU 的年出货金额（合计 " + String.format("%.0f", total) + " 万元）】");
        System.out.printf("  %-5s %-8s %10s %6s %8s%n", "SKU", "名称", "金额(万)", "占比", "累计占比");
        double cum = 0;
        List<String> tiers = new ArrayList<>();
        for (Sku s : skus) {
            cum += s.amountWan();
            String tier = tierOf(cum / total);
            tiers.add(tier);
            System.out.printf("  %-5s %-8s %10.0f %5.1f%% %8.1f%%  ->  %s 类%n",
                    s.id(), s.name(), s.amountWan(), s.amountWan() * 100 / total,
                    cum * 100 / total, tier);
        }

        System.out.println();
        System.out.println("【2. ABC 汇总：少数 SKU 贡献大部分金额】");
        for (String t : List.of("A", "B", "C")) {
            int count = 0;
            double amount = 0;
            for (int i = 0; i < skus.size(); i++) {
                if (tiers.get(i).equals(t)) {
                    count++;
                    amount += skus.get(i).amountWan();
                }
            }
            String rule = t.equals("A") ? "累计 <=80%：逐 SKU 盯预测与安全库存"
                    : t.equals("B") ? "累计 <=95%：定期盘点，按月补货"
                    : "其余：重点不是管好而是清掉";
            System.out.printf("  %s 类：%2d 个 SKU（%4.1f%%），金额 %6.0f 万（%5.1f%%）  %s%n",
                    t, count, count * 100.0 / skus.size(), amount, amount * 100 / total, rule);
        }
        System.out.println("  41.7% 的 SKU 贡献 79.6% 的金额——管理力度跟着这个分布走，不搞一刀切。");

        System.out.println();
        System.out.println("【3. 周转天数 = 平均库存 / 日均出货，跨品类可比】");
        System.out.printf("  %-5s %-8s %10s %10s %10s %8s%n", "SKU", "名称", "平均库存", "日均出货", "周转天数", "分档");
        int bandSlow = 0;
        int bandDead = 0;
        int aOverSixty = 0;
        for (int i = 0; i < skus.size(); i++) {
            Sku s = skus.get(i);
            double days = s.turnDays();
            String band = healthBand(days);
            boolean slowish = band.equals("滞销") || band.equals("呆滞");
            if (slowish) {
                bandDead++;
            } else if (band.equals("缓慢")) {
                bandSlow++;
            }
            if (tiers.get(i).equals("A") && days > 60) {
                aOverSixty++;
            }
            System.out.printf("  %-5s %-8s %10.0f %10.1f %10.1f   %s%s%n",
                    s.id(), s.name(), s.avgStock(), s.dailySold(), days, band,
                    tiers.get(i).equals("A") && days > 60 ? "（A 类超龄）" : "");
        }

        System.out.println();
        System.out.println("【4. 滞销分档统计：长尾是重灾区】");
        System.out.printf("  健康 1 个、缓慢 %d 个、滞销+呆滞 %d 个（占 %.1f%%）%n",
                bandSlow, bandDead, bandDead * 100.0 / skus.size());
        System.out.println("  滞销+呆滞全部堆在 B/C 类长尾：S07~S12 六个全中——清库存先清长尾，别动 A 类的货。");

        System.out.println();
        System.out.println("【5. 库存健康分：一个数进周会】");
        double deadShare = bandDead * 100.0 / skus.size();
        int score = (int) Math.round(100 - deadShare * 0.6 - aOverSixty * 5);
        System.out.printf("  健康分 = 100 - 滞销呆滞占比 %.1f%% × 0.6 - A 类超龄 %d 个 × 5 = %d 分%n",
                deadShare, aOverSixty, score);
        System.out.printf("  %d 分中等偏下：扣分大头是长尾（-%.0f 分），A 类书桌 62.5 天与保温杯 66.7 天再扣 %d 分——%n",
                score, deadShare * 0.6, aOverSixty * 5);
        System.out.println("  动作排序：先清 C 类长尾（降价/调拨/清仓），再压 A 类书桌与保温杯的库存水位。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 S12 挂历的日均出货改成 0.3，重算周转天数与分档，说明它会不会掉进呆滞、健康分变多少。
 * 2. 给健康分加一项「A 类缺货 SKU 数 × 8 分」的扣分，说明为什么缺货比滞销扣得更重。
 * 3. 思考题：生鲜品类周转 5 天是健康、家具 60 天才算正常——分档阈值按品类调整时，用什么数据定阈值？
 * ============================================================
 */
