/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：89-03
 * 课名：会员权益矩阵与核销
 * ------------------------------------------------------------
 * 知识点：
 *   - **权益矩阵是「等级 × 权益」的二维表**：**行是等级、列是权益、格是额度**——**权益配置化**，**新等级不改代码**。
 *   - **权益必须三本账**：**发放额度、已核销、过期作废**，**本月免邮 3 次用了 2 次剩 1 次**——**只记核销不记额度，超用与浪费都发现不了**。
 *   - **核销要幂等**：**同一订单同一权益只核销一次**——**页面重试把免邮次数扣两次，客诉立刻来**（与 83-05 幂等同机制）。
 *   - **权益核销回写业务单**：**免邮权益核销要与订单运费联动（84-04 的运费变 0）**——**权益扣了次数、运费没免，是双账本事故**。
 *   - **过期作废要提前提醒**：**月底前 7 天推送「本月免邮还剩 1 次」**——**权益过期不用是最大的浪费，也是最好的召回触点（89-08）**。
 *   - 易错点：权益额度写死在代码；核销不幂等；权益核销与业务动作脱钩；过期不提醒；权益矩阵改动直接全量生效（应灰度）。
 * ============================================================
 */

package com.heima.ch89;

import java.util.LinkedHashMap;
import java.util.Map;

public class MemberBenefit {
    // 权益矩阵：等级 -> (权益名 -> 本月额度)
    static final Map<String, Map<String, Integer>> MATRIX = new LinkedHashMap<>();
    static final Map<String, Double> DISCOUNT = new LinkedHashMap<>();

    static {
        MATRIX.put("银卡", Map.of("免邮", 1, "生日礼", 1));
        MATRIX.put("金卡", Map.of("免邮", 3, "生日礼", 1, "专属券", 2));
        MATRIX.put("铂金", Map.of("免邮", 5, "生日礼", 1, "专属券", 3));
        MATRIX.put("钻石", Map.of("免邮", 8, "生日礼", 1, "专属券", 5, "专属客服", 1));
        DISCOUNT.put("普通", 1.0);
        DISCOUNT.put("银卡", 1.0);
        DISCOUNT.put("金卡", 1.0);
        DISCOUNT.put("铂金", 0.95);
        DISCOUNT.put("钻石", 0.92);
    }

    public static void main(String[] args) {
        String tier = "金卡";
        Map<String, Integer> quota = MATRIX.get(tier);

        System.out.println("【1. 权益矩阵（金卡视角）】");
        for (Map.Entry<String, Integer> e : quota.entrySet()) {
            System.out.printf("  %-6s 每月额度 %d 次%n", e.getKey(), e.getValue());
        }
        System.out.printf("  折扣系数：%.2f（铂金 0.95 / 钻石 0.92，金卡无折扣）%n", DISCOUNT.get(tier));

        System.out.println();
        System.out.println("【2. 免邮权益核销：三本账（发放/已用/剩余）】");
        int grant = quota.get("免邮");
        int used = 2;
        System.out.printf("  本月发放 %d 次，已核销 %d 次，剩余 %d 次%n", grant, used, grant - used);

        System.out.println();
        System.out.println("【3. 核销幂等：同一订单只扣一次】");
        String orderId = "O-891001";
        Map<String, Boolean> redeemed = new LinkedHashMap<>();
        boolean first = redeemed.putIfAbsent(orderId + "|免邮", true) == null;
        if (first) {
            used += 1;
        }
        System.out.printf("  订单 %s 第一次核销：%s -> 已用 %d 次、剩余 %d 次%n",
                orderId, first ? "扣 1 次" : "重复请求，不扣", used, grant - used);
        boolean second = redeemed.putIfAbsent(orderId + "|免邮", true) == null;
        System.out.printf("  页面重试同一订单核销：%s -> 已用 %d 次、剩余 %d 次（幂等键 = 订单 + 权益）%n",
                second ? "扣 1 次" : "重复请求，不扣", used, grant - used);

        System.out.println();
        System.out.println("【4. 额度用尽：拒绝并给替代方案】");
        System.out.printf("  剩余 %d 次，再下单申请免邮 -> 拒绝；替代：本轮运费 8.00 元用 200 积分抵扣（89-04）%n",
                grant - used);
        System.out.println("  拒绝不是终点：给替代权益比冷冰冰的「额度已用完」体验好一倍。");

        System.out.println();
        System.out.println("【5. 核销与业务联动 + 过期提醒】");
        System.out.println("  免邮核销成功 -> 订单运费置 0（84-04 运费模板联动），两张账同时变动；");
        System.out.println("  每月 25 号推送「本月免邮额度月底过期」——过期提醒既是挽留触点也是权益用尽的前置信号。");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 新增权益「专属券」核销规则（券面额随等级变化），设计矩阵扩展并验证幂等键仍能防重。
 * 2. 给权益核销加「用户主动放弃」（剩 1 次免邮但用户选择不用），设计放弃的分录，说明它与「过期作废」的区别。
 * 3. 思考题：权益矩阵改动（金卡免邮 3 次 -> 2 次）对已发放的当月额度怎么处理？先到先得还是按新规则？
 * ============================================================
 */
