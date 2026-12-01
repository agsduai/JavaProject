/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：93-05
 * 课名：文档建模：嵌入 vs 引用
 * ------------------------------------------------------------
 * 知识点：
 *   - **一对多的三种建法**：**嵌入**（子文档数组放进父文档）、**引用**（父文档只存子的 `_id`，查询时二次取）、**混合**（父嵌常用摘要、全量明细引用）——没有对错，只有读写模式匹配与否。
 *   - **决策三问**：①父子**总是一起读**吗？②子会**无限增长**吗（单文档 16MB 上限）？③需要**按子维度独立查询/排序**吗？三问全「是/否」倾向就明显了。
 *   - **嵌入的收益与代价**：一次读出零 JOIN（读放大最小）；代价是更新要同步整文档、存储放大、增长受限——「评论塞商品文档」会在 16MB 处爆炸，**必须拆出去引用**。
 *   - **快照型数据要嵌入且不回填**：订单里的商品价格、收货地址是**下单那一刻的定格**，嵌进订单文档永不更新——既保审计正确又免去关联查询（与 51 章支付凭证、84 章履约快照同理）。
 *   - **引用没有外键**：引用指向的文档可能已删除，一致性靠应用层校验或多文档事务（93-07）兜底——这是文档库「自由」的对价（20 章外键约束在此缺席）。
 *   - **多对多**：用中间集合存两端 `_id`（同 20 章关联表思想），不要在两端互嵌数组无限膨胀。
 *   - 易错点：嵌套超过 3 层（难索引、难读、难更新）；把「someday 可能用到」的字段全塞进文档；用了引用却忘了给引用字段建索引（93-06）；反过来把高频更新字段嵌进大文档（每次改一个数字重写整文档）。
 * ============================================================
 */

package com.heima.ch93;

// ==================== 示例代码 ====================

import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

public class DocumentModeling {
    /** 商品 + 评价的三种建法：读放大与增长风险对比 */
    record Review(String id, String user, int stars, String content) {
    }

    public static void main(String[] args) {
        List<Review> reviews = List.of(
                new Review("r1", "u1", 5, "很好用"),
                new Review("r2", "u2", 4, "性价比高"),
                new Review("r3", "u3", 3, "一般"));

        // 方案A：嵌入——商品文档直接带评论数组
        Map<String, Object> embedded = new LinkedHashMap<>();
        embedded.put("title", "手机 X1");
        embedded.put("reviews", reviews.stream().map(r -> Map.of(
                "user", r.user(), "stars", r.stars())).toList());
        System.out.println("【A 嵌入】商品详情页 1 次读取全部拿到：");
        embedded.forEach((k, v) -> System.out.println("  " + k + " = " + v));
        System.out.println("  风险：评价涨到 10 万条 -> 文档逼近 16MB，商品文档被读放大");

        // 方案B：引用——商品只存评价 _id
        Map<String, Object> reference = new LinkedHashMap<>();
        reference.put("title", "手机 X1");
        reference.put("review_ids", reviews.stream().map(Review::id).toList());
        System.out.println();
        System.out.println("【B 引用】商品文档小而稳：");
        reference.forEach((k, v) -> System.out.println("  " + k + " = " + v));
        System.out.println("  代价：详情页要 1+N 次读取（商品 1 次 + 每条评价 1 次）");

        // 方案C：混合——嵌「最新 3 条摘要」，全量在独立集合
        Map<String, Object> hybrid = new LinkedHashMap<>();
        hybrid.put("title", "手机 X1");
        hybrid.put("review_summary", Map.of("count", 102_400, "avg_stars", 4.3,
                "latest", reviews.stream().limit(2).map(Review::content).toList()));
        System.out.println();
        System.out.println("【C 混合】详情页 1 次读出摘要，评价列表独立分页：");
        hybrid.forEach((k, v) -> System.out.println("  " + k + " = " + v));
        System.out.println("  评价列表按 _id 游标分页（93-11），摘要由异步任务回填");

        // 决策三问打分
        System.out.println();
        System.out.println("【决策三问】");
        String[][] qs = {
                {"一起读吗", "详情页要评论摘要 -> 是", "倾向嵌入摘要"},
                {"会无限增长吗", "评论 10 万+ -> 是", "倾向引用全量"},
                {"按子维度查吗", "按星级/用户查评论 -> 是", "倾向引用 + 独立索引"},
        };
        for (String[] q : qs) {
            System.out.printf("  %-8s | %-28s | %s%n", q[0], q[1], q[2]);
        }
        System.out.println("  结论：商品嵌评价摘要 + 评价独立集合引用商品 _id（方案C）");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 为「课程 + 章节 + 学习进度」做建模：课程详情页要展示章节标题列表，学习进度按用户×章节高频更新。用决策三问给出文档结构，并说明进度为什么不嵌进课程文档。
 * 2. 实现「快照定价」：下单时把商品价格、名称嵌进订单文档，随后商品改价、改名，验证订单里的快照不变，并解释审计场景为什么必须这样。
 * 3. 思考题：引用商品 _id 的评价集合，如果没有对 product_id 建索引，「查某商品的全部评价」会是什么执行形态？结合 93-06 的 explain 指标量化。
 * ============================================================
 */

