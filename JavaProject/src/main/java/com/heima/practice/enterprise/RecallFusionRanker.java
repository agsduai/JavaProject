/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 54-01
 * 课名：多路召回融合与配额
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】实现多路召回（热门、同品类、协同、向量）的去重融合：用 RRF 打分排序，按每路配额取数，输出融合结果与各路贡献，并验证热门垄断不会占满结果。
 *   - 【考核点】集合去重、RRF 加权、配额控制、排序与统计
 *   - 【易错点】融合时不去重导致重复 item；配额按“取前 N 个”而不是“新增 N 个”；忽略路数差异直接加分数
 *   - 【提示】RRF 用 1/(k+rank) 累加；配额按“本路新增成功数”计数，重复项不占配额
 * ============================================================
 */

package com.heima.practice.enterprise;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RecallFusionRanker {
    public static void main(String[] args) {
        Map<String, List<String>> channel = new LinkedHashMap<>();
        channel.put("热门", List.of("A", "B", "C", "D"));
        channel.put("同品类", List.of("C", "E", "F", "G"));
        channel.put("协同", List.of("B", "F", "H", "I"));
        channel.put("向量", List.of("A", "J", "K"));

        Map<String, Integer> quota = Map.of("热门", 3, "同品类", 2, "协同", 1, "向量", 1);
        int k = 60;
        Map<String, Double> score = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> e : channel.entrySet()) {
            int rank = 1;
            for (String item : e.getValue()) {
                score.merge(item, 1.0 / (k + rank), Double::sum);
                rank++;
            }
        }

        List<Map.Entry<String, Double>> ranked = new ArrayList<>(score.entrySet());
        ranked.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        System.out.println("RRF 全量排序（前 5）：");
        for (int i = 0; i < Math.min(5, ranked.size()); i++) {
            System.out.printf("  %d. %s  %.4f%n", i + 1, ranked.get(i).getKey(), ranked.get(i).getValue());
        }

        Set<String> picked = new LinkedHashSet<>();
        Map<String, Integer> contributed = new LinkedHashMap<>();
        for (Map.Entry<String, List<String>> e : channel.entrySet()) {
            int limit = quota.get(e.getKey());
            int added = 0;
            for (String item : e.getValue()) {
                if (added >= limit) {
                    break;
                }
                if (picked.add(item)) {
                    added++;
                }
            }
            contributed.put(e.getKey(), added);
        }
        System.out.println("融合结果：" + picked);
        System.out.println("各路实际贡献：" + contributed);
        System.out.println("候选 " + score.size() + " 个，进入结果 " + picked.size() + " 个");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给每路加权重（热门 0.5、同品类 1.0、协同 1.2、向量 1.1），比较加权前后前 5 名的差异，说明权重如何影响热门垄断。
 * 2. 实现“路级降级”：某一路超时（模拟返回空列表）时把它的配额让给下一路，验证结果数量不为 0。
 * 3. 挑战：构造“热门只有 3 个商品反复出现”的数据集，统计无配额与有配额时结果里热门商品的占比，给出你的配额方案与理由。
 * ============================================================
 */
