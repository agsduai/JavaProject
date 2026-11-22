/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：92-08
 * 课名：标签宽表与稀疏存储
 * ------------------------------------------------------------
 * 知识点：
 *   - **宽表 = 一行一个用户、一列一个标签**：**查询「单用户画像」只需读一行**——**圈选则要扫全表，两者读写模式相反**。
 *   - **标签稀疏，别全建列**：**一个用户只有几十个标签，全量标签上千个**——**存成 map 比存成几千列省空间**（与 91-01 schema 规范化同源）。
 *   - **宽表读模式 vs 倒排写模式**：**宽表适合「按用户读标签」，倒排适合「按标签读用户」**——**别用宽表做圈选，也别用倒排做单用户查询**。
 *   - **标签要带元信息**：**标签名 + 值 + 版本 + 更新时间**——**只存 name=value 会丢口径，对平无从下手**。
 *   - **热点用户要拆分**：**一个用户标签几百条，宽表一行太长会拖慢 IO**——**核心标签与长尾标签分表**。
 *   - 易错点：宽表列爆炸；稀疏标签全列；宽表当倒排用；只存标签不存版本时间；热点用户单行过长。
 * ============================================================
 */

package com.heima.ch92;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class ProfileWideTable {
    record TagVal(String name, String value, int version, long updateAt) {
    }

    public static void main(String[] args) {
        System.out.println("【1. 宽表：一行一个用户】");
        Map<Long, Map<String, TagVal>> wide = new LinkedHashMap<>();
        wide.put(1001L, profileOf(1001, Map.of(
                "gender", "女", "city", "杭州", "is_high_active", "true")));
        wide.put(1002L, profileOf(1002, Map.of(
                "gender", "男", "city", "北京", "price_sensitive", "true")));

        for (Map.Entry<Long, Map<String, TagVal>> e : wide.entrySet()) {
            System.out.println("  user=" + e.getKey() + " 画像（宽表一行）：" + e.getValue().keySet());
        }

        System.out.println();
        System.out.println("【2. 按用户读标签：宽表最优】");
        System.out.println("  查 user=1001 画像 -> " + wide.get(1001L).get("is_high_active"));

        System.out.println();
        System.out.println("【3. 稀疏存储：只存有值的标签，不存空列】");
        System.out.println("  全量标签字典 1000 个，user=1001 只有 3 个标签 -> 宽表按 map 存，省下 997 个空列。");
        System.out.println("  若按 1000 列建表，稀疏标签会把表撑爆——map 稀疏存储 + 倒排（92-09）配合才是正解。");

        System.out.println();
        System.out.println("【4. 标签带元信息：口径可对平】");
        TagVal t = wide.get(1001L).get("is_high_active");
        System.out.printf("  is_high_active=%s（v%d，更新于 %d）—— 丢版本丢时间，对平无从下手。%n",
                t.value(), t.version(), t.updateAt());
    }

    static Map<String, TagVal> profileOf(long uid, Map<String, String> tags) {
        Map<String, TagVal> m = new HashMap<>();
        for (Map.Entry<String, String> e : tags.entrySet()) {
            m.put(e.getKey(), new TagVal(e.getKey(), e.getValue(), 1, 1000 + uid));
        }
        return m;
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给宽表加「核心标签分表」：核心标签（gender/city/lifecycle）与长尾标签分开存，写一个按核心标签快速过滤的查询。
 * 2. 实现「按用户读」与「按标签统计」两种查询，比较宽表与倒排在两种场景下的遍历复杂度。
 * 3. 思考题：一个用户标签会持续新增（如兴趣 TopN 变化），宽表里如何做「标签删除」而不是无限追加？
 * ============================================================
 */
