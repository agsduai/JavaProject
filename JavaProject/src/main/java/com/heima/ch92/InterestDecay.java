/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：92-05
 * 课名：兴趣标签衰减与 TF-IDF 加权
 * ------------------------------------------------------------
 * 知识点：
 *   - **兴趣会过期**：**昨天看过的类目权重高，半年前的兴趣该衰减**——**用「时间衰减」让新兴趣浮上来**。
 *   - **指数衰减**：**权重 = 原始分 × decay^(天数/半衰期)**，**半衰期越长衰减越慢**——**半衰期按业务定，不能拍脑袋**。
 *   - **行为有强弱**：**浏览 < 收藏 < 加购 < 下单**——**给不同行为不同的原始分，再做衰减**（与 91-06 路径、92-04 窗口同源）。
 *   - **TF-IDF 抑制大众类目**：**「手机」人人买，区分度低；「胶片相机」小众但精准**——**TF 高、IDF 低要给降权**（与 91 章漏斗「分母失真」一脉相承）。
 *   - **归一化 TopN**：**衰减后的分按类目归一化，取 TopN 出标签**——**别把 20 个 0.001 的类目都当成兴趣**。
 *   - 易错点：不衰减导致旧兴趣霸榜；不同行为同分；大众类目不加 IDF 抑制；TopN 不设阈值。
 * ============================================================
 */

package com.heima.ch92;

import java.util.HashMap;
import java.util.Map;

public class InterestDecay {
    // 行为权重：浏览 < 收藏 < 加购 < 下单
    static final Map<String, Integer> ACTION_SCORE = Map.of(
            "view", 1, "fav", 3, "cart", 5, "order", 10);

    // 各品类在全体用户中的出现占比（用于 IDF 抑制大众类目）
    static final Map<String, Double> CATEGORY_DF = Map.of(
            "手机", 0.60, "数码配件", 0.35, "运动", 0.20, "胶片相机", 0.02);

    public static void main(String[] args) {
        System.out.println("【1. 行为强弱 + 时间衰减】");
        double halfLife = 30.0; // 半衰期 30 天
        Map<String, Double> raw = new HashMap<>();
        add(raw, "手机", "view", 1, halfLife);
        add(raw, "手机", "order", 3, halfLife);
        add(raw, "胶片相机", "fav", 2, halfLife);
        add(raw, "胶片相机", "order", 5, halfLife);
        add(raw, "运动", "cart", 4, halfLife);
        for (Map.Entry<String, Double> e : raw.entrySet()) {
            System.out.printf("  %s 衰减后原始分 = %.3f%n", e.getKey(), e.getValue());
        }

        System.out.println();
        System.out.println("【2. TF-IDF 抑制大众类目】");
        double N = 100.0; // 假设总品类文档数 100，用于 IDF 演示
        Map<String, Double> weighted = new HashMap<>();
        for (Map.Entry<String, Double> e : raw.entrySet()) {
            double df = CATEGORY_DF.getOrDefault(e.getKey(), 0.5);
            double idf = Math.log((N + 1) / (N * df + 1)) + 1.0; // 平滑 IDF
            weighted.put(e.getKey(), e.getValue() * idf);
            System.out.printf("  %s：IDF=%.3f，加权分 = %.3f%n", e.getKey(), idf, weighted.get(e.getKey()));
        }

        System.out.println();
        System.out.println("【3. 归一化 + TopN 阈值过滤】");
        double total = weighted.values().stream().mapToDouble(Double::doubleValue).sum();
        System.out.println("  归一化（占比）后取 TopN：");
        weighted.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .forEach(e -> {
                    double share = e.getValue() / total;
                    String flag = share >= 0.15 ? "（保留，TopN）" : "（过滤，占比 < 15%）";
                    System.out.printf("    %s：%.1f%% %s%n", e.getKey(), share * 100, flag);
                });
        System.out.println("  结论：胶片相机小众但区分度高，加权后反超大众类目「手机」，这才是有价值的兴趣标签。");
    }

    static void add(Map<String, Double> map, String category, String action, int daysAgo, double halfLife) {
        double score = ACTION_SCORE.getOrDefault(action, 1);
        double decayed = score * Math.pow(0.5, daysAgo / halfLife);
        map.merge(category, decayed, Double::sum);
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把半衰期从 30 天改成 7 天，观察「胶片相机 order(5 天前)」与「手机 order(3 天前)」的权重相对变化。
 * 2. 给行为权重加「下单金额」维度：下单金额越高原始分越高（金额用分存，避免 double）。
 * 3. 思考题：IDF 会随「全体用户分布」变化而变化，线上实时 IDF 与离线 IDF 如何保持一致？什么时候该冻结 IDF？
 * ============================================================
 */
