/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：90-04
 * 课名：个人年度限额与三单对碰
 * ------------------------------------------------------------
 * 知识点：
 *   - **跨境零售进口有个人限额**：**单次 <= 5000 元、年度 <= 26000 元**，**限额度内享综合税**——**限额账是「每人一本」的余额账**（与 89-04 积分账同构）。
 *   - **限额校验在下单前**：**剩余额度不足 -> 提示超限后果（按一般贸易全额计税）**——**下单后才发现税翻倍，客诉必然**。
 *   - **三单对碰是放行前提**：**订单、支付单、物流单三方信息（身份证、金额、商品）一致**，**海关比对一致才放行**——**碰不上的单卡在口岸**。
 *   - **退单最常见原因是身份证信息**：**姓名身份证号不匹配**——**下单时实名校验前置，比口岸退单便宜一个量级**。
 *   - **限额账要含在途**：**已用 + 在途（已下单未放行）+ 本次 <= 年度**——**不算在途会超额申报，海关退单**。
 *   - 易错点：限额只算已放行不算在途；三单金额口径不一（含税/不含税）；身份证校验后置；年度窗口跨年清零时点错；拆单规避限额（风控点）。
 * ============================================================
 */

package com.heima.ch90;

public class QuotaLimit {
    static final long ANNUAL_LIMIT_FEN = 2_600_000L;   // 年度 26000 元 = 260 万分
    static final long SINGLE_LIMIT_FEN = 500_000L;     // 单次 5000 元

    record OrderCheck(String id, long orderFen, long usedFen, long inFlightFen) {
    }

    record TriMatch(String id, boolean orderOk, boolean payOk, boolean logisticsOk) {
        boolean allMatch() {
            return orderOk && payOk && logisticsOk;
        }
    }

    static String yuan(long fen) {
        return String.format("%.2f", fen / 100.0);
    }

    public static void main(String[] args) {
        System.out.println("【1. 限额规则：单次 5000 元、年度 26000 元】");
        System.out.println("  限额账口径 = 已放行 + 在途（已申报未放行）+ 本次 <= 年度；超限 -> 按一般贸易全额计税（90-03）");

        System.out.println();
        System.out.println("【2. 下单前校验：剩余额度够不够】");
        OrderCheck[] checks = {
                new OrderCheck("O1", 300_000L, 2_400_000L, 0),
                new OrderCheck("O2", 500_001L, 1_000_000L, 0),
                new OrderCheck("O3", 300_000L, 2_200_000L, 600_000L)};
        for (OrderCheck c : checks) {
            long remain = ANNUAL_LIMIT_FEN - c.usedFen() - c.inFlightFen();
            boolean singleOk = c.orderFen() <= SINGLE_LIMIT_FEN;
            boolean annualOk = c.orderFen() <= remain;
            System.out.printf("  %-3s 订单 %s 元  已用 %s + 在途 %s -> 剩余 %s 元  单次 %s  年度 %s -> %s%n",
                    c.id(), yuan(c.orderFen()), yuan(c.usedFen()), yuan(c.inFlightFen()),
                    yuan(remain), singleOk ? "OK" : "超 5000", annualOk ? "OK" : "超限",
                    annualOk && singleOk ? "放行" : "转一般贸易计税（90-03）");
        }

        System.out.println();
        System.out.println("【3. 三单对碰：订单 / 支付单 / 物流单三方信息一致】");
        TriMatch[] matches = {
                new TriMatch("O1", true, true, true),
                new TriMatch("O4", true, true, false),
                new TriMatch("O5", true, false, true)};
        for (TriMatch m : matches) {
            String reason = m.allMatch() ? "三单一致 -> 海关放行"
                    : !m.logisticsOk() ? "物流单缺失（身份证信息不符）-> 口岸退单"
                    : "支付金额与订单不符 -> 口岸退单";
            System.out.printf("  %-3s 订单 %s 支付 %s 物流 %s -> %s%n",
                    m.id(), m.orderOk() ? "√" : "×", m.payOk() ? "√" : "×",
                    m.logisticsOk() ? "√" : "×", reason);
        }
        System.out.println("  身份证不符是最常见的退单原因——下单时实名校验前置，比口岸退单便宜一个量级。");

        System.out.println();
        System.out.println("【4. 拆单风控：限额是灰产的靶子】");
        System.out.println("  一单 6000 元拆成 1200 × 5 规避单次限额 -> 风控识别（同身份证同日多单同收货地址）");
        System.out.println("  拆单判定 -> 整单按一般贸易计税并记录——限额是税制的分水岭，也是灰产的靶子（83-07 同源对抗）。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给限额账加「年度跨年清零」逻辑（12 月 31 日清零、在途单结转），设计跨年下单的校验顺序。
 * 2. 新增「家庭成员共享限额不存在」的提示规则（每人独立），设计一单用两张身份证申报的风控场景。
 * 3. 思考题：三单对碰失败后自动重试几次合理？重试与人工介入的成本曲线怎么画？
 * ============================================================
 */
