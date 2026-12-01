/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：93-11
 * 课名：综合案例：商品详情与评价库端到端
 * ------------------------------------------------------------
 * 知识点：
 *   - **全章收口**：一条商品详情链路把建模（93-05）、索引（93-06）、游标翻页（93-02）、缓存一致性（93-09 + 81 章）串成闭环，决策全部可量化。
 *   - **存储分工**：MySQL 存交易与库存（强事务）、MongoDB 存商品详情与评价（半结构化 + 整对象读）、Redis 存热点详情（缓存）、ES 存可搜索副本（93-09 变更流驱动）——四个库各做自己最擅长的事。
 *   - **读路径**：详情页 = 商品文档一次投影读出（含评价摘要）；评价列表 = product_id 等值 + _id 游标，每页 10 条，不 skip。
 *   - **写路径**：改价在 MySQL 事务提交 → MongoDB 变更流收到 update → 删 Redis 缓存（下次读回源重建）；**先落库后删缓存**的顺序是一致性关键（81-05/81-06）。
 *   - **验证口径**：每一步都拿数字说话——检视比接近 1:1、翻页延迟不随页数增长、缓存不一致窗口 = 变更流延迟（通常亚秒）。
 * ============================================================
 */

package com.heima.ch93;

// ==================== 示例代码 ====================

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ProductReviewCase {
    /** 商品文档：嵌评价摘要（混合建模 93-05），全量评价在独立集合 */
    static Map<String, Object> productDoc() {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("_id", "g1");
        p.put("category", "数码");
        p.put("title", "手机 X1");
        p.put("price", 4999);
        p.put("params", Map.of("screen", "6.7寸", "battery", "5000mAh"));
        p.put("review_summary", Map.of("count", 102_400, "avg_stars", 4.3,
                "latest", List.of("续航强", "拍照好")));
        return p;
    }

    /** 评价集合：按 product_id + _id 游标翻页（93-02/93-11） */
    static List<Map<String, Object>> reviewsPage(List<Map<String, Object>> all,
                                                  String productId, String cursor, int size) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : all) {
            if (!productId.equals(r.get("product_id"))) {
                continue;
            }
            if (cursor != null && ((String) r.get("_id")).compareTo(cursor) <= 0) {
                continue; // _id 天然粗略有序，只往后翻
            }
            out.add(r);
            if (out.size() == size) {
                break;
            }
        }
        return out;
    }

    public static void main(String[] args) {
        System.out.println("========== 商品详情与评价库落地 ==========");

        // 1) 存储分工
        System.out.println("【存储分工】");
        System.out.println("  MySQL   : SKU/库存/订单（强事务，20/51 章）");
        System.out.println("  MongoDB : 商品详情（品类异构字段）+ 评价（93 章）");
        System.out.println("  Redis   : 热点详情缓存（25/81 章）");
        System.out.println("  ES      : 商品搜索副本（变更流驱动，38 章）");

        // 2) 读路径：一次投影 + 游标翻页
        System.out.println();
        System.out.println("【读路径】详情页一次投影读出（无二次回表）：");
        Map<String, Object> p = productDoc();
        System.out.println("  {title, price, params, review_summary} = "
                + p.get("title") + " / ￥" + p.get("price") + " / " + p.get("review_summary"));

        List<Map<String, Object>> reviews = new ArrayList<>();
        for (int i = 1; i <= 23; i++) {
            reviews.add(Map.of("_id", String.format("r%03d", i), "product_id", "g1",
                    "stars", i % 5 + 1, "content", "评价内容" + i));
        }
        String cursor = null;
        System.out.println();
        System.out.println("【评价游标翻页】每页 10 条，无 skip：");
        for (int page = 1; page <= 3; page++) {
            List<Map<String, Object>> rows = reviewsPage(reviews, "g1", cursor, 10);
            if (rows.isEmpty()) {
                System.out.println("  第" + page + "页：无数据");
                break;
            }
            cursor = (String) rows.getLast().get("_id");
            System.out.printf("  第%d页：%s ... 下一页游标=%s%n", page,
                    rows.getFirst().get("_id") + "~" + cursor, cursor);
        }

        // 3) 索引
        System.out.println();
        System.out.println("【索引】评价集合 {product_id:1, _id:1}");
        System.out.println("  ESR：等值 product_id=E，_id 排序=S；explain 检视比 10:10 ≈ 1:1");

        // 4) 写路径时序
        System.out.println();
        System.out.println("【改价时序】");
        System.out.println("  t0 MySQL 事务提交 price=4599（库存交易库先落）");
        System.out.println("  t1 变更流收到 update（changedFields={price:4599}）");
        System.out.println("  t2 删除 Redis key=product:g1（亚秒级，缓存不一致窗口≈t2-t0）");
        System.out.println("  t3 下个读请求 miss -> 从 MongoDB 回源重建 -> 用户看到新价格");
        System.out.println("  纪律：先改库后删缓存；删缓存失败靠变更流重试 + 81 章延迟双删兜底");

        // 5) 分片键
        System.out.println();
        System.out.println("【分片】评价集合按 productId 哈希：");
        System.out.println("  高基数（商品多）+ 查询必带 product_id（点射）+ 取值不随时间倾斜");
        System.out.println("  不带 product_id 的全局评价统计走离线（59/63 章），不做在线广播");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 把案例改成可运行的三层结构：GoodsRepository（Mongo 语义）+ ReviewService（游标翻页）+ CacheLayer（get/delete），改价方法里严格按「MySQL 提交 → 变更流 → 删缓存」顺序调用，打印完整时序。
 * 2. 为评价翻页加上一页/总数边界：末页不足 10 条时正确结束，空集合与游标越界都不抛异常；写 5 条断言（对照 33 章测试用例）。
 * 3. 思考题：如果变更流在 t1 积压了 30 秒，这期间用户可能读到什么？给出「读旧值可接受的业务」与「不可接受必须回源 MySQL」的业务各一个，并说明缓存 TTL 为什么仍是最后一道防线。
 * ============================================================
 */

/*
 * ============================================================
 * 本章综合练习（无参考答案）
 * ------------------------------------------------------------
 * 【场景】
 * 中型电商的商品库遇到瓶颈：商品字段因品类差异极大（服饰有尺码表、数码有参数表），MySQL 宽表 300 列还在长，改一次字段要排 DDL 工单；商品详情页 QPS 1 万，评价已积累 5000 万条，评价深翻页 越翻越慢。要求给出 MongoDB 落地方案：建模、索引、读写路径、与 MySQL/Redis 的分工、变更同步 与分片键论证，并用验证数据支撑每个决策。
 * 【呼应】文档库补齐课程最后一块存储版图：交易归 MySQL、热点归 Redis、检索归 ES、半结构化整对象归 MongoDB。
 * 【任务】
 * 1. 建模：用「嵌入 vs 引用」三问（一起读吗、会无限增长吗、要按子维度查吗）决定商品/SKU/评价/参数表各放哪，画出文档结构并说明 16MB 上限与增长约束怎么影响决策。
 * 2. 索引：为详情页查询（类目等值 + 销量排序 + 价格区间过滤）写出符合 ESR 原则的复合索引，并用 explain 的 examined/returned 比值验证索引是否有效。
 * 3. 读写路径：详情页要一次投影读出（不二次回表）；评价列表改用 _id 游标翻页替代 skip；写出「类目均价 Top3」聚合管道并说明 $match 放最前面的原因。
 * 4. 分工与一致性：明确 MySQL 管交易库存、MongoDB 管详情评价、Redis 管热点的边界；给出改价后「MySQL 事务提交 → 变更流通知 → 删缓存」的时序，并与 ch81 延迟双删对比优劣。
 * 5. 容量：为 5000 万条评价选分片键，用高基数、低突变、查询常带三条件论证；预测按商品查评价与不带分片键查询各自的执行形态（点射 vs 广播）。
 * 【验收清单】
 * [ ] [ ] 每个集合的建模决策都有三问依据，每一处引用都配了对应索引说明。
 * [ ] [ ] 详情页读取只需一次文档查询，explain 的 examined/returned 接近 1:1。
 * [ ] [ ] 评价深翻页不再用 skip，游标翻页可复现且每页条数稳定。
 * [ ] [ ] 多文档事务只出现在确需跨文档一致的场景，其余全部用单文档原子性覆盖。
 * [ ] [ ] 分片键论证覆盖高基数、低突变、查询常带三点，并量化了广播查询的代价。
 * [ ] [ ] 改价链路时序图完整：MySQL 先落库、变更流后删缓存，缓存 miss 回源读到新价格。
 * ============================================================
 */

