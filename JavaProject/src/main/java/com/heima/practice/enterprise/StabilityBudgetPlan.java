/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 56-01
 * 课名：容量与稳定性预算估算
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】给定 DAU、人均请求数、峰值系数、单实例安全 QPS 与冗余系数，算出峰值 QPS、所需实例数、峰值利用率与挂 1 台后的剩余容量，并判断是否需要扩容或降级。
 *   - 【考核点】容量公式推导、取整与冗余、利用率水位判断、单点故障校验
 *   - 【易错点】用日均 QPS 当峰值；冗余系数乘错位置；把 100% 利用率当作安全
 *   - 【提示】峰值 QPS = DAU × 人均请求 / 86400 × 峰值系数；实例数 = 峰值 QPS / 单实例 QPS × 冗余系数，向上取整
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

public class StabilityBudgetPlan {
    public static void main(String[] args) {
        long dau = 2_000_000L;
        int requestsPerUser = 20;
        double peakFactor = 3.0;
        double instanceQps = 300;
        double redundancy = 1.5;
        double p99BudgetMs = 200;

        double peakQps = dau * requestsPerUser / 86_400.0 * peakFactor;
        double rawNeeded = peakQps / instanceQps * redundancy;
        int instances = (int) Math.ceil(rawNeeded);
        System.out.printf("峰值 QPS：%.1f（P99 预算 %.0fms）%n", peakQps, p99BudgetMs);
        System.out.printf("所需实例数：%.2f -> %d 台%n", rawNeeded, instances);

        double utilization = peakQps / (instances * instanceQps);
        System.out.printf("峰值利用率：%.1f%%（>70%% 预警，>80%% 危险）%n", utilization * 100);

        double remaining = (instances - 1) * instanceQps;
        boolean safe = remaining >= peakQps;
        System.out.printf("挂 1 台后剩余容量：%.0f QPS，%s%n", remaining, safe ? "仍可承载" : "会过载，需要 N+1");
        System.out.println(safe
                ? "结论：容量达标，按 70% 水位设置扩容告警"
                : "结论：冗余不足，先加 1 台或准备限流降级预案");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把冗余系数从 1.5 改成 1.2，重算实例数与峰值利用率，说明可用性风险如何变化。
 * 2. 单实例 P99 从 200ms 放宽到 300ms 时安全 QPS 下降 30%，重算所需实例，并说明“放宽超时换容量”的副作用。
 * 3. 挑战：给出大促 3 倍流量下的扩容计划（提前扩容、弹性扩容、限流降级三段），每段写出触发阈值与回退条件。
 * ============================================================
 */
