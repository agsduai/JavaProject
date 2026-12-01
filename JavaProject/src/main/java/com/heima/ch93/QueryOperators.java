/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：93-03
 * 课名：查询进阶：条件、逻辑与数组字段
 * ------------------------------------------------------------
 * 知识点：
 *   - **比较操作符**：`$gt/$gte/$lt/$lte/$ne/$in/$nin`，写法是 SQL WHERE 的「倒装」——`{"price": {"$gt": 100}}` 读作「price 大于 100」。
 *   - **逻辑操作符**：同一文档多字段逗号并列 = 隐式 `$and`；`$or/$nor` 显式接条件数组；**同一字段要两个范围**（如 100~500）必须写进同一个操作符文档 `{"price":{"$gte":100,"$lte":500}}`。
 *   - **数组字段的直觉匹配**：`{"tags": "促销"}` 直接命中「数组里含促销元素」的文档——不用写 any，MongoDB 对数组字段自动展开匹配（ch92 标签圈选同款思想）。
 *   - `$all` 要求数组**同时包含**全部给定元素；`$size` 精确匹配长度（不能写范围）；对象数组要多条件用 **$elemMatch**（如 skills 含 {name:"java", level:$gte:5} 同一元素）。
 *   - **点路径**：嵌套字段用 `"address.city"` 直达，不用先取出外层——与 ch20 的 JSON 函数、ch92 的标签字段访问一脉相承。
 *   - `$exists` 查「有没有这个字段」、`$type` 查「字段什么类型」——无模式库的**数据体检必备**（同集合字段类型漂移是真实事故源）。
 *   - 易错点：正则查询只有前缀锚定（^abc）才能走索引（93-06）；$size 写成范围直接报错；$or 里对同一字段放两个 $gt 结果与直觉不符（应合并进一个操作符文档）。
 * ============================================================
 */

package com.heima.ch93;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

public class QueryOperators {
    /** 支持 $gt/$gte/$in/$exists 与数组 $all/$size 的迷你查询引擎 */
    static boolean matchField(Object v, Object cond) {
        if (!(cond instanceof Map<?, ?> op)) {
            return String.valueOf(v).equals(String.valueOf(cond)) // 数组元素包含语义
                    || containsArray(v, cond);
        }
        for (Map.Entry<?, ?> e : op.entrySet()) {
            String k = String.valueOf(e.getKey());
            Object arg = e.getValue();
            boolean ok = switch (k) {
                case "$gt" -> cmp(v, arg) > 0;
                case "$gte" -> cmp(v, arg) >= 0;
                case "$lt" -> cmp(v, arg) < 0;
                case "$lte" -> cmp(v, arg) <= 0;
                case "$in" -> arg instanceof List<?> l && l.contains(v);
                case "$exists" -> (Boolean) arg == (v != null);
                case "$all" -> arg instanceof List<?> need && containsAll(v, need);
                case "$size" -> v instanceof List<?> l && l.size() == ((Number) arg).intValue();
                default -> throw new IllegalArgumentException("不支持 " + k);
            };
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    static int cmp(Object a, Object b) {
        return ((Comparable<Object>) a).compareTo(b);
    }

    static boolean containsArray(Object v, Object one) {
        if (v instanceof List<?> l) {
            for (Object e : l) {
                if (String.valueOf(e).equals(String.valueOf(one))) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean containsAll(Object v, List<?> need) {
        if (!(v instanceof List<?> l)) {
            return false;
        }
        for (Object n : need) {
            boolean found = false;
            for (Object e : l) {
                if (String.valueOf(e).equals(String.valueOf(n))) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings("unchecked")
    static boolean match(Map<String, Object> d, Map<String, Object> q) {
        for (Map.Entry<String, Object> e : q.entrySet()) {
            if (e.getKey().equals("$or")) {
                boolean any = false;
                for (Object sub : (List<?>) e.getValue()) {
                    if (match(d, (Map<String, Object>) sub)) {
                        any = true;
                        break;
                    }
                }
                if (!any) {
                    return false;
                }
            } else {
                Object v = d.get(e.getKey());
                if (v == null || !matchField(v, e.getValue())) {
                    return false;
                }
            }
        }
        return true;
    }

    public static void main(String[] args) {
        List<Map<String, Object>> goods = new ArrayList<>();
        goods.add(new LinkedHashMap<>(Map.of("title", "手机 X1", "category", "数码", "price", 4999, "tags", List.of("新品", "5G"))));
        goods.add(new LinkedHashMap<>(Map.of("title", "耳机 P2", "category", "数码", "price", 399, "tags", List.of("促销"))));
        goods.add(new LinkedHashMap<>(Map.of("title", "棉麻衬衫", "category", "服饰", "price", 199, "tags", List.of("促销", "新品"))));
        goods.add(new LinkedHashMap<>(Map.of("title", "帆布鞋", "category", "服饰", "price", 129, "tags", List.of("清仓"))));

        System.out.println("price $gt 300        -> "
                + goods.stream().filter(d -> match(d, Map.of("price", Map.of("$gt", 300)))).map(d -> d.get("title")).toList());
        System.out.println("price $gte100 $lte500 -> "
                + goods.stream().filter(d -> match(d, Map.of("price", Map.of("$gte", 100, "$lte", 500)))).map(d -> d.get("title")).toList());
        System.out.println("category $in 数码/服饰 且 price>200 -> "
                + goods.stream().filter(d -> match(d, new LinkedHashMap<>(Map.of("category", Map.of("$in", List.of("数码", "服饰")))))).filter(d -> match(d, Map.of("price", Map.of("$gt", 200)))).map(d -> d.get("title")).toList());
        System.out.println("$or [category=服饰, price>4000] -> "
                + goods.stream().filter(d -> match(d, Map.of("$or", List.of(Map.of("category", "服饰"), Map.of("price", Map.of("$gt", 4000)))))).map(d -> d.get("title")).toList());
        System.out.println("tags $all [促销,新品] -> "
                + goods.stream().filter(d -> match(d, Map.of("tags", Map.of("$all", List.of("促销", "新品"))))).map(d -> d.get("title")).toList());
        System.out.println("tags 含「促销」（数组直觉匹配） -> "
                + goods.stream().filter(d -> match(d, Map.of("tags", "促销"))).map(d -> d.get("title")).toList());
        System.out.println("tags $size 1 -> "
                + goods.stream().filter(d -> match(d, Map.of("tags", Map.of("$size", 1)))).map(d -> d.get("title")).toList());
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 为查询引擎补上 $ne/$nin/$not/$elemMatch 四个操作符，并用「price 不等于 199 且 category 不在服饰」等 6 组查询验证，说明 $not 的操作数为什么是操作符文档而不是值，$elemMatch 为什么不能用两个平铺条件代替。
 * 2. 实现点路径取值 getIn(doc, "address.city")：支持任意深度嵌套，然后改造 matchField 支持 "address.city": "杭州" 查询，并测试字段缺失时返回 null 的行为。
 * 3. 思考题：tags 数组 10 万条文档里查询「含促销」没有索引会怎样？对比 ch34 哈希表与 92-09 倒排索引，说明给数组字段建多键索引（multikey）解决的是什么问题。
 * ============================================================
 */

