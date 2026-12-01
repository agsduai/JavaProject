/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：93-04
 * 课名：聚合管道 Aggregation
 * ------------------------------------------------------------
 * 知识点：
 *   - **聚合 = 流水线**：文档依次流过多个阶段，上一站的输出就是下一站的输入——`$match`（过滤）→ `$group`（分组）→ `$sort`（排序）→ `$project`（整形）→ `$limit/$skip`。
 *   - **$group 的 `_id` 就是分组键**：可以是单字段，也可以是组合键文档；累加器 `$sum/$avg/$min/$max/$count` 负责统计——与 SQL 的 GROUP BY + 聚合函数一一对应（20-05 呼应）。
 *   - **$project**：重命名、算计算字段、剔除字段，是「输出长什么样」的最后一站；`$unwind` 把数组**拆成多行**再分组——「展开再聚合」是文档库的招牌动作（一单多商品拆行统计）。
 *   - **顺序即性能**：`$match` 放最前面先减量，聚合面越小越快——与 39 章深分页（延迟关联先减量再取行）、46 章 Parquet 统计裁剪是同一条原则。
 *   - **多级 $group**：第一轮按天、第二轮按月，可以实现同比/环比这类两段计算，对应 SQL 的子查询嵌套。
 *   - 易错点：$group 之后只剩 `_id` 与累加字段，原字段全部丢失（要带走请放进累加器如 $first/$push）；$sort 放 $group 前后语义不同（前者排原始文档、后者排分组结果）；大聚合默认 100MB 内存上限，先 $match 减量或 allowDiskUse 落盘。
 * ============================================================
 */

package com.heima.ch93;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.DoubleSummaryStatistics;
import java.util.stream.Collectors;

public class AggregationPipeline {
    record Order(String id, String category, int price, int qty, List<String> tags) {
        Map<String, Object> toDoc() {
            return new LinkedHashMap<>(Map.of("id", id, "category", category,
                    "price", price, "qty", qty, "tags", tags));
        }
    }

    public static void main(String[] args) {
        List<Order> orders = List.of(
                new Order("o1", "数码", 4999, 1, List.of("5G", "新品")),
                new Order("o2", "数码", 399, 3, List.of("促销")),
                new Order("o3", "服饰", 199, 2, List.of("新品")),
                new Order("o4", "服饰", 129, 5, List.of("清仓", "促销")),
                new Order("o5", "家居", 89, 4, List.of("日用")));

        // 1) $match -> $group -> $sort：类目销售额与均价
        System.out.println("【管道1】$match(price>100) -> $group(类目: 销售额/均价/单数) -> $sort(销售额 desc)");
        System.out.println("  SQL 对照: SELECT category, SUM(price*qty), AVG(price) ... WHERE price>100 GROUP BY category ORDER BY 2 DESC");
        orders.stream()
                .filter(o -> o.price() > 100)                       // $match 先减量
                .collect(Collectors.groupingBy(Order::category,
                        Collectors.summingInt(o -> o.price() * o.qty())))
                .entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())      // $sort
                .forEach(e -> {
                    List<Order> sub = orders.stream().filter(o -> o.category().equals(e.getKey())
                            && o.price() > 100).toList();
                    DoubleSummaryStatistics st = sub.stream().mapToDouble(Order::price).summaryStatistics();
                    System.out.printf("  %-4s 销售额=%6d  均价=%7.1f  单数=%d%n",
                            e.getKey(), e.getValue(), st.getAverage(), sub.size());
                });

        // 2) $unwind：把 tags 拆成多行再统计每个标签出现在多少订单里
        System.out.println();
        System.out.println("【管道2】$unwind(tags) -> $group(tag: 订单数) -> $sort");
        Map<String, Long> tagCount = new LinkedHashMap<>();
        for (Order o : orders) {
            for (String t : o.tags()) {
                tagCount.merge(t, 1L, Long::sum);
            }
        }
        tagCount.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .forEach(e -> System.out.printf("  %-4s 出现 %d 次%n", e.getKey(), e.getValue()));

        // 3) $project：重命名 + 计算字段 + 剔除
        System.out.println();
        System.out.println("【管道3】$project(输出 name=category, turnover=price*qty, 剔除 tags)");
        orders.stream().limit(2).forEach(o -> {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("name", o.category());
            out.put("turnover", o.price() * o.qty());
            System.out.println("  " + out);
        });

        // 4) 多级 $group：先按类目取最大单价，再算「各类目占总额比例」
        System.out.println();
        System.out.println("【管道4】两级 $group：类目小计 -> 占总销售额比例");
        int total = orders.stream().mapToInt(o -> o.price() * o.qty()).sum();
        orders.stream()
                .collect(Collectors.groupingBy(Order::category,
                        Collectors.summingInt(o -> o.price() * o.qty())))
                .forEach((k, v) -> System.out.printf("  %-4s %5d 元（%.1f%%）%n", k, v, v * 100.0 / total));
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 在订单数据上追加下单日期字段，写「两级 $group」管道：先按 类目+日期 统计日销售额，再按类目汇总月销售额，输出对照表。
 * 2. 实现 $unwind 的 preserveNullAndEmptyIndexes 语义：tags 为空数组的订单拆行后是「消失」还是保留一条 tags=null？用数据验证并说明对统计口径的影响。
 * 3. 思考题：一个聚合先 $sort 再 $limit 与先 $limit 再 $sort 结果有何不同？$group 后取「每组前 3 名」为什么不加 $topN 时容易写错？
 * ============================================================
 */

