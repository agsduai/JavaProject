/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 91-01
 * 课名：漏斗分析与留存 Cohort
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】按四步漏斗计算环比转化率与累计转化率，输出每一步流失；再按 Cohort 输出次日/7 日/30 日留存三角，说明两个指标要一起看。
 *   - 【考核点】漏斗转化、累计与环比、Cohort 留存、指标口径
 *   - 【易错点】累计转化率与环比混淆；留存分母用错；只看漏斗不看留存
 *   - 【提示】环比 = 本步/上一步；累计 = 本步/第一步；留存 = 第 N 日回访用户/当批新增用户
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

public class FunnelRetentionAnalyzer {
    public static void main(String[] args) {
        int[] steps = {10_000, 6_000, 2_400, 480};
        String[] names = {"进入详情", "加入购物车", "提交订单", "支付成功"};
        System.out.println("漏斗：");
        for (int i = 0; i < steps.length; i++) {
            double stepRate = i == 0 ? 1.0 : (double) steps[i] / steps[i - 1];
            double totalRate = (double) steps[i] / steps[0];
            System.out.printf("  %-10s %6d  环比 %5.1f%%  累计 %5.1f%%%n",
                    names[i], steps[i], stepRate * 100, totalRate * 100);
        }
        System.out.println("最大流失在“加购→提交”：" + (steps[1] - steps[2]) + " 人");

        int[][] cohorts = {
                {1000, 420, 280, 210},
                {1200, 480, 300, 240},
                {900, 360, 230, 0}};
        String[] labels = {"第 0 天", "次日", "7 日", "30 日"};
        System.out.println("留存 Cohort：");
        for (int i = 0; i < cohorts.length; i++) {
            StringBuilder line = new StringBuilder("  批次 " + (i + 1) + "：");
            for (int day = 0; day < cohorts[i].length; day++) {
                if (cohorts[i][day] == 0) {
                    continue;
                }
                line.append(labels[day]).append(" ").append(cohorts[i][day]);
                if (day > 0) {
                    line.append("（").append(String.format("%.0f%%", cohorts[i][day] * 100.0 / cohorts[i][0])).append("）");
                }
                line.append("  ");
            }
            System.out.println(line);
        }
        System.out.println("结论：漏斗看单次路径流失，留存看长期价值；只看漏斗会漏掉“买完就走”的问题");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把漏斗改成“按渠道拆分”（app/h5/小程序），比较各渠道的支付转化率，说明为什么要分维度看。
 * 2. 实现“留存分母校验”：某批次 30 日留存数据缺失（未满 30 天），输出时标注 N/A 而不是 0。
 * 3. 挑战：设计北极星指标与支撑指标（如支付转化率 + 30 日留存 + 复购频次），说明为什么单一指标会误导。
 * ============================================================
 */
