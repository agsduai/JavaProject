/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：93-08
 * 课名：Spring Data MongoDB 分层用法
 * ------------------------------------------------------------
 * 知识点：
 *   - **两把刀**：`MongoRepository`——接口声明即实现，方法名派生查询（findByCategoryAndPriceLessThan 自动翻译成条件）；`MongoTemplate`——手写 Criteria/Query，复杂条件、聚合、批量用它。**约定覆盖 80% 简单场景，Template 收拾 20% 硬骨头**。
 *   - **分层纪律**：Controller 只碰 DTO，Service 依赖 Repository/Template，**禁止在 Controller 直接摸库**；查询逻辑优先长在 Repository 派生方法或 @Query 注解里，长不出来再下沉到 Template。
 *   - **实体映射三件套**：`@Document("collection")` 指定集合名、`@Id` 标主键、`@Field("biz_name")` 改字段名；BigDecimal/LocalDate 等类型要显式注册 Converter，否则**悄悄存成别的类型**（老坑）。
 *   - **分页**：Repository 的 Pageable 是 skip+limit 的封装——翻到深处照样慢；**深翻页一律换 _id 游标**（39 章方案，93-11 落地）。
 *   - **派生查询的可读性边界**：findByCategoryAndSalesAuthorityCodeAndStatusOrderBySalesDesc 这种方法名本身就是坏味道——**可读性优先于约定**，写 @Query 或 Template 更诚实。
 *   - **N+1 与注入**：循环里逐个 findById 是文档版 N+1，用 `$in` 一次批量取回；把用户输入拼进查询字符串是注入同款（21 章 SQL 注入的 NoSQL 版），必须参数化 Criteria。
 *   - 易错点：实体字段名与文档字段对不上**不报错、静默映射成 null**（比异常更可怕）；Repository 与 Template 混用导致同一集合两套命名；把聚合逻辑散落在多个 Service 里无人维护。
 * ============================================================
 */

package com.heima.ch93;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

public class SpringDataMongo {
    record Goods(String id, String category, int price, int sales) {
        Map<String, Object> doc() {
            return new LinkedHashMap<>(Map.of("_id", id, "category", category,
                    "price", price, "sales", sales));
        }
    }

    /** 简化的 Criteria：条件用类型安全的 builder 拼，杜绝字符串拼接 */
    record Criteria(String field, String op, Object value) {
        static Criteria is(String field, Object v) {
            return new Criteria(field, "eq", v);
        }
        static Criteria lt(String field, Object v) {
            return new Criteria(field, "lt", v);
        }
        static Criteria gt(String field, Object v) {
            return new Criteria(field, "gt", v);
        }
        String toMongo() {
            return "eq".equals(op) ? field + ": " + value : field + ": {$" + op + ": " + value + "}";
        }
    }

    /** MongoRepository 模拟：方法名派生查询 */
    static class GoodsRepository {
        final List<Goods> store;

        GoodsRepository(List<Goods> store) {
            this.store = store;
        }

        /** findByCategoryAndPriceLessThan —— 派生查询名解析器 */
        List<Goods> findByCategoryAndPriceLessThan(String category, int price) {
            Criteria[] cs = {Criteria.is("category", category), Criteria.lt("price", price)};
            System.out.println("  [派生] findByCategoryAndPriceLessThan -> "
                    + cs[0].toMongo() + " AND " + cs[1].toMongo());
            return store.stream().filter(g -> g.category().equals(category)
                    && g.price() < price).toList();
        }

        /** $in 批量取回，替代循环 findById */
        List<Goods> findAllByIdIn(List<String> ids) {
            System.out.println("  [派生] findAllByIdIn -> _id: {$in: " + ids + "}");
            return store.stream().filter(g -> ids.contains(g.id())).toList();
        }
    }

    /** MongoTemplate 模拟：手写 Criteria 组合 */
    static class GoodsTemplate {
        final List<Goods> store;

        GoodsTemplate(List<Goods> store) {
            this.store = store;
        }

        List<Goods> find(List<Criteria> cs) {
            System.out.println("  [模板] find(" + cs.stream().map(Criteria::toMongo)
                    .reduce((a, b) -> a + ", " + b).orElse("{}") + ")");
            return store.stream().filter(g -> cs.stream().allMatch(c -> switch (c.op()) {
                case "eq" -> field(g, c.field()).equals(c.value());
                case "lt" -> toInt(field(g, c.field())) < toInt(c.value());
                case "gt" -> toInt(field(g, c.field())) > toInt(c.value());
                default -> false;
            })).toList();
        }

        static Object field(Goods g, String f) {
            return switch (f) {
                case "category" -> g.category();
                case "price" -> g.price();
                case "sales" -> g.sales();
                default -> null;
            };
        }

        static int toInt(Object o) {
            return ((Number) o).intValue();
        }
    }

    public static void main(String[] args) {
        List<Goods> store = List.of(
                new Goods("g1", "数码", 4999, 900),
                new Goods("g2", "数码", 399, 8800),
                new Goods("g3", "服饰", 199, 6000),
                new Goods("g4", "服饰", 129, 15000));

        System.out.println("【Repository：简单 CRUD 走约定】");
        GoodsRepository repo = new GoodsRepository(store);
        repo.findByCategoryAndPriceLessThan("数码", 4000).forEach(g -> System.out.println("    " + g));
        repo.findAllByIdIn(List.of("g1", "g3")).forEach(g -> System.out.println("    " + g));

        System.out.println();
        System.out.println("【Template：复杂条件走手写】");
        GoodsTemplate tpl = new GoodsTemplate(store);
        tpl.find(List.of(Criteria.is("category", "服饰"), Criteria.gt("sales", 7000)))
                .forEach(g -> System.out.println("    " + g));

        System.out.println();
        System.out.println("【分层纪律】Controller(DTO) -> Service(业务) -> Repository/Template(数据)");
        System.out.println("  反例：循环 findById（N+1）、字符串拼查询（注入）、方法名 60 个字符长");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给 GoodsRepository 增加 findByCategoryAndSalesGreaterThanOrderBySalesDesc 派生方法：先把方法名解析成 Criteria + 排序再执行；然后把同一个查询改写成 @Query 风格，对比两种写法的可读性。
 * 2. 模拟「静默映射坑」：实体字段 priceCents 与文档字段 price 对不上，打印映射结果为 null 的现象；再用 @Field 修复并总结上线路径（启动时字段比对检查）。
 * 3. 思考题：Controller 里直接注入 Template 写查询为什么是坏味道？从测试替身（33 章 Mock）、查询复用、权限校验三处各给一个理由。
 * ============================================================
 */

