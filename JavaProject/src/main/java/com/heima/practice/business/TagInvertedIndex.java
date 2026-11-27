/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：实操 92-01
 * 课名：标签倒排索引与人群圈选
 * ------------------------------------------------------------
 * 知识点：
 *   - 【题目要求】用标签到用户集合的倒排索引实现 AND/OR 圈选，输出命中人群；再用 long 位图做同一交集，验证结果一致并说明位图的空间优势。
 *   - 【考核点】倒排索引、集合交并、位图运算、结果一致性
 *   - 【易错点】AND 用 addAll 写成并集；位图位移从 0 开始与用户 ID 错位；大 Tag 双击圈选未做人数预估
 *   - 【提示】AND 用 retainAll，OR 用 addAll；位图用 1L << userId（用户 ID 从 1 开始），交并用 & 与 |
 * ============================================================
 */

package com.heima.practice.business;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class TagInvertedIndex {
    static String bitsToUsers(long bits) {
        List<Integer> users = new ArrayList<>();
        for (int id = 1; id < 64; id++) {
            if ((bits & (1L << id)) != 0) {
                users.add(id);
            }
        }
        return users.toString();
    }

    public static void main(String[] args) {
        int[][] userTags = {{1, 0}, {2, 0}, {2, 1}, {3, 1}, {4, 0}, {4, 2}, {5, 2}};
        Map<String, Set<Integer>> index = new LinkedHashMap<>();
        for (int[] pair : userTags) {
            index.computeIfAbsent("tag-" + pair[1], k -> new TreeSet<>()).add(pair[0]);
        }
        System.out.println("倒排索引：" + index);

        Set<Integer> and = new TreeSet<>(index.getOrDefault("tag-0", Set.of()));
        and.retainAll(index.getOrDefault("tag-2", Set.of()));
        Set<Integer> or = new TreeSet<>(index.getOrDefault("tag-0", Set.of()));
        or.addAll(index.getOrDefault("tag-1", Set.of()));
        System.out.println("tag-0 AND tag-2：" + and);
        System.out.println("tag-0 OR  tag-1：" + or);

        long bitmapTag0 = 0L;
        for (int userId : index.getOrDefault("tag-0", Set.of())) {
            bitmapTag0 |= 1L << userId;
        }
        long bitmapTag2 = 0L;
        for (int userId : index.getOrDefault("tag-2", Set.of())) {
            bitmapTag2 |= 1L << userId;
        }
        long andBits = bitmapTag0 & bitmapTag2;
        System.out.println("位图 AND：" + bitsToUsers(andBits) + "，与集合结果一致？"
                + bitsToUsers(andBits).equals(and.toString()));
        System.out.println("位图优势：一次位运算完成交集，百万人群只占几十 KB；代价是仅适合稠密、ID 可映射的场景");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给圈选加“人数预估”：用每个标签的集合大小做上界估算，说明为什么要在真正取数前预估。
 * 2. 实现“差集”（tag-0 且非 tag-1），分别用集合与位图做，验证结果一致。
 * 3. 挑战：设计“标签更新”方案：新增/删除标签时如何增量维护倒排与位图，说明全量重建与增量的取舍。
 * ============================================================
 */
