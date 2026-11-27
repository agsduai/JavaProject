/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 80-01
 * 课名：延迟分位数与平均值陷阱
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】给定 100 个延迟样本（95 个 20ms、4 个 80ms、1 个 300ms），计算平均值与 P50/P95/P99/最大值，说明为什么压测报告必须给分位数，并解释协调遗漏。
 *   - 【考核点】分位数计算、平均值对比、长尾识别、协调遗漏概念
 *   - 【易错点】用平均值代表用户体验；分位数下标算错；并发压测未完成请求不计入样本
 *   - 【提示】P99 下标 = ceil(0.99 × N) - 1；平均值会被长尾拉高，但拉不到 P99 的高度
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.Arrays;

public class LatencyPercentileReport {
    static long percentile(long[] sorted, double p) {
        int index = (int) Math.ceil(p * sorted.length) - 1;
        int safe = Math.max(0, Math.min(index, sorted.length - 1));
        return sorted[safe];
    }

    public static void main(String[] args) {
        long[] samples = new long[100];
        Arrays.fill(samples, 0, 95, 20);
        Arrays.fill(samples, 95, 99, 80);
        samples[99] = 300;
        Arrays.sort(samples);

        long sum = 0;
        for (long value : samples) {
            sum += value;
        }
        System.out.println("样本数：" + samples.length);
        System.out.printf("平均值：%.2fms（被 1 个 300ms 样本拉高）%n", sum / (double) samples.length);
        System.out.printf("P50=%dms  P95=%dms  P99=%dms  max=%dms%n",
                percentile(samples, 0.50), percentile(samples, 0.95),
                percentile(samples, 0.99), samples[samples.length - 1]);
        System.out.println("结论：平均值掩盖长尾，SLO 与压测报告必须给 P95/P99");
        System.out.println("协调遗漏：并发压测时没完成的请求不进入样本，P99 会失真，需用开放式模型");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把 300ms 样本增加到 5 个，重算平均值与 P99，说明平均值与分位数对长尾的敏感度差异。
 * 2. 实现“分桶直方图”统计 P99（桶宽 10ms），与精确分位数对比误差，说明监控系统为什么常用直方图。
 * 3. 挑战：设计一份压测报告模板（QPS、P50/P95/P99、错误率、资源水位、瓶颈结论），并说明缺少哪项会导致误判。
 * ============================================================
 */
