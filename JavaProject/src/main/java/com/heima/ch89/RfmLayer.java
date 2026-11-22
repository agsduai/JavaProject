/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：89-05
 * 课名：RFM 分层与用户分箱
 * ------------------------------------------------------------
 * 知识点：
 *   - **RFM 用三个维度给用户画像**：**R 最近一次购买距今天数（越小越好）、F 购买频率（越大越好）、M 消费金额（越大越好）**——**三个数字回答「谁是核心用户、谁在流失」**。
 *   - **分箱打分 1~3 而不是连续值**：**R <=7 天 3 分、8~30 天 2 分、>30 天 1 分**，**F/M 同理**——**分箱让运营策略可枚举**，**连续值没法配策略**。
 *   - **8 宫格映射要有优先级规则**：**333 重要价值 > 133 重要挽留 > 111 流失预警**——**按「价值 × 风险」排序的 if 链**，**先判价值再判风险**。
 *   - **分箱阈值按业务定且定期校准**：**7/30 天对快消合适、对家电是灾难**——**阈值是运营口径，进配置**（与 87-05 标签阈值同理）。
 *   - **分层直接绑定动作**：**重要挽留 -> 挽留券（89-07）**、**流失预警 -> 触达（89-08）**、**重要价值 -> 专属权益（89-03）**——**没有动作的分层是一张废表**。
 *   - 易错点：阈值全品类一刀切；连续值直接当分层；8 宫格映射规则互相覆盖无优先级；分层不绑动作；R 用注册时间而非购买时间。
 * ============================================================
 */

package com.heima.ch89;

public class RfmLayer {
    record Customer(String id, int daysSinceBuy, int monthOrders, long monthAmountFen) {
    }

    record Layer(String id, int r, int f, int m, String label, String action) {
    }

    static int scoreR(int days) {
        return days <= 7 ? 3 : days <= 30 ? 2 : 1;
    }

    static int scoreF(int orders) {
        return orders >= 6 ? 3 : orders >= 3 ? 2 : 1;
    }

    static int scoreM(long amountFen) {
        long yuan = amountFen / 100;
        return yuan >= 1000 ? 3 : yuan >= 300 ? 2 : 1;
    }

    // 8 宫格映射：按「价值优先、风险次之」的规则链
    static String labelOf(int r, int f, int m) {
        if (r == 3 && f == 3 && m == 3) {
            return "重要价值客户";
        }
        if (r == 1 && f == 3 && m == 3) {
            return "重要挽留客户";
        }
        if (r == 1 && f == 1 && m == 1) {
            return "流失预警客户";
        }
        if (r == 3 && f == 1 && m == 1) {
            return "潜力新客户";
        }
        if (f == 3) {
            return "重要保持客户";
        }
        if (m == 3) {
            return "高客单维系客户";
        }
        return "一般维系客户";
    }

    static String actionOf(String label) {
        return switch (label) {
            case "重要价值客户" -> "专属权益（89-03）+ 新品优先购";
            case "重要挽留客户" -> "挽留券 + 人工关怀（89-07）";
            case "流失预警客户" -> "低成本触达唤醒（89-08）";
            case "潜力新客户" -> "首购转化礼包";
            case "重要保持客户" -> "复购激励";
            default -> "常规触达";
        };
    }

    public static void main(String[] args) {
        Customer[] customers = {
                new Customer("U1", 3, 8, 150000),
                new Customer("U2", 20, 4, 60000),
                new Customer("U3", 45, 2, 25000),
                new Customer("U4", 5, 3, 20000),
                new Customer("U5", 60, 7, 120000),
                new Customer("U6", 15, 1, 80000)};

        System.out.println("【1. 打分分箱：R/F/M 各 1~3 分】");
        System.out.println("  R：<=7 天 3 分、8~30 天 2 分、>30 天 1 分");
        System.out.println("  F：>=6 次 3 分、3~5 次 2 分、<3 次 1 分；M：>=1000 元 3 分、300~999 元 2 分、<300 元 1 分");

        System.out.println();
        System.out.println("【2. 六个用户的分层结果】");
        System.out.printf("  %-4s %4s %4s %6s  %-4s %-4s %-4s  %-14s %s%n",
                "用户", "R天", "月单", "月额", "R分", "F分", "M分", "分层", "绑定动作");
        for (Customer c : customers) {
            int r = scoreR(c.daysSinceBuy());
            int f = scoreF(c.monthOrders());
            int m = scoreM(c.monthAmountFen());
            String label = labelOf(r, f, m);
            System.out.printf("  %-4s %4d %4d %6.0f元  %-4d %-4d %-4d  %-14s %s%n",
                    c.id(), c.daysSinceBuy(), c.monthOrders(), c.monthAmountFen() / 100.0,
                    r, f, m, label, actionOf(label));
        }

        System.out.println();
        System.out.println("【3. 关键分层的教学点】");
        System.out.println("  U5（R1F3M3）是最危险的组合：高价值但 60 天没来 -> 重要挽留，动作优先级最高；");
        System.out.println("  U4（R3F1M1）是新客：钱少频次低但刚买，动作是「转化复购」而不是「挽留」；");
        System.out.println("  规则链的优先级（价值 > 风险 > 常规）决定了同一用户只落一个格子，策略不打架。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 M 的阈值改成 500/2000 元，重算六人分层，观察 U6 的分层与动作变化，说明阈值对策略的牵引。
 * 2. 新增维度「退货率」作为第四维（RFM-R），设计分层扩展并讨论八宫格变十六宫格是否值得。
 * 3. 思考题：分层每天算一次还是实时算？实时分层的用户在两小时内跨层，触达策略会打架吗？
 * ============================================================
 */
