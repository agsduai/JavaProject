/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：92-09
 * 课名：倒排索引与人群圈选
 * ------------------------------------------------------------
 * 知识点：
 *   - **倒排 = 标签 -> 用户集**：**「性别=女」「城市=杭州」「高活跃=true」各自映射到一组用户**——**圈选就是「从标签出发找用户」**（与 91 章漏斗方向相反）。
 *   - **圈选是集合运算**：**AND 交、OR 并、NOT 补**——**用 Set 交并补模拟，线上用位图（92-10）加速**。
 *   - **倒排 vs 宽表互补**：**按标签圈选走倒排，按用户查画像走宽表**——**读写模式决定存储结构，别混用**。
 *   - **倒排要同源**：**同一个标签的枚举值必须来自同一字典（92-02）**——**「男」和「男性」混存会导致圈选漏人**。
 *   - **圈选结果要可解释**：**返回命中标签 + 命中人数**——**运营要能回答「这群人为什么被选中」**。
 *   - 易错点：倒排与宽表混用；标签值不归一；AND/OR 优先级混乱；圈选结果不可解释；枚举值大小写/空格不一致。
 * ============================================================
 */

package com.heima.ch92;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class InvertedIndex {
    // 倒排：标签 -> 用户集
    static Map<String, Set<Long>> inverted = new HashMap<>();

    public static void main(String[] args) {
        System.out.println("【1. 从用户标签构建倒排】");
        put("gender=女", 1001, 1003, 1005);
        put("gender=男", 1002, 1004);
        put("city=杭州", 1001, 1003);
        put("city=北京", 1002);
        put("is_high_active=true", 1001, 1002, 1003, 1004);
        for (Map.Entry<String, Set<Long>> e : inverted.entrySet()) {
            System.out.println("  " + e.getKey() + " -> " + e.getValue());
        }

        System.out.println();
        System.out.println("【2. 圈选：标签条件 -> 用户集】");
        Set<Long> women = get("gender=女");
        Set<Long> hangzhou = get("city=杭州");
        Set<Long> high = get("is_high_active=true");

        Set<Long> and = new HashSet<>(women);
        and.retainAll(hangzhou);
        System.out.println("  「性别=女 AND 城市=杭州」 = " + and + "（" + and.size() + " 人）");

        Set<Long> or = new HashSet<>(women);
        or.addAll(get("city=北京"));
        System.out.println("  「性别=女 OR 城市=北京」 = " + or + "（" + or.size() + " 人）");

        Set<Long> not = new HashSet<>(high);
        not.removeAll(get("city=杭州"));
        System.out.println("  「高活跃 NOT 城市=杭州」 = " + not + "（" + not.size() + " 人）");

        System.out.println();
        System.out.println("【3. 圈选可解释：命中哪些标签、命中多少人】");
        System.out.println("  圈选「性别=女 AND 城市=杭州」命中 " + and.size() + " 人，标签来自 gender 与 city 两个字典，口径同源。");
    }

    static void put(String tag, long... users) {
        for (long u : users) {
            inverted.computeIfAbsent(tag, k -> new HashSet<>()).add(u);
        }
    }

    static Set<Long> get(String tag) {
        return inverted.getOrDefault(tag, Set.of());
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 实现「NOT」补集圈选：给定全集 U，圈出「不是性别=女」的用户，注意补集依赖全集边界。
 * 2. 给圈选加「条件表达式解析」，支持形如 `(gender=女 AND city=杭州) OR is_high_active=true` 的简单优先级。
 * 3. 思考题：倒排索引在「用户集很大」时用 Set 会占用大量内存，位图（92-10）为什么能显著压缩？
 * ============================================================
 */
