/**
 * ============================================================
 * 课程来源：黑马程序员《2026版 AI+Java 零基础全套视频课程》
 *            B站 BV1TJxCzSEEZ（阿玮老师）
 * 说明：官方课程视频到第 14 章结束，本章为按同一格式补充的扩展内容
 * 课号：93-06
 * 课名：索引与执行计划
 * ------------------------------------------------------------
 * 知识点：
 *   - **默认只有 _id 索引**：任何其他查询没索引就是 **COLLSCAN（全集合扫描）**——与 20 章全表扫、77 章 B+ 树同一件事的文档库版本。
 *   - **复合索引与 ESR 原则**：**E**quality 等值字段在前 → **S**ort 排序字段居中 → **R**ange 范围字段殿后；顺序错了，排序就要在内存里现做（sort 阶段超 100MB 直接报错）。
 *   - **explain 三档**：`queryPlanner` 只看选了什么计划；`executionStats` 真实执行，看 **totalDocsExamined / nReturned 的检视比**——比值越接近 1 越健康，1 万比 10 就是没走对索引（77 章执行计划同款方法论）。
 *   - **覆盖查询（covered query）**：查询条件 + 投影字段全部在索引里时**不回表取文档**——与 77 章覆盖索引完全同构，是详情页 QPS 的最后一档加速。
 *   - **部分索引 / TTL 索引**：只给满足条件的文档建索引（如 only 未完成订单）省空间省写放大；**TTL 索引**按时间自动删文档——会话、验证码、临时任务场景对照 25 章 Redis 过期。
 *   - **索引的写税**：每个索引都让写入多维护一棵树——写入密集集合要克制；低选择性字段（性别、状态）单独建索引几乎无效（区分度思想同 77 章）。
 *   - 易错点：正则只有前缀锚定 `^abc` 走索引，中间匹配 `abc.*` 不走；$in 大列表让索引退化；为每个查询各建一个索引而不是合并成复合索引；建了索引从不看 explain 就上线。
 * ============================================================
 */

package com.heima.ch93;

// ==================== 示例代码 ====================

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class IndexAndExplain {
    /** ESR 索引顾问 + explain 检视比模拟 */
    record QueryPlan(String desc, long docsExamined, long nReturned) {
        double ratio() {
            return nReturned == 0 ? Double.POSITIVE_INFINITY : (double) docsExamined / nReturned;
        }
    }

    /** 按 ESR 顺序给查询推荐复合索引字段顺序 */
    static String esrIndex(String eq, String sortField, String range) {
        StringBuilder sb = new StringBuilder("{ ");
        if (eq != null) {
            sb.append(eq).append(": 1, ");
        }
        if (sortField != null) {
            sb.append(sortField).append(": -1, ");
        }
        if (range != null) {
            sb.append(range).append(": 1");
        }
        return sb.append(" }").toString().replaceAll(", }$", " }");
    }

    public static void main(String[] args) {
        // 1) 详情页查询：类目等值 + 销量倒序 + 价格区间
        System.out.println("【查询】{category: \"数码\"} 排序 sales desc 范围 price 100~3000");
        System.out.println("ESR 推荐索引 = " + esrIndex("category", "sales", "price"));
        System.out.println("  E=category(等值) S=sales(排序) R=price(范围) —— 顺序不可换");

        // 2) explain executionStats：有没有索引差多少
        System.out.println();
        System.out.println("【explain】检视比 = totalDocsExamined / nReturned");
        List<QueryPlan> plans = List.of(
                new QueryPlan("COLLSCAN 无索引（10 万文档取 50 条）", 100_000, 50),
                new QueryPlan("IXSCAN 但字段顺序错（先 range）", 12_000, 50),
                new QueryPlan("IXSCAN ESR 正确 + 覆盖投影", 57, 50));
        for (QueryPlan p : plans) {
            System.out.printf("  %-38s examined=%7d returned=%3d 检视比=%8.0f%n",
                    p.desc(), p.docsExamined(), p.nReturned(), p.ratio());
        }
        System.out.println("  判据：检视比接近 1 才叫走对了索引；>100 先修索引再谈加机器");

        // 3) 覆盖查询：条件与投影全在索引里，不回表
        System.out.println();
        System.out.println("【覆盖查询】索引 {category:1, sales:-1, price:1} 查 category+投影 sales/price");
        System.out.println("  totalDocsExamined=0（只读索引），fetch 阶段消失 —— 77 章覆盖索引同款");

        // 4) TTL 索引：验证码文档 300 秒后由 mongod 自动删除
        System.out.println();
        System.out.println("【TTL 索引】expireAfterSeconds=300");
        long now = System.currentTimeMillis() / 1000;
        Map<String, Long> captcha = new LinkedHashMap<>();
        captcha.put("c1", now - 100); // 存活
        captcha.put("c2", now - 301); // 过期
        captcha.forEach((k, v) -> System.out.printf("  %s 创建于 %ds 前 -> %s%n",
                k, now - v, now - v > 300 ? "TTL 后台删除" : "存活"));

        // 5) 写税
        System.out.println();
        System.out.println("【索引不是越多越好】每个索引：写入多一棵树 + 内存一份驻留");
        System.out.println("  规则：读密集集合按 ESR 精建；写入密集集合宁可用 COLLSCAN 的低频查询也不滥建");
    }
}

/*
 * ============================================================
 * 课后练习题（无参考答案）
 * ------------------------------------------------------------
 * 1. 给「订单集合：{userId 等值, createdAt 排序, amount 范围}」写出 ESR 索引；再把范围字段挪到最前，画两次执行的 examined/returned 对比，解释为什么 E 在前 S 在中 R 在后。
 * 2. 为 MiniCollection（93-02）实现一个真索引：category -> 文档位置的倒排 Map，用 1 万条数据对比有索引与无索引的查询扫描次数，输出你自己的 executionStats。
 * 3. 思考题：TTL 索引与 Redis 的 EXPIRE 有什么本质差别（谁负责删除、删除精度、能否当主键）？哪些场景两者都能用，你选哪个，为什么？
 * ============================================================
 */

