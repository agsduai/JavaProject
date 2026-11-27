/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 87-01
 * 课名：Wilson 下界排序好评率
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】用 Wilson 下界为不同样本量的好评率排序：9/10 与 90/100 都是 90%，但下界不同；输出各样例的下界与排名，说明为什么不能只看好评率。
 *   - 【考核点】Wilson 公式、样本量影响、排序稳定性
 *   - 【易错点】直接用好评率排序导致小样本霸榜；z 值取错；零好评未处理
 *   - 【提示】下界 = (p + z²/2n - z√((p(1-p) + z²/4n)/n)) / (1 + z²/n)，z 取 1.96（95%）
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;

public class WilsonLowerBoundRank {
    record EntScore(String name, int positive, int total, double lowerBound) {
    }

    static double wilsonLowerBound(int positive, int total, double z) {
        double p = (double) positive / total;
        double denominator = 1 + z * z / total;
        double center = p + z * z / (2 * total);
        double margin = z * Math.sqrt((p * (1 - p) + z * z / (4 * total)) / total);
        return (center - margin) / denominator;
    }

    public static void main(String[] args) {
        double z = 1.96;
        int[][] raw = {{9, 10}, {90, 100}, {0, 1}, {2, 3}, {48, 50}};
        String[] names = {"A 9/10", "B 90/100", "C 0/1", "D 2/3", "E 48/50"};
        List<EntScore> scores = new ArrayList<>();
        for (int i = 0; i < raw.length; i++) {
            double lower = wilsonLowerBound(raw[i][0], raw[i][1], z);
            scores.add(new EntScore(names[i], raw[i][0], raw[i][1], lower));
        }

        System.out.println("好评率与 Wilson 下界：");
        for (EntScore score : scores) {
            System.out.printf("  %-10s 好评率 %.1f%%  下界 %.1f%%%n",
                    score.name(), (double) score.positive() / score.total() * 100,
                    score.lowerBound() * 100);
        }
        scores.sort((a, b) -> Double.compare(b.lowerBound(), a.lowerBound()));
        System.out.println("按下界排序：" + scores.stream().map(EntScore::name).toList());
        System.out.println("结论：A 与 B 好评率相同，但 B 样本多、下界更高；小样本必须先降权再排序");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把置信水平从 95% 改成 90%（z=1.64），重算下界与排名，说明置信水平对排序的影响。
 * 2. 实现贝叶斯平均（先验 4.5 分、先验样本 10）与 Wilson 下界对比，说明两种小样本修正的差异。
 * 3. 挑战：给评价排序加“时间衰减”：老评价权重按半衰期 90 天下降，说明新老评价如何平衡。
 * ============================================================
 */
